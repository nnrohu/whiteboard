package com.chalkmate.core.ink.internal

import android.view.MotionEvent
import com.chalkmate.core.model.PageId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StylusFilterAndDrawNotifierTest {
    private val page1 = PageId("p_1")
    private val page2 = PageId("p_2")

    @Test
    fun `tool type filter allows stylus, eraser end, and mouse only`() {
        val allowed = listOf(MotionEvent.TOOL_TYPE_STYLUS, MotionEvent.TOOL_TYPE_ERASER, MotionEvent.TOOL_TYPE_MOUSE)
        val blocked = listOf(MotionEvent.TOOL_TYPE_FINGER, MotionEvent.TOOL_TYPE_UNKNOWN, 99)
        allowed.forEach {
            assertTrue(isAllowedInStylusOnlyMode(it))
            assertEquals(PointerStartDecision.ALLOW, decidePointerStart(stylusOnly = true, toolType = it))
            assertEquals(PointerStartDecision.ALLOW, decidePointerStart(stylusOnly = false, toolType = it))
        }
        blocked.forEach {
            assertFalse(isAllowedInStylusOnlyMode(it))
            assertEquals(PointerStartDecision.REJECT_NON_STYLUS, decidePointerStart(stylusOnly = true, toolType = it))
            assertEquals(PointerStartDecision.ALLOW, decidePointerStart(stylusOnly = false, toolType = it))
        }
    }

    @Test
    fun `draw notifier fires once per page load and cancels stale callbacks`() {
        val posted = ArrayDeque<Runnable>()
        val reported = mutableListOf<PageId?>()
        val notifier = DryPageDrawNotifier(post = posted::addLast, cancel = posted::remove)

        notifier.updatePage(page1)
        notifier.onPageDrawn(page1) { { reported += it } }
        notifier.onPageDrawn(page1) { { reported += it } }
        assertEquals(1, posted.size)
        assertTrue(reported.isEmpty())

        // Page switch before the posted runnable fires cancels the stale page callback.
        notifier.updatePage(page2)
        assertTrue(posted.isEmpty())
        notifier.onPageDrawn(page1) { { reported += it } }
        assertTrue(posted.isEmpty())

        notifier.onPageDrawn(page2) { { reported += it } }
        posted.removeFirst().run()
        assertEquals(listOf<PageId?>(page2), reported)

        // Repeated draws on the same page do not spam; switching back notifies once.
        notifier.onPageDrawn(page2) { { reported += it } }
        assertTrue(posted.isEmpty())
        notifier.updatePage(page1)
        notifier.onPageDrawn(page1) { { reported += it } }
        posted.removeFirst().run()
        assertEquals(listOf<PageId?>(page2, page1), reported)

        // Dispose cancels any queued callback before it runs.
        notifier.updatePage(page2)
        notifier.onPageDrawn(page2) { { reported += it } }
        notifier.dispose()
        assertTrue(posted.isEmpty())
        assertEquals(listOf<PageId?>(page2, page1), reported)
    }
}
