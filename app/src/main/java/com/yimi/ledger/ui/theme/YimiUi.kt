package com.yimi.ledger.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DecimalFormat
import java.util.Locale

private val MoneyFormat = DecimalFormat("#,##0.00")

fun moneyYuan(value: Double): String = "¥" + MoneyFormat.format(value)

fun moneyPlain(value: Double): String = MoneyFormat.format(value)

@Composable
fun YimiCard(
    modifier: Modifier = Modifier,
    radius: Dp = 20.dp,
    content: @Composable () -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(SurfaceWhite)
            .border(1.dp, Hairline, RoundedCornerShape(radius))
            .padding(16.dp),
    ) {
        content()
    }
}

@Composable
fun YimiSubPageHeader(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = if (subtitle.isNullOrBlank()) 16.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).border(1.dp, Hairline, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "返回", tint = Ink)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (!subtitle.isNullOrBlank()) Text(subtitle, color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
        trailing?.invoke()
    }
}

@Composable
fun YimiSubPageScaffold(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().background(Bg).verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        YimiSubPageHeader(title, onBack, subtitle, trailing)
        content()
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
fun YimiSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(text, color = InkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = modifier.padding(top = 16.dp, bottom = 7.dp))
}

@Composable
fun YimiButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true,
) {
    Text(
        label,
        modifier = modifier.clip(RoundedCornerShape(12.dp))
            .background(if (filled) Ink else FillMuted)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        color = if (filled) Color.White else Ink,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
    )
}

@Composable
fun YimiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    prefix: String? = null,
    password: Boolean = false,
) {
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(FillMuted).border(1.dp, Hairline, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!prefix.isNullOrBlank()) {
            Text(prefix, color = Ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 6.dp))
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            textStyle = TextStyle(color = Ink, fontSize = 15.sp, fontFamily = CjkSans),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (value.isBlank() && placeholder.isNotBlank()) Text(placeholder, color = InkTertiary, fontSize = 14.sp)
                inner()
            },
        )
    }
}

@Composable
fun YimiBanner(message: String, modifier: Modifier = Modifier) {
    if (message.isNotBlank()) {
        Text(message, color = InkSecondary, fontSize = 13.sp, modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ReadyGreenBg).padding(12.dp))
    }
}

@Composable
fun CategoryBadge(category: String, size: Dp = 38.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(categoryBadgeBg(category)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = category,
            tint = categoryAccent(category),
            modifier = Modifier.size(size * 0.48f),
        )
    }
}

@Composable
fun MoneyText(
    value: Double,
    modifier: Modifier = Modifier,
    color: Color = Ink,
    fontSize: androidx.compose.ui.unit.TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    prefix: String = "¥",
) {
    Text(
        text = prefix + moneyPlain(value),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        style = TabularFigures,
    )
}

@Composable
fun MonthPill(
    label: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(SurfaceWhite)
            .border(1.dp, Hairline, RoundedCornerShape(999.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            "‹",
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onPrev)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            color = Ink,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(label, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(
            "›",
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onNext)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            color = Ink,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun SegmentedToggle(
    left: String,
    right: String,
    leftSelected: Boolean,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(QuoteFill)
            .padding(3.dp),
    ) {
        SegmentChip(left, leftSelected, onLeft)
        SegmentChip(right, !leftSelected, onRight)
    }
}

@Composable
private fun SegmentChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) Ink else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        color = if (selected) Color.White else InkSecondary,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
    )
}

@Composable
fun YimiSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = Ink,
            checkedBorderColor = Ink,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = Color(0xFFE5E7EB),
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
fun StatusPill(text: String, ready: Boolean) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (ready) ReadyGreenBg else QuoteFill)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        color = if (ready) ReadyGreen else InkSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Suppress("UNUSED")
private val unusedLocale = Locale.CHINA
