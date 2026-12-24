package com.yimi.ledger.ui.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.data.db.CategoryEntity
import com.yimi.ledger.data.db.RecurringFrequency
import com.yimi.ledger.data.db.RecurringKind
import com.yimi.ledger.data.db.RecurringRuleEntity
import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.YimiCard
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun BudgetScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as LedgerApp
    val scope = rememberCoroutineScope()
    val settings by app.container.settings.settings.collectAsState(initial = com.yimi.ledger.data.AppSettings())
    val month = YearMonth.now().toString()
    val budgets by app.container.books.observeBudgets(settings.currentLedgerId, month).collectAsState(initial = emptyList())
    var total by remember { mutableStateOf(budgets.find { it.category.isNullOrBlank() }?.amount?.toString() ?: "3000") }
    ManageScaffold("预算", onBack) {
        Text("当前账本月度总预算", color = InkSecondary)
        androidx.compose.foundation.text.BasicTextField(value = total, onValueChange = { total = it }, modifier = Modifier.padding(vertical = 8.dp))
        Text("保存总预算", color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
            scope.launch { total.toDoubleOrNull()?.let { app.container.books.setBudget(settings.currentLedgerId, month, it) } }
        })
        Spacer(Modifier.height(16.dp))
        Categories.EXPENSE.forEach { category ->
            var value by remember(category) { mutableStateOf(budgets.find { it.category == category }?.amount?.toString() ?: "") }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text(category, modifier = Modifier.weight(1f), color = Ink)
                androidx.compose.foundation.text.BasicTextField(value = value, onValueChange = { value = it }, modifier = Modifier.weight(1f))
                Text("保存", color = Ink, modifier = Modifier.clickable {
                    scope.launch { value.toDoubleOrNull()?.let { app.container.books.setBudget(settings.currentLedgerId, month, it, category) } }
                })
            }
        }
    }
}

@Composable
fun CategoryScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as LedgerApp
    val cats by app.container.books.observeCategories().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var addOpen by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf(Categories.TYPE_EXPENSE) }
    ManageScaffold("分类", onBack) {
        Text("+ 新增分类", color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
            newName = ""
            newType = Categories.TYPE_EXPENSE
            addOpen = true
        }.padding(vertical = 8.dp))
        cats.filter { it.parentId == null }.forEach { cat ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text("${cat.name} · ${if (cat.type == "income") "收入" else "支出"}", modifier = Modifier.weight(1f), color = Ink)
                Text("↑", modifier = Modifier.clickable { scope.launch { app.container.books.moveCategory(cat.id, -1) } }.padding(horizontal = 8.dp), color = InkSecondary)
                Text("↓", modifier = Modifier.clickable { scope.launch { app.container.books.moveCategory(cat.id, 1) } }.padding(horizontal = 8.dp), color = InkSecondary)
                if (!cat.builtin) Text("删除", color = InkSecondary, modifier = Modifier.clickable { scope.launch { app.container.books.deleteCategory(cat.id) } })
            }
        }
    }
    if (addOpen) {
        AlertDialog(
            onDismissRequest = { addOpen = false },
            title = { Text("新增分类", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("分类名称") },
                        placeholder = { Text("例如：宠物、教育") },
                        singleLine = true,
                    )
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                        Text("支出", color = if (newType == Categories.TYPE_EXPENSE) Ink else InkSecondary, modifier = Modifier.clickable { newType = Categories.TYPE_EXPENSE }.padding(8.dp))
                        Text("收入", color = if (newType == Categories.TYPE_INCOME) Ink else InkSecondary, modifier = Modifier.clickable { newType = Categories.TYPE_INCOME }.padding(8.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newName.isNotBlank(),
                    onClick = {
                        scope.launch {
                            app.container.books.saveCategory(CategoryEntity(name = newName.trim(), type = newType, sortOrder = cats.size))
                            addOpen = false
                        }
                    },
                ) { Text("保存", color = Ink) }
            },
            dismissButton = { TextButton(onClick = { addOpen = false }) { Text("取消", color = InkSecondary) } },
        )
    }
}

