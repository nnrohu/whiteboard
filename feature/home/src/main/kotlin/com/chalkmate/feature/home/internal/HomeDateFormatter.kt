package com.chalkmate.feature.home.internal

import com.chalkmate.core.domain.api.BoardTitleFormatter
import com.chalkmate.core.model.CanvasOp
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Instant
import java.time.Instant as JavaInstant

/**
 * Locale- and timezone-aware default board title formatter (`BH2`, ADR 0009), producing values like
 * `"21 Dec, 10:42"`.
 */
internal class DefaultBoardTitleFormatter(
    private val localeProvider: () -> Locale = Locale::getDefault,
    private val zoneIdProvider: () -> ZoneId = ZoneId::systemDefault,
) : BoardTitleFormatter {
    override fun formatDefaultTitle(createdAt: Instant): String {
        val locale = localeProvider()
        val zoneId = zoneIdProvider()
        val zoned = JavaInstant.ofEpochMilli(createdAt.toEpochMilliseconds()).atZone(zoneId)
        val formatter = DateTimeFormatter.ofPattern("d MMM, HH:mm", locale)
        return truncateToCodePoints(formatter.format(zoned).trim { it.isWhitespace() })
    }
}

/** Formatted timestamp metadata backing `'Edited today, 10:42'` vs `'Edited 14 Dec'` (`H2`). */
internal data class EditedDisplayStamp(val isToday: Boolean, val formattedWhen: String)

internal class HomeEditedTimestampFormatter(
    private val localeProvider: () -> Locale = Locale::getDefault,
    private val zoneIdProvider: () -> ZoneId = ZoneId::systemDefault,
) {
    fun format(lastChangedAt: Instant, now: Instant): EditedDisplayStamp {
        val locale = localeProvider()
        val zoneId = zoneIdProvider()
        val changed = JavaInstant.ofEpochMilli(lastChangedAt.toEpochMilliseconds()).atZone(zoneId)
        val today = JavaInstant.ofEpochMilli(now.toEpochMilliseconds()).atZone(zoneId).toLocalDate()
        return if (changed.toLocalDate() == today) {
            EditedDisplayStamp(
                isToday = true,
                formattedWhen = DateTimeFormatter.ofPattern("HH:mm", locale).format(changed),
            )
        } else {
            EditedDisplayStamp(
                isToday = false,
                formattedWhen = DateTimeFormatter.ofPattern("d MMM", locale).format(changed),
            )
        }
    }
}

/**
 * Truncates [input] to at most [maxCodePoints] Unicode code points without splitting surrogate
 * pairs (`BH4`, ADR 0009).
 */
internal fun truncateToCodePoints(input: String, maxCodePoints: Int = CanvasOp.BOARD_TITLE_MAX_CODE_POINTS): String {
    if (input.codePointCount(0, input.length) <= maxCodePoints) return input
    val endIndex = input.offsetByCodePoints(0, maxCodePoints)
    return input.substring(0, endIndex)
}

internal fun codePointLength(input: String): Int = input.codePointCount(0, input.length)
