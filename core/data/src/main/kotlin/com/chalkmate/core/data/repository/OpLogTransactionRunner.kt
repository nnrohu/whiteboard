package com.chalkmate.core.data.repository

/** Runs an op-log validation + insert sequence inside one atomic database transaction. */
internal fun interface OpLogTransactionRunner {
    suspend fun runInTransaction(block: suspend () -> Unit)
}
