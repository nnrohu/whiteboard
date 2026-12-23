package com.chalkmate.core.domain.api

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.time.Instant

/**
 * Formats a board's creation instant as its default display title (`B2`, `BH2`, ADR 0009).
 *
 * Implemented in `app` (`S3-12`) using the device's locale and time zone so `core:domain` stays
 * pure Kotlin (`ARCH-002`).
 */
fun interface BoardTitleFormatter {
    /** Formats [createdAt] as a single-line default board title in the device locale (`BH2`). */
    fun formatDefaultTitle(createdAt: Instant): String
}

/**
 * Generates schema-valid typed identifiers for ops, boards, pages, elements, local teachers, and AI runs.
 *
 * Production bindings delegate to `UlidGenerator` with `Clock.System` and a secure `Random` (`S1-03`);
 * tests substitute deterministic sequences via `core:testing`.
 */
interface IdGenerator {
    /** Returns a new sortable ULID [OpId]. */
    fun nextOpId(): OpId

    /**
     * Returns a new sortable ULID [GroupId] shared by ops of one multi-op gesture (`G2`, ADR 0008).
     *
     * Defaults to wrapping [nextOpId] so existing implementations keep compiling; implementations
     * backed by `UlidGenerator` should override this to call `nextGroupId()` directly.
     */
    fun nextGroupId(): GroupId = GroupId(nextOpId().value)

    /** Returns a new [BoardId] (`b_<ulid>`). */
    fun nextBoardId(): BoardId

    /** Returns a new [PageId] (`p_<ulid>`). */
    fun nextPageId(): PageId

    /** Returns a new [ElementId] (`e_<ulid>`). */
    fun nextElementId(): ElementId

    /** Returns a new [AssetId] (`a_<ulid>`) for app-private local image storage (`EL3`). */
    fun nextAssetId(): AssetId = AssetId("a_${nextOpId().value}")

    /** Returns a new local teacher [UserId] (`u_<ulid>`). */
    fun nextUserId(): UserId

    /** Returns a new AI [RunId] (`run_<ulid>`). */
    fun nextRunId(): RunId
}

/**
 * Injectable coroutine dispatchers for domain, data, and UI layers (`ARCH-002` pure Kotlin).
 *
 * Callers inject [DispatcherProvider] instead of referencing `kotlinx.coroutines.Dispatchers`
 * directly so tests can substitute deterministic test dispatchers.
 */
interface DispatcherProvider {
    val main: CoroutineDispatcher
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
}
