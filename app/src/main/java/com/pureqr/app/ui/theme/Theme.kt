package com.pureqr.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// Indigo Night. Cards (surfaceContainer) sit one clear step above the background, with a fine
// outline (outlineVariant), so they stand out in the dark too. The Scan card uses the brand indigo:
// primaryContainer in the dark theme, primary in the light one.
private val DarkColorScheme = darkColorScheme(
    primary = NightAccent,
    onPrimary = NightOnAccent,
    primaryContainer = BrandIndigo,
    onPrimaryContainer = Color.White,
    inversePrimary = BrandIndigo,
    secondary = Color(0xFFC7D2FE),
    onSecondary = NightOnAccent,
    secondaryContainer = Color(0xFF312E81),
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = Color(0xFF93C5FD),
    onTertiary = Color(0xFF0C2A4D),
    tertiaryContainer = Color(0xFF1E3A8A),
    onTertiaryContainer = Color(0xFFDBEAFE),
    background = NightBackground,
    onBackground = NightText,
    surface = NightBackground,
    onSurface = NightText,
    surfaceVariant = NightContainerHigh,
    onSurfaceVariant = NightTextMuted,
    surfaceTint = NightAccent,
    inverseSurface = NightText,
    inverseOnSurface = NightContainer,
    outline = NightOutline,
    outlineVariant = NightOutlineVariant,
    surfaceBright = Color(0xFF2A3350),
    surfaceDim = NightBackground,
    surfaceContainerLowest = NightContainerLowest,
    surfaceContainerLow = NightContainerLow,
    surfaceContainer = NightContainer,
    surfaceContainerHigh = NightContainerHigh,
    surfaceContainerHighest = NightContainerHighest
)

private val LightColorScheme = lightColorScheme(
    primary = BrandIndigo,
    onPrimary = Color.White,
    primaryContainer = DayAccentContainer,
    onPrimaryContainer = DayOnAccentContainer,
    inversePrimary = NightAccent,
    secondary = Color(0xFF4338CA),
    onSecondary = Color.White,
    secondaryContainer = DayAccentContainer,
    onSecondaryContainer = DayOnAccentContainer,
    tertiary = Color(0xFF0369A1),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF0C4A6E),
    background = DayBackground,
    onBackground = DayText,
    surface = DayBackground,
    onSurface = DayText,
    surfaceVariant = DayContainerHighest,
    onSurfaceVariant = DayTextMuted,
    surfaceTint = BrandIndigo,
    inverseSurface = Color(0xFF1F2433),
    inverseOnSurface = Color(0xFFF1F3FA),
    outline = DayOutline,
    outlineVariant = DayOutlineVariant,
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFDCDFEA),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = DayContainerLow,
    surfaceContainer = DayContainer,
    surfaceContainerHigh = DayContainerHigh,
    surfaceContainerHighest = DayContainerHighest
)

/** The brand fill and the text on it, the same indigo in both themes (the Scan card, hero surfaces). */
@Composable
fun brandFill(): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    return if (c.background.luminance() < 0.5f) c.primaryContainer to c.onPrimaryContainer else c.primary to c.onPrimary
}

// One corner scale for the whole app: chips/fields 12, cards 16, sheets 24, hero surfaces 28
private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PureQRTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Wallpaper colors (Android 12+), only when chosen in Settings: by default every phone shows
    // the same Indigo Night, which the screenshots and the website match
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    // Manual status bar color manipulation is deprecated in Android 15
    // when using enableEdgeToEdge(). The system now handles this automatically.

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
