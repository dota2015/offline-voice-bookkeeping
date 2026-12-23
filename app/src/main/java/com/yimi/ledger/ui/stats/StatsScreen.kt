package com.yimi.ledger.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.ui.theme.CreamCard
import com.yimi.ledger.ui.theme.ExpenseRed
import com.yimi.ledger.ui.theme.IncomeGreen
import com.yimi.ledger.ui.theme.InkSoft
import com.yimi.ledger.ui.theme.Terracotta
import java.util.Locale
import kotlin.math.max

private val Palette = listOf(
    Color(0xFFC46B3A), Color(0xFF3E7C59), Color(0xFF4C6A92), Color(0xFFB5523A),
    Color(0xFF8A6A3D), Color(0xFF6B5B95), Color(0xFF2F6F6A), Color(0xFF9A4D6E),
)

@Composable
fun StatsScreen(viewModel: StatsViewModel) {
    val state by viewModel.state.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        Text("统计", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { viewModel.shiftMonth(-1) }) { Text("上一月") }
            Text("${state.month.year}年${state.month.monthValue}月", fontWeight = FontWeight.SemiBold)
            TextButton(onClick = { viewModel.shiftMonth(1) }) { Text("下一月") }
        }
        CardBlock("分类占比") {
            DonutChart(
                values = state.categories.map { it.total.toFloat() },
                modifier = Modifier.fillMaxWidth().height(200.dp),
            )
            Text("本月支出 ${money(state.expenseTotal)}", color = InkSoft, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        Spacer(Modifier.height(12.dp))
        CardBlock("收支趋势") {
            TrendChart(
                expense = state.daily.map { it.expense.toFloat() },
                income = state.daily.map { it.income.toFloat() },
                modifier = Modifier.fillMaxWidth().height(180.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("支出", color = ExpenseRed, fontSize = 12.sp)
                Text("收入", color = IncomeGreen, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        CardBlock("分类排行") {
            if (state.categories.isEmpty()) {
                Text("本月暂无支出", color = InkSoft)
            }
            state.categories.forEachIndexed { index, item ->
                val pct = if (state.expenseTotal <= 0) 0f else (item.total / state.expenseTotal).toFloat()
                Column(Modifier.padding(vertical = 6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.category)
                        Text("${money(item.total)}  ${(pct * 100).toInt()}%")
                    }
                    Box(
                        Modifier.fillMaxWidth().height(8.dp).background(Color(0xFFEADFD2), RoundedCornerShape(8.dp)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(pct.coerceIn(0f, 1f))
                                .height(8.dp)
                                .background(Palette[index % Palette.size], RoundedCornerShape(8.dp)),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun CardBlock(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(CreamCard, RoundedCornerShape(20.dp)).padding(16.dp),
    ) {
        Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
        content()
    }
}

@Composable
private fun DonutChart(values: List<Float>, modifier: Modifier = Modifier) {
    val total = values.sum().coerceAtLeast(0.0001f)
    Canvas(modifier) {
        val stroke = 36.dp.toPx()
        val diameter = size.minDimension - stroke
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        var start = -90f
        if (values.isEmpty() || values.all { it <= 0f }) {
            drawArc(
                color = Color(0xFFEADFD2),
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
                drawArc(
                    color = Palette[index % Palette.size],
                    startAngle = start,
                    sweepAngle = sweep,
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
private fun TrendChart(expense: List<Float>, income: List<Float>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val maxVal = max(expense.maxOrNull() ?: 0f, income.maxOrNull() ?: 0f).coerceAtLeast(1f)
        fun points(series: List<Float>): List<Offset> {
            if (series.isEmpty()) return emptyList()
            val step = if (series.size == 1) 0f else size.width / (series.size - 1)
            return series.mapIndexed { i, v ->
                Offset(i * step, size.height - (v / maxVal) * size.height)
            }
        }
        fun drawSeries(series: List<Float>, color: Color) {
            val pts = points(series)
            for (i in 0 until pts.lastIndex) {
                drawLine(color, pts[i], pts[i + 1], strokeWidth = 6f, cap = StrokeCap.Round)
            }
            pts.forEach { drawCircle(color, 6f, it) }
        }
        drawSeries(expense, ExpenseRed)
        drawSeries(income, IncomeGreen)
    }
}

private fun money(value: Double) = String.format(Locale.CHINA, "%.2f", value)

@Suppress("UNUSED")
private val unusedTerracotta = Terracotta
