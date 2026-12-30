package com.yimi.ledger.ui.stats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.data.calc.CurrencyConverter
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.ui.confirm.ConfirmSheet
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.BrandAccent
import com.yimi.ledger.ui.theme.CategoryBadge
import com.yimi.ledger.ui.theme.ChartPalette
import com.yimi.ledger.ui.theme.DividerSoft
import com.yimi.ledger.ui.theme.ExpenseRed
import com.yimi.ledger.ui.theme.FillMuted
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.IncomeGreen
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.InkTertiary
import com.yimi.ledger.ui.theme.MoneyText
import com.yimi.ledger.ui.theme.MonthPill
import com.yimi.ledger.ui.theme.QuoteFill
import com.yimi.ledger.ui.theme.SegmentedToggle
import com.yimi.ledger.ui.theme.SurfaceWhite
import com.yimi.ledger.ui.theme.TabularFigures
import com.yimi.ledger.ui.theme.UsageObjectAvatar
import com.yimi.ledger.ui.theme.YimiCard
import com.yimi.ledger.ui.theme.categoryAccent
import com.yimi.ledger.ui.theme.moneyYuan
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    onOpenUsageObjects: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext as com.yimi.ledger.LedgerApp
    val usageObjects by app.container.books.observeUsageObjects().collectAsState(initial = emptyList())
    val categoryRows by app.container.books.observeCategories().collectAsState(initial = emptyList())
    val accounts by app.container.books.observeAccounts().collectAsState(initial = emptyList())
    val rates by app.container.books.observeRates().collectAsState(initial = emptyList())
    val avatarByName = remember(usageObjects) {
        usageObjects.associate { it.name to it.avatarPath }
    }
    val parentByDetail = remember(categoryRows) {
        buildMap {
            Categories.SUBCATEGORIES.forEach { (parent, children) ->
                children.forEach { child -> putIfAbsent(child, parent) }
            }
            val rootNames = categoryRows.filter { it.parentId == null }.associate { it.id to it.name }
            categoryRows.filter { it.parentId != null }.forEach { child ->
                rootNames[child.parentId]?.let { parent -> put(child.name, parent) }
            }
        }
    }
    val expenseMode = state.mode == StatsMode.EXPENSE
    val accent = if (expenseMode) ExpenseRed else IncomeGreen
    val rows = state.breakdown
    val isYearly = state.range == StatsRange.YEAR
    var selectedSliceIndex by remember(state.month, state.mode, state.range, state.dimension, rows.size) {
        mutableStateOf<Int?>(null)
    }
    var selectedTrendIndex by remember(state.month, state.mode, state.range) {
        mutableStateOf<Int?>(null)
    }
    var detailSortByAmount by remember(state.month, state.mode, state.range, state.dimension) {
        mutableStateOf(false)
    }
    var showAllComparisons by remember(state.month, state.mode, state.range, state.dimension) {
        mutableStateOf(false)
    }
    var editing by remember { mutableStateOf<TransactionEntity?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val selectedSlice = selectedSliceIndex?.let { rows.getOrNull(it) }
    val sliceColors = rows.mapIndexed { index, item ->
        if (state.dimension == StatsDimension.CATEGORY) categoryAccent(item.label) else ChartPalette[index % ChartPalette.size]
    }
    val comparisonByLabel = remember(state.comparisons) {
        state.comparisons.associateBy { it.label }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text("统计", fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Ink)
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonthPill(
                label = if (isYearly) "${state.month.year}年" else "${state.month.year}年${state.month.monthValue}月",
                onPrev = { viewModel.shiftMonth(-1) },
                onNext = { viewModel.shiftMonth(1) },
            )
        }
        Row(Modifier.padding(top = 8.dp)) {
            SegmentedToggle(
                left = "按月",
                right = "按年",
                leftSelected = !isYearly,
                onLeft = { viewModel.setRange(StatsRange.MONTH) },
                onRight = { viewModel.setRange(StatsRange.YEAR) },
            )
            SegmentedToggle(
                left = "支出",
                right = "收入",
                leftSelected = expenseMode,
                onLeft = { viewModel.setMode(StatsMode.EXPENSE) },
                onRight = { viewModel.setMode(StatsMode.INCOME) },
            )
        }
        DimensionToggle(state.dimension, viewModel::setDimension)
        Spacer(Modifier.height(12.dp))

        // 1. Donut Chart Card
        YimiCard {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(dimensionTitle(state.dimension) + "占比", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 16.sp)
                if (selectedSlice != null) {
                    Text(
                        "查看全部",
                        color = BrandAccent,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { selectedSliceIndex = null }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                } else if (rows.isNotEmpty()) {
                    Text("点击扇区查看明细", color = InkTertiary, fontSize = 11.sp)
                }
            }
            Box(
                Modifier.fillMaxWidth().height(166.dp).padding(top = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                DonutChart(
                    values = rows.map { it.total.toFloat() },
                    colors = sliceColors,
                    selectedIndex = selectedSliceIndex,
                    onSelectIndex = { hit ->
                        selectedSliceIndex = if (hit == selectedSliceIndex) null else hit
                    },
                    modifier = Modifier.size(156.dp),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (selectedSlice != null) {
                        val pct = if (state.activeTotal <= 0) 0 else ((selectedSlice.total / state.activeTotal) * 100).toInt()
                        Text(selectedSlice.label, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        MoneyText(selectedSlice.total, fontSize = 16.sp, modifier = Modifier.padding(top = 1.dp))
                        Text("$pct% · ${selectedSlice.count}笔", color = InkSecondary, fontSize = 11.sp)
                    } else {
                        Text(
                            when {
                                isYearly && expenseMode -> "全年支出"
                                isYearly -> "全年收入"
                                expenseMode -> "本月支出"
                                else -> "本月收入"
                            },
                            color = InkSecondary,
                            fontSize = 12.sp,
                        )
                        MoneyText(state.activeTotal, fontSize = 18.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.withIndex().toList().chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { (idx, item) ->
                            val isSelected = selectedSliceIndex == idx
                            Row(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) FillMuted else Color.Transparent)
                                    .clickable { selectedSliceIndex = if (isSelected) null else idx }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(sliceColors.getOrElse(idx) { ChartPalette[idx % ChartPalette.size] }),
                                )
                                Text(
                                    item.label,
                                    color = if (isSelected) Ink else InkSecondary,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 2. Trend Card
        YimiCard {
            val visibleDaily = visibleTrendDays(state.month, state.daily)
            val series = if (isYearly) {
                state.yearly.map { if (expenseMode) it.expense.toFloat() else it.income.toFloat() }
            } else {
                visibleDaily.map { if (expenseMode) it.expense.toFloat() else it.income.toFloat() }
            }
            val labels = if (isYearly) state.yearly.map { it.month } else visibleDaily.map { it.date }
            val activeTrendIdx = selectedTrendIndex?.takeIf { it in series.indices }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (isYearly) {
                        if (expenseMode) "全年每月支出" else "全年每月收入"
                    } else if (expenseMode) "每日支出趋势" else "每日收入趋势",
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    fontSize = 16.sp,
                )
                if (activeTrendIdx != null) {
                    val labelText = formatTrendLabel(labels[activeTrendIdx], isYearly)
                    val valueText = moneyYuan(series[activeTrendIdx].toDouble())
                    Text(
                        "$labelText · $valueText",
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TabularFigures,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(FillMuted)
                            .clickable { selectedTrendIndex = null }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                } else if (series.isNotEmpty()) {
                    Text("点击或滑动查看", color = InkTertiary, fontSize = 11.sp)
                }
            }
            TrendChart(
                values = series,
                dates = labels,
                color = accent,
                isYearly = isYearly,
                selectedIndex = activeTrendIdx,
                onSelectIndex = { selectedTrendIndex = it },
                modifier = Modifier.fillMaxWidth().height(142.dp).padding(top = 6.dp),
            )
            if (isYearly) {
                Text(
                    "全年支出 ${moneyYuan(state.expenseTotal)} · 收入 ${moneyYuan(state.incomeTotal)} · 结余 ${moneyYuan(state.incomeTotal - state.expenseTotal)}",
                    color = InkSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // 3. Expandable Ranking Card (click any row to inspect history + transactions)
        YimiCard {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(dimensionTitle(state.dimension) + "排行", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 16.sp)
                    if (rows.isNotEmpty()) {
                        Text("点击任意一项展开明细与趋势", color = InkTertiary, fontSize = 11.sp)
                    }
                }
                if (state.dimension == StatsDimension.USAGE_OBJECT) {
                    Text(
                        "设置头像",
                        color = BrandAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(FillMuted)
                            .clickable(onClick = onOpenUsageObjects)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            if (rows.isEmpty()) {
                Text(
                    "${if (isYearly) "本年" else "本月"}暂无${if (expenseMode) "支出" else "收入"}",
                    color = InkSecondary,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            rows.forEachIndexed { index, item ->
                val pct = if (state.activeTotal <= 0) 0f else (item.total / state.activeTotal).toFloat()
                val isExpanded = selectedSliceIndex == index
                val itemColor = sliceColors.getOrElse(index) { ChartPalette[index % ChartPalette.size] }
                val comp = comparisonByLabel[item.label]
                val chevronAngle by animateFloatAsState(
                    targetValue = if (isExpanded) 90f else 0f,
                    label = "expand_chevron",
                )
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isExpanded) FillMuted else Color.Transparent)
                            .clickable { selectedSliceIndex = if (isExpanded) null else index }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DimensionItemBadge(
                            dimension = state.dimension,
                            label = item.label,
                            parentByDetail = parentByDetail,
                            avatarByName = avatarByName,
                            size = 40.dp,
                            onAvatarClick = onOpenUsageObjects,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f, fill = false),
                                ) {
                                    Text(
                                        item.label,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        " ${item.count}笔",
                                        color = InkTertiary,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(start = 4.dp),
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        moneyYuan(item.total),
                                        fontWeight = FontWeight.Bold,
                                        color = Ink,
                                        style = TabularFigures,
                                    )
                                    Text(
                                        " ${(pct * 100).toInt()}%",
                                        color = InkSecondary,
                                        fontSize = 12.sp,
                                        style = TabularFigures,
                                    )
                                }
                            }
                            if (comp != null && state.previousPeriodLabel.isNotEmpty() && (comp.previousTotal > 0.0 || comp.isNew)) {
                                val deltaText = formatInlineDelta(comp, state.previousPeriodLabel)
                                val deltaColor = deltaToneColor(comp.delta, expenseMode)
                                Text(
                                    deltaText,
                                    color = deltaColor,
                                    fontSize = 11.sp,
                                    style = TabularFigures,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(DividerSoft),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(pct.coerceIn(0f, 1f))
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(itemColor),
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (isExpanded) itemColor.copy(alpha = 0.16f) else QuoteFill),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = if (isExpanded) "收起明细" else "展开明细",
                                tint = if (isExpanded) itemColor else InkSecondary,
                                modifier = Modifier.size(16.dp).rotate(chevronAngle),
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        val rawTxns = state.currentTransactionsByLabel[item.label].orEmpty()
                        val sortedTxns = remember(rawTxns, detailSortByAmount) {
                            if (detailSortByAmount) {
                                rawTxns.sortedWith(
                                    compareByDescending<TransactionEntity> { it.amount }
                                        .thenByDescending { it.date },
                                )
                            } else {
                                rawTxns
                            }
                        }
                        val history = state.itemHistories[item.label].orEmpty()
                        ExpandedDetailPanel(
                            label = item.label,
                            dimension = state.dimension,
                            isYearly = isYearly,
                            accentColor = itemColor,
                            history = history,
                            transactions = sortedTxns,
                            sortByAmount = detailSortByAmount,
                            onToggleSort = { detailSortByAmount = it },
                            onEditTransaction = { editing = it },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 4. Period-over-Period Comparison Card (Monthly or Yearly by Category / Detail / Usage Object)
        PeriodComparisonCard(
            dimension = state.dimension,
            isYearly = isYearly,
            expenseMode = expenseMode,
            currentPeriodLabel = state.currentPeriodLabel,
            previousPeriodLabel = state.previousPeriodLabel,
            currentTotal = state.activeTotal,
            previousTotal = state.previousTotal,
            comparisons = state.comparisons,
            parentByDetail = parentByDetail,
            avatarByName = avatarByName,
            showAll = showAllComparisons,
            onToggleShowAll = { showAllComparisons = !showAllComparisons },
            onOpenUsageObjects = onOpenUsageObjects,
        )

        Spacer(Modifier.height(16.dp))
    }

    editing?.let { entity ->
        val accountName = accounts.firstOrNull { it.id == entity.accountId }?.name
        val targetAccountName = accounts.firstOrNull { it.id == entity.targetAccountId }?.name
        ModalBottomSheet(
            onDismissRequest = { editing = null },
            sheetState = sheetState,
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 0.dp,
        ) {
            ConfirmSheet(
                rawText = entity.rawText.orEmpty(),
                drafts = listOf(
                    ParsedTransaction(
                        amount = entity.originalAmount ?: entity.amount,
                        type = entity.type,
                        category = entity.category,
                        date = entity.date,
                        note = entity.note,
                        account = accountName,
                        targetAccount = targetAccountName,
                        subcategory = entity.subcategory,
                        currency = entity.currency,
                        reimburseStatus = entity.reimburseStatus,
                        attachmentPath = entity.attachmentPath,
                        debtKind = entity.debtKind,
                        detailCategory = entity.detailCategory,
                    ),
                ),
                onChange = { list ->
                    val first = list.first()
                    val resolvedAccountId = first.account?.let { name ->
                        accounts.firstOrNull { it.name == name }?.id
                    } ?: entity.accountId
                    val resolvedTargetAccountId = first.targetAccount?.let { name ->
                        accounts.firstOrNull { it.name == name }?.id
                    }
                    val rate = CurrencyConverter.rateOf(first.currency, rates)
                    val cny = CurrencyConverter.toCny(first.amount, first.currency, rates)
                    editing = entity.copy(
                        amount = cny,
                        originalAmount = first.amount,
                        fxRate = rate,
                        currency = first.currency,
                        type = first.type,
                        category = first.category,
                        date = first.date,
                        note = first.note,
                        accountId = resolvedAccountId,
                        targetAccountId = if (first.type == Categories.TYPE_TRANSFER) resolvedTargetAccountId else null,
                        subcategory = first.subcategory,
                        detailCategory = first.detailCategory,
                        reimburseStatus = first.reimburseStatus,
                        attachmentPath = first.attachmentPath,
                        debtKind = first.debtKind,
                    )
                },
                onSave = {
                    editing?.let(viewModel::updateTransaction)
                    editing = null
                },
                onDismiss = { editing = null },
                accounts = accounts,
                categoryRows = categoryRows,
                usageObjects = usageObjects.map { it.name },
                onDelete = {
                    viewModel.deleteTransaction(entity)
                    editing = null
                },
            )
        }
    }
}

@Composable
private fun DimensionItemBadge(
    dimension: StatsDimension,
    label: String,
    parentByDetail: Map<String, String>,
    avatarByName: Map<String, String?>,
    size: androidx.compose.ui.unit.Dp,
    onAvatarClick: () -> Unit,
) {
    when (dimension) {
        StatsDimension.CATEGORY -> CategoryBadge(label, size = size)
        StatsDimension.DETAIL_CATEGORY -> CategoryBadge(parentByDetail[label] ?: "其他", size = size)
        StatsDimension.USAGE_OBJECT -> UsageObjectAvatar(
            name = label,
            avatarPath = avatarByName[label],
            size = size,
            modifier = Modifier.clickable(onClick = onAvatarClick),
        )
    }
}

@Composable
private fun ExpandedDetailPanel(
    label: String,
    dimension: StatsDimension,
    isYearly: Boolean,
    accentColor: Color,
    history: List<HistoryBucket>,
    transactions: List<TransactionEntity>,
    sortByAmount: Boolean,
    onToggleSort: (Boolean) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(QuoteFill)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (history.isNotEmpty()) {
            Text(
                if (isYearly) "近3年「$label」对比" else "近6个月「$label」对比",
                color = InkSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            ItemHistoryMiniChart(
                buckets = history,
                accentColor = accentColor,
                modifier = Modifier.fillMaxWidth(),
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = DividerSoft,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "本期明细（${transactions.size}笔）",
                color = InkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SurfaceWhite)
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SortChip("按日期", selected = !sortByAmount) { onToggleSort(false) }
                SortChip("按金额", selected = sortByAmount) { onToggleSort(true) }
            }
        }
        if (transactions.isEmpty()) {
            Text(
                "暂无明细记录",
                color = InkTertiary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            Spacer(Modifier.height(4.dp))
            transactions.forEachIndexed { idx, txn ->
                if (idx > 0) {
                    HorizontalDivider(color = DividerSoft.copy(alpha = 0.7f))
                }
                val title = txn.note.ifBlank {
                    txn.detailCategory?.takeIf { it.isNotBlank() && it != "待归类" } ?: txn.category
                }
                val subtitle = buildDetailSubtitle(txn, dimension, isYearly)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onEditTransaction(txn) }
                        .padding(vertical = 8.dp, horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            title,
                            color = Ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            subtitle,
                            color = InkTertiary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            moneyYuan(txn.amount),
                            color = Ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TabularFigures,
                        )
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "编辑",
                            tint = InkTertiary,
                            modifier = Modifier.size(16.dp).padding(start = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SortChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text,
        color = if (selected) Color.White else InkSecondary,
        fontSize = 10.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) Ink else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun ItemHistoryMiniChart(
    buckets: List<HistoryBucket>,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val maxVal = max(buckets.maxOfOrNull { it.total } ?: 0.0, 1.0)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        buckets.forEachIndexed { idx, bucket ->
            val isCurrent = idx == buckets.lastIndex
            val ratio = (bucket.total / maxVal).toFloat().coerceIn(0f, 1f)
            val barHeight = if (bucket.total <= 0.0) 3.dp else (46f * ratio).coerceAtLeast(6f).dp
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (bucket.total <= 0.0) "0" else compactShortYuan(bucket.total),
                    color = if (isCurrent) Ink else InkTertiary,
                    fontSize = 9.sp,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    style = TabularFigures,
                    maxLines = 1,
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier.height(48.dp).fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.56f)
                            .height(barHeight)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                            .background(
                                when {
                                    bucket.total <= 0.0 -> DividerSoft
                                    isCurrent -> accentColor
                                    else -> accentColor.copy(alpha = 0.35f)
                                },
                            ),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    bucket.label,
                    color = if (isCurrent) Ink else InkSecondary,
                    fontSize = 10.sp,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PeriodComparisonCard(
    dimension: StatsDimension,
    isYearly: Boolean,
    expenseMode: Boolean,
    currentPeriodLabel: String,
    previousPeriodLabel: String,
    currentTotal: Double,
    previousTotal: Double,
    comparisons: List<ComparisonItem>,
    parentByDetail: Map<String, String>,
    avatarByName: Map<String, String?>,
    showAll: Boolean,
    onToggleShowAll: () -> Unit,
    onOpenUsageObjects: () -> Unit,
) {
    val primaryColor = if (expenseMode) ExpenseRed else IncomeGreen
    val previousColor = InkTertiary.copy(alpha = 0.38f)
    val totalDelta = currentTotal - previousTotal
    val totalPct = if (previousTotal > 0.0) (totalDelta / previousTotal) * 100.0 else null
    val visibleItems = if (showAll || comparisons.size <= 6) comparisons else comparisons.take(6)
    val maxBarValue = comparisons.maxOfOrNull { max(it.currentTotal, it.previousTotal) }?.coerceAtLeast(1.0) ?: 1.0

    YimiCard {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${dimensionTitle(dimension)}${if (isYearly) "年度" else "月度"}对比",
                fontWeight = FontWeight.SemiBold,
                color = Ink,
                fontSize = 16.sp,
            )
            if (currentPeriodLabel.isNotEmpty() && previousPeriodLabel.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendDot(color = primaryColor, text = currentPeriodLabel)
                    LegendDot(color = previousColor, text = previousPeriodLabel)
                }
            }
        }

        if (currentPeriodLabel.isNotEmpty() && previousPeriodLabel.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(QuoteFill)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "$currentPeriodLabel ${moneyYuan(currentTotal)}  vs  $previousPeriodLabel ${moneyYuan(previousTotal)}",
                        color = Ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        style = TabularFigures,
                    )
                    val summaryDelta = formatTotalDelta(totalDelta, totalPct, previousPeriodLabel)
                    Text(
                        summaryDelta,
                        color = deltaToneColor(totalDelta, expenseMode),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TabularFigures,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }

        if (comparisons.isEmpty()) {
            Text(
                "${currentPeriodLabel}与${previousPeriodLabel}暂无${if (expenseMode) "支出" else "收入"}对比数据",
                color = InkSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 12.dp),
            )
        } else {
            Spacer(Modifier.height(6.dp))
            visibleItems.forEachIndexed { idx, item ->
                if (idx > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = DividerSoft.copy(alpha = 0.7f),
                    )
                }
                val barColor = if (dimension == StatsDimension.CATEGORY) categoryAccent(item.label) else primaryColor
                Row(
                    Modifier.fillMaxWidth().padding(top = if (idx == 0) 4.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DimensionItemBadge(
                        dimension = dimension,
                        label = item.label,
                        parentByDetail = parentByDetail,
                        avatarByName = avatarByName,
                        size = 34.dp,
                        onAvatarClick = onOpenUsageObjects,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                item.label,
                                color = Ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                formatComparisonBadge(item),
                                color = deltaToneColor(item.delta, expenseMode),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TabularFigures,
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        ComparisonBarRow(
                            periodLabel = currentPeriodLabel,
                            amount = item.currentTotal,
                            fraction = (item.currentTotal / maxBarValue).toFloat().coerceIn(0f, 1f),
                            barColor = barColor,
                            emphasize = true,
                        )
                        Spacer(Modifier.height(4.dp))
                        ComparisonBarRow(
                            periodLabel = previousPeriodLabel,
                            amount = item.previousTotal,
                            fraction = (item.previousTotal / maxBarValue).toFloat().coerceIn(0f, 1f),
                            barColor = previousColor,
                            emphasize = false,
                        )
                    }
                }
            }
            if (comparisons.size > 6) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(FillMuted)
                        .clickable(onClick = onToggleShowAll)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (showAll) "收起对比列表" else "展开全部 ${comparisons.size} 项对比",
                        color = BrandAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(text, color = InkSecondary, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun ComparisonBarRow(
    periodLabel: String,
    amount: Double,
    fraction: Float,
    barColor: Color,
    emphasize: Boolean,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            periodLabel,
            color = if (emphasize) InkSecondary else InkTertiary,
            fontSize = 10.sp,
            modifier = Modifier.width(42.dp),
            maxLines = 1,
        )
        Box(
            Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(DividerSoft.copy(alpha = 0.7f)),
        ) {
            if (amount > 0.0) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction.coerceAtLeast(0.03f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(barColor),
                )
            }
        }
        Text(
            moneyYuan(amount),
            color = if (emphasize) Ink else InkSecondary,
            fontSize = 11.sp,
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal,
            style = TabularFigures,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.width(72.dp).padding(start = 6.dp),
            maxLines = 1,
        )
    }
}

private fun buildDetailSubtitle(
    txn: TransactionEntity,
    dimension: StatsDimension,
    isYearly: Boolean,
): String {
    val dateLabel = formatShortDate(txn.date, isYearly)
    val parts = mutableListOf(dateLabel)
    when (dimension) {
        StatsDimension.CATEGORY -> {
            txn.detailCategory?.takeIf { it.isNotBlank() && it != "待归类" }?.let(parts::add)
            txn.subcategory?.takeIf { it.isNotBlank() }?.let(parts::add)
        }
        StatsDimension.DETAIL_CATEGORY -> {
            parts.add(txn.category)
            txn.subcategory?.takeIf { it.isNotBlank() }?.let(parts::add)
        }
        StatsDimension.USAGE_OBJECT -> {
            parts.add(txn.category)
            txn.detailCategory?.takeIf { it.isNotBlank() && it != "待归类" }?.let(parts::add)
        }
    }
    return parts.joinToString(" · ")
}

private fun formatShortDate(rawDate: String, includeMonthAlways: Boolean): String {
    val parsed = runCatching { LocalDate.parse(rawDate) }.getOrNull() ?: return rawDate
    return if (includeMonthAlways) {
        "${parsed.monthValue}月${parsed.dayOfMonth}日"
    } else {
        "${parsed.monthValue}月${parsed.dayOfMonth}日"
    }
}

private fun formatInlineDelta(comp: ComparisonItem, previousPeriodLabel: String): String {
    if (comp.isNew) return "较$previousPeriodLabel 新增"
    if (abs(comp.delta) < 0.005) return "与$previousPeriodLabel 持平"
    val sign = if (comp.delta > 0) "+" else "-"
    val amt = moneyYuan(abs(comp.delta))
    val pctPart = comp.deltaPercent?.let { " (${if (it > 0) "+" else ""}${it.roundToInt()}%)" }.orEmpty()
    return "较$previousPeriodLabel $sign$amt$pctPart"
}

private fun formatComparisonBadge(item: ComparisonItem): String {
    if (item.isNew) return "新增"
    if (item.currentTotal <= 0.0 && item.previousTotal > 0.0) return "-${moneyYuan(item.previousTotal)} (-100%)"
    if (abs(item.delta) < 0.005) return "持平"
    val sign = if (item.delta > 0) "+" else "-"
    val amt = moneyYuan(abs(item.delta))
    val pctPart = item.deltaPercent?.let { " (${if (it > 0) "+" else ""}${it.roundToInt()}%)" }.orEmpty()
    return "$sign$amt$pctPart"
}

private fun formatTotalDelta(delta: Double, pct: Double?, previousPeriodLabel: String): String {
    if (abs(delta) < 0.005) return "与$previousPeriodLabel 持平"
    val sign = if (delta > 0) "+" else "-"
    val amt = moneyYuan(abs(delta))
    val pctPart = pct?.let { " (${if (it > 0) "+" else ""}${it.roundToInt()}%)" }.orEmpty()
    return "较$previousPeriodLabel $sign$amt$pctPart"
}

private fun deltaToneColor(delta: Double, expenseMode: Boolean): Color {
    if (abs(delta) < 0.005) return InkTertiary
    val isIncrease = delta > 0
    return if (expenseMode) {
        if (isIncrease) ExpenseRed else IncomeGreen
    } else {
        if (isIncrease) IncomeGreen else ExpenseRed
    }
}

private fun compactShortYuan(value: Double): String = when {
    value >= 10_000.0 -> "${"%.1f".format(value / 10_000.0)}w"
    value >= 1_000.0 -> "${"%.1f".format(value / 1_000.0)}k"
    value == value.toLong().toDouble() -> "${value.toLong()}"
    else -> "%.0f".format(value)
}

@Composable
private fun DimensionToggle(
    selected: StatsDimension,
    onSelect: (StatsDimension) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(999.dp)).background(QuoteFill).padding(3.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        listOf(
            StatsDimension.CATEGORY to "一级分类",
            StatsDimension.DETAIL_CATEGORY to "二级分类",
            StatsDimension.USAGE_OBJECT to "使用对象",
        ).forEach { (dimension, label) ->
            Text(
                label,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(999.dp))
                    .background(if (selected == dimension) Ink else Color.Transparent)
                    .clickable { onSelect(dimension) }.padding(vertical = 7.dp),
                color = if (selected == dimension) Color.White else InkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

private fun dimensionTitle(dimension: StatsDimension): String = when (dimension) {
    StatsDimension.CATEGORY -> "分类"
    StatsDimension.DETAIL_CATEGORY -> "二级分类"
    StatsDimension.USAGE_OBJECT -> "使用对象"
}

private fun visibleTrendDays(month: YearMonth, daily: List<com.yimi.ledger.data.db.DailyTotal>): List<com.yimi.ledger.data.db.DailyTotal> {
    val today = LocalDate.now()
    if (month != YearMonth.from(today)) return daily
    return daily.filter { runCatching { LocalDate.parse(it.date) }.getOrNull()?.let { it <= today } ?: true }
}

internal fun hitTestDonutSlice(
    dx: Float,
    dy: Float,
    innerRadius: Float,
    outerRadius: Float,
    values: List<Float>,
): Int? {
    if (values.isEmpty() || values.all { it <= 0f }) return null
    val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
    if (dist < innerRadius || dist > outerRadius) return null
    var angle = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
    if (angle < 0f) angle += 360f
    val total = values.sum().coerceAtLeast(0.0001f)
    var acc = 0f
    values.forEachIndexed { index, value ->
        val sweep = 360f * (value.coerceAtLeast(0f) / total)
        if (angle >= acc && angle < acc + sweep) return index
        acc += sweep
    }
    return values.lastIndex
}

internal fun nearestTrendIndex(x: Float, width: Float, count: Int): Int? {
    if (count <= 0 || width <= 0f) return null
    if (count == 1) return 0
    val ratio = (x / width).coerceIn(0f, 1f)
    return kotlin.math.round(ratio * (count - 1)).toInt().coerceIn(0, count - 1)
}

internal fun formatTrendLabel(raw: String, isYearly: Boolean): String {
    if (isYearly) {
        val parts = raw.split("-")
        return if (parts.size >= 2) "${parts[0]}年${parts[1].toIntOrNull() ?: parts[1]}月" else raw
    }
    val parsed = runCatching { LocalDate.parse(raw) }.getOrNull() ?: return raw
    return "${parsed.monthValue}月${parsed.dayOfMonth}日"
}

@Composable
private fun DonutChart(
    values: List<Float>,
    colors: List<Color>,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = values.sum().coerceAtLeast(0.0001f)
    val baseStrokeDp = 22.dp
    Canvas(
        modifier.pointerInput(values) {
            detectTapGestures { tap ->
                val strokePx = baseStrokeDp.toPx()
                val diameter = size.width.coerceAtMost(size.height) - strokePx - 12.dp.toPx()
                val ringRadius = diameter / 2f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val hit = hitTestDonutSlice(
                    dx = tap.x - cx,
                    dy = tap.y - cy,
                    innerRadius = (ringRadius - strokePx * 0.85f).coerceAtLeast(12f),
                    outerRadius = ringRadius + strokePx * 0.95f,
                    values = values,
                )
                onSelectIndex(hit)
            }
        },
    ) {
        val stroke = baseStrokeDp.toPx()
        val selectedExtra = 5.dp.toPx()
        val diameter = size.minDimension - stroke - selectedExtra * 2f
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        var start = -90f
        if (values.isEmpty() || values.all { it <= 0f }) {
            drawArc(
                color = DividerSoft,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = Stroke(stroke, cap = StrokeCap.Butt),
            )
        } else {
            values.forEachIndexed { index, value ->
                val sweep = 360f * (value / total)
                val gap = if (values.size > 1) 2.4f else 0f
                val isSelected = selectedIndex == index
                val alpha = if (selectedIndex == null || isSelected) 1f else 0.36f
                val sliceStroke = if (isSelected) stroke + selectedExtra else stroke
                drawArc(
                    color = colors.getOrElse(index) { ChartPalette[index % ChartPalette.size] }.copy(alpha = alpha),
                    startAngle = start + gap / 2f,
                    sweepAngle = (sweep - gap).coerceAtLeast(0.8f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(sliceStroke, cap = StrokeCap.Butt),
                )
                start += sweep
            }
        }
    }
}

@Composable
private fun TrendChart(
    values: List<Float>,
    dates: List<String>,
    color: Color,
    isYearly: Boolean,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxVal = max(values.maxOrNull() ?: 0f, 1f)
    Column(modifier) {
        Row(Modifier.fillMaxWidth().weight(1f)) {
            Column(
                Modifier.width(40.dp).fillMaxSize().padding(bottom = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(compactYuan(maxVal), color = InkTertiary, fontSize = 10.sp, style = TabularFigures)
                Text(compactYuan(maxVal / 2f), color = InkTertiary, fontSize = 10.sp, style = TabularFigures)
                Text("¥0", color = InkTertiary, fontSize = 10.sp, style = TabularFigures)
            }
            Canvas(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .pointerInput(values) {
                        detectTapGestures { tap ->
                            val idx = nearestTrendIndex(tap.x, size.width.toFloat(), values.size)
                            onSelectIndex(if (idx == selectedIndex) null else idx)
                        }
                    }
                    .pointerInput(values) {
                        detectHorizontalDragGestures { change, _ ->
                            val idx = nearestTrendIndex(change.position.x, size.width.toFloat(), values.size)
                            if (idx != null) onSelectIndex(idx)
                        }
                    },
            ) {
                val chartH = size.height
                val grid = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                for (i in 0..3) {
                    val y = chartH * i / 3f
                    drawLine(
                        color = Hairline,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 2f,
                        pathEffect = grid,
                    )
                }
                if (values.isEmpty()) return@Canvas
                val step = if (values.size == 1) 0f else size.width / (values.size - 1)
                val pts = values.mapIndexed { i, v ->
                    Offset(i * step, chartH - (v / maxVal) * chartH)
                }
                val fill = Path().apply {
                    moveTo(pts.first().x, chartH)
                    pts.forEach { lineTo(it.x, it.y) }
                    lineTo(pts.last().x, chartH)
                    close()
                }
                drawPath(
                    fill,
                    brush = Brush.verticalGradient(
                        colors = listOf(color.copy(alpha = 0.22f), color.copy(alpha = 0.02f)),
                        startY = 0f,
                        endY = chartH,
                    ),
                )
                for (i in 0 until pts.lastIndex) {
                    drawLine(color, pts[i], pts[i + 1], strokeWidth = 5f, cap = StrokeCap.Round)
                }
                if (pts.size == 1) {
                    drawCircle(color, radius = 5.dp.toPx(), center = pts.first())
                }
                selectedIndex?.takeIf { it in pts.indices }?.let { idx ->
                    val pt = pts[idx]
                    drawLine(
                        color = color.copy(alpha = 0.5f),
                        start = Offset(pt.x, 0f),
                        end = Offset(pt.x, chartH),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                    )
                    drawCircle(color.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = pt)
                    drawCircle(Color.White, radius = 5.5.dp.toPx(), center = pt)
                    drawCircle(color, radius = 3.8.dp.toPx(), center = pt)
                }
            }
        }
        val xTicks = if (dates.isEmpty()) {
            emptyList()
        } else if (isYearly) {
            listOf(0, 3, 7, 11).mapNotNull { dates.getOrNull(it) }.map {
                "${it.substringAfter("-").toIntOrNull() ?: it}月"
            }
        } else {
            val tickIndices = if (dates.size <= 4) {
                dates.indices.toList()
            } else {
                listOf(0, dates.lastIndex / 3, (dates.lastIndex * 2) / 3, dates.lastIndex).distinct()
            }
            tickIndices.map { dates[it].substring(5).replace('-', '/') }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 40.dp, top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            xTicks.forEach { label ->
                Text(label, color = InkTertiary, fontSize = 10.sp, style = TabularFigures)
            }
        }
    }
}

private fun compactYuan(value: Float): String =
    if (value >= 1000f) "¥${"%.0f".format(value)}" else "¥${"%.0f".format(value)}"
