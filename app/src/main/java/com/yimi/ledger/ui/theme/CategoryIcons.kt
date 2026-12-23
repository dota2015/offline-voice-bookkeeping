package com.yimi.ledger.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

fun categoryIcon(category: String): ImageVector = when (category) {
    "餐饮" -> Icons.Outlined.Restaurant
    "交通" -> Icons.Outlined.DirectionsBus
    "购物" -> Icons.Outlined.ShoppingBag
    "娱乐" -> Icons.Outlined.SportsEsports
    "居住" -> Icons.Outlined.Home
    "医疗" -> Icons.Outlined.LocalHospital
    "通讯" -> Icons.Outlined.PhoneAndroid
    "工资" -> Icons.Outlined.Work
    "兼职" -> Icons.Outlined.Work
    "红包" -> Icons.Outlined.CardGiftcard
    "理财" -> Icons.Outlined.AccountBalanceWallet
    else -> Icons.Outlined.MoreHoriz
}

fun categoryAccent(category: String): Color = when (category) {
    "餐饮" -> Color(0xFFD97706)
    "交通" -> Color(0xFF0284C7)
    "购物" -> Color(0xFFE11D48)
    "娱乐" -> Color(0xFF7C3AED)
    "居住" -> Color(0xFF4F46E5)
    "医疗" -> Color(0xFF0D9488)
    "通讯" -> Color(0xFF0891B2)
    "工资" -> Color(0xFF059669)
    "兼职" -> Color(0xFF059669)
    "红包" -> Color(0xFFE11D48)
    "理财" -> Color(0xFF0284C7)
    else -> Color(0xFF6B7280)
}

fun categoryBadgeBg(category: String): Color = when (category) {
    "餐饮" -> Color(0xFFFEF3C7)
    "交通" -> Color(0xFFE0F2FE)
    "购物" -> Color(0xFFFFE4E6)
    "娱乐" -> Color(0xFFEDE9FE)
    "居住" -> Color(0xFFE0E7FF)
    "医疗" -> Color(0xFFCCFBF1)
    "通讯" -> Color(0xFFCFFAFE)
    "工资" -> Color(0xFFD1FAE5)
    "兼职" -> Color(0xFFD1FAE5)
    "红包" -> Color(0xFFFFE4E6)
    "理财" -> Color(0xFFE0F2FE)
    else -> Color(0xFFF3F4F6)
}

val ChartPalette = listOf(
    Color(0xFFF59E0B),
    Color(0xFF38BDF8),
    Color(0xFFFB7185),
    Color(0xFFA78BFA),
    Color(0xFF818CF8),
    Color(0xFF2DD4BF),
    Color(0xFF22D3EE),
    Color(0xFF34D399),
)
