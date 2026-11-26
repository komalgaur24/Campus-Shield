package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = MidnightNavy,
    primaryContainer = Color(0xFF0A2A3F),
    onPrimaryContainer = Color(0xFFB8F2FF),
    secondary = DeepTeal,
    onSecondary = MidnightNavy,
    secondaryContainer = Color(0xFF0D302D),
    onSecondaryContainer = Color(0xFF99F6E4),
    tertiary = SoftViolet,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF281D45),
    onTertiaryContainer = Color(0xFFDDD6FE),
    background = MidnightNavy,
    onBackground = TextPrimaryDark,
    surface = GraphiteSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CharcoalCard,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = CharcoalCard,
    surfaceContainerHigh = ElevatedCharcoal,
    outline = SlateBorderDark,
    outlineVariant = Color(0xFF1C2940),
    error = SafetyRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryCyanLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF075985),
    secondary = SecondaryTealLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF115E59),
    tertiary = TertiaryVioletLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF4C1D95),
    background = OffWhiteBg,
    onBackground = DeepNavyText,
    surface = PureWhiteSurface,
    onSurface = DeepNavyText,
    surfaceVariant = SoftSlateSurface,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerLow = PureWhiteSurface,
    surfaceContainer = SoftSlateSurface,
    surfaceContainerHigh = Color(0xFFE2E8F0),
    outline = SlateBorderLight,
    outlineVariant = Color(0xFFCBD5E1),
    error = SafetyRed,
    onError = Color.White
)

val CampusShieldShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CampusShieldTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    MaterialTheme(
        colorScheme = if (useDark) DarkColorScheme else LightColorScheme,
        typography = CampusShieldTypography,
        shapes = CampusShieldShapes,
        content = content
    )
}
