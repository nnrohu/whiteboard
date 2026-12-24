package com.chalkmate.core.domain.api

import com.chalkmate.core.model.BoardId
import kotlinx.coroutines.CancellationException

/** Maximum number of tags stored per board (`HT2`). */
const val MAX_TAGS_PER_BOARD: Int = 5

/** Maximum trimmed character length of a single board tag (`HT2`). */
const val MAX_TAG_LENGTH: Int = 24

private const val MAX_ASCII_CONTROL_CHAR: Char = '\u001F'
private const val DELETE_CONTROL_CHAR: Char = '\u007F'
private const val LINE_SEPARATOR_CHAR: Char = '\u2028'
private const val PARAGRAPH_SEPARATOR_CHAR: Char = '\u2029'

/**
 * Validates and trims one board tag (`1..24` chars, single-line, no control characters).
 *
 * @throws IllegalArgumentException when [raw] is blank, multiline, contains controls, or exceeds [MAX_TAG_LENGTH].
 */
fun requireValidBoardTag(raw: String): String {
    val trimmed = raw.trim { it.isWhitespace() }
    require(trimmed.length in 1..MAX_TAG_LENGTH) {
        "Tag length must be in 1..$MAX_TAG_LENGTH, got ${trimmed.length}"
    }
    require(
        trimmed.none {
            it in '\u0000'..MAX_ASCII_CONTROL_CHAR ||
                it == DELETE_CONTROL_CHAR ||
                it == LINE_SEPARATOR_CHAR ||
                it == PARAGRAPH_SEPARATOR_CHAR
        },
    ) {
        "Tag must be single-line without control characters"
    }
    return trimmed
}

/**
 * Validates, trims, and case-insensitively deduplicates [rawTags] (preserving first display case)
 * while enforcing [MAX_TAGS_PER_BOARD] (`HT2`).
 */
fun normalizeBoardTags(rawTags: Iterable<String>): Set<String> {
    val seenLower = LinkedHashSet<String>()
    val normalized = LinkedHashSet<String>()
    rawTags.forEach { raw ->
        val valid = requireValidBoardTag(raw)
        val key = valid.lowercase()
        if (seenLower.add(key)) {
            normalized += valid
        }
    }
    require(normalized.size <= MAX_TAGS_PER_BOARD) {
        "A board can have at most $MAX_TAGS_PER_BOARD tags, got ${normalized.size}"
    }
    return normalized
}

/** Persists validated per-board tags in [SessionSettingsRepository] (`HT2`, zero contract bump). */
class SetBoardTagsUseCase(private val sessionSettingsRepository: SessionSettingsRepository) {
    /** Replaces all tags on [boardId] with normalized [rawTags] (empty clears the entry). */
    suspend operator fun invoke(boardId: BoardId, rawTags: Iterable<String>): Result<Set<String>> = try {
        val normalized = normalizeBoardTags(rawTags)
        sessionSettingsRepository.updateSettings { it.withBoardTags(boardId, normalized) }
        Result.success(normalized)
    } catch (e: CancellationException) {
        throw e
    } catch (e: IllegalArgumentException) {
        Result.failure(e)
    }

    /** Adds [rawTag] to [boardId], deduplicating case-insensitively and enforcing [MAX_TAGS_PER_BOARD]. */
    suspend fun addTag(boardId: BoardId, rawTag: String): Result<Set<String>> = try {
        val valid = requireValidBoardTag(rawTag)
        var updated: Set<String> = emptySet()
        sessionSettingsRepository.updateSettings { settings ->
            val current = settings.tagsFor(boardId)
            val next = normalizeBoardTags(current + valid)
            updated = next
            settings.withBoardTags(boardId, next)
        }
        Result.success(updated)
    } catch (e: CancellationException) {
        throw e
    } catch (e: IllegalArgumentException) {
        Result.failure(e)
    }

    /** Removes [tag] (case-insensitive) from [boardId]. */
    suspend fun removeTag(boardId: BoardId, tag: String): Set<String> {
        val target = tag.trim { it.isWhitespace() }.lowercase()
        var updated: Set<String> = emptySet()
        sessionSettingsRepository.updateSettings { settings ->
            val next = settings.tagsFor(boardId).filterTo(LinkedHashSet()) {
                it.lowercase() != target
            }
            updated = next
            settings.withBoardTags(boardId, next)
        }
        return updated
    }
}

/** Copies tags from one board to another after duplicating a board (`HT2`, `BD1`). */
class CopyBoardTagsUseCase(private val sessionSettingsRepository: SessionSettingsRepository) {
    /** Copies tags on [sourceBoardId] to [targetBoardId] if any exist. */
    suspend operator fun invoke(sourceBoardId: BoardId, targetBoardId: BoardId) {
        sessionSettingsRepository.updateSettings { it.withCopiedTags(sourceBoardId, targetBoardId) }
    }
}

/** Pure-Kotlin Home tag chip aggregation and case-insensitive board filtering (`HT2`). */
object FilterBoardsByTag {
    /** Returns distinct display tags across [liveBoardIds], sorted case-insensitively. */
    fun distinctTags(liveBoardIds: Iterable<BoardId>, boardTags: Map<BoardId, Set<String>>): List<String> {
        val byKey = LinkedHashMap<String, String>()
        liveBoardIds.forEach { id ->
            boardTags[id].orEmpty().forEach { tag ->
                val trimmed = tag.trim { it.isWhitespace() }
                if (trimmed.isNotEmpty()) {
                    byKey.putIfAbsent(trimmed.lowercase(), trimmed)
                }
            }
        }
        return byKey.values.sortedBy { it.lowercase() }
    }

    /** Filters [summaries] to boards bearing [activeTag] (case-insensitive), or returns all when blank/`null`. */
    fun filter(
        summaries: List<BoardSummary>,
        boardTags: Map<BoardId, Set<String>>,
        activeTag: String?,
    ): List<BoardSummary> {
        val key = activeTag?.trim { it.isWhitespace() }?.lowercase().orEmpty()
        return if (key.isEmpty()) {
            summaries
        } else {
            summaries.filter { summary ->
                boardTags[summary.id].orEmpty().any { it.trim().lowercase() == key }
            }
        }
    }
}
