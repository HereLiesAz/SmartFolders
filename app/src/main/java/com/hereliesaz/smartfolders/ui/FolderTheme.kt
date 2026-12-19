package com.hereliesaz.smartfolders.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.hereliesaz.smartfolders.core.FolderStyle

/** Concrete values after layering a user's [FolderStyle] over the launcher-matching defaults. */
data class ResolvedStyle(
    val background: Color, val label: Color, val accent: Color,
    val cornerRadiusDp: Int, val iconScale: Float, val showLabels: Boolean,
)

object FolderTheme {
    /** Pixel Launcher folders: large-radius surface, themed from Material You. */
    const val DEFAULT_CORNER_DP = 28

    /** Pure so it can be unit-tested; null style fields fall through to [defaults]. */
    fun resolve(style: FolderStyle, defaults: ResolvedStyle): ResolvedStyle = ResolvedStyle(
        background = style.background?.let { Color(it) } ?: defaults.background,
        label = style.labelColor?.let { Color(it) } ?: style.background?.let { readableOn(Color(it)) } ?: defaults.label,
        accent = style.accent?.let { Color(it) } ?: defaults.accent,
        cornerRadiusDp = style.cornerRadiusDp ?: defaults.cornerRadiusDp,
        iconScale = style.iconScale, showLabels = style.showLabels,
    )

    /** Black or white, whichever reads better on [bg]; used when the user picks a background but no label colour. */
    fun readableOn(bg: Color): Color = if (bg.luminance() > 0.4f) Color.Black else Color.White

    @Composable
    fun resolve(style: FolderStyle): ResolvedStyle {
        val c = MaterialTheme.colorScheme
        return resolve(style, ResolvedStyle(c.surfaceContainerHigh, c.onSurface, c.primary, DEFAULT_CORNER_DP, 1f, true))
    }
}
