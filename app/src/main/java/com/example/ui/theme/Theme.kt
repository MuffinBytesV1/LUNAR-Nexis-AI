package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ZarbDarkWhiteColorScheme = lightColorScheme(
    primary = NexisOrange,
    onPrimary = NexisFrostWhite,
    primaryContainer = NexisOrangeContainer,
    onPrimaryContainer = NexisOrangeBright,
    secondary = NexisOrangeCore,
    onSecondary = NexisFrostWhite,
    secondaryContainer = NexisSurfaceHigh,
    onSecondaryContainer = NexisTextPrimary,
    tertiary = NexisSuccess,
    onTertiary = NexisFrostWhite,
    background = NexisBlack,
    onBackground = NexisTextPrimary,
    surface = NexisCharcoal,
    onSurface = NexisTextPrimary,
    surfaceVariant = NexisSurfaceElevated,
    onSurfaceVariant = NexisTextSecondary,
    surfaceContainerLowest = NexisObsidian,
    surfaceContainerLow = NexisBlack,
    surfaceContainer = NexisCharcoal,
    surfaceContainerHigh = NexisSurfaceElevated,
    surfaceContainerHighest = NexisSurfaceHigh,
    outline = NexisBorderSubtle,
    outlineVariant = NexisBorderContrast,
    error = NexisError,
    onError = NexisFrostWhite,
    errorContainer = NexisErrorContainer,
    onErrorContainer = NexisError,
)

private val NexisShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Immutable
data class NexisVisualExtras(
    val borderColor: Color = NexisBorderSubtle,
    val glowAlphaMultiplier: Float = 1.25f,
    val reducedMotion: Boolean = false,
    val visualState: com.example.data.preferences.LunarVisualState = com.example.data.preferences.LunarVisualState(),
)

val LocalNexisVisualExtras = staticCompositionLocalOf { NexisVisualExtras() }

@Composable
fun NexisTheme(
    fontScale: Float = 1f,
    highContrastBorders: Boolean = false,
    glowIntensity: Float = 1.25f,
    reducedMotion: Boolean = false,
    visualState: com.example.data.preferences.LunarVisualState = com.example.data.preferences.LunarVisualState(),
    content: @Composable () -> Unit,
) {
    val extras = NexisVisualExtras(
        borderColor = if (highContrastBorders) NexisBorderContrast else NexisBorderSubtle,
        glowAlphaMultiplier = glowIntensity,
        reducedMotion = reducedMotion,
        visualState = visualState,
    )
    CompositionLocalProvider(LocalNexisVisualExtras provides extras) {
        MaterialTheme(
            colorScheme = ZarbDarkWhiteColorScheme,
            typography = createNexisTypography(fontScale),
            shapes = NexisShapes,
            content = content,
        )
    }
}
