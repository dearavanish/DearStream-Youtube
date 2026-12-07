package com.deardecoder.decoderstream.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.deardecoder.decoderstream.R

object AmoledColors {
    val PureBlack = Color(0xFF000000)
    val SurfaceCard = Color(0xFF0B0D14)
    val SurfaceElevated = Color(0xFF121623)
    val BorderSubtle = Color(0xFF1E2436)
    val IndigoPrimary = Color(0xFF6366F1)
    val IndigoBright = Color(0xFF818CF8)
    val IndigoMuted = Color(0xFF232652)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val LiveEmerald = Color(0xFF10B981)
    val LiveEmeraldBg = Color(0xFF082F23)
    val WarningAmber = Color(0xFFF59E0B)
    val WarningAmberBg = Color(0xFF2D2106)
    val DangerRose = Color(0xFFF43F5E)
    val DangerRoseBg = Color(0xFF310B16)
}

val PoppinsFontFamily = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold)
)

private val DecoderStreamTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp
    )
)

private val AmoledColorScheme = darkColorScheme(
    primary = AmoledColors.IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = AmoledColors.IndigoMuted,
    onPrimaryContainer = AmoledColors.IndigoBright,
    secondary = AmoledColors.IndigoBright,
    onSecondary = AmoledColors.PureBlack,
    background = AmoledColors.PureBlack,
    onBackground = AmoledColors.TextPrimary,
    surface = AmoledColors.SurfaceCard,
    onSurface = AmoledColors.TextPrimary,
    surfaceVariant = AmoledColors.SurfaceElevated,
    onSurfaceVariant = AmoledColors.TextSecondary,
    outline = AmoledColors.BorderSubtle,
    error = AmoledColors.DangerRose,
    onError = Color.White
)

@Composable
fun DecoderStreamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmoledColorScheme,
        typography = DecoderStreamTypography,
        content = content
    )
}
