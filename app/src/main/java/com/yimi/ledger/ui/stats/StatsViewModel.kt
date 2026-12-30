package com.yimi.ledger.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yimi.ledger.data.db.CategoryTotal
import com.yimi.ledger.data.db.DailyTotal
import com.yimi.ledger.data.db.DimensionTotal
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.di.AppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

enum class StatsMode { EXPENSE, INCOME }
enum class StatsRange { MONTH, YEAR }
enum class StatsDimension { CATEGORY, DETAIL_CATEGORY, USAGE_OBJECT }

data class StatsUiState(
    val month: YearMonth = YearMonth.now(),
    val mode: StatsMode = StatsMode.EXPENSE,
    val range: StatsRange = StatsRange.MONTH,
    val dimension: StatsDimension = StatsDimension.CATEGORY,
    val categories: List<CategoryTotal> = emptyList(),
    val breakdown: List<DimensionTotal> = emptyList(),
    val daily: List<DailyTotal> = emptyList(),
    val yearly: List<com.yimi.ledger.data.db.MonthTotal> = emptyList(),
    val expenseTotal: Double = 0.0,
    val incomeTotal: Double = 0.0,
    val comparisons: List<ComparisonItem> = emptyList(),
    val previousTotal: Double = 0.0,
    val currentTransactionsByLabel: Map<String, List<TransactionEntity>> = emptyMap(),
    val itemHistories: Map<String, List<HistoryBucket>> = emptyMap(),
    val currentPeriodLabel: String = "",
    val previousPeriodLabel: String = "",
) {
    val activeTotal: Double get() = if (mode == StatsMode.EXPENSE) expenseTotal else incomeTotal
}

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(private val container: AppContainer) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val mode = MutableStateFlow(StatsMode.EXPENSE)
    private val range = MutableStateFlow(StatsRange.MONTH)
    private val dimension = MutableStateFlow(StatsDimension.CATEGORY)
    private val ledgerId = container.settings.settings

    private val breakdown = combine(month, range, dimension, ledgerId) { ym, currentRange, currentDimension, settings ->
        Quad(ym, currentRange, currentDimension, settings.currentLedgerId)
    }.flatMapLatest { (ym, currentRange, currentDimension, id) ->
        when {
            currentDimension == StatsDimension.CATEGORY && currentRange == StatsRange.YEAR -> container.repository.observeYearCategoryBreakdown(ym.year.toString(), id)
                .let { flow -> kotlinx.coroutines.flow.flow { flow.collect { rows -> emit(rows.map { DimensionTotal(it.category, it.type, it.total, it.count) }) } } }
            currentDimension == StatsDimension.CATEGORY -> container.repository.observeCategoryBreakdown(ym.toString(), id)
                .let { flow -> kotlinx.coroutines.flow.flow { flow.collect { rows -> emit(rows.map { DimensionTotal(it.category, it.type, it.total, it.count) }) } } }
            currentDimension == StatsDimension.DETAIL_CATEGORY && currentRange == StatsRange.YEAR -> container.repository.observeYearDetailBreakdown(ym.year.toString(), id)
            currentDimension == StatsDimension.DETAIL_CATEGORY -> container.repository.observeDetailBreakdown(ym.toString(), id)
            currentRange == StatsRange.YEAR -> container.repository.observeYearUsageObjectBreakdown(ym.year.toString(), id)
            else -> container.repository.observeUsageObjectBreakdown(ym.toString(), id)
        }
    }

    private val windowTransactions = combine(month, range, ledgerId) { ym, currentRange, settings ->
        Triple(ym, currentRange, settings.currentLedgerId)
    }.flatMapLatest { (ym, currentRange, id) ->
        val (startDate, endDate) = StatsAnalytics.dateWindow(ym, currentRange)
        container.repository.observeInDateRange(startDate, endDate, id)
    }

    private val controls = combine(month, mode, range, dimension) { ym, currentMode, currentRange, currentDimension ->
        StatsControls(ym, currentMode, currentRange, currentDimension)
    }

    val state = combine(
        controls,
        combine(month, ledgerId) { ym, settings -> ym to settings.currentLedgerId }
            .flatMapLatest { (ym, id) -> container.repository.observeCategoryBreakdown(ym.toString(), id) },
        combine(month, ledgerId) { ym, settings -> ym to settings.currentLedgerId }
            .flatMapLatest { (ym, id) -> container.repository.observeDailyTrend(ym.toString(), id) },
        breakdown,
    ) { controls, cats, daily, dimensionRows ->
        StatsUiState(month = controls.month, mode = controls.mode, range = controls.range, dimension = controls.dimension, daily = fillMonth(controls.month, daily))
            .let { base ->
                val expenseCats = cats.filter { it.type == "expense" }
                val incomeCats = cats.filter { it.type == "income" }
                base.copy(
                    categories = if (controls.mode == StatsMode.EXPENSE) expenseCats else incomeCats,
                    breakdown = dimensionRows.filter { it.type == if (controls.mode == StatsMode.EXPENSE) "expense" else "income" },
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
    }.combine(windowTransactions) { base, txns ->
        val (currLabel, prevLabel) = StatsAnalytics.periodLabels(base.month, base.range)
        base.copy(
            comparisons = StatsAnalytics.buildComparison(txns, base.month, base.range, base.mode, base.dimension),
            previousTotal = StatsAnalytics.previousPeriodTotal(txns, base.month, base.range, base.mode),
            currentTransactionsByLabel = StatsAnalytics.groupCurrentTransactions(txns, base.month, base.range, base.mode, base.dimension),
            itemHistories = StatsAnalytics.buildItemHistories(txns, base.month, base.range, base.mode, base.dimension),
            currentPeriodLabel = currLabel,
            previousPeriodLabel = prevLabel,
        )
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

    fun setDimension(next: StatsDimension) {
        dimension.value = next
    }

    fun updateTransaction(entity: TransactionEntity) {
        viewModelScope.launch { container.repository.update(entity) }
    }

    fun deleteTransaction(entity: TransactionEntity) {
        viewModelScope.launch { container.repository.delete(entity) }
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

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
private data class StatsControls(
    val month: YearMonth,
    val mode: StatsMode,
    val range: StatsRange,
    val dimension: StatsDimension,
)
