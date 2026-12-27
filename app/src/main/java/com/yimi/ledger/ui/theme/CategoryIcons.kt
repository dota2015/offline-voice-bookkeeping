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
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.SwapHoriz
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
    "学习教育" -> Icons.Outlined.School
    "人情往来" -> Icons.Outlined.FavoriteBorder
    "美容美发" -> Icons.Outlined.ContentCut
    "母婴亲子" -> Icons.Outlined.ChildCare
    "宠物" -> Icons.Outlined.Pets
    "金融保险" -> Icons.Outlined.Shield
    "经营收入" -> Icons.Outlined.Storefront
    "报销退款" -> Icons.Outlined.ReceiptLong
    "红包礼金" -> Icons.Outlined.CardGiftcard
    "转账" -> Icons.Outlined.SwapHoriz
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
    "学习教育" -> Color(0xFFB48752)
    "人情往来" -> Color(0xFFF06B57)
    "美容美发" -> Color(0xFFCB8F76)
    "母婴亲子" -> Color(0xFFF39A32)
    "宠物" -> Color(0xFF8EAC45)
    "金融保险" -> Color(0xFF7E9B55)
    "经营收入" -> Color(0xFF6E9F8A)
    "报销退款" -> Color(0xFF839E3E)
    "红包礼金" -> Color(0xFFF06B57)
    "转账" -> Color(0xFFA68C78)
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
    "学习教育" -> Color(0xFFF3E2C9)
    "人情往来" -> Color(0xFFFFD8CD)
    "美容美发" -> Color(0xFFF3E2C9)
    "母婴亲子" -> Color(0xFFFFE2C4)
    "宠物" -> Color(0xFFE4EDB9)
    "金融保险" -> Color(0xFFE0EBCB)
    "经营收入" -> Color(0xFFDCECE1)
    "报销退款" -> Color(0xFFE8F0CF)
    "红包礼金" -> Color(0xFFFFD8CD)
    "转账" -> Color(0xFFF3E8DE)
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
