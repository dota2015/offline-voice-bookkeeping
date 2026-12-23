package com.yimi.ledger.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.data.db.TypeTotal
import com.yimi.ledger.di.AppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

data class DayGroup(
    val date: String,
    val items: List<TransactionEntity>,
    val expense: Double,
    val income: Double,
)

data class HomeUiState(
    val month: YearMonth = YearMonth.now(),
    val query: String = "",
    val income: Double = 0.0,
    val expense: Double = 0.0,
    val groups: List<DayGroup> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val query = MutableStateFlow("")

    private val monthRows = month.flatMapLatest { ym ->
        container.repository.observeMonth(ym.toString())
    }
    private val searchRows = query.flatMapLatest { q ->
        if (q.isBlank()) monthRows else container.repository.search(q)
    }
    private val totals = month.flatMapLatest { ym ->
        container.repository.observeMonthlyTotals(ym.toString())
    }

    val state: StateFlow<HomeUiState> = combine(month, query, searchRows, totals) { ym, q, rows, tot ->
        HomeUiState(
            month = ym,
            query = q,
            income = tot.find { it.type == "income" }?.total ?: 0.0,
            expense = tot.find { it.type == "expense" }?.total ?: 0.0,
            groups = group(rows),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun shiftMonth(delta: Long) {
        month.value = month.value.plusMonths(delta)
    }

    fun delete(entity: TransactionEntity) {
        viewModelScope.launch { container.repository.delete(entity) }
    }

    fun update(entity: TransactionEntity) {
        viewModelScope.launch { container.repository.update(entity) }
    }

    private fun group(rows: List<TransactionEntity>): List<DayGroup> {
        return rows.groupBy { it.date }.toSortedMap(compareByDescending { it }).map { (date, items) ->
            DayGroup(
                date = date,
                items = items,
                expense = items.filter { it.type == "expense" }.sumOf { it.amount },
                income = items.filter { it.type == "income" }.sumOf { it.amount },
            )
        }
    }

    companion object {
        fun factory(container: AppContainer) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(container) as T
        }
    }
}

@Suppress("UNUSED")
private fun unused(t: TypeTotal) = t
