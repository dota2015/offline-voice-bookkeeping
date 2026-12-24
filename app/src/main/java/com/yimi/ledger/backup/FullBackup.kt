package com.yimi.ledger.backup

import com.yimi.ledger.LedgerApp
import com.yimi.ledger.data.db.AccountEntity
import com.yimi.ledger.data.db.BudgetEntity
import com.yimi.ledger.data.db.CategoryEntity
import com.yimi.ledger.data.db.CurrencyRateEntity
import com.yimi.ledger.data.db.LedgerEntity
import com.yimi.ledger.data.db.RecurringRuleEntity
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.data.db.UsageObjectEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class FullBackupSnapshot(
    val version: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val ledgers: List<LedgerEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val rules: List<RecurringRuleEntity> = emptyList(),
    val rates: List<CurrencyRateEntity> = emptyList(),
    val usageObjects: List<UsageObjectEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
)

object FullBackup {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun export(app: LedgerApp): String {
        val snap = FullBackupSnapshot(
            ledgers = app.container.books.ledgers(),
            accounts = app.container.books.accounts(),
            categories = app.container.books.categories(),
            budgets = app.container.books.budgets(),
            rules = app.container.books.rules(),
            rates = app.container.books.rates(),
            usageObjects = app.container.books.usageObjects(),
            transactions = app.container.repository.getAll(),
        )
        return json.encodeToString(snap)
    }

    suspend fun restore(app: LedgerApp, text: String) {
        val snap = json.decodeFromString<FullBackupSnapshot>(text)
        app.container.books.replaceAll(snap.ledgers, snap.accounts, snap.categories, snap.budgets, snap.rules, snap.rates, snap.usageObjects)
        app.container.repository.replaceAll(snap.transactions)
    }

    fun encode(snap: FullBackupSnapshot): String = json.encodeToString(snap)
    fun decode(text: String): FullBackupSnapshot = json.decodeFromString(text)
}
