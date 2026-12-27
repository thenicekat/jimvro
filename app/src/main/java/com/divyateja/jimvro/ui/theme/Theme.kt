package com.divyateja.jimvro.ui.theme

import androidx.activity.compose.LocalActivity
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.view.WindowCompat
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.divyateja.jimvro.R

private val Paper = Color(0xFFF3F3F3)
private val Ink = Color(0xFF191919)
private val MutedInk = Color(0xFF5E5E5E)
private val Charcoal = Color(0xFF151515)
private val DarkSurface = Color(0xFF222222)
private val LightInk = Color(0xFFF1F1F1)

internal val ClubDisplay = FontFamily(Font(R.font.barlow_condensed_black_italic))

private val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_extrabold, FontWeight.ExtraBold),
)

private val JournalTypography = with(Typography()) {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Barlow),
        displayMedium = displayMedium.copy(fontFamily = Barlow),
        displaySmall = displaySmall.copy(fontFamily = Barlow, fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1.5).sp),
        headlineLarge = headlineLarge.copy(fontFamily = ClubDisplay, fontSize = 36.sp, lineHeight = 39.sp, fontWeight = FontWeight.Normal, letterSpacing = (-.3).sp),
        headlineMedium = headlineMedium.copy(fontFamily = Barlow, fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.8).sp),
        headlineSmall = headlineSmall.copy(fontFamily = Barlow, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = Barlow, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Medium),
        titleMedium = titleMedium.copy(fontFamily = Barlow, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
        titleSmall = titleSmall.copy(fontFamily = Barlow, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium),
        bodyLarge = bodyLarge.copy(fontFamily = Barlow, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Normal),
        bodyMedium = bodyMedium.copy(fontFamily = Barlow, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
        bodySmall = bodySmall.copy(fontFamily = Barlow),
        labelLarge = labelLarge.copy(fontFamily = Barlow, fontSize = 14.sp, fontWeight = FontWeight.Medium),
        labelMedium = labelMedium.copy(fontFamily = Barlow, fontSize = 12.sp, fontWeight = FontWeight.Medium),
        labelSmall = labelSmall.copy(fontFamily = Barlow),
    )
}

internal val LocalCoverAccent = staticCompositionLocalOf { accentPalette(AccentColor.Default, true) }

internal val LightColors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEAEAEA),
    onSurfaceVariant = MutedInk,
    surfaceTint = Ink,
    surfaceDim = Color(0xFFDADADA),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFDEDEDE),
    inverseSurface = DarkSurface,
    inverseOnSurface = LightInk,
    inversePrimary = LightInk,
    outlineVariant = Color(0xFFDADADA),
    outline = Color(0xFF777777),
    error = Color(0xFFB3261E),
)

internal val DarkColors = darkColorScheme(
    primary = LightInk,
    onPrimary = Charcoal,
    background = Charcoal,
    onBackground = LightInk,
    surface = DarkSurface,
    onSurface = LightInk,
    surfaceVariant = Color(0xFF303030),
    onSurfaceVariant = Color(0xFFBDBDBD),
    surfaceTint = LightInk,
    surfaceDim = Charcoal,
    surfaceBright = Color(0xFF393939),
    surfaceContainerLowest = Charcoal,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = Color(0xFF2D2D2D),
    surfaceContainerHighest = Color(0xFF393939),
    inverseSurface = Paper,
    inverseOnSurface = Ink,
    inversePrimary = Ink,
    outlineVariant = Color(0xFF3D3D3D),
    outline = Color(0xFF969696),
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

internal fun accentColorScheme(dark: Boolean, accent: AccentColor): ColorScheme {
    val palette = accentPalette(accent, dark)
    val base = if (dark) DarkColors else LightColors
    return base.copy(
        primaryContainer = palette.container,
        onPrimaryContainer = palette.onContainer,
        secondary = palette.color,
        onSecondary = palette.onColor,
        secondaryContainer = palette.container,
        onSecondaryContainer = palette.onContainer,
        tertiary = palette.color,
        onTertiary = palette.onColor,
        tertiaryContainer = palette.container,
        onTertiaryContainer = palette.onContainer,
    )
}

@Composable
fun JimvroTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentColor: AccentColor = AccentColor.Default,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    val activity = LocalActivity.current
    if (!view.isInEditMode && activity != null) {
        SideEffect {
            WindowCompat.getInsetsController(activity.window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    CompositionLocalProvider(LocalCoverAccent provides accentPalette(accentColor, true)) {
        MaterialTheme(
            colorScheme = accentColorScheme(darkTheme, accentColor),
            typography = JournalTypography,
            content = content,
        )
    }
}
