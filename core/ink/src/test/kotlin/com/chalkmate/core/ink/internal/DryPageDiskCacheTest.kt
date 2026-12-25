package com.chalkmate.core.ink.internal

import androidx.compose.ui.graphics.Color
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.UNSCOPED_DERIVED_FILES_FOLDER
import com.chalkmate.core.model.derivedFilesFolderName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException
import java.nio.file.Path
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DryPageDiskCacheTest {
    private val lightPalette = InkSurfacePalette(
        pageColor = Color(0xFFFFFFFF),
        isDarkTheme = false,
        strokeColors = mapOf("ink.default" to Color(0xFF111827), "ink.accent" to Color(0xFF2563EB)),
    )
    private val baseKey = DryPageCacheKey(PageId("p_1"), widthPx = 1280, heightPx = 720, palette = lightPalette)
    private val baseStroke = stroke("e_1")

    @Test
    fun `fingerprint is deterministic and sensitive to every key and stroke field`() {
        val base = computeDryPageFingerprint(baseKey, listOf(baseStroke))
        assertEquals(base, computeDryPageFingerprint(baseKey, listOf(baseStroke.copy())))
        assertTrue(base.matches(Regex("[0-9a-f]{16}_[0-9a-f]{16}")))

        assertNotEquals(base, computeDryPageFingerprint(baseKey.copy(pageId = PageId("p_2")), listOf(baseStroke)))
        assertNotEquals(base, computeDryPageFingerprint(baseKey.copy(widthPx = 1281), listOf(baseStroke)))
        assertNotEquals(base, computeDryPageFingerprint(baseKey.copy(heightPx = 721), listOf(baseStroke)))
        val darkKey = baseKey.copy(palette = lightPalette.copy(isDarkTheme = true))
        assertNotEquals(base, computeDryPageFingerprint(darkKey, listOf(baseStroke)))
        val pageColorKey = baseKey.copy(palette = lightPalette.copy(pageColor = Color(0xFFF8FAFC)))
        assertNotEquals(base, computeDryPageFingerprint(pageColorKey, listOf(baseStroke)))
        val resolvedColorKey = baseKey.copy(
            palette = lightPalette.copy(strokeColors = mapOf("ink.default" to Color(0xFFDC2626))),
        )
        assertNotEquals(base, computeDryPageFingerprint(resolvedColorKey, listOf(baseStroke)))

        val diffColor = baseStroke.copy(brush = baseStroke.brush.copy(color = ColorToken("ink.accent")))
        assertNotEquals(base, computeDryPageFingerprint(baseKey, listOf(diffColor)))
        val diffSize = baseStroke.copy(brush = baseStroke.brush.copy(size = 6.0))
        assertNotEquals(base, computeDryPageFingerprint(baseKey, listOf(diffSize)))
        val diffFamily = baseStroke.copy(brush = baseStroke.brush.copy(family = BrushFamily.HIGHLIGHTER))
        assertNotEquals(base, computeDryPageFingerprint(baseKey, listOf(diffFamily)))
        val diffPoint = baseStroke.copy(points = listOf(StrokePoint(0.001, 0.0, 0.5, 0L)))
        assertNotEquals(base, computeDryPageFingerprint(baseKey, listOf(diffPoint)))
        val diffPressure = baseStroke.copy(points = listOf(StrokePoint(0.0, 0.0, null, 0L)))
        assertNotEquals(base, computeDryPageFingerprint(baseKey, listOf(diffPressure)))
        val diffTime = baseStroke.copy(points = listOf(StrokePoint(0.0, 0.0, 0.5, 1L)))
        assertNotEquals(base, computeDryPageFingerprint(baseKey, listOf(diffTime)))
    }

    @Test
    fun `file cache saves atomically, loads, cleans up failed writes, and handles corrupt entries`(@TempDir dir: Path) {
        var now = 1_000L
        val cache = DryPageFileCache(dir.toFile(), maxCachedPages = 16, clockMs = { now++ })
        val payload = byteArrayOf(1, 2, 3, 4)

        assertTrue(
            cache.save("fp_ok") { out ->
                out.write(payload)
                true
            },
        )
        assertTrue(File(cache.dir, "fp_ok.png").isFile)
        assertFalse(File(cache.dir, "fp_ok.tmp").exists())
        assertContentEquals(payload, cache.load("fp_ok") { it.readBytes() })

        // Failed encoder cleans up .tmp and does not leave a .png behind.
        assertFalse(
            cache.save("fp_fail") { out ->
                out.write(9)
                false
            },
        )
        assertFalse(File(cache.dir, "fp_fail.tmp").exists())
        assertFalse(File(cache.dir, "fp_fail.png").exists())

        // IOException during write cleans up .tmp and returns false without throwing.
        assertFalse(cache.save("fp_io") { throw IOException("disk full") })
        assertFalse(File(cache.dir, "fp_io.tmp").exists())
        assertFalse(File(cache.dir, "fp_io.png").exists())

        // Corrupt or mismatched decode deletes the bad file and returns null.
        assertNull(cache.load("fp_ok") { null })
        assertFalse(File(cache.dir, "fp_ok.png").exists())
    }

    @Test
    fun `file cache prunes oldest files beyond maxCachedPages respecting read touch and clears dir`(
        @TempDir dir: Path,
    ) {
        var now = 1_000L
        val cache = DryPageFileCache(dir.toFile(), maxCachedPages = MAX_CACHED_PAGES, clockMs = {
            now += 1_000L
            now
        })

        // Save 16 entries (fp_00 is oldest).
        for (i in 0 until MAX_CACHED_PAGES) {
            assertTrue(
                cache.save("fp_%02d".format(i)) { out ->
                    out.write(i)
                    true
                },
            )
        }
        // Touch fp_00 so fp_01 becomes the oldest.
        assertContentEquals(byteArrayOf(0), cache.load("fp_00") { it.readBytes() })

        // Adding 17th entry must evict fp_01 while keeping fp_00 and fp_16.
        assertTrue(
            cache.save("fp_16") { out ->
                out.write(16)
                true
            },
        )
        val remaining = cache.dir.listFiles()?.map { it.name }?.toSet().orEmpty()
        assertEquals(MAX_CACHED_PAGES, remaining.size)
        assertTrue("fp_00.png" in remaining)
        assertFalse("fp_01.png" in remaining)
        assertTrue("fp_16.png" in remaining)

        // clear() removes all cached files.
        cache.clear()
        assertTrue(cache.dir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `revision image key is deterministic, order-independent for tokens, and sensitive to every input`() {
        val board1 = BoardId("b_1")
        val page1 = PageId("p_1")
        val reorderedPalette = lightPalette.copy(
            strokeColors = linkedMapOf("ink.accent" to Color(0xFF2563EB), "ink.default" to Color(0xFF111827)),
        )
        assertEquals(resolvePaletteTokenHash(lightPalette), resolvePaletteTokenHash(reorderedPalette))

        val base = dryPageImageKey(board1, page1, pageRevision = 42L, 1280, 720, lightPalette, paletteVersion = "1")
        val baseKey = computeRevisionImageKey(base)
        assertEquals(baseKey, computeRevisionImageKey(base.copy()))
        assertTrue(baseKey.matches(Regex("b_[0-9a-f]{32}/pg_[0-9a-f]{16}_rev_[0-9a-f]{16}_[0-9a-f]{16}")))
        assertTrue(baseKey.startsWith("${board1.derivedFilesFolderName()}/"))
        assertTrue(
            computeRevisionImageKey(dryPageImageKey(null, page1, 42L, 1280, 720, lightPalette, "1"))
                .startsWith("$UNSCOPED_DERIVED_FILES_FOLDER/"),
        )

        val variants = listOf(
            dryPageImageKey(null, page1, 42L, 1280, 720, lightPalette, "1"),
            dryPageImageKey(BoardId("b_2"), page1, 42L, 1280, 720, lightPalette, "1"),
            dryPageImageKey(board1, PageId("p_2"), 42L, 1280, 720, lightPalette, "1"),
            dryPageImageKey(board1, page1, 43L, 1280, 720, lightPalette, "1"),
            dryPageImageKey(board1, page1, 42L, 960, 720, lightPalette, "1"),
            dryPageImageKey(board1, page1, 42L, 1280, 540, lightPalette, "1"),
            dryPageImageKey(board1, page1, 42L, 1280, 720, lightPalette.copy(isDarkTheme = true), "1"),
            dryPageImageKey(board1, page1, 42L, 1280, 720, lightPalette.copy(pageColor = Color(0xFFF8FAFC)), "1"),
            dryPageImageKey(
                board1,
                page1,
                42L,
                1280,
                720,
                lightPalette.copy(strokeColors = lightPalette.strokeColors + ("ink.default" to Color(0xFFDC2626))),
                "1",
            ),
            dryPageImageKey(board1, page1, 42L, 1280, 720, lightPalette, "2"),
        )
        variants.forEach { variant -> assertNotEquals(baseKey, computeRevisionImageKey(variant)) }
    }

    @Test
    fun `deleting dry_pages directory misses cleanly and recreates on next save`(@TempDir dir: Path) {
        val cache = DryPageFileCache(dir.toFile())
        val revKey = computeRevisionImageKey(
            dryPageImageKey(BoardId("b_1"), PageId("p_1"), pageRevision = 7L, 640, 360, lightPalette),
        )
        assertTrue(cache.save(revKey) { it.write(byteArrayOf(7, 8)).let { true } })
        assertTrue(cache.dir.deleteRecursively())
        assertNull(cache.load(revKey) { it.readBytes() })
        assertTrue(cache.save(revKey) { it.write(byteArrayOf(9)).let { true } })
        assertContentEquals(byteArrayOf(9), cache.load(revKey) { it.readBytes() })
    }

    @Test
    fun `prune counts every board folder and loose legacy files, and drops emptied folders`(@TempDir dir: Path) {
        var now = 1_000L
        val cache = DryPageFileCache(dir.toFile(), maxCachedPages = 3, clockMs = {
            now += 1_000L
            now
        })
        val legacy = File(cache.dir, "legacy.png").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(0))
            setLastModified(1L)
        }
        assertTrue(cache.save("b_one/rev_a") { it.write(1).let { true } })
        assertTrue(cache.save("b_two/rev_b") { it.write(2).let { true } })
        assertTrue(cache.save("b_two/rev_c") { it.write(3).let { true } })
        assertFalse(legacy.exists(), "oldest loose file is pruned first")

        assertTrue(cache.save("b_two/rev_d") { it.write(4).let { true } })
        assertFalse(File(cache.dir, "b_one").exists(), "emptied board folder is removed")
        assertContentEquals(byteArrayOf(4), cache.load("b_two/rev_d") { it.readBytes() })
    }

    private fun stroke(id: String): Element.Stroke = Element.Stroke(
        id = ElementId(id),
        bounds = Bounds(0.0, 0.0, 10.0, 10.0),
        brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default")),
        points = listOf(StrokePoint(0.0, 0.0, 0.5, 0L)),
    )
}
