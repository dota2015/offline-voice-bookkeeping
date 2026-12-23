package com.yimi.ledger.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.yimi.ledger.R

val Bg = Color(0xFFF5F6F8)
val SurfaceWhite = Color(0xFFFFFFFF)
val Hairline = Color(0xFFECEEF2)
val DividerSoft = Color(0xFFF2F4F7)
val FillMuted = Color(0xFFF8F9FB)
val QuoteFill = Color(0xFFF3F4F6)
val Ink = Color(0xFF111827)
val InkSecondary = Color(0xFF6B7280)
val InkTertiary = Color(0xFF9CA3AF)
val ExpenseRed = Color(0xFFE5484D)
val IncomeGreen = Color(0xFF10B981)
val ReadyGreen = Color(0xFF059669)
val ReadyGreenBg = Color(0xFFD1FAE5)

// Compatibility aliases used by older call sites.
val Cream = Bg
val CreamCard = SurfaceWhite
val InkSoft = InkSecondary
val Terracotta = Ink
val TerracottaSoft = Hairline
val Line = Hairline

val CjkSans = FontFamily(
    Font(R.font.noto_sans_sc, FontWeight.Normal),
    Font(R.font.noto_sans_sc, FontWeight.Medium),
    Font(R.font.noto_sans_sc, FontWeight.SemiBold),
    Font(R.font.noto_sans_sc, FontWeight.Bold),
)

val TabularFigures = TextStyle(
    fontFamily = CjkSans,
    fontFeatureSettings = "tnum",
)

private val LightColors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF3F4F6),
    onPrimaryContainer = Ink,
    secondary = IncomeGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF065F46),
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
        bodyLarge = bodyLarge.withCjk().copy(color = Ink),
        bodyMedium = bodyMedium.withCjk().copy(color = Ink),
        bodySmall = bodySmall.withCjk().copy(color = InkSecondary),
        labelLarge = labelLarge.withCjk().copy(fontWeight = FontWeight.SemiBold, color = Ink),
        labelMedium = labelMedium.withCjk().copy(color = InkSecondary),
        labelSmall = labelSmall.withCjk().copy(color = InkTertiary),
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
