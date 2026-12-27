package com.yimi.ledger.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "ledgers")
data class LedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String,
    val initialBalance: Double = 0.0,
    val creditLimit: Double? = null,
    val billDay: Int? = null,
    val repayDay: Int? = null,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val parentId: Long? = null,
    val icon: String = "other",
    val color: String = "#6B7280",
    val sortOrder: Int = 0,
    val builtin: Boolean = false,
)

@Serializable
@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ledgerId: Long,
    val yearMonth: String,
    val category: String? = null,
    val amount: Double,
)

@Serializable
@Entity(tableName = "recurring_rules")
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ledgerId: Long,
    val kind: String,
    val type: String,
    val amount: Double,
    val category: String,
    val accountId: Long? = null,
    val note: String = "",
    val frequency: String = "monthly",
    val dayOfMonth: Int? = 1,
    val dayOfWeek: Int? = null,
    val totalAmount: Double? = null,
    val totalPeriods: Int? = null,
    val postedPeriods: Int = 0,
    val installmentAmount: Double? = null,
    val nextDate: String,
    val lastPostedKey: String? = null,
    val autoPost: Boolean = true,
    val enabled: Boolean = true,
)

@Serializable
@Entity(tableName = "currency_rates")
data class CurrencyRateEntity(
    @PrimaryKey val code: String,
    val name: String,
    val rateToCny: Double,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "usage_objects")
data class UsageObjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val avatarPath: String? = null,
)

object AccountKind {
    const val FUND = "fund"
    const val CREDIT = "credit"
    const val DEBT = "debt"
}

object RecurringKind {
    const val RECURRING = "recurring"
    const val INSTALLMENT = "installment"
}

object RecurringFrequency {
    const val DAILY = "daily"
    const val WEEKLY = "weekly"
    const val MONTHLY = "monthly"
}

object ReimburseStatus {
    const val PENDING = "pending"
    const val DONE = "done"
}

object DebtKind {
    const val LEND = "lend"
    const val BORROW = "borrow"
}
