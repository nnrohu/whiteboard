package com.chalkmate.app

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class AttachedDrawExecutorTest {
    @Test
    fun `defers draw listener registration until host attaches to window`() {
        val host = FakeDrawHost(attached = false)
        val executor = AttachedDrawExecutor(host)
        var calls = 0

        executor.execute { calls++ }

        assertEquals(0, calls)
        assertEquals(1, host.attachSubscriptions)
        assertEquals(0, host.drawRequests)

        host.triggerAttach()
        assertEquals(0, calls)
        assertEquals(1, host.drawRequests)

        host.triggerDraw()
        assertEquals(1, calls)
    }

    @Test
    fun `invalidates and runs command on next draw when already attached`() {
        val host = FakeDrawHost(attached = true)
        val executor = AttachedDrawExecutor(host)
        val log = mutableListOf<String>()

        executor.execute { log += "first" }
        executor.execute { log += "second" }

        assertEquals(0, host.attachSubscriptions)
        assertEquals(1, host.drawRequests)
        assertEquals(emptyList(), log)

        host.triggerDraw()
        assertEquals(listOf("first", "second"), log)
    }

    @Test
    fun `dispatches off-main-thread execute via postToMain before scheduling`() {
        val host = FakeDrawHost(attached = true, onMainThread = false)
        val executor = AttachedDrawExecutor(host)
        var ran = false

        executor.execute { ran = true }

        assertEquals(0, host.drawRequests)
        assertEquals(1, host.postedMainActions.size)

        host.onMainThread = true
        host.drainPostedMain()
        assertEquals(1, host.drawRequests)
        assertEquals(false, ran)

        host.triggerDraw()
        assertEquals(true, ran)
    }

    @Test
    fun `schedules re-entrant execute calls after current draw pass rather than during dispatch`() {
        val host = FakeDrawHost(attached = true)
        val executor = AttachedDrawExecutor(host)
        val log = mutableListOf<String>()

        executor.execute {
            log += "outer"
            executor.execute { log += "reentrant" }
            assertEquals(1, host.drawRequests)
        }

        host.triggerDraw()
        assertEquals(listOf("outer"), log)
        assertEquals(1, host.drawRequests)
        assertEquals(1, host.postedMainActions.size)

        host.drainPostedMain()
        assertEquals(2, host.drawRequests)

        host.triggerDraw()
        assertEquals(listOf("outer", "reentrant"), log)
    }

    @Test
    fun `stops scheduling and discards pending work once destroyed or cleared`() {
        val host = FakeDrawHost(attached = false)
        val executor = AttachedDrawExecutor(host)
        var ran = false

        executor.execute { ran = true }
        host.destroyed = true
        executor.clear()
        host.triggerAttach()
        host.triggerDraw()

        assertEquals(0, host.drawRequests)
        assertEquals(false, ran)
    }

    private class FakeDrawHost(
        var attached: Boolean,
        var onMainThread: Boolean = true,
        var destroyed: Boolean = false,
    ) : AttachedDrawExecutor.Host {
        var attachSubscriptions = 0
        var drawRequests = 0
        val postedMainActions = ArrayDeque<() -> Unit>()
        private var pendingAttach: (() -> Unit)? = null
        private var pendingDraw: (() -> Unit)? = null

        override val isDestroyed: Boolean get() = destroyed
        override val isAttachedToWindow: Boolean get() = attached
        override val isOnMainThread: Boolean get() = onMainThread

        override fun postToMain(action: () -> Unit) {
            postedMainActions.addLast(action)
        }

        override fun onNextAttach(action: () -> Unit) {
            attachSubscriptions++
            pendingAttach = action
        }

        override fun invalidateAndOnNextDraw(onDraw: () -> Unit) {
            drawRequests++
            pendingDraw = onDraw
        }

        fun triggerAttach() {
            attached = true
            val action = pendingAttach ?: return
            pendingAttach = null
            action()
        }

        fun triggerDraw() {
            val action = pendingDraw ?: return
            pendingDraw = null
            action()
        }

        fun drainPostedMain() {
            while (postedMainActions.isNotEmpty()) {
                postedMainActions.removeFirst().invoke()
            }
        }
    }
}
