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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.data.db.CategoryEntity
import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.ui.theme.CjkSans
import com.yimi.ledger.ui.theme.ExpenseRed
import com.yimi.ledger.ui.theme.FillMuted
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.InkTertiary
import com.yimi.ledger.ui.theme.QuoteFill
import com.yimi.ledger.ui.theme.ReadyGreen
import com.yimi.ledger.ui.theme.ReadyGreenBg
import com.yimi.ledger.ui.theme.IncomeGreen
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
    accounts: List<com.yimi.ledger.data.db.AccountEntity> = emptyList(),
    onPickAttachment: ((Int) -> Unit)? = null,
    parseError: String? = null,
    categoryRows: List<CategoryEntity> = emptyList(),
    usageObjects: List<String> = emptyList(),
    onDelete: (() -> Unit)? = null,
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
        if (!parseError.isNullOrBlank()) {
            Text(
                parseError,
                modifier = Modifier.padding(bottom = 12.dp),
                color = Color(0xFFDC2626),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        drafts.forEachIndexed { index, item ->
            DraftEditor(
                item = item,
                accounts = accounts,
                categoryRows = categoryRows,
                usageObjects = usageObjects,
                onPickAttachment = onPickAttachment?.let { picker -> { picker(index) } },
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
                if (onDelete != null) {
                    Text(
                        "删除",
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onDelete)
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        color = ExpenseRed,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.width(8.dp))
                } else {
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
                                        subcategory = "自己",
                                        detailCategory = "待归类",
                                    ),
                                )
                            }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        color = Ink,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }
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
                    if (onDelete != null) "保存" else "保存 (${drafts.size}笔)",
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
    accounts: List<com.yimi.ledger.data.db.AccountEntity>,
    categoryRows: List<CategoryEntity>,
    usageObjects: List<String>,
    onPickAttachment: (() -> Unit)?,
    onChange: (ParsedTransaction) -> Unit,
) {
    val context = LocalContext.current
    var amountText by remember { mutableStateOf(if (item.amount == 0.0) "" else formatAmount(item.amount)) }
    LaunchedEffect(item.amount) {
        val currentNumeric = amountText.toDoubleOrNull() ?: 0.0
        if (kotlin.math.abs(currentNumeric - item.amount) > 0.0001) {
            amountText = if (item.amount == 0.0) "" else formatAmount(item.amount)
        }
    }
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
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TypeChip("支出", item.type == Categories.TYPE_EXPENSE) {
                    onChange(item.copy(type = Categories.TYPE_EXPENSE, category = Categories.normalize(Categories.TYPE_EXPENSE, item.category), detailCategory = null))
                }
                TypeChip("收入", item.type == Categories.TYPE_INCOME) {
                    onChange(item.copy(type = Categories.TYPE_INCOME, category = Categories.normalize(Categories.TYPE_INCOME, item.category), detailCategory = null))
                }
                TypeChip("转账", item.type == Categories.TYPE_TRANSFER) {
                    onChange(item.copy(type = Categories.TYPE_TRANSFER, category = "转账"))
                }
            }
            Text(
                item.date,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SurfaceWhite)
                    .border(1.dp, Hairline, RoundedCornerShape(999.dp))
                    .clickable {
                        val initial = runCatching { java.time.LocalDate.parse(item.date) }.getOrElse { java.time.LocalDate.now() }
                        android.app.DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                onChange(item.copy(date = java.time.LocalDate.of(y, m + 1, d).toString()))
                            },
                            initial.year,
                            initial.monthValue - 1,
                            initial.dayOfMonth,
                        ).show()
                    }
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
                value = amountText,
                onValueChange = { raw ->
                    val filtered = sanitizeDecimalInput(raw)
                    amountText = filtered
                    onChange(item.copy(amount = filtered.toDoubleOrNull() ?: 0.0))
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
                    if (amountText.isEmpty()) {
                        Text("0.00", color = InkTertiary, fontSize = 28.sp, fontWeight = FontWeight.Bold, style = TabularFigures)
                    }
                    inner()
                },
            )
        }
        if (item.type != Categories.TYPE_TRANSFER) {
            val roots = categoryRows.filter { it.parentId == null && it.type == item.type }.sortedBy { it.sortOrder }.map { it.name }
            CategoryGrid(
                categories = roots.ifEmpty { Categories.of(item.type) },
                selected = item.category,
                type = item.type,
                onSelect = { onChange(item.copy(category = it, detailCategory = null)) },
            )
            val selectedRoot = categoryRows.firstOrNull { it.parentId == null && it.name == item.category }
            val detailCategories = categoryRows
                .filter { selectedRoot != null && it.parentId == selectedRoot.id }
                .sortedBy { it.sortOrder }
                .map { it.name }
                .ifEmpty { Categories.subcategoriesFor(item.category) }
            val visibleDetailCategories = detailCategories.ifEmpty { listOf("待归类") }
            Text("二级分类", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            DetailCategoryGrid(
                categories = visibleDetailCategories,
                selected = item.detailCategory,
                onSelect = { onChange(item.copy(detailCategory = it)) },
            )
            Text("使用对象", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            val visibleUsageObjects = (listOf("自己") + usageObjects).distinct()
            UsageObjectGrid(
                categories = visibleUsageObjects,
                selected = item.subcategory ?: "自己",
                onSelect = { onChange(item.copy(subcategory = it)) },
            )
            Text("对象自定义", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
            BasicTextField(
                value = item.subcategory.orEmpty(),
                onValueChange = { onChange(item.copy(subcategory = it.ifBlank { null })) },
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
                    if (item.subcategory.isNullOrBlank()) Text("使用对象（可选，例如：妹妹）", color = InkTertiary, fontSize = 14.sp)
                    inner()
                },
            )
        }
        if (item.type == Categories.TYPE_TRANSFER) {
            val transferRoot = categoryRows.firstOrNull { it.parentId == null && it.name == "转账" }
            val transferDetails = categoryRows
                .filter { transferRoot != null && it.parentId == transferRoot.id }
                .sortedBy { it.sortOrder }
                .map { it.name }
                .ifEmpty { Categories.subcategoriesFor("转账") }
            Text("转账类型", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            DetailCategoryGrid(transferDetails.ifEmpty { listOf("待归类") }, item.detailCategory) { onChange(item.copy(detailCategory = it)) }
        }
        if (accounts.isNotEmpty()) {
            Text(if (item.type == Categories.TYPE_TRANSFER) "转出账户" else "账户", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            AccountPills(accounts, item.account) { onChange(item.copy(account = it)) }
            if (item.type == Categories.TYPE_TRANSFER) {
                Text("转入账户", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                AccountPills(accounts, item.targetAccount) { onChange(item.copy(targetAccount = it)) }
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TypeChip(if (item.currency == "CNY") "CNY" else item.currency, true) {
                val next = when (item.currency) {
                    "CNY" -> "USD"
                    "USD" -> "HKD"
                    "HKD" -> "JPY"
                    "JPY" -> "EUR"
                    else -> "CNY"
                }
                onChange(item.copy(currency = next))
            }
            TypeChip(
                when (item.reimburseStatus) {
                    "pending" -> "待报销"
                    "done" -> "已报销"
                    else -> "报销"
                },
                item.reimburseStatus != null,
            ) {
                onChange(item.copy(reimburseStatus = if (item.reimburseStatus == null) "pending" else if (item.reimburseStatus == "pending") "done" else null))
            }
            TypeChip(if (item.attachmentPath.isNullOrBlank()) "小票" else "已附小票", !item.attachmentPath.isNullOrBlank()) {
                onPickAttachment?.invoke()
            }
        }
        Text("备注", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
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
    type: String,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.distinctBy { Categories.displayName(it, type) }.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { cat ->
                    val active = cat == selected
                    Text(
                        Categories.displayName(cat, type),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) if (type == Categories.TYPE_INCOME) IncomeGreen else ExpenseRed else SurfaceWhite)
                            .border(1.dp, if (active) Color.Transparent else Hairline, RoundedCornerShape(10.dp))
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

@Composable
private fun DetailCategoryGrid(
    categories: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    var expanded by remember(categories, selected) { mutableStateOf(selected != null && categories.indexOf(selected) >= 8) }
    val shown = if (categories.size > 8 && !expanded) categories.take(8) else categories
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        shown.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { category ->
                    val active = category == selected
                    Text(
                        category,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) QuoteFill else SurfaceWhite)
                            .border(1.dp, if (active) Ink else Hairline, RoundedCornerShape(9.dp))
                            .clickable { onSelect(category) }
                            .padding(vertical = 7.dp),
                        color = if (active) Ink else InkSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (categories.size > 8) {
            Text(
                if (expanded) "收起" else "展开全部 (${categories.size})",
                color = InkSecondary,
                fontSize = 12.sp,
                modifier = Modifier.clickable { expanded = !expanded }.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun UsageObjectGrid(
    categories: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        categories.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { category ->
                    val active = category == selected
                    Text(
                        category,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(999.dp))
                            .background(if (active) ReadyGreenBg else SurfaceWhite)
                            .border(1.dp, if (active) ReadyGreen else Hairline, RoundedCornerShape(999.dp))
                            .clickable { onSelect(category) }.padding(vertical = 7.dp),
                        color = if (active) ReadyGreen else InkSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TypeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) Ink else SurfaceWhite)
            .border(1.dp, if (selected) Ink else Hairline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        color = if (selected) Color.White else Ink,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun AccountPills(
    accounts: List<com.yimi.ledger.data.db.AccountEntity>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        accounts.filter { !it.archived }.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { account ->
                    TypeChip(account.name, account.name == selected) { onSelect(account.name) }
                }
            }
        }
    }
}

private fun formatAmount(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.2f".format(value).trimEnd('0').trimEnd('.')

internal fun sanitizeDecimalInput(raw: String): String {
    val out = StringBuilder()
    var hasDot = false
    var decimalDigits = 0
    for (ch in raw) {
        when {
            ch in '0'..'9' -> {
                if (!hasDot || decimalDigits < 2) {
                    out.append(ch)
                    if (hasDot) decimalDigits += 1
                }
            }
            ch == '.' && !hasDot -> {
                if (out.isEmpty()) out.append('0')
                out.append('.')
                hasDot = true
            }
        }
    }
    return out.toString()
}
