package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.data.local.AppThemeMode

private val LightColors = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = OnPrimaryWhite,
    primaryContainer = PrimaryContainerBlue,
    onPrimaryContainer = OnPrimaryContainerBlue,
    secondary = SecondarySky,
    onSecondary = OnPrimaryWhite,
    secondaryContainer = SecondaryContainerSky,
    onSecondaryContainer = OnSecondaryContainerSky,
    tertiary = TertiaryIndigo,
    onTertiary = OnPrimaryWhite,
    tertiaryContainer = TertiaryContainerIndigo,
    onTertiaryContainer = OnPrimaryContainerBlue,
    background = SurfaceOffWhite,
    onBackground = TextPrimaryDark,
    surface = SurfaceCardWhite,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceVariantSoft,
    onSurfaceVariant = TextSecondarySlate,
    outline = OutlineSubtle,
    error = ErrorRed,
    onError = OnPrimaryWhite,
    errorContainer = ErrorContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = PrimaryContainerBlue,
    secondary = PrimaryBlueLight,
    onSecondary = DarkOnPrimary,
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = SecondaryContainerSky,
    tertiary = Color(0xFF9FA8DA),
    onTertiary = DarkOnPrimary,
    background = DarkBackground,
    onBackground = Color(0xFFF8FAFC),
    surface = DarkSurface,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = DarkOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = ErrorContainer
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun isAppDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun adaptiveSuccessColor(): Color = if (isAppDarkTheme()) DarkSuccessGreen else SuccessGreen

@Composable
fun adaptiveWarningColor(): Color = if (isAppDarkTheme()) DarkWarningAmber else WarningAmber

@Composable
fun adaptiveBlueAccent(lightColor: Color): Color {
    if (!isAppDarkTheme()) return lightColor
    return when (lightColor) {
        PrimaryBlueDark -> FrostCyanGlow
        PrimaryBlue -> DarkPrimary
        TertiaryIndigo -> Color(0xFFA5B4FC)
        SuccessGreen -> DarkSuccessGreen
        WarningAmber -> DarkWarningAmber
        ErrorRed -> MaterialTheme.colorScheme.error
        else -> lightColor
    }
}

@Composable
fun TalimNazoratiTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
