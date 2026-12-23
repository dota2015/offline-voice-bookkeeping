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

data class StatsUiState(
    val month: YearMonth = YearMonth.now(),
    val categories: List<CategoryTotal> = emptyList(),
    val daily: List<DailyTotal> = emptyList(),
    val expenseTotal: Double = 0.0,
)

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(container: AppContainer) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())

    val state = combine(
        month,
        month.flatMapLatest { container.repository.observeCategoryBreakdown(it.toString()) },
        month.flatMapLatest { container.repository.observeDailyTrend(it.toString()) },
    ) { ym, cats, daily ->
        val expenseCats = cats.filter { it.type == "expense" }
        StatsUiState(
            month = ym,
            categories = expenseCats,
            daily = daily,
            expenseTotal = expenseCats.sumOf { it.total },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun shiftMonth(delta: Long) {
        month.value = month.value.plusMonths(delta)
    }

    companion object {
        fun factory(container: AppContainer) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = StatsViewModel(container) as T
        }
    }
}
