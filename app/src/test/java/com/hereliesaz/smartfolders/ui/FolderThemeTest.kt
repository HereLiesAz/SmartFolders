package com.hereliesaz.smartfolders.ui

import androidx.compose.ui.graphics.Color
import com.hereliesaz.smartfolders.core.FolderStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderThemeTest {
    private val d = ResolvedStyle(Color.Black, Color.White, Color.Red, 28, 1f, true)
    @Test fun nullStyleKeepsLauncherDefaults() = assertEquals(d, FolderTheme.resolve(FolderStyle(), d))
    @Test fun overridesLayerOverDefaults() {
        val r = FolderTheme.resolve(FolderStyle(background = 0xFF112233.toInt(), cornerRadiusDp = 4, iconScale = 1.5f, showLabels = false), d)
        assertEquals(Color(0xFF112233), r.background); assertEquals(Color.White, r.label)
        assertEquals(4, r.cornerRadiusDp); assertEquals(1.5f, r.iconScale); assertEquals(false, r.showLabels)
    }
}
