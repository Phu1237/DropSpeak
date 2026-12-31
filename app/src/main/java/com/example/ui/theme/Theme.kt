package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = VermilionPrimary,
    onPrimary = OnVermilion,
    primaryContainer = VermilionContainer,
    onPrimaryContainer = OnVermilionContainer,
    secondary = StudioTeal,
    onSecondary = OnStudioTeal,
    secondaryContainer = StudioTealContainer,
    onSecondaryContainer = OnStudioTealContainer,
    tertiary = BroadcastAmber,
    onTertiary = OnBroadcastAmber,
    tertiaryContainer = BroadcastAmberContainer,
    onTertiaryContainer = OnBroadcastAmberContainer,
    background = AlabasterBg,
    onBackground = SlateInk,
    surface = AlabasterBg,
    onSurface = SlateInk,
    surfaceVariant = PaperMid,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = PaperLowest,
    surfaceContainerLow = PaperLow,
    surfaceContainer = PaperMid,
    surfaceContainerHigh = PaperHigh,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = VermilionDark,
    onPrimary = OnVermilionDark,
    primaryContainer = VermilionContainerDark,
    onPrimaryContainer = OnVermilionContainerDark,
    secondary = StudioTealDark,
    onSecondary = OnStudioTealDark,
    secondaryContainer = StudioTealContainerDark,
    onSecondaryContainer = OnStudioTealContainerDark,
    tertiary = BroadcastAmberDark,
    onTertiary = OnBroadcastAmberDark,
    tertiaryContainer = BroadcastAmberContainerDark,
    onTertiaryContainer = OnBroadcastAmberContainerDark,
    background = ObsidianBg,
    onBackground = CloudInk,
    surface = ObsidianBg,
    onSurface = CloudInk,
    surfaceVariant = ObsidianMid,
    onSurfaceVariant = CloudMuted,
    surfaceContainerLowest = ObsidianLowest,
    surfaceContainerLow = ObsidianLow,
    surfaceContainer = ObsidianMid,
    surfaceContainerHigh = ObsidianHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

val DropSpeakShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DropSpeakTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DropSpeakTypography,
        shapes = DropSpeakShapes,
        content = content
    )
}
