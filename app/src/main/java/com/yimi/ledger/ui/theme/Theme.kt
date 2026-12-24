package com.yimi.ledger.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// C 方案的暖米色生活账本色板。所有页面共享这一组颜色，避免设置、统计和明细各自使用一套视觉语言。
val Bg = Color(0xFFFFF8F0)
val SurfaceWhite = Color(0xFFFFFCF7)
val Hairline = Color(0xFFF1E4D6)
val DividerSoft = Color(0xFFF5E9DD)
val FillMuted = Color(0xFFFFF1E5)
val QuoteFill = Color(0xFFFFEBDD)
val Ink = Color(0xFF4A2718)
val InkSecondary = Color(0xFF765B4A)
val InkTertiary = Color(0xFFA68C78)
val ExpenseRed = Color(0xFFF06B57)
val IncomeGreen = Color(0xFF839E3E)
val ReadyGreen = Color(0xFF6F8C31)
val ReadyGreenBg = Color(0xFFE8F0CF)

// Compatibility aliases used by older call sites.
val Cream = Bg
val CreamCard = SurfaceWhite
val InkSoft = InkSecondary
val Terracotta = Ink
val TerracottaSoft = Hairline
val Line = Hairline

// Use the device system family so Regular/Medium/SemiBold/Bold CJK weights resolve correctly.
val CjkSans = FontFamily.Default

val TabularFigures = TextStyle(
    fontFamily = CjkSans,
    fontFeatureSettings = "tnum",
)

private val LightColors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEBDD),
    onPrimaryContainer = Ink,
    secondary = IncomeGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8F0CF),
    onSecondaryContainer = Color(0xFF536D24),
    tertiary = InkSecondary,
    onTertiary = Color.White,
    tertiaryContainer = QuoteFill,
    onTertiaryContainer = Ink,
    background = Bg,
    onBackground = Ink,
    surface = SurfaceWhite,
    onSurface = Ink,
    surfaceVariant = FillMuted,
    onSurfaceVariant = InkSecondary,
    surfaceTint = Color.Transparent,
    outline = Hairline,
    outlineVariant = DividerSoft,
    error = ExpenseRed,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = ExpenseRed,
    inverseSurface = Ink,
    inverseOnSurface = Color.White,
    inversePrimary = Color.White,
    scrim = Color(0x66111827),
)

private fun TextStyle.withCjk(): TextStyle = copy(fontFamily = CjkSans)

private val YimiTypography = Typography().run {
    copy(
        displayLarge = displayLarge.withCjk().copy(fontWeight = FontWeight.Bold, color = Ink),
        displayMedium = displayMedium.withCjk().copy(fontWeight = FontWeight.Bold, color = Ink),
        displaySmall = displaySmall.withCjk().copy(fontWeight = FontWeight.Bold, color = Ink),
        headlineLarge = headlineLarge.withCjk().copy(fontWeight = FontWeight.Bold, color = Ink),
        headlineMedium = headlineMedium.withCjk().copy(fontWeight = FontWeight.Bold, color = Ink),
        headlineSmall = headlineSmall.withCjk().copy(fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Ink),
        titleLarge = titleLarge.withCjk().copy(fontWeight = FontWeight.Bold, color = Ink),
        titleMedium = titleMedium.withCjk().copy(fontWeight = FontWeight.SemiBold, color = Ink),
        titleSmall = titleSmall.withCjk().copy(fontWeight = FontWeight.SemiBold, color = Ink),
        bodyLarge = bodyLarge.withCjk().copy(fontWeight = FontWeight.Medium, color = Ink),
        bodyMedium = bodyMedium.withCjk().copy(fontWeight = FontWeight.Medium, color = Ink),
        bodySmall = bodySmall.withCjk().copy(fontWeight = FontWeight.Medium, color = InkSecondary),
        labelLarge = labelLarge.withCjk().copy(fontWeight = FontWeight.SemiBold, color = Ink),
        labelMedium = labelMedium.withCjk().copy(fontWeight = FontWeight.Medium, color = InkSecondary),
        labelSmall = labelSmall.withCjk().copy(fontWeight = FontWeight.Medium, color = InkTertiary),
    )
}

@Composable
fun YimiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = YimiTypography,
        content = content,
    )
}
