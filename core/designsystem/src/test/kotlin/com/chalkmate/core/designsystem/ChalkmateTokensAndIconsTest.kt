package com.chalkmate.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChalkmateTokensAndIconsTest {
    @Test
    fun `dimension tokens preserve accessible touch target and positive sizes`() {
        assertEquals(48.dp, ChalkmateDimensions.TouchTargetMin)
        assertEquals(24.dp, ChalkmateDimensions.IconSize)
        assertEquals(8.dp, ChalkmateDimensions.BarPadding)
        assertEquals(4.dp, ChalkmateDimensions.BarItemSpacing)
        assertEquals(14.dp, ChalkmateDimensions.BarCornerRadius)
        assertEquals(14.dp, ChalkmateDimensions.PopupCornerRadius)
        assertEquals(1.dp, ChalkmateDimensions.ToggleBorderStroke)
        assertTrue(ChalkmateDimensions.ErrorCardMaxWidth > ChalkmateDimensions.ErrorCardPadding)
        assertTrue(ChalkmateDimensions.AnnouncementHorizontalPadding > 0.dp)
        assertTrue(ChalkmateDimensions.AnnouncementVerticalPadding > 0.dp)
        assertTrue(ChalkmateDimensions.AnnouncementMargin > 0.dp)
        assertTrue(ChalkmateDimensions.AnnouncementElevation > 0.dp)
        assertTrue(ChalkmateDimensions.ErrorCardSpacing > 0.dp)
        assertTrue(ChalkmateDimensions.ErrorOuterMargin > 0.dp)
    }

    @Test
    fun `shared icons use 24dp intrinsic size and 24x24 viewport`() {
        listOf(ChalkmateIcons.DeletePage, ChalkmateIcons.StylusOnly).forEach { icon ->
            assertEquals(24.dp, icon.defaultWidth)
            assertEquals(24.dp, icon.defaultHeight)
            assertEquals(24f, icon.viewportWidth)
            assertEquals(24f, icon.viewportHeight)
        }
    }
}
