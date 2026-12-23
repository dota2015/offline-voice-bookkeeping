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
import com.yimi.ledger.R

val Cream = Color(0xFFF6EFE6)
val CreamCard = Color(0xFFFFFBF6)
val Ink = Color(0xFF3D2B1F)
val InkSoft = Color(0xFF7A6556)
val Terracotta = Color(0xFFC46B3A)
val TerracottaSoft = Color(0xFFE8C4AE)
val IncomeGreen = Color(0xFF3E7C59)
val ExpenseRed = Color(0xFFB5523A)
val Line = Color(0xFFE6D8C8)

private val LightColors = lightColorScheme(
    primary = Terracotta,
    onPrimary = Color.White,
    secondary = IncomeGreen,
    background = Cream,
    surface = CreamCard,
    onBackground = Ink,
    onSurface = Ink,
    outline = Line,
)

private val CjkSans = FontFamily(
    Font(R.font.noto_sans_sc, FontWeight.Normal),
    Font(R.font.noto_sans_sc, FontWeight.Medium),
    Font(R.font.noto_sans_sc, FontWeight.SemiBold),
    Font(R.font.noto_sans_sc, FontWeight.Bold),
)

private fun TextStyle.withCjk(): TextStyle = copy(fontFamily = CjkSans)

private val YimiTypography = Typography().run {
    copy(
        displayLarge = displayLarge.withCjk(),
        displayMedium = displayMedium.withCjk(),
        displaySmall = displaySmall.withCjk(),
        headlineLarge = headlineLarge.withCjk(),
        headlineMedium = headlineMedium.withCjk(),
        headlineSmall = headlineSmall.withCjk(),
        titleLarge = titleLarge.withCjk(),
        titleMedium = titleMedium.withCjk(),
        titleSmall = titleSmall.withCjk(),
        bodyLarge = bodyLarge.withCjk(),
        bodyMedium = bodyMedium.withCjk(),
        bodySmall = bodySmall.withCjk(),
        labelLarge = labelLarge.withCjk(),
        labelMedium = labelMedium.withCjk(),
        labelSmall = labelSmall.withCjk(),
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
