package com.divyateja.jimvro.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val light = maxOf(a.luminance(), b.luminance())
        val dark = minOf(a.luminance(), b.luminance())
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Test fun `accent text and selected calendar dates meet normal text contrast in both themes`() {
        AccentColor.entries.forEach { accent ->
            listOf(false, true).forEach { dark ->
                val colors = accentColorScheme(dark, accent)
                val description = "$accent, dark=$dark"
                assertTrue(description, contrast(colors.secondary, colors.background) >= 4.5f)
                assertTrue(description, contrast(colors.secondary, colors.surface) >= 4.5f)
                assertTrue(description, contrast(colors.onSecondary, colors.secondary) >= 4.5f)
                assertTrue(description, contrast(colors.onSecondaryContainer, colors.secondaryContainer) >= 4.5f)
                assertTrue(description, contrast(colors.onBackground, colors.background) >= 4.5f)
                assertTrue(description, contrast(colors.onSurface, colors.surface) >= 4.5f)
                assertTrue(description, contrast(colors.onSurfaceVariant, colors.surfaceVariant) >= 4.5f)
                assertTrue(description, contrast(colors.outline, colors.surface) >= 3f)
            }
        }
    }

    @Test fun `field boundaries meet nontext contrast in both themes`() {
        listOf(LightColors, DarkColors).forEach { colors ->
            assertTrue(contrast(colors.outline, colors.surface) >= 3f)
        }
    }

    @Test fun `all accents share neutral surfaces in both themes`() {
        for (dark in listOf(false, true)) {
            val base = surfaces(if (dark) DarkColors else LightColors)
            for (color in base) {
                assertEquals(color.red, color.green, 0f)
                assertEquals(color.green, color.blue, 0f)
            }
            for (accent in AccentColor.entries) {
                assertEquals("$accent, dark=$dark", base, surfaces(accentColorScheme(dark, accent)))
            }
        }
    }

    private fun surfaces(colors: ColorScheme) = listOf(
        colors.background, colors.surface, colors.surfaceVariant, colors.surfaceTint,
        colors.surfaceDim, colors.surfaceBright, colors.surfaceContainerLowest, colors.surfaceContainerLow,
        colors.surfaceContainer, colors.surfaceContainerHigh, colors.surfaceContainerHighest, colors.inverseSurface,
    )
}
