package com.yimi.ledger.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
fun StatsScreen(viewModel: StatsViewModel) {
    val state by viewModel.state.collectAsState()
    val expenseMode = state.mode == StatsMode.EXPENSE
    val accent = if (expenseMode) ExpenseRed else IncomeGreen
    val rows = state.breakdown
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
                label = if (state.range == com.yimi.ledger.ui.stats.StatsRange.YEAR) "${state.month.year}年" else "${state.month.year}年${state.month.monthValue}月",
                onPrev = { viewModel.shiftMonth(-1) },
                onNext = { viewModel.shiftMonth(1) },
            )
        }
        Row(Modifier.padding(top = 8.dp)) {
            SegmentedToggle(
                left = "按月",
                right = "按年",
                leftSelected = state.range == com.yimi.ledger.ui.stats.StatsRange.MONTH,
                onLeft = { viewModel.setRange(com.yimi.ledger.ui.stats.StatsRange.MONTH) },
                onRight = { viewModel.setRange(com.yimi.ledger.ui.stats.StatsRange.YEAR) },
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
            Text(dimensionTitle(state.dimension) + "占比", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 16.sp)
            Box(
                Modifier.fillMaxWidth().height(146.dp).padding(top = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                DonutChart(
                    values = rows.map { it.total.toFloat() },
                    colors = rows.mapIndexed { index, item -> if (state.dimension == StatsDimension.CATEGORY) categoryAccent(item.label) else ChartPalette[index % ChartPalette.size] },
                    modifier = Modifier.size(140.dp),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (expenseMode) "本月支出" else "本月收入", color = InkSecondary, fontSize = 12.sp)
                    MoneyText(state.activeTotal, fontSize = 18.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
            Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { item ->
                            Row(
                                Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (state.dimension == StatsDimension.CATEGORY) categoryAccent(item.label) else ChartPalette[rows.indexOf(item) % ChartPalette.size]),
                                )
                                Text(
                                    item.label,
                                    color = InkSecondary,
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
            Text(
                if (state.range == com.yimi.ledger.ui.stats.StatsRange.YEAR) {
                    if (expenseMode) "全年每月支出" else "全年每月收入"
                } else if (expenseMode) "每日支出趋势" else "每日收入趋势",
                fontWeight = FontWeight.SemiBold,
                color = Ink,
                fontSize = 16.sp,
            )
            val visibleDaily = visibleTrendDays(state.month, state.daily)
            val series = if (state.range == com.yimi.ledger.ui.stats.StatsRange.YEAR) {
                state.yearly.map { if (expenseMode) it.expense.toFloat() else it.income.toFloat() }
            } else {
                visibleDaily.map { if (expenseMode) it.expense.toFloat() else it.income.toFloat() }
            }
            val labels = if (state.range == com.yimi.ledger.ui.stats.StatsRange.YEAR) state.yearly.map { it.month } else visibleDaily.map { it.date }
            TrendChart(
                values = series,
                dates = labels,
                color = accent,
                modifier = Modifier.fillMaxWidth().height(136.dp).padding(top = 6.dp),
            )
            if (state.range == com.yimi.ledger.ui.stats.StatsRange.YEAR) {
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
            Text(dimensionTitle(state.dimension) + "排行", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 16.sp)
            if (rows.isEmpty()) {
                Text(
                    if (expenseMode) "本月暂无支出" else "本月暂无收入",
                    color = InkSecondary,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            rows.forEachIndexed { index, item ->
                val pct = if (state.activeTotal <= 0) 0f else (item.total / state.activeTotal).toFloat()
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryBadge(if (state.dimension == StatsDimension.CATEGORY) item.label else "其他")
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
                                .background(if (state.dimension == StatsDimension.CATEGORY) categoryAccent(item.label) else ChartPalette[index % ChartPalette.size]),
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

@Composable
private fun DonutChart(
    values: List<Float>,
    colors: List<Color>,
    modifier: Modifier = Modifier,
) {
    val total = values.sum().coerceAtLeast(0.0001f)
    Canvas(modifier) {
        val stroke = 22.dp.toPx()
        val diameter = size.minDimension - stroke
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
                drawArc(
                    color = colors.getOrElse(index) { ChartPalette[index % ChartPalette.size] },
                    startAngle = start + gap / 2f,
                    sweepAngle = (sweep - gap).coerceAtLeast(0.8f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(stroke, cap = StrokeCap.Butt),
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
            Canvas(Modifier.weight(1f).fillMaxSize()) {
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
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 40.dp, top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf(1, 8, 15, 23).forEach { day ->
                val label = dates.firstOrNull { it.endsWith("-%02d".format(day)) }?.let {
                    it.substring(5).replace('-', '/')
                } ?: "12/%02d".format(day)
                Text(label, color = InkTertiary, fontSize = 10.sp, style = TabularFigures)
            }
        }
    }
}

private fun compactYuan(value: Float): String =
    if (value >= 1000f) "¥${"%.0f".format(value)}" else "¥${"%.0f".format(value)}"
