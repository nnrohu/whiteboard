package com.chalkmate.app

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewTreeObserver
import android.view.Window
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.concurrent.Executor

/**
 * [Executor] used by [androidx.activity.FullyDrawnReporter] on API levels below 26 where
 * `ViewTreeObserver.merge` drops pre-attach [ViewTreeObserver.OnDrawListener] registrations
 * when a floating observer merges into the attached `AttachInfo.mTreeObserver`.
 *
 * Defers [ViewTreeObserver.OnDrawListener] registration until [Host.isAttachedToWindow] is true,
 * and falls back to [Host.onNextAttach] when executed prior to attachment.
 */
internal class AttachedDrawExecutor(private val host: Host) : Executor {
    internal interface Host {
        val isDestroyed: Boolean
        val isAttachedToWindow: Boolean
        val isOnMainThread: Boolean
        fun postToMain(action: () -> Unit)
        fun onNextAttach(action: () -> Unit)
        fun invalidateAndOnNextDraw(onDraw: () -> Unit)
    }

    private val pending = ArrayDeque<Runnable>()
    private var awaitAttachScheduled = false
    private var awaitDrawScheduled = false
    private var dispatchingDraw = false

    override fun execute(command: Runnable) {
        if (host.isOnMainThread) {
            enqueueAndSchedule(command)
        } else {
            host.postToMain { enqueueAndSchedule(command) }
        }
    }

    fun clear() {
        pending.clear()
        awaitAttachScheduled = false
        awaitDrawScheduled = false
        dispatchingDraw = false
    }

    private fun enqueueAndSchedule(command: Runnable) {
        if (host.isDestroyed) return
        pending.addLast(command)
        if (!dispatchingDraw) {
            scheduleNextPass()
        }
    }

    private fun scheduleNextPass() {
        if (host.isDestroyed || pending.isEmpty()) return
        if (!host.isAttachedToWindow) {
            if (!awaitAttachScheduled) {
                awaitAttachScheduled = true
                host.onNextAttach {
                    awaitAttachScheduled = false
                    scheduleNextPass()
                }
            }
            return
        }
        if (!awaitDrawScheduled) {
            awaitDrawScheduled = true
            host.invalidateAndOnNextDraw(::drainPending)
        }
    }

    private fun drainPending() {
        awaitDrawScheduled = false
        if (host.isDestroyed) {
            pending.clear()
            return
        }
        val batchCount = pending.size
        dispatchingDraw = true
        try {
            repeat(batchCount) {
                if (host.isDestroyed || pending.isEmpty()) return@repeat
                pending.removeFirst().run()
            }
            if (host.isDestroyed) {
                pending.clear()
            }
        } finally {
            dispatchingDraw = false
        }
        if (pending.isNotEmpty() && !host.isDestroyed) {
            host.postToMain { scheduleNextPass() }
        }
    }
}

internal class WindowDecorDrawHost(
    private val window: Window,
    private val lifecycle: Lifecycle,
    onDestroyed: () -> Unit = {},
) : AttachedDrawExecutor.Host {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeAttachListener: View.OnAttachStateChangeListener? = null
    private var activeDrawListener: ViewTreeObserver.OnDrawListener? = null
    private var attachedDrawObserver: ViewTreeObserver? = null
    private var lifecycleRegistered = false

    private val destroyObserver = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_DESTROY) {
            cleanup()
            onDestroyed()
        }
    }

    override val isDestroyed: Boolean
        get() = lifecycle.currentState == Lifecycle.State.DESTROYED

    override val isAttachedToWindow: Boolean
        get() = window.decorView.isAttachedToWindow

    override val isOnMainThread: Boolean
        get() = Looper.myLooper() == Looper.getMainLooper()

    override fun postToMain(action: () -> Unit) {
        mainHandler.post {
            ensureLifecycleObserverRegistered()
            if (!isDestroyed) action()
        }
    }

    override fun onNextAttach(action: () -> Unit) {
        ensureLifecycleObserverRegistered()
        if (isDestroyed) return
        val decorView = window.decorView
        if (decorView.isAttachedToWindow) {
            action()
            return
        }
        activeAttachListener?.let(decorView::removeOnAttachStateChangeListener)
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                if (activeAttachListener === this) {
                    activeAttachListener = null
                }
                v.removeOnAttachStateChangeListener(this)
                if (!isDestroyed) {
                    action()
                }
            }

            override fun onViewDetachedFromWindow(v: View) = Unit
        }
        activeAttachListener = listener
        decorView.addOnAttachStateChangeListener(listener)
    }

    override fun invalidateAndOnNextDraw(onDraw: () -> Unit) {
        ensureLifecycleObserverRegistered()
        if (isDestroyed) return
        val decorView = window.decorView
        val observer = decorView.viewTreeObserver
        if (!decorView.isAttachedToWindow || !observer.isAlive) {
            onNextAttach { invalidateAndOnNextDraw(onDraw) }
            return
        }
        clearDrawListener()
        val listener = object : ViewTreeObserver.OnDrawListener {
            private var dispatched = false

            override fun onDraw() {
                if (dispatched) return
                dispatched = true
                if (activeDrawListener === this) {
                    activeDrawListener = null
                }
                // Removal during dispatchOnDraw() mutates the listener list mid-iteration; defer to next message.
                mainHandler.post {
                    val vto = attachedDrawObserver
                    if (vto != null && vto.isAlive) {
                        vto.removeOnDrawListener(this)
                    } else if (decorView.viewTreeObserver.isAlive) {
                        decorView.viewTreeObserver.removeOnDrawListener(this)
                    }
                    if (attachedDrawObserver === vto) {
                        attachedDrawObserver = null
                    }
                }
                if (!isDestroyed) {
                    onDraw()
                }
            }
        }
        activeDrawListener = listener
        attachedDrawObserver = observer
        observer.addOnDrawListener(listener)
        decorView.invalidate()
    }

    private fun ensureLifecycleObserverRegistered() {
        if (lifecycleRegistered || !isOnMainThread) return
        lifecycleRegistered = true
        if (!isDestroyed) {
            lifecycle.addObserver(destroyObserver)
        }
    }

    private fun clearDrawListener() {
        val listener = activeDrawListener ?: return
        activeDrawListener = null
        val vto = attachedDrawObserver
        attachedDrawObserver = null
        if (vto != null && vto.isAlive) {
            vto.removeOnDrawListener(listener)
        } else if (window.decorView.viewTreeObserver.isAlive) {
            window.decorView.viewTreeObserver.removeOnDrawListener(listener)
        }
    }

    private fun cleanup() {
        activeAttachListener?.let(window.decorView::removeOnAttachStateChangeListener)
        activeAttachListener = null
        clearDrawListener()
        mainHandler.removeCallbacksAndMessages(null)
    }
}
