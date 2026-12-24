package com.yimi.ledger.ui.assets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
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
import com.yimi.ledger.ui.theme.ExpenseRed
import com.yimi.ledger.ui.theme.FillMuted
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.IncomeGreen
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

    Column(
        Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("资产", fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Ink)
            ActionChip("转账") { transferOpen = true }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFF56F5B), Color(0xFFE85C49))))
                .padding(18.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Text("净资产", color = Color.White.copy(alpha = .9f), fontSize = 13.sp)
                MoneyText(overview.netWorth, color = Color.White, fontSize = 32.sp, modifier = Modifier.padding(top = 4.dp))
                Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("总资产", color = Color.White.copy(alpha = .82f), fontSize = 12.sp)
                        MoneyText(overview.totalAssets, color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("总负债", color = Color.White.copy(alpha = .82f), fontSize = 12.sp)
                        MoneyText(overview.totalLiabilities, color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            AssetPlant(Modifier.align(androidx.compose.ui.Alignment.BottomEnd).size(62.dp))
        }
        AccountGroup("资金账户", overview.accounts.filter { it.account.kind == AccountKind.FUND }, onCalibrate = { calibrate = it })
        AccountGroup("信用账户", overview.accounts.filter { it.account.kind == AccountKind.CREDIT }, onCalibrate = { calibrate = it })
        AccountGroup("债权债务", overview.accounts.filter { it.account.kind == AccountKind.DEBT }, onCalibrate = { calibrate = it })
        Spacer(Modifier.height(24.dp))
    }

    if (transferOpen) {
        var amount by remember { mutableStateOf("") }
        var from by remember { mutableStateOf(accounts.firstOrNull()?.name.orEmpty()) }
        var to by remember { mutableStateOf(accounts.getOrNull(1)?.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { transferOpen = false },
            title = {
                Column {
                    Text("记一笔转账", fontWeight = FontWeight.Bold)
                    Text("先选转出账户，再选转入账户", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("转账金额") },
                        prefix = { Text("¥") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TransferEndpoint(
                        label = "转出账户",
                        selected = from,
                        accounts = accounts,
                        accent = ExpenseRed,
                        onSelect = { from = it },
                    )
                    Text("↓", color = InkSecondary, fontSize = 20.sp, modifier = Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally))
                    TransferEndpoint(
                        label = "转入账户",
                        selected = to,
                        accounts = accounts,
                        accent = IncomeGreen,
                        onSelect = { to = it },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val value = amount.toDoubleOrNull() ?: return@launch
                        val fromId = accounts.find { it.name == from }?.id
                        val toId = accounts.find { it.name == to }?.id
                        if (fromId == null || toId == null || fromId == toId) return@launch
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
        var value by remember(account.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { calibrate = null },
            title = { Text("余额校准", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("校准后的余额") },
                    prefix = { Text("¥") },
                    supportingText = { Text("请输入该账户当前真实余额") },
                    singleLine = true,
                )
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


}

@Composable
private fun AssetPlant(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val leaf = Color(0xFF839E3E)
        drawLine(leaf, Offset(size.width * .5f, size.height), Offset(size.width * .5f, size.height * .28f), 3.dp.toPx())
        drawOval(leaf, Offset(size.width * .42f, size.height * .08f), androidx.compose.ui.geometry.Size(size.width * .36f, size.height * .22f))
        drawOval(leaf, Offset(size.width * .58f, size.height * .24f), androidx.compose.ui.geometry.Size(size.width * .34f, size.height * .2f))
        drawOval(leaf, Offset(size.width * .2f, size.height * .3f), androidx.compose.ui.geometry.Size(size.width * .34f, size.height * .2f))
        drawRoundRect(
            Color(0xFFFFC079),
            Offset(size.width * .28f, size.height * .68f),
            androidx.compose.ui.geometry.Size(size.width * .44f, size.height * .23f),
            androidx.compose.ui.geometry.CornerRadius(10.dp.toPx(), 10.dp.toPx()),
        )
    }
}


@Composable
private fun AccountPicker(
    label: String,
    selected: String,
    accounts: List<AccountEntity>,
    onSelect: (String) -> Unit,
) {
    Column {
        Text(label, color = InkSecondary, fontSize = 12.sp)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            accounts.filter { !it.archived }.forEach { account ->
                Text(
                    account.name,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (account.name == selected) Ink else Color(0xFFF3F4F6))
                        .clickable { onSelect(account.name) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    color = if (account.name == selected) Color.White else Ink,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun TransferEndpoint(
    label: String,
    selected: String,
    accounts: List<AccountEntity>,
    accent: Color,
    onSelect: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(FillMuted)
            .padding(10.dp),
    ) {
        Text(label, color = accent, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        Text(selected.ifBlank { "请选择账户" }, color = Ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
        AccountPicker("", selected, accounts, onSelect)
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
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(ExpenseRed).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        color = Color.White,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
    )
}
