package com.yimi.ledger.data.calc

import com.yimi.ledger.data.db.BudgetEntity
import java.time.LocalDate
import java.time.YearMonth

data class BudgetSnapshot(
    val totalBudget: Double,
    val spent: Double,
    val remaining: Double,
    val dailyAvailable: Double,
    val overspent: Boolean,
    val categoryBudgets: List<CategoryBudgetProgress> = emptyList(),
)

data class CategoryBudgetProgress(
    val category: String,
    val budget: Double,
    val spent: Double,
) {
    val remaining: Double get() = budget - spent
    val overspent: Boolean get() = remaining < 0
}

object BudgetCalculator {
    fun snapshot(
        budgets: List<BudgetEntity>,
        monthExpense: Double,
        categorySpent: Map<String, Double>,
        today: LocalDate = LocalDate.now(),
        month: YearMonth = YearMonth.from(today),
    ): BudgetSnapshot? {
        val total = budgets.firstOrNull { it.category.isNullOrBlank() }?.amount ?: return null
        val remaining = total - monthExpense
        val daysLeft = if (YearMonth.from(today) == month) {
            (month.lengthOfMonth() - today.dayOfMonth + 1).coerceAtLeast(1)
        } else {
            month.lengthOfMonth()
        }
        val categoryBudgets = budgets.filter { !it.category.isNullOrBlank() }.map { budget ->
            CategoryBudgetProgress(
                category = budget.category.orEmpty(),
                budget = budget.amount,
                spent = categorySpent[budget.category] ?: 0.0,
            )
        }
        return BudgetSnapshot(
            totalBudget = total,
            spent = monthExpense,
            remaining = remaining,
            dailyAvailable = remaining / daysLeft,
            overspent = remaining < 0,
            categoryBudgets = categoryBudgets,
        )
    }
}
