package io.github.herotux.shwen.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp\nimport io.github.herotux.shwen.R

private val Forest = Color(0xFF23483D)
private val ForestDeep = Color(0xFF18382F)
private val Paper = Color(0xFFF6F5F0)
private val WarmWhite = Color(0xFFFFFDF9)
private val Ink = Color(0xFF242B27)
private val MutedInk = Color(0xFF737A74)
private val Border = Color(0xFFE7E5DE)
private val Champagne = Color(0xFFB69A6B)

private val ShwenLightColors = lightColorScheme(
    primary = Forest,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4ECE7),
    onPrimaryContainer = ForestDeep,
    secondary = Champagne,
    onSecondary = Color(0xFF292316),
    background = Paper,
    onBackground = Ink,
    surface = WarmWhite,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDECE6),
    onSurfaceVariant = MutedInk,
    outline = Border,
    outlineVariant = Color(0xFFECEAE4),
    error = Color(0xFFA34E49),
    onError = Color.White
)

private val ShwenDarkColors = darkColorScheme(
    primary = Color(0xFF9AB9AA),
    onPrimary = Color(0xFF10251E),
    primaryContainer = Color(0xFF29483D),
    onPrimaryContainer = Color(0xFFDCEBE2),
    secondary = Color(0xFFD0B88D),
    onSecondary = Color(0xFF302719),
    background = Color(0xFF151B18),
    onBackground = Color(0xFFE8ECE8),
    surface = Color(0xFF1D2521),
    onSurface = Color(0xFFE8ECE8),
    surfaceVariant = Color(0xFF29332D),
    onSurfaceVariant = Color(0xFFB6C0B9),
    outline = Color(0xFF46534B),
    outlineVariant = Color(0xFF354139),
    error = Color(0xFFE5A19A),
    onError = Color(0xFF3B1110)
)

private val ShwenFont = FontFamily(\n    Font(R.font.vazirmatn_regular, FontWeight.Normal),\n    Font(R.font.vazirmatn_medium, FontWeight.Medium),\n    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold)\n)\n\nprivate val ShwenTypography = Typography(
    displayLarge = TextStyle(fontFamily = ShwenFont, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = (-0.5).sp),
    displayMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 36.sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 24.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp)
)

private val ShwenShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ShwenTheme(
    darkTheme: Boolean = androidx.compose.foundation.isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) ShwenDarkColors else ShwenLightColors,
        typography = ShwenTypography,
        shapes = ShwenShapes,
        content = content
    )
}
