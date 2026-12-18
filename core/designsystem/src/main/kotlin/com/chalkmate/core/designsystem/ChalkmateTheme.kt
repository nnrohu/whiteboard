package com.chalkmate.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// UI Material 3 palettes; kept separate from stroke ink/highlight tokens in ChalkmateColors.
internal val LightChalkmateColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFFC2570C),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF334155),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF111827),
    tertiary = Color(0xFF0F766E),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF3F5F9),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFF8FAFC),
    onSurfaceVariant = Color(0xFF4B5563),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF3F5F9),
    surfaceContainerHigh = Color(0xFFEEF1F5),
    surfaceContainerHighest = Color(0xFFE2E7EE),
    outline = Color(0xFF7B8494),
    outlineVariant = Color(0xFFE2E7EE),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
)

internal val DarkChalkmateColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFFB923C),
    onPrimary = Color(0xFF0B0F17),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0B0F17),
    secondaryContainer = Color(0xFF222B38),
    onSecondaryContainer = Color(0xFFF1F5F9),
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF0B0F17),
    background = Color(0xFF0B0F17),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF151B26),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1B2230),
    onSurfaceVariant = Color(0xFFA3AEBF),
    surfaceContainerLowest = Color(0xFF05080D),
    surfaceContainerLow = Color(0xFF0B0F17),
    surfaceContainer = Color(0xFF151B26),
    surfaceContainerHigh = Color(0xFF1B2230),
    surfaceContainerHighest = Color(0xFF222B38),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF2A3342),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF0B0F17),
)

/** CompositionLocal supplying [ChalkmateColors] inside [ChalkmateTheme]. */
val LocalChalkmateColors: ProvidableCompositionLocal<ChalkmateColors> = staticCompositionLocalOf {
    LightChalkmateColors
}

/** Accessors for extended Chalkmate tokens inside and outside composition. */
object ChalkmateTheme {
    val colors: ChalkmateColors
        @Composable
        @ReadOnlyComposable
        get() = LocalChalkmateColors.current

    /** Non-composable lookup for tests and non-UI callers. */
    fun colors(darkTheme: Boolean): ChalkmateColors = if (darkTheme) DarkChalkmateColors else LightChalkmateColors

    internal fun colorScheme(darkTheme: Boolean): ColorScheme =
        if (darkTheme) DarkChalkmateColorScheme else LightChalkmateColorScheme
}

/**
 * Chalkmate Material 3 theme wrapping [MaterialTheme] with [ChalkmateColors] provided via
 * [LocalChalkmateColors].
 */
@Composable
fun ChalkmateTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalChalkmateColors provides ChalkmateTheme.colors(darkTheme)) {
        MaterialTheme(
            colorScheme = ChalkmateTheme.colorScheme(darkTheme),
            content = content,
        )
    }
}
