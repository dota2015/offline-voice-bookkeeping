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
enum class StatsRange { MONTH, YEAR }

data class StatsUiState(
    val month: YearMonth = YearMonth.now(),
    val mode: StatsMode = StatsMode.EXPENSE,
    val range: StatsRange = StatsRange.MONTH,
    val categories: List<CategoryTotal> = emptyList(),
    val daily: List<DailyTotal> = emptyList(),
    val yearly: List<com.yimi.ledger.data.db.MonthTotal> = emptyList(),
    val expenseTotal: Double = 0.0,
    val incomeTotal: Double = 0.0,
) {
    val activeTotal: Double get() = if (mode == StatsMode.EXPENSE) expenseTotal else incomeTotal
}

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(container: AppContainer) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val mode = MutableStateFlow(StatsMode.EXPENSE)
    private val range = MutableStateFlow(StatsRange.MONTH)
    private val ledgerId = container.settings.settings

    val state = combine(
        month,
        mode,
        range,
        combine(month, ledgerId) { ym, settings -> ym to settings.currentLedgerId }
            .flatMapLatest { (ym, id) -> container.repository.observeCategoryBreakdown(ym.toString(), id) },
        combine(month, ledgerId) { ym, settings -> ym to settings.currentLedgerId }
            .flatMapLatest { (ym, id) -> container.repository.observeDailyTrend(ym.toString(), id) },
    ) { ym, currentMode, currentRange, cats, daily ->
        StatsUiState(month = ym, mode = currentMode, range = currentRange, daily = fillMonth(ym, daily))
            .let { base ->
                val expenseCats = cats.filter { it.type == "expense" }
                val incomeCats = cats.filter { it.type == "income" }
                base.copy(
                    categories = if (currentMode == StatsMode.EXPENSE) expenseCats else incomeCats,
                    expenseTotal = expenseCats.sumOf { it.total },
                    incomeTotal = incomeCats.sumOf { it.total },
                )
            }
    }.combine(
        combine(month, ledgerId) { ym, settings -> ym.year to settings.currentLedgerId }
            .flatMapLatest { (year, id) -> container.repository.observeYearMonthly(year.toString(), id) },
    ) { base, yearly ->
        base.copy(yearly = fillYear(base.month.year, yearly))
    }.combine(
        combine(month, range, ledgerId) { ym, currentRange, settings -> Triple(ym, currentRange, settings.currentLedgerId) }
            .flatMapLatest { (ym, currentRange, id) ->
                if (currentRange == StatsRange.YEAR) {
                    container.repository.observeYearCategoryBreakdown(ym.year.toString(), id)
                } else {
                    container.repository.observeCategoryBreakdown(ym.toString(), id)
                }
            },
    ) { base, cats ->
        val expenseCats = cats.filter { it.type == "expense" }
        val incomeCats = cats.filter { it.type == "income" }
        if (base.range == StatsRange.YEAR) {
            base.copy(
                categories = if (base.mode == StatsMode.EXPENSE) expenseCats else incomeCats,
                expenseTotal = base.yearly.sumOf { it.expense },
                incomeTotal = base.yearly.sumOf { it.income },
            )
        } else {
            base.copy(
                categories = if (base.mode == StatsMode.EXPENSE) expenseCats else incomeCats,
                expenseTotal = expenseCats.sumOf { it.total },
                incomeTotal = incomeCats.sumOf { it.total },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun shiftMonth(delta: Long) {
        month.value = if (range.value == StatsRange.YEAR) month.value.plusYears(delta) else month.value.plusMonths(delta)
    }

    fun setMode(next: StatsMode) {
        mode.value = next
    }

    fun setRange(next: StatsRange) {
        range.value = next
    }

    companion object {
        fun factory(container: AppContainer) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = StatsViewModel(container) as T
        }

        private fun fillYear(year: Int, monthly: List<com.yimi.ledger.data.db.MonthTotal>): List<com.yimi.ledger.data.db.MonthTotal> {
            val byMonth = monthly.associateBy { it.month }
            return (1..12).map { month ->
                val key = "%04d-%02d".format(year, month)
                byMonth[key] ?: com.yimi.ledger.data.db.MonthTotal(key, 0.0, 0.0)
            }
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
