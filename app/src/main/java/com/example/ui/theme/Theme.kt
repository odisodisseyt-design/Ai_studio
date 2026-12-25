package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkStudioColorScheme = darkColorScheme(
    primary = ElectricMint,
    onPrimary = Color(0xFF042619),
    primaryContainer = ElectricMintContainerDark,
    onPrimaryContainer = ElectricMint,
    secondary = SkyCyan,
    onSecondary = Color(0xFF032333),
    secondaryContainer = SkyCyanContainerDark,
    onSecondaryContainer = SkyCyan,
    tertiary = PixelCoral,
    onTertiary = Color(0xFF2D0D05),
    tertiaryContainer = PixelCoralContainerDark,
    onTertiaryContainer = PixelCoral,
    background = ObsidianBg,
    onBackground = TextDarkPrimary,
    surface = ObsidianPanel,
    onSurface = TextDarkPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextDarkSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianPanel,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardHigh,
    surfaceContainerHighest = Color(0xFF2B3548),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = StatusDanger,
    onError = Color.White,
    errorContainer = StatusDangerContainerDark,
    onErrorContainer = Color(0xFFFFB4BC),
)

private val LightStudioColorScheme = lightColorScheme(
    primary = ElectricMintDark,
    onPrimary = Color.White,
    primaryContainer = ElectricMintContainerLight,
    onPrimaryContainer = Color(0xFF06402B),
    secondary = SkyCyanDark,
    onSecondary = Color.White,
    secondaryContainer = SkyCyanContainerLight,
    onSecondaryContainer = Color(0xFF063D5C),
    tertiary = PixelCoralDark,
    onTertiary = Color.White,
    tertiaryContainer = PixelCoralContainerLight,
    onTertiaryContainer = Color(0xFF5D1D0D),
    background = StudioLightBg,
    onBackground = TextLightPrimary,
    surface = StudioLightPanel,
    onSurface = TextLightPrimary,
    surfaceVariant = StudioLightCard,
    onSurfaceVariant = TextLightSecondary,
    surfaceContainerLowest = StudioLightPanel,
    surfaceContainerLow = StudioLightBg,
    surfaceContainer = StudioLightCard,
    surfaceContainerHigh = Color(0xFFE3E8F2),
    surfaceContainerHighest = Color(0xFFD8DFEC),
    outline = StudioLightOutline,
    outlineVariant = Color(0xFFE3E7F0),
    error = Color(0xFFD32F3F),
    onError = Color.White,
    errorContainer = Color(0xFFFFE5E8),
    onErrorContainer = Color(0xFF690E17),
)

val SpriteChatShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun SpriteChatTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkStudioColorScheme else LightStudioColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SpriteChatTypography,
        shapes = SpriteChatShapes,
        content = content,
    )
}
