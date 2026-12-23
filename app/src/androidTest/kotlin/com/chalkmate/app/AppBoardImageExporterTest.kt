package com.chalkmate.app

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chalkmate.app.pdf.AppBoardImageExporter
import com.chalkmate.app.pdf.EXPORTS_DIR_NAME
import com.chalkmate.app.pdf.createShareImageIntent
import com.chalkmate.app.pdf.fileProviderAuthority
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.ExportedImage
import com.chalkmate.core.domain.api.MIME_TYPE_PNG
import com.chalkmate.core.ink.api.InkPngExporter
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.DataInputStream
import java.io.File
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class AppBoardImageExporterTest {
    private lateinit var context: Context
    private lateinit var exportsDir: File

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        exportsDir = File(context.cacheDir, EXPORTS_DIR_NAME)
        exportsDir.deleteRecursively()
    }

    @After
    fun tearDown() {
        exportsDir.deleteRecursively()
    }

    @Test
    fun exportPagePngWritesValidPngPrunesStaleAndBuildsLeastPrivilegeSendIntent(): Unit = runBlocking {
        exportsDir.mkdirs()
        val stalePdf = File(exportsDir, "notes_stale.pdf").apply { writeText("old-pdf") }
        val stalePng = File(exportsDir, "page_stale.png").apply { writeText("old-png") }
        val staleDir = File(exportsDir, "nested").apply { mkdirs() }

        val board = sampleBoard()
        val page = board.pages.single()
        val exporter = AppBoardImageExporter(context, StubBoardReader { board }, TestDispatchers)

        val result = exporter.exportPagePng(board.id, page.id)
        val exported = result.getOrThrow()

        assertEquals(MIME_TYPE_PNG, exported.mimeType)
        assertTrue(exported.displayName.startsWith("page_") && exported.displayName.endsWith(".png"))
        assertFalse(board.id.value in exported.displayName || page.id.value in exported.displayName)
        assertTrue(exported.sizeBytes > 0L)

        assertFalse(stalePdf.exists())
        assertFalse(stalePng.exists())
        assertFalse(staleDir.exists())

        val outputFile = File(exportsDir, exported.displayName)
        assertTrue(outputFile.isFile)
        assertEquals(exported.sizeBytes, outputFile.length())
        val header = ByteArray(PNG_SIGNATURE.size)
        DataInputStream(outputFile.inputStream()).use { it.readFully(header) }
        assertContentEquals(PNG_SIGNATURE, header)

        val bitmap = assertNotNull(BitmapFactory.decodeFile(outputFile.absolutePath))
        try {
            assertEquals(InkPngExporter.PAGE_WIDTH_PX, bitmap.width)
            assertEquals(InkPngExporter.PAGE_HEIGHT_PX, bitmap.height)
        } finally {
            bitmap.recycle()
        }

        val uri = exported.uri.toUri()
        assertEquals("content", uri.scheme)
        assertEquals(fileProviderAuthority(context.packageName), uri.authority)

        val intent = assertNotNull(createShareImageIntent(context, exported))
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals(MIME_TYPE_PNG, intent.type)
        assertEquals(uri, intent.streamExtraUri())
        assertEquals(uri, intent.clipData?.getItemAt(0)?.uri)
        assertTrue((intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    }

    @Test
    fun createShareImageIntentRejectsInvalidSchemeAuthorityOrMime() {
        val validUri = "content://${fileProviderAuthority(context.packageName)}/exports/page_abcd.png"
        assertNull(
            createShareImageIntent(
                context,
                ExportedImage("file:///data/local/tmp/page.png", "page_abcd.png", MIME_TYPE_PNG, 128L),
            ),
        )
        assertNull(
            createShareImageIntent(
                context,
                ExportedImage("content://com.evil.provider/exports/page.png", "page_abcd.png", MIME_TYPE_PNG, 128L),
            ),
        )
        assertNull(
            createShareImageIntent(
                context,
                ExportedImage(validUri, "page_abcd.png", "application/pdf", 128L),
            ),
        )
    }

    @Test
    fun exportPagePngFailsForMissingBoardMissingPageAndCorruptBoard(): Unit = runBlocking {
        val board = sampleBoard()
        val missingPageId = PageId("p_01MA462BM0A92QP5MEK5NJE999")

        val missingBoardExporter = AppBoardImageExporter(context, StubBoardReader { null }, TestDispatchers)
        val missingBoardFailure =
            missingBoardExporter.exportPagePng(board.id, board.pages.single().id).exceptionOrNull()
        assertIs<IllegalArgumentException>(missingBoardFailure)

        val missingPageExporter = AppBoardImageExporter(context, StubBoardReader { board }, TestDispatchers)
        val missingPageFailure = missingPageExporter.exportPagePng(board.id, missingPageId).exceptionOrNull()
        assertIs<IllegalArgumentException>(missingPageFailure)

        val corruptExporter = AppBoardImageExporter(
            context,
            StubBoardReader { throw CorruptOpLogException(board.id, "Corrupt fixture log") },
            TestDispatchers,
        )
        val corruptFailure = corruptExporter.exportPagePng(board.id, board.pages.single().id).exceptionOrNull()
        assertIs<CorruptOpLogException>(corruptFailure)
    }

    @Suppress("DEPRECATION")
    private fun Intent.streamExtraUri(): Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
        getParcelableExtra(Intent.EXTRA_STREAM)
    }

    private fun sampleBoard(): Board {
        val boardId = BoardId("b_01MA462BM0A92QP5MEK5NJE573")
        val pageId = PageId("p_01MA462BM0A92QP5MEK5NJE573")
        val stroke = Element.Stroke(
            id = ElementId("e_01MA462BM0A92QP5MEK5NJE573"),
            bounds = Bounds(x = 100.0, y = 120.0, w = 200.0, h = 40.0),
            brush = Brush(family = BrushFamily.PEN, size = 4.0, color = ColorToken("ink.blue")),
            points = listOf(
                StrokePoint(x = 100.0, y = 120.0, p = 0.5, t = 0L),
                StrokePoint(x = 200.0, y = 140.0, p = 0.6, t = 16L),
                StrokePoint(x = 300.0, y = 160.0, p = 0.5, t = 32L),
            ),
        )
        return Board(
            id = boardId,
            pages = listOf(Page(id = pageId, background = PageBackground.GRID, elements = listOf(stroke))),
            title = "Secret lesson title",
        )
    }

    private class StubBoardReader(private val provider: suspend (BoardId) -> Board?) : BoardReader {
        override fun observeBoardIds(): Flow<List<BoardId>> = flowOf(emptyList())

        override fun observeBoard(boardId: BoardId): Flow<Board?> = flowOf(null)

        override suspend fun getBoard(boardId: BoardId): Board? = provider(boardId)
    }

    private object TestDispatchers : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Main.immediate
        override val io: CoroutineDispatcher = Dispatchers.IO
        override val default: CoroutineDispatcher = Dispatchers.Default
    }

    private companion object {
        val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    }
}
