package com.arvian.jelajahkota.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val LightColorScheme = lightColorScheme(
    primary = BrandBluePrimary,
    onPrimary = White,
    primaryContainer = BrandBlueContainer,
    onPrimaryContainer = BrandBlueDark,
    secondary = OrangeRibbon,
    onSecondary = White,
    secondaryContainer = Color(0xFFFFECE0),
    onSecondaryContainer = Color(0xFF5A2300),
    tertiary = SuccessGreen,
    onTertiary = White,
    tertiaryContainer = SuccessGreenContainer,
    onTertiaryContainer = SuccessGreenOnContainer,
    background = White,
    onBackground = DarkText,
    surface = White,
    onSurface = DarkText,
    surfaceVariant = SurfaceGray,
    onSurfaceVariant = SubtitleText,
    surfaceContainerLowest = White,
    surfaceContainerLow = SurfaceGray,
    surfaceContainer = Color(0xFFF3F5F8),
    surfaceContainerHigh = Color(0xFFECEFF3),
    inverseSurface = Color(0xFF1E2430),
    inverseOnSurface = Color(0xFFF2F5FA),
    inversePrimary = BrandBlueLightDarkMode,
    outline = BrandBlueOutline,
    outlineVariant = BorderColor,
    error = ErrorRed,
    onError = White,
    errorContainer = ErrorRedContainer,
    onErrorContainer = Color(0xFF8C1D18)
)

private val DarkColorScheme = darkColorScheme(
    primary = BrandBlueLightDarkMode,
    onPrimary = Color(0xFF00244D),
    primaryContainer = Color(0xFF0E3466),
    onPrimaryContainer = Color(0xFFD8E9FF),
    secondary = Color(0xFFFF9248),
    onSecondary = Color(0xFF381600),
    secondaryContainer = Color(0xFF4D2406),
    onSecondaryContainer = Color(0xFFFFDBC5),
    tertiary = SuccessGreenDark,
    onTertiary = Color(0xFF0A2E10),
    tertiaryContainer = SuccessGreenContainerDark,
    onTertiaryContainer = SuccessGreenOnContainerDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceHigh,
    inverseSurface = Color(0xFFE7ECF4),
    inverseOnSurface = Color(0xFF151922),
    inversePrimary = BrandBluePrimary,
    outline = BrandBlueLightDarkMode,
    outlineVariant = DarkOutlineVariant,
    error = ErrorRedDark,
    onError = Color(0xFF490B0E),
    errorContainer = ErrorRedContainerDark,
    onErrorContainer = Color(0xFFFFB4AB)
)

/** Theme-aware star accent color: higher contrast amber on light surfaces, vibrant gold on dark surfaces. */
@Composable
fun starAccentColor(): Color = if (LocalIsDarkTheme.current) StarYellow else StarAmberLight

@Composable
fun JelajahKotaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = JelajahKotaTypography,
            content = content
        )
    }
}
