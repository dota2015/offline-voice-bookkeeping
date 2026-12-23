package com.yimi.ledger.ui.confirm

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.ui.theme.CjkSans
import com.yimi.ledger.ui.theme.FillMuted
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.InkTertiary
import com.yimi.ledger.ui.theme.QuoteFill
import com.yimi.ledger.ui.theme.SegmentedToggle
import com.yimi.ledger.ui.theme.SurfaceWhite
import com.yimi.ledger.ui.theme.TabularFigures

@Composable
fun ConfirmSheet(
    rawText: String,
    drafts: List<ParsedTransaction>,
    onChange: (List<ParsedTransaction>) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    compactActions: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceWhite)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("确认记账", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Ink)
        if (rawText.isNotBlank()) {
            Text(
                "“$rawText”",
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 12.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(QuoteFill)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                color = InkSecondary,
                fontSize = 13.sp,
            )
        }
        drafts.forEachIndexed { index, item ->
            DraftEditor(
                item = item,
                onChange = { updated ->
                    onChange(drafts.toMutableList().also { it[index] = updated })
                },
            )
            Spacer(Modifier.height(10.dp))
        }
        if (!compactActions) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "+ 再加一笔",
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            onChange(
                                drafts + ParsedTransaction(
                                    amount = 0.0,
                                    type = Categories.TYPE_EXPENSE,
                                    category = "其他",
                                    date = drafts.lastOrNull()?.date ?: java.time.LocalDate.now().toString(),
                                    note = "",
                                ),
                            )
                        }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    color = Ink,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "取消",
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    color = InkSecondary,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "保存 (${drafts.size}笔)",
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink)
                        .clickable(onClick = onSave)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DraftEditor(
    item: ParsedTransaction,
    onChange: (ParsedTransaction) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(FillMuted)
            .padding(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SegmentedToggle(
                left = "支出",
                right = "收入",
                leftSelected = item.type == Categories.TYPE_EXPENSE,
                onLeft = {
                    onChange(item.copy(type = Categories.TYPE_EXPENSE, category = Categories.normalize(Categories.TYPE_EXPENSE, item.category)))
                },
                onRight = {
                    onChange(item.copy(type = Categories.TYPE_INCOME, category = Categories.normalize(Categories.TYPE_INCOME, item.category)))
                },
            )
            Text(
                item.date,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SurfaceWhite)
                    .border(1.dp, Hairline, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                color = InkSecondary,
                fontSize = 12.sp,
                style = TabularFigures,
            )
        }
        Row(
            Modifier.padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("¥", color = Ink, fontWeight = FontWeight.Bold, fontSize = 28.sp, style = TabularFigures)
            Spacer(Modifier.width(6.dp))
            BasicTextField(
                value = if (item.amount == 0.0) "" else formatAmount(item.amount),
                onValueChange = { text ->
                    onChange(item.copy(amount = text.toDoubleOrNull() ?: 0.0))
                },
                singleLine = true,
                cursorBrush = SolidColor(Ink),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = TextStyle(
                    color = Ink,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CjkSans,
                    fontFeatureSettings = "tnum",
                ),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (item.amount == 0.0) {
                        Text("0.00", color = InkTertiary, fontSize = 28.sp, fontWeight = FontWeight.Bold, style = TabularFigures)
                    }
                    inner()
                },
            )
        }
        CategoryGrid(
            categories = Categories.of(item.type),
            selected = item.category,
            onSelect = { onChange(item.copy(category = it)) },
        )
        BasicTextField(
            value = item.note,
            onValueChange = { onChange(item.copy(note = it)) },
            singleLine = true,
            cursorBrush = SolidColor(Ink),
            textStyle = TextStyle(color = Ink, fontSize = 14.sp, fontFamily = CjkSans),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceWhite)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            decorationBox = { inner ->
                if (item.note.isBlank()) Text("备注", color = InkTertiary, fontSize = 14.sp)
                inner()
            },
        )
    }
}

@Composable
private fun CategoryGrid(
    categories: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { cat ->
                    val active = cat == selected
                    Text(
                        cat,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) Ink else SurfaceWhite)
                            .border(1.dp, if (active) Ink else Hairline, RoundedCornerShape(10.dp))
                            .clickable { onSelect(cat) }
                            .padding(vertical = 8.dp),
                        color = if (active) Color.White else Ink,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private fun formatAmount(value: Double): String =
    if (value % 1.0 == 0.0) String.format("%.2f", value) else value.toString()
