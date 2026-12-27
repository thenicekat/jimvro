package com.divyateja.jimvro.ui.theme

import androidx.compose.ui.graphics.Color

enum class AccentColor(val label: String) {
    OLIVE("Olive"), GLACIER("Glacier"), BLUE("Blue"), VIOLET("Violet"), ROSE("Rose"), AMBER("Amber");

    companion object {
        val Default = OLIVE

        fun fromPreference(value: String?): AccentColor = entries.firstOrNull { it.name == value } ?: Default
    }
}

internal data class AccentPalette(
    val color: Color,
    val onColor: Color,
    val container: Color,
    val onContainer: Color,
)

/** Paired roles, rather than a raw hue, keep each accent readable in both themes. */
internal fun accentPalette(accent: AccentColor, dark: Boolean): AccentPalette = when (accent) {
    AccentColor.OLIVE -> if (dark) {
        AccentPalette(Color(0xFFB5E963), Color(0xFF152000), Color(0xFF2D3A1E), Color(0xFFD5EDB5))
    } else {
        AccentPalette(Color(0xFF50731E), Color.White, Color(0xFFE1EBCF), Color(0xFF191919))
    }
    AccentColor.GLACIER -> if (dark) {
        AccentPalette(Color(0xFF9DE1EB), Color(0xFF0B313A), Color(0xFF23414B), Color(0xFFD6F4FA))
    } else {
        AccentPalette(Color(0xFF0B566B), Color.White, Color(0xFFD8EEF3), Color(0xFF153E4A))
    }
    AccentColor.BLUE -> if (dark) {
        AccentPalette(Color(0xFFADC7FF), Color(0xFF092F65), Color(0xFF233E67), Color(0xFFD6E3FF))
    } else {
        AccentPalette(Color(0xFF2852A3), Color.White, Color(0xFFDFE7F6), Color(0xFF183C83))
    }
    AccentColor.VIOLET -> if (dark) {
        AccentPalette(Color(0xFFD0BCFF), Color(0xFF381E72), Color(0xFF493468), Color(0xFFECDDFF))
    } else {
        AccentPalette(Color(0xFF6947A5), Color.White, Color(0xFFECDDFF), Color(0xFF2B0F52))
    }
    AccentColor.ROSE -> if (dark) {
        AccentPalette(Color(0xFFFFB0C8), Color(0xFF5E1133), Color(0xFF612D40), Color(0xFFFFD9E2))
    } else {
        AccentPalette(Color(0xFF98435E), Color.White, Color(0xFFFFD9E2), Color(0xFF3E001D))
    }
    AccentColor.AMBER -> if (dark) {
        AccentPalette(Color(0xFFEDC069), Color(0xFF412D00), Color(0xFF51401C), Color(0xFFFFDF9B))
    } else {
        AccentPalette(Color(0xFF785900), Color.White, Color(0xFFFFDF9B), Color(0xFF261A00))
    }
}
