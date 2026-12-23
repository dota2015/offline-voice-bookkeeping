package com.yimi.ledger.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yimi.ledger.data.db.CategoryTotal
import com.yimi.ledger.data.db.DailyTotal
import com.yimi.ledger.di.AppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth

enum class StatsMode { EXPENSE, INCOME }

data class StatsUiState(
    val month: YearMonth = YearMonth.now(),
    val mode: StatsMode = StatsMode.EXPENSE,
    val categories: List<CategoryTotal> = emptyList(),
    val daily: List<DailyTotal> = emptyList(),
    val expenseTotal: Double = 0.0,
    val incomeTotal: Double = 0.0,
) {
    val activeTotal: Double get() = if (mode == StatsMode.EXPENSE) expenseTotal else incomeTotal
}

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(container: AppContainer) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val mode = MutableStateFlow(StatsMode.EXPENSE)

    val state = combine(
        month,
        mode,
        month.flatMapLatest { container.repository.observeCategoryBreakdown(it.toString()) },
        month.flatMapLatest { container.repository.observeDailyTrend(it.toString()) },
    ) { ym, currentMode, cats, daily ->
        val expenseCats = cats.filter { it.type == "expense" }
        val incomeCats = cats.filter { it.type == "income" }
        StatsUiState(
            month = ym,
            mode = currentMode,
            categories = if (currentMode == StatsMode.EXPENSE) expenseCats else incomeCats,
            daily = fillMonth(ym, daily),
            expenseTotal = expenseCats.sumOf { it.total },
            incomeTotal = incomeCats.sumOf { it.total },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun shiftMonth(delta: Long) {
        month.value = month.value.plusMonths(delta)
    }

    fun setMode(next: StatsMode) {
        mode.value = next
    }

    companion object {
        fun factory(container: AppContainer) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = StatsViewModel(container) as T
        }

        private fun fillMonth(month: YearMonth, daily: List<DailyTotal>): List<DailyTotal> {
            val byDate = daily.associateBy { it.date }
            return (1..month.lengthOfMonth()).map { day ->
                val date = month.atDay(day).toString()
                byDate[date] ?: DailyTotal(date = date, expense = 0.0, income = 0.0)
            }
        }
    }
}
