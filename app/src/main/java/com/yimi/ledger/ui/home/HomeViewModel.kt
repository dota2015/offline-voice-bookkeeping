package com.yimi.ledger.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yimi.ledger.data.calc.BudgetCalculator
import com.yimi.ledger.data.calc.BudgetSnapshot
import com.yimi.ledger.data.db.LedgerEntity
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.di.AppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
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
    val ledgers: List<LedgerEntity> = emptyList(),
    val currentLedgerId: Long = 1L,
    val currentLedgerName: String = "日常账本",
    val budget: BudgetSnapshot? = null,
    val calendarMode: Boolean = false,
    val selectedDate: String? = null,
    val dailyExpense: Map<String, Double> = emptyMap(),
    val dailyIncome: Map<String, Double> = emptyMap(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val query = MutableStateFlow("")
    private val calendarMode = MutableStateFlow(false)
    private val selectedDate = MutableStateFlow<String?>(null)

    private val ledgerId = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.yimi.ledger.data.AppSettings())

    private val monthRows = combine(month, ledgerId) { ym, settings -> ym to settings.currentLedgerId }
        .flatMapLatest { (ym, id) -> container.repository.observeMonth(ym.toString(), id) }
    private val searchRows = combine(query, monthRows, ledgerId) { q, rows, settings ->
        Triple(q, rows, settings.currentLedgerId)
    }.flatMapLatest { (q, rows, id) ->
        if (q.isBlank()) kotlinx.coroutines.flow.flowOf(rows) else container.repository.search(q, id)
    }
    private val totals = combine(month, ledgerId) { ym, settings -> ym to settings.currentLedgerId }
        .flatMapLatest { (ym, id) -> container.repository.observeMonthlyTotals(ym.toString(), id) }
    private val budgets = combine(month, ledgerId) { ym, settings -> ym to settings.currentLedgerId }
        .flatMapLatest { (ym, id) -> container.books.observeBudgets(id, ym.toString()) }
    private val daily = combine(month, ledgerId) { ym, settings -> ym to settings.currentLedgerId }
        .flatMapLatest { (ym, id) -> container.repository.observeDailyTrend(ym.toString(), id) }

    val state: StateFlow<HomeUiState> = combine(
        combine(month, query, searchRows, totals) { ym, q, rows, tot -> Quad(ym, q, rows, tot) },
        combine(container.books.observeLedgers(), ledgerId, budgets, daily) { ledgers, settings, budgetRows, dailyRows ->
            Quad(ledgers, settings, budgetRows, dailyRows)
        },
        calendarMode,
        selectedDate,
    ) { left, right, calendar, selected ->
        val ym = left.a
        val q = left.b
        val rows = left.c
        val tot = left.d
        val ledgers = right.a
        val settings = right.b
        val budgetRows = right.c
        val dailyRows = right.d
        val expense = tot.find { it.type == "expense" }?.total ?: 0.0
        val income = tot.find { it.type == "income" }?.total ?: 0.0
        val visible = if (selected.isNullOrBlank()) rows else rows.filter { it.date == selected }
        val categorySpent = rows.filter { it.type == "expense" }.groupBy { it.category }.mapValues { it.value.sumOf { txn -> txn.amount } }
        HomeUiState(
            month = ym,
            query = q,
            income = income,
            expense = expense,
            groups = group(visible),
            ledgers = ledgers,
            currentLedgerId = settings.currentLedgerId,
            currentLedgerName = ledgers.find { it.id == settings.currentLedgerId }?.name ?: "日常账本",
            budget = BudgetCalculator.snapshot(budgetRows, expense, categorySpent, LocalDate.now(), ym),
            calendarMode = calendar,
            selectedDate = selected,
            dailyExpense = dailyRows.associate { it.date to it.expense },
            dailyIncome = dailyRows.associate { it.date to it.income },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    init {
        viewModelScope.launch {
            container.books.ensureReady()
            container.books.postDueRecurring()
        }
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun shiftMonth(delta: Long) {
        month.value = month.value.plusMonths(delta)
        selectedDate.value = null
    }

    fun toggleCalendar() {
        calendarMode.value = !calendarMode.value
        if (!calendarMode.value) selectedDate.value = null
    }

    fun selectDate(date: String?) {
        selectedDate.value = date
    }

    fun switchLedger(id: Long) {
        viewModelScope.launch { container.settings.setCurrentLedger(id) }
    }

    fun addLedger(name: String) {
        viewModelScope.launch {
            val id = container.books.addLedger(name)
            container.settings.setCurrentLedger(id)
        }
    }

    fun delete(entity: TransactionEntity) {
        viewModelScope.launch { container.repository.delete(entity) }
    }

    fun update(entity: TransactionEntity) {
        viewModelScope.launch { container.repository.update(entity) }
    }

    fun currentLedgerId(): Long = ledgerId.value.currentLedgerId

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

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
