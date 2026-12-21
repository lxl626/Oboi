package com.oboi.anime.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object OboiColors {
    val Orange = Color(0xFFF0803C)
    val OrangeDeep = Color(0xFFD96822)
    val OrangeSoft = Color(0xFFFFF4EA)
    val OrangeLine = Color(0xFFFFDCC1)
    val Bg = Color(0xFFFFFFFF)
    val SurfaceAlt = Color(0xFFFBF7F3)
    val Line = Color(0xFFF0E8E0)
    val Text = Color(0xFF261E18)
    val TextSub = Color(0xFF7D7268)
    val TextHint = Color(0xFFA9A099)
    val Rating = Color(0xFFE2761B)
    val Error = Color(0xFFD4483F)
}

private val OboiColorScheme = lightColorScheme(
    primary = OboiColors.Orange,
    onPrimary = Color.White,
    primaryContainer = OboiColors.OrangeSoft,
    onPrimaryContainer = OboiColors.OrangeDeep,
    secondary = OboiColors.OrangeDeep,
    onSecondary = Color.White,
    background = OboiColors.Bg,
    onBackground = OboiColors.Text,
    surface = OboiColors.Bg,
    onSurface = OboiColors.Text,
    surfaceVariant = OboiColors.SurfaceAlt,
    onSurfaceVariant = OboiColors.TextSub,
    outline = OboiColors.Line,
    outlineVariant = OboiColors.Line,
    error = OboiColors.Error,
)

private val OboiTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, lineHeight = 25.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 13.5.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
)

private val OboiShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun OboiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OboiColorScheme,
        typography = OboiTypography,
        shapes = OboiShapes,
        content = content,
    )
}
