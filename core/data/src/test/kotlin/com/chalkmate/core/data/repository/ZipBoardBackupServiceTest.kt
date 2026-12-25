package com.chalkmate.core.data.repository

import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.LocalImageAssetStore
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.tagsFor
import com.chalkmate.core.domain.api.withBoardTags
import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.UserId
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class ZipBoardBackupServiceTest {
    @TempDir
    lateinit var tempDir: File

    private val t0 = Instant.parse("2026-12-24T09:00:00Z")
    private val validPng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4)

    @Test
    fun `export and import round-trip remaps all IDs, keeps title, preserves undo and assets`() = runTest {
        val h = newHarness(testScheduler)
        val srcBoard = BoardId("b_orig")
        val assetId = AssetId("a_pic1")
        h.assets.putPng(assetId, validPng)
        val ops = sampleRoundTripOps(h.ids, srcBoard, assetId)
        h.repo.appendAll(ops)

        val outFile = File(tempDir, "backup.chalkmate")
        val exportSize = h.service.exportToFile(srcBoard, outFile).getOrThrow()
        assertTrue(exportSize > 0L && outFile.isFile)

        val imported = h.service.importFromStream(outFile.inputStream()).getOrThrow()
        assertNotEquals(srcBoard, imported.boardId)
        assertEquals("Fractions Lesson", imported.title)
        assertEquals(2, imported.pageCount)
        assertEquals(ops.size, imported.opCount)
        assertEquals(1, imported.assetCount)

        val importedOps = h.repo.getOps(imported.boardId)
        assertEquals(2, h.repo.boards.size)
        val importedBoard = BoardReducer.reduce(imported.boardId, importedOps)
        assertEquals("Fractions Lesson", importedBoard.title)
        val img0 = assertIs<Element.Image>(importedBoard.pages[0].elements[0])
        val img1 = assertIs<Element.Image>(importedBoard.pages[0].elements[1])
        assertEquals("Slice", img0.alt)
        assertEquals("Pie chart", img1.alt)
        assertEquals(img0.assetId, img1.assetId)
        assertNotEquals(assetId, img0.assetId)
        assertTrue(h.assets.getPngBytes(img0.assetId)!!.contentEquals(validPng))
        assertTrue(UndoRedoHistory.rebuild(imported.boardId, importedOps).canUndo)
    }

    private fun sampleRoundTripOps(ids: IdGenerator, srcBoard: BoardId, assetId: AssetId): List<CanvasOp> {
        val p1 = PageId("p_1")
        val p2 = PageId("p_2")
        val e1 = ElementId("e_1")
        val e2 = ElementId("e_2")
        val teacher = Author.Teacher(UserId("u_7"))
        return listOf(
            CanvasOp.CreatePage(
                ids.nextOpId(),
                srcBoard,
                p1,
                Author.System(SystemReason.TEMPLATE),
                PageSpec(0, PageBackground.GRID, "Intro"),
                t0,
            ),
            CanvasOp.SetBoardTitle(ids.nextOpId(), srcBoard, teacher, "Fractions Lesson", t0),
            CanvasOp.CreatePage(ids.nextOpId(), srcBoard, p2, teacher, PageSpec(1, PageBackground.PLAIN), t0),
            CanvasOp.AddElement(
                ids.nextOpId(),
                srcBoard,
                p1,
                teacher,
                Element.Image(e1, Bounds(10.0, 20.0, 100.0, 80.0), assetId, "Pie chart"),
                t0,
            ),
            CanvasOp.AddElement(
                ids.nextOpId(),
                srcBoard,
                p1,
                teacher,
                Element.Image(e2, Bounds(30.0, 40.0, 60.0, 60.0), assetId, "Slice"),
                t0,
            ),
            CanvasOp.ReorderElements(ids.nextOpId(), srcBoard, p1, teacher, listOf(e2, e1), t0),
        )
    }

    @Test
    fun `import rejects zip-slip, unknown entries, duplicate entries, bad manifest, bad PNG, and corrupt ops`() =
        runTest {
            val h = newHarness(testScheduler)
            val goodOps = validMinimalOps(h.ids)
            val goodOpsLine = goodOps.joinToString("\n", transform = CanvasOpJson::encodeOp)

            val attacks = listOf(
                zipOf("manifest.json" to BACKUP_MANIFEST_JSON.toByteArray(), "../evil" to byteArrayOf(1)),
                zipOf(
                    "manifest.json" to BACKUP_MANIFEST_JSON.toByteArray(),
                    "ops.jsonl" to goodOpsLine.toByteArray(),
                    "notes.txt" to byteArrayOf(1),
                ),
                zipOf(
                    "manifest.json" to BACKUP_MANIFEST_JSON.toByteArray(),
                    "ops.jsonl" to goodOpsLine.toByteArray(),
                    "assets/bad/name.png" to validPng,
                ),
                zipOf(
                    "manifest.json" to """{"format":"other","version":1}""".toByteArray(),
                    "ops.jsonl" to goodOpsLine.toByteArray(),
                ),
                zipOf(
                    "manifest.json" to """{"format":"chalkmate-board","version":2}""".toByteArray(),
                    "ops.jsonl" to goodOpsLine.toByteArray(),
                ),
                zipOf(
                    "manifest.json" to BACKUP_MANIFEST_JSON.toByteArray(),
                    "ops.jsonl" to goodOpsLine.toByteArray(),
                    "assets/a_bad.png" to byteArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8),
                ),
                zipOf("manifest.json" to BACKUP_MANIFEST_JSON.toByteArray(), "ops.jsonl" to "{bad json".toByteArray()),
                zipOf("ops.jsonl" to goodOpsLine.toByteArray()),
                zipOf("manifest.json" to BACKUP_MANIFEST_JSON.toByteArray()),
            )
            attacks.forEach { bytes ->
                assertTrue(h.service.importFromStream(ByteArrayInputStream(bytes)).isFailure)
            }
            assertTrue(h.repo.boards.isEmpty())
            assertTrue(h.assets.store.isEmpty())
        }

    @Test
    fun `import enforces entry count, uncompressed byte cap, asset size cap, and max ops cap`() = runTest {
        val h = newHarness(
            testScheduler,
            BackupLimits(
                maxEntries = 3,
                maxTotalUncompressedBytes = 1024L,
                maxAssetBytes = 32,
                maxOpsCount = 1,
            ),
        )
        val goodOps = validMinimalOps(h.ids)
        val goodOpsLine = goodOps.joinToString("\n", transform = CanvasOpJson::encodeOp)

        val tooManyEntries = zipOf(
            "manifest.json" to BACKUP_MANIFEST_JSON.toByteArray(),
            "ops.jsonl" to goodOpsLine.toByteArray(),
            "assets/a_1.png" to validPng,
            "assets/a_2.png" to validPng,
        )
        val oversizedTotal = zipOf(
            "manifest.json" to BACKUP_MANIFEST_JSON.toByteArray(),
            "ops.jsonl" to (" ".repeat(1100) + "\n" + goodOpsLine).toByteArray(),
        )
        val oversizedAsset = zipOf(
            "manifest.json" to BACKUP_MANIFEST_JSON.toByteArray(),
            "ops.jsonl" to goodOpsLine.toByteArray(),
            "assets/a_1.png" to (validPng + ByteArray(40)),
        )
        val twoOps = validMinimalOps(h.ids) + CanvasOp.SetBoardTitle(
            h.ids.nextOpId(),
            BoardId("b_min"),
            Author.Teacher(UserId("u_7")),
            "Extra",
            t0,
        )
        val tooManyOps = zipOf(
            "manifest.json" to BACKUP_MANIFEST_JSON.toByteArray(),
            "ops.jsonl" to twoOps.joinToString("\n", transform = CanvasOpJson::encodeOp).toByteArray(),
        )
        listOf(tooManyEntries, oversizedTotal, oversizedAsset, tooManyOps).forEach { bytes ->
            assertTrue(h.service.importFromStream(ByteArrayInputStream(bytes)).isFailure)
        }
        assertTrue(h.repo.boards.isEmpty())
    }

    @Test
    fun `import rolls back written assets when opLogWriter fails`() = runTest {
        val h = newHarness(testScheduler, failWrite = true)
        val ops = listOf(
            CanvasOp.CreatePage(
                h.ids.nextOpId(),
                BoardId("b_rb"),
                PageId("p_1"),
                Author.System(SystemReason.TEMPLATE),
                PageSpec(0, PageBackground.PLAIN),
                t0,
            ),
            CanvasOp.AddElement(
                h.ids.nextOpId(),
                BoardId("b_rb"),
                PageId("p_1"),
                Author.Teacher(UserId("u_7")),
                Element.Image(ElementId("e_1"), Bounds(0.0, 0.0, 50.0, 50.0), AssetId("a_rb1"), "Rollback"),
                t0,
            ),
        )
        val archive = zipOf(
            "manifest.json" to BACKUP_MANIFEST_JSON.toByteArray(),
            "ops.jsonl" to ops.joinToString("\n", transform = CanvasOpJson::encodeOp).toByteArray(),
            "assets/a_rb1.png" to validPng,
        )
        assertTrue(h.service.importFromStream(ByteArrayInputStream(archive)).isFailure)
        assertTrue(h.assets.store.isEmpty())
        assertTrue(h.repo.boards.isEmpty())
    }

    @Test
    fun `untagged export stays v1, tagged export emits v2 and restores tags onto remapped boardId`() = runTest {
        val settings = FakeSessionSettingsRepository()
        val h = newHarness(testScheduler, sessionSettingsRepository = settings)
        val untaggedId = BoardId("b_min")
        h.repo.appendAll(validMinimalOps(h.ids))
        val v1File = File(tempDir, "untagged.chalkmate")
        assertTrue(h.service.exportToFile(untaggedId, v1File).getOrThrow() > 0L)
        assertEquals(BACKUP_MANIFEST_JSON, readManifestText(v1File))

        val taggedId = BoardId("b_tagged")
        val taggedOps = validMinimalOps(h.ids).map {
            (it as CanvasOp.CreatePage).copy(boardId = taggedId)
        }
        h.repo.appendAll(taggedOps)
        settings.updateSettings { it.withBoardTags(taggedId, setOf("Algebra", "Grade 8")) }
        val v2File = File(tempDir, "tagged.chalkmate")
        assertTrue(h.service.exportToFile(taggedId, v2File).getOrThrow() > 0L)
        assertEquals(
            """{"format":"chalkmate-board","version":2,"tags":["Algebra","Grade 8"]}""",
            readManifestText(v2File),
        )

        val imported = h.service.importFromStream(v2File.inputStream()).getOrThrow()
        assertNotEquals(taggedId, imported.boardId)
        assertEquals(setOf("Algebra", "Grade 8"), settings.getSettings().tagsFor(imported.boardId))
        assertEquals(setOf("Algebra", "Grade 8"), settings.getSettings().tagsFor(taggedId))
    }

    @Test
    fun `import rejects malformed v2 manifests, unknown keys, excess tags, and oversized tags`() = runTest {
        val h = newHarness(testScheduler, sessionSettingsRepository = FakeSessionSettingsRepository())
        val goodOpsLine = validMinimalOps(h.ids).joinToString("\n", transform = CanvasOpJson::encodeOp)
        val badManifests = listOf(
            """{"format":"chalkmate-board","version":1,"tags":["Math"]}""",
            """{"format":"chalkmate-board","version":2,"tags":[]}""",
            """{"format":"chalkmate-board","version":2,"tags":["Math"],"extra":true}""",
            """{"format":"chalkmate-board","version":2,"tags":["a","b","c","d","e","f"]}""",
            """{"format":"chalkmate-board","version":2,"tags":["${"x".repeat(25)}"]}""",
            """{"format":"chalkmate-board","version":3}""",
            """{"format":"chalkmate-board","version":2,"tags":["   "]}""",
            """not-json""",
        )
        badManifests.forEach { json ->
            val archive = zipOf(
                "manifest.json" to json.toByteArray(Charsets.UTF_8),
                "ops.jsonl" to goodOpsLine.toByteArray(Charsets.UTF_8),
            )
            assertTrue(
                h.service.importFromStream(ByteArrayInputStream(archive)).isFailure,
                "Expected rejection for manifest: $json",
            )
        }
        assertTrue(h.repo.boards.isEmpty())
    }

    private fun readManifestText(file: File): String = java.util.zip.ZipFile(file).use { zip ->
        zip.getInputStream(zip.getEntry(BACKUP_MANIFEST_ENTRY)).readBytes().toString(Charsets.UTF_8)
    }

    private fun validMinimalOps(ids: IdGenerator): List<CanvasOp> = listOf(
        CanvasOp.CreatePage(
            ids.nextOpId(),
            BoardId("b_min"),
            PageId("p_1"),
            Author.System(SystemReason.TEMPLATE),
            PageSpec(0, PageBackground.PLAIN),
            t0,
        ),
    )

    private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, data) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun newHarness(
        scheduler: TestCoroutineScheduler,
        limits: BackupLimits = BackupLimits(),
        failWrite: Boolean = false,
        sessionSettingsRepository: SessionSettingsRepository? = null,
    ): Harness {
        val ids = FakeIdGenerator()
        val repo = InMemoryOpLogRepo(failWrite)
        val assets = InMemoryAssetStore()
        val service = ZipBoardBackupService(
            repo,
            repo,
            assets,
            ids,
            FakeDispatcherProvider(scheduler),
            limits,
            sessionSettingsRepository,
        )
        return Harness(ids, repo, assets, service)
    }

    private class Harness(
        val ids: IdGenerator,
        val repo: InMemoryOpLogRepo,
        val assets: InMemoryAssetStore,
        val service: ZipBoardBackupService,
    )

    private class InMemoryOpLogRepo(private val failWrite: Boolean) :
        OpLogReader,
        OpLogWriter {
        val boards = linkedMapOf<BoardId, MutableList<CanvasOp>>()
        override fun observeOps(boardId: BoardId): Flow<List<CanvasOp>> = MutableStateFlow(boards[boardId].orEmpty())
        override suspend fun getOps(boardId: BoardId): List<CanvasOp> = boards[boardId].orEmpty()
        override suspend fun append(op: CanvasOp) = appendAll(listOf(op))
        override suspend fun appendAll(ops: List<CanvasOp>) {
            if (failWrite) throw IOException("simulated DB failure")
            if (ops.isEmpty()) return
            val boardId = ops.first().boardId
            val list = boards.getOrPut(boardId) { mutableListOf() }
            UndoRedoHistory.validateAppendAll(boardId, list, ops)
            list.addAll(ops)
        }
    }

    private class InMemoryAssetStore : LocalImageAssetStore {
        val store = linkedMapOf<AssetId, ByteArray>()
        override suspend fun putPng(assetId: AssetId, pngBytes: ByteArray): Result<Unit> {
            store[assetId] = pngBytes.copyOf()
            return Result.success(Unit)
        }
        override suspend fun getPngBytes(assetId: AssetId): ByteArray? = store[assetId]?.copyOf()
        override suspend fun deleteAsset(assetId: AssetId) {
            store.remove(assetId)
        }
        override suspend fun listAssetIds(): Set<AssetId> = store.keys.toSet()
        override suspend fun deleteUnreferenced(referencedAssetIds: Set<AssetId>): Int = 0
    }
}
