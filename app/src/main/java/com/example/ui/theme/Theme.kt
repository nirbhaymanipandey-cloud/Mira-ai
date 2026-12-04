package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MiraDarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = DeepVioletContainer,
    onPrimaryContainer = SoftLavender,
    secondary = SaffronGold,
    onSecondary = MidnightIndigo,
    secondaryContainer = DeepAmberContainer,
    onSecondaryContainer = WarmGoldText,
    tertiary = WhatsAppEmerald,
    onTertiary = Color.White,
    tertiaryContainer = WhatsAppContainer,
    onTertiaryContainer = Color(0xFFB5F5D4),
    background = MidnightIndigo,
    onBackground = SoftWhite,
    surface = DeepCosmicSurface,
    onSurface = SoftWhite,
    surfaceVariant = ElevatedIndigoCard,
    onSurfaceVariant = MutedLavenderText,
    surfaceContainerLowest = MidnightIndigo,
    surfaceContainerLow = DeepCosmicSurface,
    surfaceContainer = ElevatedIndigoCard,
    surfaceContainerHigh = HighIndigoCard,
    outline = IndigoOutline,
    outlineVariant = IndigoOutlineSubtle,
    error = CoralError,
    onError = Color.White,
    errorContainer = CoralErrorContainer,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val MiraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MiraTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MiraDarkColorScheme,
        typography = MiraTypography,
        shapes = MiraShapes,
        content = content
    )
}
