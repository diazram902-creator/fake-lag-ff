package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SpartanDarkColorScheme = darkColorScheme(
    primary = NeonGreen,
    onPrimary = SpartanBlack,
    primaryContainer = NeonGreenContainer,
    onPrimaryContainer = NeonGreen,
    secondary = CyberPurple,
    onSecondary = TextPrimary,
    secondaryContainer = CyberPurpleContainer,
    onSecondaryContainer = CyberPurpleBright,
    tertiary = CyanTech,
    onTertiary = SpartanBlack,
    background = SpartanBlack,
    onBackground = TextPrimary,
    surface = SpartanSurface,
    onSurface = TextPrimary,
    surfaceVariant = SpartanSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = SpartanBorder,
    outlineVariant = Color(0xFF1B2330),
    error = AlertRed,
    onError = TextPrimary,
    errorContainer = AlertRedContainer,
    onErrorContainer = AlertRed,
)

private val SpartanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FakeLagProTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SpartanDarkColorScheme,
        typography = SpartanTypography,
        shapes = SpartanShapes,
        content = content,
    )
}
