package com.yimi.ledger.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.ui.confirm.ConfirmSheet
import com.yimi.ledger.ui.theme.CreamCard
import com.yimi.ledger.ui.theme.ExpenseRed
import com.yimi.ledger.ui.theme.IncomeGreen
import com.yimi.ledger.ui.theme.InkSoft
import com.yimi.ledger.ui.theme.Terracotta
import com.yimi.ledger.ui.theme.categoryIcon
import com.yimi.ledger.ui.voice.VoicePhase
import com.yimi.ledger.ui.voice.VoiceSessionViewModel
import com.yimi.ledger.ui.voice.Waveform
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    homeViewModel: HomeViewModel,
    voiceViewModel: VoiceSessionViewModel,
    onRequestMic: () -> Unit,
) {
    val home by homeViewModel.state.collectAsState()
    val voice by voiceViewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<TransactionEntity?>(null) }
    var typed by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            Text("一米记账", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            MonthHeader(
                monthLabel = "${home.month.year}年${home.month.monthValue}月",
                income = home.income,
                expense = home.expense,
                onPrev = { homeViewModel.shiftMonth(-1) },
                onNext = { homeViewModel.shiftMonth(1) },
            )
            OutlinedTextField(
                value = home.query,
                onValueChange = homeViewModel::setQuery,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                placeholder = { Text("搜索备注、分类或原文") },
                singleLine = true,
            )
            voice.asrHint?.let {
                Text(
                    it,
                    color = InkSoft,
                    fontSize = 12.sp,
                    maxLines = 2,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            LazyColumn(
                modifier = Modifier.weight(1f).padding(bottom = 196.dp),
                contentPadding = PaddingValues(bottom = 12.dp, top = 8.dp),
            ) {
                home.groups.forEach { group ->
                    stickyHeader {
                        Row(
                            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(group.date, fontWeight = FontWeight.Medium)
                            Text(
                                "支 ${money(group.expense)}  收 ${money(group.income)}",
                                color = InkSoft,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    items(group.items, key = { it.id }) { item ->
                        TransactionRow(
                            item = item,
                            onClick = { editing = item },
                            onDelete = { homeViewModel.delete(item) },
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(bottom = 12.dp, top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (voice.phase != VoicePhase.IDLE && voice.phase != VoicePhase.CONFIRM) {
                Text(
                    voice.statusText,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(CreamCard)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    color = Terracotta,
                )
                Waveform(amplitude = voice.amplitude, active = voice.phase == VoicePhase.LISTENING)
            }
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Terracotta)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onRequestMic()
                                voiceViewModel.onPressStart(context)
                                tryAwaitRelease()
                                voiceViewModel.onPressEnd()
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Mic, contentDescription = "按住说话", tint = androidx.compose.ui.graphics.Color.White)
                    Text("按住说话", color = androidx.compose.ui.graphics.Color.White, fontSize = 11.sp)
                }
            }
            Row(
                Modifier.padding(top = 8.dp).fillMaxWidth(0.92f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("也可输入：打车25") },
                    singleLine = true,
                )
                TextButton(onClick = {
                    if (typed.isNotBlank()) {
                        voiceViewModel.parseText(typed.trim())
                        typed = ""
                    }
                }) { Text("解析") }
            }
            voice.error?.let { Text(it, color = ExpenseRed, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)) }
        }
    }

    if (voice.phase == VoicePhase.CONFIRM) {
        ModalBottomSheet(
            onDismissRequest = { voiceViewModel.dismissConfirm() },
            sheetState = sheetState,
        ) {
            ConfirmSheet(
                rawText = voice.rawText,
                drafts = voice.drafts,
                onChange = voiceViewModel::updateDrafts,
                onSave = { scope.launch { voiceViewModel.saveDrafts() } },
                onDismiss = { voiceViewModel.dismissConfirm() },
            )
        }
    }

    editing?.let { entity ->
        AlertDialog(
            onDismissRequest = { editing = null },
            confirmButton = {
                TextButton(onClick = {
                    homeViewModel.update(entity)
                    editing = null
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("取消") } },
            title = { Text("编辑账单") },
            text = {
                ConfirmSheet(
                    rawText = entity.rawText.orEmpty(),
                    drafts = listOf(
                        ParsedTransaction(entity.amount, entity.type, entity.category, entity.date, entity.note),
                    ),
                    onChange = { list ->
                        val first = list.first()
                        editing = entity.copy(
                            amount = first.amount,
                            type = first.type,
                            category = first.category,
                            date = first.date,
                            note = first.note,
                        )
                    },
                    onSave = {
                        editing?.let(homeViewModel::update)
                        editing = null
                    },
                    onDismiss = { editing = null },
                )
            },
        )
    }
}

@Composable
private fun MonthHeader(
    monthLabel: String,
    income: Double,
    expense: Double,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CreamCard)
            .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onPrev) { Text("上一月") }
            Text(monthLabel, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onNext) { Text("下一月") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat("支出", expense, ExpenseRed)
            Stat("收入", income, IncomeGreen)
            Stat("结余", income - expense, Terracotta)
        }
    }
}

@Composable
private fun Stat(label: String, value: Double, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(label, color = InkSoft, fontSize = 12.sp)
        Text(money(value), color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

@Composable
private fun TransactionRow(
    item: TransactionEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(CreamCard)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(categoryIcon(item.category), contentDescription = item.category, tint = Terracotta)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(item.note.ifBlank { item.category }, fontWeight = FontWeight.Medium)
            Text(item.category, color = InkSoft, fontSize = 12.sp)
        }
        Text(
            (if (item.type == "income") "+" else "-") + money(item.amount),
            color = if (item.type == "income") IncomeGreen else ExpenseRed,
            fontWeight = FontWeight.SemiBold,
        )
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, contentDescription = "删除", tint = InkSoft)
        }
    }
}

private fun money(value: Double): String = String.format(Locale.CHINA, "%.2f", value)
