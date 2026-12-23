package com.yimi.ledger.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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

@Composable
fun YimiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content,
    )
}
