package com.chalkmate.core.recognition.internal

import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Awaits a Google Play Services [Task] without pulling in `kotlinx-coroutines-play-services`.
 */
internal suspend fun <T> Task<T>.awaitTask(): T {
    if (isComplete) {
        val error = exception
        return when {
            error != null -> throw error
            isCanceled -> throw kotlinx.coroutines.CancellationException("ML Kit task was canceled")
            else -> result
        }
    }
    return suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { value ->
            if (continuation.isActive) continuation.resume(value)
        }
        addOnFailureListener { error ->
            if (continuation.isActive) continuation.resumeWithException(error)
        }
        addOnCanceledListener {
            if (continuation.isActive) continuation.cancel()
        }
    }
}
