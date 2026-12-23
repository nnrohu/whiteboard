package com.chalkmate.core.ink.api

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.chalkmate.core.model.AssetId

private val LightPlaceholderSurface = Color(0xFFE2E8F0)
private val LightPlaceholderBorder = Color(0xFF475569)
private val LightPlaceholderIcon = Color(0xFF334155)
private val DarkPlaceholderSurface = Color(0xFF283244)
private val DarkPlaceholderBorder = Color(0xFF94A3B8)
private val DarkPlaceholderIcon = Color(0xFFCBD5E1)

/**
 * Resolves an [AssetId] to a decoded [Bitmap] for rendering [com.chalkmate.core.model.Element.Image]
 * across Board, Present, PDF, and PNG surfaces (`EL3`, `S7-07`). Return `null` when unavailable so
 * renderers display the missing-image placeholder cleanly.
 */
fun interface InkImageProvider {
    fun getBitmap(assetId: AssetId): Bitmap?
}

/**
 * Theme-resolved colours for missing-image placeholders passed into [InkSurfacePalette] so
 * `core:ink` remains decoupled from `core:designsystem` (`ADR 0007`, `S7-07`).
 */
@Immutable
data class InkPlaceholderColors(val surface: Color, val border: Color, val icon: Color) {
    companion object {
        fun defaultFor(isDarkTheme: Boolean): InkPlaceholderColors = if (isDarkTheme) {
            InkPlaceholderColors(DarkPlaceholderSurface, DarkPlaceholderBorder, DarkPlaceholderIcon)
        } else {
            InkPlaceholderColors(LightPlaceholderSurface, LightPlaceholderBorder, LightPlaceholderIcon)
        }
    }
}
