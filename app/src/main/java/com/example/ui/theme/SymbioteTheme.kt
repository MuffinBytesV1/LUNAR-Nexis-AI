package com.example.ui.theme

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
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.R

val DisplayFont = FontFamily(Font(R.font.chakra_petch, FontWeight.Normal))
val BodyFont = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))

object SymbioteColors {
    val DeepNavy = Color(0xFF0B1020)
    val PanelDark = Color(0xE0111930)
    val PanelBorder = Color(0x3D7EB6FF)
    val Gold = Color(0xFFFFCA44)
    val GoldDeep = Color(0xFFC98A0C)
    val Cyan = Color(0xFF36F2D6)
    val Crimson = Color(0xFFFF4D5A)
    val Amber = Color(0xFFFFA52F)
    val Emerald = Color(0xFF39F58E)
    val TextPrimary = Color(0xFFF6F9FF)
    val TextMuted = Color(0xFFAAB8D6)
}

private val SymbioteDarkScheme = darkColorScheme(
    primary = SymbioteColors.Cyan,
    onPrimary = Color(0xFF042022),
    secondary = SymbioteColors.Gold,
    onSecondary = Color(0xFF281900),
    tertiary = Color(0xFFD66BFF),
    background = SymbioteColors.DeepNavy,
    onBackground = SymbioteColors.TextPrimary,
    surface = Color(0xFF121A30),
    onSurface = SymbioteColors.TextPrimary,
    surfaceVariant = Color(0xFF1B2746),
    onSurfaceVariant = SymbioteColors.TextMuted,
    error = SymbioteColors.Crimson,
)

private val SymbioteTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = 1.4.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.8.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.5.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.4.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.8.sp,
    ),
)

private val SymbioteShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun SymbioteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SymbioteDarkScheme,
        typography = SymbioteTypography,
        shapes = SymbioteShapes,
        content = content,
    )
}
