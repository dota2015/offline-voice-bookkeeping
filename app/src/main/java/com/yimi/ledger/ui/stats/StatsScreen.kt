package com.yimi.ledger.ui.stats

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.CategoryBadge
import com.yimi.ledger.ui.theme.ChartPalette
import com.yimi.ledger.ui.theme.DividerSoft
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.ExpenseRed
import com.yimi.ledger.ui.theme.IncomeGreen
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.InkTertiary
import com.yimi.ledger.ui.theme.MoneyText
import com.yimi.ledger.ui.theme.MonthPill
import com.yimi.ledger.ui.theme.SegmentedToggle
import com.yimi.ledger.ui.theme.TabularFigures
import com.yimi.ledger.ui.theme.YimiCard
import com.yimi.ledger.ui.theme.categoryAccent
import com.yimi.ledger.ui.theme.moneyYuan
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.max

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
    val avatarByName = androidx.compose.runtime.remember(usageObjects) {
        usageObjects.associate { it.name to it.avatarPath }
    }
    val parentByDetail = androidx.compose.runtime.remember(categoryRows) {
        buildMap {
            com.yimi.ledger.data.model.Categories.SUBCATEGORIES.forEach { (parent, children) ->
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
    var selectedSliceIndex by androidx.compose.runtime.remember(state.month, state.mode, state.range, state.dimension, rows.size) {
        androidx.compose.runtime.mutableStateOf<Int?>(null)
    }
    var selectedTrendIndex by androidx.compose.runtime.remember(state.month, state.mode, state.range) {
        androidx.compose.runtime.mutableStateOf<Int?>(null)
    }
    val selectedSlice = selectedSliceIndex?.let { rows.getOrNull(it) }
    val sliceColors = rows.mapIndexed { index, item ->
        if (state.dimension == StatsDimension.CATEGORY) categoryAccent(item.label) else ChartPalette[index % ChartPalette.size]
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
                        color = com.yimi.ledger.ui.theme.BrandAccent,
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
                                    .background(if (isSelected) com.yimi.ledger.ui.theme.FillMuted else Color.Transparent)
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
                            .background(com.yimi.ledger.ui.theme.FillMuted)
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
        YimiCard {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(dimensionTitle(state.dimension) + "排行", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 16.sp)
                if (state.dimension == StatsDimension.USAGE_OBJECT) {
                    Text(
                        "设置头像",
                        color = InkSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenUsageObjects)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            if (rows.isEmpty()) {
                Text(
                    if (expenseMode) "本月暂无支出" else "本月暂无收入",
                    color = InkSecondary,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            rows.forEachIndexed { index, item ->
                val pct = if (state.activeTotal <= 0) 0f else (item.total / state.activeTotal).toFloat()
                val isSelected = selectedSliceIndex == index
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) com.yimi.ledger.ui.theme.FillMuted else Color.Transparent)
                        .clickable { selectedSliceIndex = if (isSelected) null else index }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (state.dimension) {
                        StatsDimension.CATEGORY -> CategoryBadge(item.label)
                        StatsDimension.DETAIL_CATEGORY -> CategoryBadge(parentByDetail[item.label] ?: "其他")
                        StatsDimension.USAGE_OBJECT -> com.yimi.ledger.ui.theme.UsageObjectAvatar(
                            name = item.label,
                            avatarPath = avatarByName[item.label],
                            size = 40.dp,
                            modifier = Modifier.clickable(onClick = onOpenUsageObjects),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.label, fontWeight = FontWeight.SemiBold, color = Ink)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    moneyYuan(item.total),
                                    fontWeight = FontWeight.Bold,
                                    color = Ink,
                                    style = TabularFigures,
                                )
                                Text(
                                    "  ${(pct * 100).toInt()}%",
                                    color = InkSecondary,
                                    fontSize = 12.sp,
                                    style = TabularFigures,
                                )
                            }
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(DividerSoft),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(pct.coerceIn(0f, 1f))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(sliceColors.getOrElse(index) { ChartPalette[index % ChartPalette.size] }),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun DimensionToggle(
    selected: StatsDimension,
    onSelect: (StatsDimension) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(999.dp)).background(com.yimi.ledger.ui.theme.QuoteFill).padding(3.dp),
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
