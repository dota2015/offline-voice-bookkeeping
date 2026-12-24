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
    "餐饮" -> Color(0xFFF39A32)
    "交通" -> Color(0xFF8EAC45)
    "购物" -> Color(0xFFF06B57)
    "娱乐" -> Color(0xFFB48752)
    "居住" -> Color(0xFFD88942)
    "医疗" -> Color(0xFF7E9B55)
    "通讯" -> Color(0xFF6E9F8A)
    "工资" -> Color(0xFF839E3E)
    "兼职" -> Color(0xFF839E3E)
    "红包" -> Color(0xFFF06B57)
    "理财" -> Color(0xFF7E9B55)
    else -> Color(0xFFA68C78)
}

fun categoryBadgeBg(category: String): Color = when (category) {
    "餐饮" -> Color(0xFFFFE8A8)
    "交通" -> Color(0xFFE4EDB9)
    "购物" -> Color(0xFFFFD8CD)
    "娱乐" -> Color(0xFFF3E2C9)
    "居住" -> Color(0xFFFFE2C4)
    "医疗" -> Color(0xFFE0EBCB)
    "通讯" -> Color(0xFFDCECE1)
    "工资" -> Color(0xFFE8F0CF)
    "兼职" -> Color(0xFFE8F0CF)
    "红包" -> Color(0xFFFFD8CD)
    "理财" -> Color(0xFFE0EBCB)
    else -> Color(0xFFF3E8DE)
}

val ChartPalette = listOf(
    Color(0xFFF06B57),
    Color(0xFFF39A32),
    Color(0xFF839E3E),
    Color(0xFFB48752),
    Color(0xFFD88942),
    Color(0xFF6E9F8A),
    Color(0xFF8EAC45),
    Color(0xFFCB8F76),
)
