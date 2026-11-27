package com.scanpro.scanner.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.scanpro.scanner.data.AccentTone
import com.scanpro.scanner.data.ThemeMode

val BrandGreen = Color(0xFF00B896)
val BrandTeal = Color(0xFF0BC09F)
val BrandGreenDark = Color(0xFF008F76)
val BrandMist = Color(0xFFF6F8F7)
val BrandLine = Color(0xFFE7ECEA)
val BrandInk = Color(0xFF17211E)
val BrandMuted = Color(0xFF6F7B76)
val CameraBlack = Color(0xFF101312)
val FilterBlack = Color(0xFF121514)

private val LightColors = lightColorScheme(
    primary = BrandGreen,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8F5EE),
    onPrimaryContainer = Color(0xFF00382D),
    inversePrimary = Color(0xFF6EDFC7),
    secondary = Color(0xFF2F6F62),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDF3EC),
    onSecondaryContainer = Color(0xFF12332C),
    tertiary = Color(0xFF4A635B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD6E8E1),
    onTertiaryContainer = Color(0xFF17251F),
    background = BrandMist,
    onBackground = BrandInk,
    surface = Color(0xFFFFFFFF),
    onSurface = BrandInk,
    surfaceVariant = Color(0xFFEDF1EF),
    onSurfaceVariant = BrandMuted,
    surfaceTint = BrandGreen,
    inverseSurface = Color(0xFF26302C),
    inverseOnSurface = Color(0xFFF0F4F2),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF8B9691),
    outlineVariant = BrandLine,
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDCE2DF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF1F5F3),
    surfaceContainerHigh = Color(0xFFEAF0ED),
    surfaceContainerHighest = Color(0xFFE3EAE6),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6EDFC7),
    onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF005142),
    onPrimaryContainer = Color(0xFFB5F2E4),
    inversePrimary = BrandGreen,
    secondary = Color(0xFFB4CCC3),
    onSecondary = Color(0xFF1F352F),
    secondaryContainer = Color(0xFF354B44),
    onSecondaryContainer = Color(0xFFD0E8DF),
    tertiary = Color(0xFFBACCC4),
    onTertiary = Color(0xFF25332E),
    tertiaryContainer = Color(0xFF3B4A44),
    onTertiaryContainer = Color(0xFFD6E8E1),
    background = Color(0xFF0F1412),
    onBackground = Color(0xFFE1E6E3),
    surface = Color(0xFF141A17),
    onSurface = Color(0xFFE1E6E3),
    surfaceVariant = Color(0xFF3F4844),
    onSurfaceVariant = Color(0xFFBEC9C4),
    surfaceTint = Color(0xFF6EDFC7),
    inverseSurface = Color(0xFFE1E6E3),
    inverseOnSurface = Color(0xFF26302C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF88938E),
    outlineVariant = Color(0xFF3F4844),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF343B37),
    surfaceDim = Color(0xFF0F1412),
    surfaceContainerLowest = Color(0xFF0A0F0D),
    surfaceContainerLow = Color(0xFF141A17),
    surfaceContainer = Color(0xFF181E1B),
    surfaceContainerHigh = Color(0xFF232A26),
    surfaceContainerHighest = Color(0xFF2E3531),
)

private val ScanShapes = Shapes()

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun ScanProTheme(
    accent: AccentTone = AccentTone.GREEN,
    fontScale: Float = 1f,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val base = if (darkTheme) DarkColors else LightColors
    val colorScheme = base.copy(
        primary = Color(accent.primary),
        onPrimary = Color.White,
        primaryContainer = Color(accent.container),
        onPrimaryContainer = Color(accent.onContainer),
        secondary = Color(accent.primary),
        secondaryContainer = Color(accent.container),
        onSecondaryContainer = Color(accent.onContainer),
        tertiary = Color(accent.primary),
        tertiaryContainer = Color(accent.container),
        onTertiaryContainer = Color(accent.onContainer),
        surfaceTint = Color(accent.primary),
    )
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, fontScale.coerceIn(0.8f, 1.4f)),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography(),
            shapes = ScanShapes,
            content = content,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.navigationBarColor = colorScheme.surface.toArgb()
        }
    }
}
