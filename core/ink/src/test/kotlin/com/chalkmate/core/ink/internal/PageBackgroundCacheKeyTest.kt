package com.chalkmate.core.ink.internal

import androidx.compose.ui.graphics.Color
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.Viewport
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PageBackgroundCacheKeyTest {
    private val basePalette = InkSurfacePalette(
        pageColor = Color.White,
        isDarkTheme = false,
        strokeColors = mapOf("ink.default" to Color.Black),
        patternLineColor = Color(0xFFD5DCE6),
        patternDotColor = Color(0xFFBAC4D4),
    )

    @Test
    fun `page background spacing matches spec geometry at fit zoom and culls when zoomed`() {
        val ruledFit = PageBackgroundSpec.ruledYs(Viewport.FIT)
        assertEquals(60.0, ruledFit.first())
        assertEquals(840.0, ruledFit.last())
        assertEquals(14, ruledFit.size)

        val gridXs = PageBackgroundSpec.gridXs(Viewport.FIT)
        val gridYs = PageBackgroundSpec.gridYs(Viewport.FIT)
        assertEquals(31, gridXs.size)
        assertEquals(17, gridYs.size)
        assertEquals(50.0, gridXs.first())
        assertEquals(1550.0, gridXs.last())

        val zoomed = Viewport(zoom = 2.0, originX = 100.0, originY = 100.0)
        val ruledZoomed = PageBackgroundSpec.ruledYs(zoomed)
        assertTrue(
            ruledZoomed.all {
                it >= zoomed.originY - PageBackgroundSpec.RULED_SPACING &&
                    it <= zoomed.originY + zoomed.visibleHeight + PageBackgroundSpec.RULED_SPACING
            },
        )
        assertTrue(ruledZoomed.size < ruledFit.size)
    }

    @Test
    fun `revision image key, fingerprint, and cache keys miss when background or pattern colors change`() {
        val boardId = BoardId("b_1")
        val pageId = PageId("p_1")

        val revKeys = PageBackground.entries.map { bg ->
            computeRevisionImageKey(
                dryPageImageKey(boardId, pageId, pageRevision = 5L, 800, 450, basePalette, background = bg),
            )
        }
        assertEquals(PageBackground.entries.size, revKeys.toSet().size)

        val fingerprints = PageBackground.entries.map { bg ->
            computeDryPageFingerprint(DryPageCacheKey(pageId, 800, 450, basePalette, bg), emptyList())
        }
        assertEquals(PageBackground.entries.size, fingerprints.toSet().size)

        val changedLinePalette = basePalette.copy(patternLineColor = Color(0xFF99AABB))
        val plainHash = resolvePaletteTokenHash(basePalette)
        val changedLineHash = resolvePaletteTokenHash(changedLinePalette)
        assertNotEquals(plainHash, changedLineHash)
        val baseRuled = DryPageCacheKey(pageId, 800, 450, basePalette, PageBackground.RULED)
        val changedRuled = DryPageCacheKey(pageId, 800, 450, changedLinePalette, PageBackground.RULED)
        assertNotEquals(
            computeDryPageFingerprint(baseRuled, emptyList()),
            computeDryPageFingerprint(changedRuled, emptyList()),
        )

        val fitKey = DryPageCacheKey(pageId, 800, 450, basePalette, PageBackground.PLAIN)
        assertNotEquals(fitKey, fitKey.copy(background = PageBackground.GRID))

        val zoomKey = ZoomedPageCacheKey(pageId, 800, 450, basePalette, Viewport(zoom = 2.0), PageBackground.PLAIN)
        assertNotEquals(zoomKey, zoomKey.copy(background = PageBackground.DOTS))
    }
}
