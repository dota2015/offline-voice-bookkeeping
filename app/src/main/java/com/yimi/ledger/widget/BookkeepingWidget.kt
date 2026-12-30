package com.yimi.ledger.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.QuickVoiceActivity
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class BookkeepingWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as LedgerApp
        val today = LocalDate.now().toString()
        val month = YearMonth.now().toString()
        val dayExpense = app.container.repository.observeDayExpense(today).first()
        val monthExpense = app.container.repository.observeMonthExpense(month).first()
        provideContent {
            GlanceTheme {
                WidgetContent(dayExpense, monthExpense)
            }
        }
    }
}

@Composable
private fun WidgetContent(dayExpense: Double, monthExpense: Double) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(androidx.compose.ui.graphics.Color(0xFFF6EFE6)))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("霞姐AI记账", style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp))
        Spacer(GlanceModifier.height(6.dp))
        Text("今日支出 ${money(dayExpense)}", style = TextStyle(fontSize = 13.sp))
        Text("本月支出 ${money(monthExpense)}", style = TextStyle(fontSize = 13.sp))
        Spacer(GlanceModifier.height(8.dp))
        Text(
            text = "语音记一笔",
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(ColorProvider(androidx.compose.ui.graphics.Color(0xFFC46B3A)))
                .padding(10.dp)
                .clickable(actionStartActivity<QuickVoiceActivity>()),
            style = TextStyle(
                color = ColorProvider(androidx.compose.ui.graphics.Color.White),
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
            ),
        )
    }
}

private fun money(value: Double) = String.format(Locale.CHINA, "%.2f", value)

class BookkeepingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BookkeepingWidget()
}
