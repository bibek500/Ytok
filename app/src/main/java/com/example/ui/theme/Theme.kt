package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val YtokDarkColorScheme = darkColorScheme(
    primary = YtokPink,
    onPrimary = YtokWhite,
    primaryContainer = YtokPinkContainerDark,
    onPrimaryContainer = YtokPinkSoft,
    secondary = YtokPinkBright,
    onSecondary = YtokObsidian,
    secondaryContainer = YtokSurfaceHighDark,
    onSecondaryContainer = YtokWhite,
    tertiary = YtokVerifiedBlue,
    onTertiary = YtokWhite,
    background = YtokObsidian,
    onBackground = YtokWhite,
    surface = YtokSurfaceDark,
    onSurface = YtokWhite,
    surfaceVariant = YtokSurfaceHighDark,
    onSurfaceVariant = YtokPinkSoft.copy(alpha = 0.72f),
    surfaceContainerLowest = YtokObsidian,
    surfaceContainerLow = YtokSurfaceDark,
    surfaceContainer = YtokSurfaceHighDark,
    surfaceContainerHigh = YtokSurfaceHighestDark,
    outline = YtokOutlineDark,
    outlineVariant = YtokOutlineDark.copy(alpha = 0.55f),
    error = YtokLiveRed,
    onError = YtokWhite,
)

private val YtokLightColorScheme = lightColorScheme(
    primary = YtokPink,
    onPrimary = YtokWhite,
    primaryContainer = YtokPinkContainerLight,
    onPrimaryContainer = YtokPinkDeep,
    secondary = YtokInk,
    onSecondary = YtokWhite,
    secondaryContainer = YtokSurfaceHighLight,
    onSecondaryContainer = YtokInk,
    tertiary = YtokVerifiedBlue,
    onTertiary = YtokWhite,
    background = YtokWhite,
    onBackground = YtokInk,
    surface = YtokSurfaceLight,
    onSurface = YtokInk,
    surfaceVariant = YtokSurfaceHighLight,
    onSurfaceVariant = YtokInkMuted,
    surfaceContainerLowest = YtokWhite,
    surfaceContainerLow = YtokSurfaceLight,
    surfaceContainer = YtokSurfaceHighLight,
    surfaceContainerHigh = YtokOutlineLight,
    outline = YtokOutlineLight,
    outlineVariant = YtokOutlineLight.copy(alpha = 0.7f),
    error = YtokLiveRed,
    onError = YtokWhite,
)

val YtokShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun YtokTheme(
    themeMode: String = "DARK",
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode.uppercase()) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }
    val colorScheme = if (useDark) YtokDarkColorScheme else YtokLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = YtokTypography,
        shapes = YtokShapes,
        content = content,
    )
}
