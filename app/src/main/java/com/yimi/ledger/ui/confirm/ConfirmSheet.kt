package com.yimi.ledger.ui.confirm

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.ui.theme.CreamCard
import com.yimi.ledger.ui.theme.InkSoft

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConfirmSheet(
    rawText: String,
    drafts: List<ParsedTransaction>,
    onChange: (List<ParsedTransaction>) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CreamCard, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("确认记账", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (rawText.isNotBlank()) {
            Text("识别原文：$rawText", color = InkSoft, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
        }
        drafts.forEachIndexed { index, item ->
            DraftEditor(
                item = item,
                onChange = { updated ->
                    onChange(drafts.toMutableList().also { it[index] = updated })
                },
            )
            Spacer(Modifier.height(12.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
            Button(onClick = onSave, modifier = Modifier.weight(1f)) { Text("保存") }
        }
        TextButton(
            onClick = {
                onChange(
                    drafts + ParsedTransaction(
                        amount = 0.0,
                        type = Categories.TYPE_EXPENSE,
                        category = "其他",
                        date = drafts.lastOrNull()?.date ?: java.time.LocalDate.now().toString(),
                        note = "",
                    ),
                )
            },
        ) { Text("再加一笔") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftEditor(
    item: ParsedTransaction,
    onChange: (ParsedTransaction) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(16.dp))
            .padding(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = item.type == Categories.TYPE_EXPENSE,
                onClick = {
                    onChange(item.copy(type = Categories.TYPE_EXPENSE, category = Categories.normalize(Categories.TYPE_EXPENSE, item.category)))
                },
                label = { Text("支出") },
            )
            FilterChip(
                selected = item.type == Categories.TYPE_INCOME,
                onClick = {
                    onChange(item.copy(type = Categories.TYPE_INCOME, category = Categories.normalize(Categories.TYPE_INCOME, item.category)))
                },
                label = { Text("收入") },
            )
        }
        OutlinedTextField(
            value = if (item.amount == 0.0) "" else item.amount.toString(),
            onValueChange = { text ->
                onChange(item.copy(amount = text.toDoubleOrNull() ?: 0.0))
            },
            label = { Text("金额") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            Categories.of(item.type).forEach { cat ->
                FilterChip(
                    selected = item.category == cat,
                    onClick = { onChange(item.copy(category = cat)) },
                    label = { Text(cat) },
                )
            }
        }
        OutlinedTextField(
            value = item.date,
            onValueChange = { onChange(item.copy(date = it)) },
            label = { Text("日期 YYYY-MM-DD") },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            TextButton(onClick = { onChange(item.copy(date = java.time.LocalDate.now().toString())) }) { Text("今天") }
            TextButton(onClick = { onChange(item.copy(date = java.time.LocalDate.now().minusDays(1).toString())) }) { Text("昨天") }
            TextButton(onClick = { onChange(item.copy(date = java.time.LocalDate.now().minusDays(2).toString())) }) { Text("前天") }
        }
        OutlinedTextField(
            value = item.note,
            onValueChange = { onChange(item.copy(note = it)) },
            label = { Text("备注") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