@Composable
fun RecurringScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as LedgerApp
    val settings by app.container.settings.settings.collectAsState(initial = com.yimi.ledger.data.AppSettings())
    val rules by app.container.books.observeRecurring(settings.currentLedgerId).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    ManageScaffold("周期与分期", onBack) {
        Text("新增每月房租", color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
            scope.launch {
                app.container.books.saveRule(
                    RecurringRuleEntity(
                        ledgerId = settings.currentLedgerId,
                        kind = RecurringKind.RECURRING,
                        type = Categories.TYPE_EXPENSE,
                        amount = 3500.0,
                        category = "居住",
                        note = "房租",
                        frequency = RecurringFrequency.MONTHLY,
                        dayOfMonth = 1,
                        nextDate = LocalDate.now().withDayOfMonth(1).toString(),
                    ),
                )
            }
        })
        Text("新增 12 期分期", color = Ink, modifier = Modifier.padding(top = 8.dp).clickable {
            scope.launch {
                app.container.books.saveRule(
                    RecurringRuleEntity(
                        ledgerId = settings.currentLedgerId,
                        kind = RecurringKind.INSTALLMENT,
                        type = Categories.TYPE_EXPENSE,
                        amount = 500.0,
                        category = "购物",
                        note = "分期",
                        frequency = RecurringFrequency.MONTHLY,
                        totalAmount = 6000.0,
                        totalPeriods = 12,
                        installmentAmount = 500.0,
                        nextDate = LocalDate.now().toString(),
                    ),
                )
            }
        })
        rules.forEach { rule ->
            YimiCard(modifier = Modifier.padding(top = 10.dp)) {
                Text("${rule.note.ifBlank { rule.category }} · ${rule.amount}", color = Ink, fontWeight = FontWeight.SemiBold)
                Text("${rule.kind} / ${rule.frequency} / 下次 ${rule.nextDate}", color = InkSecondary, fontSize = 12.sp)
                Text("删除", color = InkSecondary, modifier = Modifier.clickable { scope.launch { app.container.books.deleteRule(rule.id) } })
            }
        }
    }
}

@Composable
fun CurrencyScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as LedgerApp
    val rates by app.container.books.observeRates().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    ManageScaffold("汇率", onBack) {
        Text("本地离线汇率，可手动修改。1 外币 = ? 人民币", color = InkSecondary)
        rates.forEach { rate ->
            var value by remember(rate.code, rate.rateToCny) { mutableStateOf(rate.rateToCny.toString()) }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text("${rate.code} ${rate.name}", modifier = Modifier.weight(1f), color = Ink)
                androidx.compose.foundation.text.BasicTextField(value = value, onValueChange = { value = it }, modifier = Modifier.weight(1f))
                Text("保存", color = Ink, modifier = Modifier.clickable {
                    scope.launch { value.toDoubleOrNull()?.let { app.container.books.updateRate(rate.code, it) } }
                })
            }
        }
    }
}

@Composable
fun LedgerManageScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as LedgerApp
    val ledgers by app.container.books.observeLedgers().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    ManageScaffold("账本", onBack) {
        Text("新建旅行账本", color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
            scope.launch {
                val id = app.container.books.addLedger("旅行")
                app.container.settings.setCurrentLedger(id)
            }
        })
        ledgers.forEach { ledger ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(ledger.name, modifier = Modifier.weight(1f).clickable {
                    scope.launch { app.container.settings.setCurrentLedger(ledger.id) }
                }, color = Ink)
                if (ledger.id != 1L) {
                    Text("删除", color = InkSecondary, modifier = Modifier.clickable { scope.launch { app.container.books.deleteLedger(ledger.id) } })
                }
            }
        }
    }
}

@Composable
private fun ManageScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("‹ 返回", color = Ink, modifier = Modifier.clickable(onClick = onBack).padding(bottom = 8.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Ink)
        Spacer(Modifier.height(12.dp))
        content()
        Spacer(Modifier.height(40.dp))
    }
}
