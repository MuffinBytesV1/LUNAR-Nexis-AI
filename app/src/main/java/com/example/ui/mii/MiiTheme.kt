package com.example.ui.mii

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

object MiiPalette {
    val Background = Color(0xFF0D0D0F)
    val Sidebar = Color(0xFF141417)
    val Surface = Color(0xFF1B1B20)
    val SurfaceElevated = Color(0xFF232329)
    val UserBubble = Color(0xFF2C2C34)
    val Border = Color(0xFF31313A)
    val BorderLight = Color(0xFF3E3E4A)

    // Required signature red send button (with pure white arrow)
    val SendRed = Color(0xFFE53935)
    val SendRedPressed = Color(0xFFC62828)
    val SendRedDisabled = Color(0xFF5C2626)

    val BannerBg = Color(0xFF1A1417)
    val BannerBorder = Color(0xFF4A2529)

    val TextPrimary = Color(0xFFF4F4F6)
    val TextSecondary = Color(0xFFA7A7B4)
    val TextMuted = Color(0xFF747482)
    val LinkBlue = Color(0xFF69A7FF)
    val LiveGreen = Color(0xFF34C759)
    val ErrorRed = Color(0xFFFF6B6B)
    val ErrorContainer = Color(0xFF3A1A1D)
    val White = Color(0xFFFFFFFF)
    val Black = Color(0xFF000000)
}

val MiiSansFont = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold),
)

val MiiDisplayFont = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold),
)

val MiiMonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
)

private val MiiDarkColorScheme = darkColorScheme(
    primary = MiiPalette.SendRed,
    onPrimary = MiiPalette.White,
    primaryContainer = MiiPalette.BannerBg,
    onPrimaryContainer = MiiPalette.TextPrimary,
    secondary = MiiPalette.LinkBlue,
    onSecondary = MiiPalette.Black,
    secondaryContainer = MiiPalette.SurfaceElevated,
    onSecondaryContainer = MiiPalette.TextPrimary,
    background = MiiPalette.Background,
    onBackground = MiiPalette.TextPrimary,
    surface = MiiPalette.Surface,
    onSurface = MiiPalette.TextPrimary,
    surfaceVariant = MiiPalette.SurfaceElevated,
    onSurfaceVariant = MiiPalette.TextSecondary,
    outline = MiiPalette.Border,
    outlineVariant = MiiPalette.BorderLight,
    error = MiiPalette.ErrorRed,
    onError = MiiPalette.White,
    errorContainer = MiiPalette.ErrorContainer,
    onErrorContainer = MiiPalette.ErrorRed,
)

private val MiiTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = MiiDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = MiiDisplayFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = MiiSansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = MiiSansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = MiiSansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 23.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = MiiSansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = MiiSansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = MiiSansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = MiiSansFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = MiiSansFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

private val MiiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun MiiAiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MiiDarkColorScheme,
        typography = MiiTypography,
        shapes = MiiShapes,
        content = content,
    )
}
