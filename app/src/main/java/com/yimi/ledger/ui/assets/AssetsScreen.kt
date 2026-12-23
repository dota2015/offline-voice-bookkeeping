package com.yimi.ledger.ui.assets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.data.calc.BalanceCalculator
import com.yimi.ledger.data.db.AccountEntity
import com.yimi.ledger.data.db.AccountKind
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.MoneyText
import com.yimi.ledger.ui.theme.SurfaceWhite
import com.yimi.ledger.ui.theme.YimiCard
import com.yimi.ledger.ui.theme.moneyYuan
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun AssetsScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as LedgerApp
    val accounts by app.container.books.observeAccounts().collectAsState(initial = emptyList())
    val txns by app.container.repository.observeAll().collectAsState(initial = emptyList())
    val overview = BalanceCalculator.overview(accounts, txns)
    val scope = rememberCoroutineScope()
    var transferOpen by remember { mutableStateOf(false) }
    var calibrate by remember { mutableStateOf<AccountEntity?>(null) }
    var edit by remember { mutableStateOf<AccountEntity?>(null) }

    Column(
        Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        Text("资产", fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Ink)
        YimiCard(modifier = Modifier.padding(top = 12.dp), radius = 20.dp) {
            Text("净资产", color = InkSecondary, fontSize = 13.sp)
            MoneyText(overview.netWorth, fontSize = 32.sp, modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("总资产", color = InkSecondary, fontSize = 12.sp)
                    MoneyText(overview.totalAssets, fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("总负债", color = InkSecondary, fontSize = 12.sp)
                    MoneyText(overview.totalLiabilities, fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionChip("记一笔转账") { transferOpen = true }
            ActionChip("新增账户") {
                edit = AccountEntity(name = "新账户", kind = AccountKind.FUND)
            }
        }
        AccountGroup("资金账户", overview.accounts.filter { it.account.kind == AccountKind.FUND }, onCalibrate = { calibrate = it })
        AccountGroup("信用账户", overview.accounts.filter { it.account.kind == AccountKind.CREDIT }, onCalibrate = { calibrate = it })
        AccountGroup("债权债务", overview.accounts.filter { it.account.kind == AccountKind.DEBT }, onCalibrate = { calibrate = it })
        Spacer(Modifier.height(24.dp))
    }

    if (transferOpen) {
        var amount by remember { mutableStateOf("500") }
        var from by remember { mutableStateOf(accounts.firstOrNull()?.name ?: "储蓄卡") }
        var to by remember { mutableStateOf(accounts.getOrNull(1)?.name ?: "微信") }
        AlertDialog(
            onDismissRequest = { transferOpen = false },
            title = { Text("转账", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("从 $from 到 $to", color = InkSecondary)
                    androidx.compose.foundation.text.BasicTextField(value = amount, onValueChange = { amount = it })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                        accounts.take(4).forEach { account ->
                            Text(account.name, modifier = Modifier.clickable { from = account.name }.padding(4.dp), color = Ink)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        accounts.take(4).forEach { account ->
                            Text(account.name, modifier = Modifier.clickable { to = account.name }.padding(4.dp), color = InkSecondary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val value = amount.toDoubleOrNull() ?: return@launch
                        val fromId = accounts.find { it.name == from }?.id
                        val toId = accounts.find { it.name == to }?.id
                        val ledgerId = app.container.settings.settings.first().currentLedgerId
                        app.container.repository.insert(
                            TransactionEntity(
                                amount = value,
                                type = Categories.TYPE_TRANSFER,
                                category = "转账",
                                date = LocalDate.now().toString(),
                                note = "$from → $to",
                                rawText = null,
                                ledgerId = ledgerId,
                                accountId = fromId,
                                targetAccountId = toId,
                            ),
                        )
                        transferOpen = false
                    }
                }) { Text("保存", color = Ink, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { transferOpen = false }) { Text("取消", color = InkSecondary) } },
            containerColor = SurfaceWhite,
        )
    }

    calibrate?.let { account ->
        var value by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { calibrate = null },
            title = { Text("余额校准", fontWeight = FontWeight.Bold) },
            text = {
                androidx.compose.foundation.text.BasicTextField(value = value, onValueChange = { value = it })
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        value.toDoubleOrNull()?.let { app.container.books.calibrate(account.id, it) }
                        calibrate = null
                    }
                }) { Text("保存", color = Ink) }
            },
            dismissButton = { TextButton(onClick = { calibrate = null }) { Text("取消", color = InkSecondary) } },
            containerColor = SurfaceWhite,
        )
    }

    edit?.let { account ->
        var name by remember { mutableStateOf(account.name) }
        var initial by remember { mutableStateOf(account.initialBalance.toString()) }
        AlertDialog(
            onDismissRequest = { edit = null },
            title = { Text(if (account.id == 0L) "新增账户" else "编辑账户", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    androidx.compose.foundation.text.BasicTextField(value = name, onValueChange = { name = it })
                    androidx.compose.foundation.text.BasicTextField(value = initial, onValueChange = { initial = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        app.container.books.saveAccount(
                            account.copy(name = name, initialBalance = initial.toDoubleOrNull() ?: 0.0),
                        )
                        edit = null
                    }
                }) { Text("保存", color = Ink) }
            },
            dismissButton = {
                Row {
                    if (account.id != 0L) {
                        TextButton(onClick = {
                            scope.launch { app.container.books.archiveAccount(account.id); edit = null }
                        }) { Text("归档", color = InkSecondary) }
                    }
                    TextButton(onClick = { edit = null }) { Text("取消", color = InkSecondary) }
                }
            },
            containerColor = SurfaceWhite,
        )
    }
}

@Composable
private fun AccountGroup(
    title: String,
    rows: List<com.yimi.ledger.data.calc.AccountBalance>,
    onCalibrate: (AccountEntity) -> Unit,
) {
    Text(title, color = InkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SurfaceWhite).border(1.dp, Hairline, RoundedCornerShape(16.dp)),
    ) {
        rows.forEach { item ->
            Row(
                Modifier.fillMaxWidth().clickable { onCalibrate(item.account) }.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(item.account.name, color = Ink, fontWeight = FontWeight.SemiBold)
                    val extra = buildString {
                        item.account.creditLimit?.let { append("额度 ${moneyYuan(it)}") }
                        item.account.billDay?.let { append("  账单日 $it") }
                        item.account.repayDay?.let { append("  还款日 $it") }
                    }
                    if (extra.isNotBlank()) Text(extra, color = InkSecondary, fontSize = 12.sp)
                }
                Text(moneyYuan(item.balance), color = Ink, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ActionChip(label: String, onClick: () -> Unit) {
    Text(
        label,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Ink).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        color = Color.White,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
    )
}
