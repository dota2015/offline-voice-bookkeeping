package com.yimi.ledger.data.repo

import com.yimi.ledger.data.DefaultCatalog
import com.yimi.ledger.data.calc.BalanceCalculator
import com.yimi.ledger.data.calc.RecurringEngine
import com.yimi.ledger.data.db.AccountEntity
import com.yimi.ledger.data.db.AppDatabase
import com.yimi.ledger.data.db.BudgetEntity
import com.yimi.ledger.data.db.CategoryEntity
import com.yimi.ledger.data.db.CurrencyRateEntity
import com.yimi.ledger.data.db.LedgerEntity
import com.yimi.ledger.data.db.RecurringRuleEntity
import com.yimi.ledger.data.db.UsageObjectEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class LedgerBooks(private val db: AppDatabase) {
    fun observeLedgers(): Flow<List<LedgerEntity>> = db.ledgerDao().observeActive()
    fun observeAccounts(): Flow<List<AccountEntity>> = db.accountDao().observeActive()
    fun observeCategories(): Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    fun observeBudgets(ledgerId: Long, yearMonth: String) = db.budgetDao().observeMonth(ledgerId, yearMonth)
    fun observeRecurring(ledgerId: Long) = db.recurringDao().observeLedger(ledgerId)
    fun observeRates(): Flow<List<CurrencyRateEntity>> = db.currencyDao().observeAll()
    fun observeUsageObjects(): Flow<List<UsageObjectEntity>> = db.usageObjectDao().observeAll()

    suspend fun ensureReady() {
        if (db.ledgerDao().count() == 0) db.ledgerDao().insert(DefaultCatalog.ledger())
        if (db.accountDao().count() == 0) DefaultCatalog.accounts().forEach { db.accountDao().insert(it) }
        if (db.categoryDao().count() == 0) {
            DefaultCatalog.categories().filter { it.parentId == null }.forEach { db.categoryDao().insert(it) }
        }
        ensureDefaultSubcategories()
        if (db.currencyDao().count() == 0) DefaultCatalog.currencies().forEach { db.currencyDao().upsert(it) }
    }

    private suspend fun ensureDefaultSubcategories() {
        val categories = db.categoryDao().getAll()
        DefaultCatalog.subcategories().forEach { (parentName, children) ->
            val parent = categories.firstOrNull { it.name == parentName && it.parentId == null } ?: return@forEach
            children.forEachIndexed { index, child ->
                if (categories.none { it.name == child && it.parentId == parent.id }) {
                    db.categoryDao().insert(
                        CategoryEntity(
                            name = child,
                            type = parent.type,
                            parentId = parent.id,
                            color = parent.color,
                            sortOrder = index,
                            builtin = true,
                        ),
                    )
                }
            }
        }
    }

    suspend fun addLedger(name: String): Long =
        db.ledgerDao().insert(LedgerEntity(name = name.trim().ifBlank { "新账本" }, sortOrder = db.ledgerDao().getAll().size))

    suspend fun renameLedger(id: Long, name: String) {
        db.ledgerDao().getById(id)?.let { db.ledgerDao().update(it.copy(name = name.trim().ifBlank { it.name })) }
    }

    suspend fun deleteLedger(id: Long) {
        if (id == DefaultCatalog.DEFAULT_LEDGER_ID) return
        db.transactionDao().deleteByLedger(id)
        db.ledgerDao().deleteById(id)
    }

    suspend fun saveAccount(account: AccountEntity) {
        if (account.id == 0L) db.accountDao().insert(account) else db.accountDao().update(account)
    }

    suspend fun archiveAccount(id: Long) {
        db.accountDao().getById(id)?.let { db.accountDao().update(it.copy(archived = true)) }
    }

    suspend fun calibrate(accountId: Long, targetBalance: Double) {
        val account = db.accountDao().getById(accountId) ?: return
        val txns = db.transactionDao().getAll()
        val initial = BalanceCalculator.calibratedInitial(account, txns, targetBalance)
        db.accountDao().update(account.copy(initialBalance = initial))
    }

    suspend fun saveCategory(category: CategoryEntity) {
        if (category.id == 0L) db.categoryDao().insert(category) else db.categoryDao().update(category)
    }

    suspend fun deleteCategory(id: Long) {
        val current = db.categoryDao().getAll().find { it.id == id } ?: return
        if (current.builtin) return
        db.categoryDao().getAll().filter { it.parentId == id && !it.builtin }.forEach { db.categoryDao().deleteById(it.id) }
        db.categoryDao().deleteById(id)
    }

    suspend fun moveCategory(id: Long, delta: Int) {
        val currentCategory = db.categoryDao().getAll().find { it.id == id } ?: return
        val all = db.categoryDao().getAll().filter { it.parentId == currentCategory.parentId }.sortedBy { it.sortOrder }
        val index = all.indexOfFirst { it.id == id }
        val swapWith = all.getOrNull(index + delta) ?: return
        val current = all[index]
        db.categoryDao().update(current.copy(sortOrder = swapWith.sortOrder))
        db.categoryDao().update(swapWith.copy(sortOrder = current.sortOrder))
    }

    suspend fun setBudget(ledgerId: Long, yearMonth: String, amount: Double, category: String? = null) {
        val existing = db.budgetDao().getMonth(ledgerId, yearMonth)
            .find { (it.category ?: "") == (category ?: "") }
        if (existing == null) {
            db.budgetDao().insert(BudgetEntity(ledgerId = ledgerId, yearMonth = yearMonth, category = category, amount = amount))
        } else {
            db.budgetDao().update(existing.copy(amount = amount))
        }
    }

    suspend fun saveRule(rule: RecurringRuleEntity) {
        if (rule.id == 0L) db.recurringDao().insert(rule) else db.recurringDao().update(rule)
    }

    suspend fun deleteRule(id: Long) = db.recurringDao().deleteById(id)

    suspend fun postDueRecurring(today: LocalDate = LocalDate.now()): Int {
        val rules = db.recurringDao().getEnabled()
        val posted = db.transactionDao().getAll()
            .mapNotNull { txn -> txn.recurringRuleId?.let { it to txn.date } }
            .toSet()
        val posts = RecurringEngine.duePosts(rules, today) { ruleId, date ->
            (ruleId to date) in posted
        }
        posts.forEach { post ->
            db.transactionDao().insert(post.transaction)
            db.recurringDao().update(post.updatedRule)
        }
        return posts.size
    }

    suspend fun updateRate(code: String, rate: Double) {
        val current = db.currencyDao().get(code) ?: return
        db.currencyDao().upsert(current.copy(rateToCny = rate, updatedAt = System.currentTimeMillis()))
    }

    suspend fun accounts() = db.accountDao().getAll()
    suspend fun ledgers() = db.ledgerDao().getAll()
    suspend fun categories() = db.categoryDao().getAll()
    suspend fun budgets() = db.budgetDao().getAll()
    suspend fun rules() = db.recurringDao().getAll()
    suspend fun rates() = db.currencyDao().getAll()
    suspend fun usageObjects() = db.usageObjectDao().getAll()

    suspend fun saveUsageObject(entity: UsageObjectEntity) {
        val clean = entity.copy(name = entity.name.trim())
        if (clean.name.isBlank()) return
        val existingAll = db.usageObjectDao().getAll()
        val existing = if (clean.id != 0L) {
            existingAll.firstOrNull { it.id == clean.id }
        } else {
            existingAll.firstOrNull { it.name == clean.name }
        }
        if (existing != null) {
            if (existing.avatarPath != clean.avatarPath) {
                com.yimi.ledger.backup.AvatarStore.deleteIfLocalPhoto(existing.avatarPath)
            }
            db.usageObjectDao().update(clean.copy(id = existing.id, createdAt = existing.createdAt))
        } else {
            db.usageObjectDao().insert(clean)
        }
    }

    suspend fun deleteUsageObject(id: Long) {
        val existing = db.usageObjectDao().getAll().firstOrNull { it.id == id }
        com.yimi.ledger.backup.AvatarStore.deleteIfLocalPhoto(existing?.avatarPath)
        db.usageObjectDao().deleteById(id)
    }

    suspend fun replaceAll(
        ledgers: List<LedgerEntity>,
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        budgets: List<BudgetEntity>,
        rules: List<RecurringRuleEntity>,
        rates: List<CurrencyRateEntity>,
        usageObjects: List<UsageObjectEntity> = emptyList(),
    ) {
        db.ledgerDao().deleteAll()
        db.accountDao().deleteAll()
        db.categoryDao().deleteAll()
        db.budgetDao().deleteAll()
        db.recurringDao().deleteAll()
        db.currencyDao().deleteAll()
        db.usageObjectDao().deleteAll()
        ledgers.forEach { db.ledgerDao().insert(it) }
        accounts.forEach { db.accountDao().insert(it) }
        categories.forEach { db.categoryDao().insert(it) }
        budgets.forEach { db.budgetDao().insert(it) }
        rules.forEach { db.recurringDao().insert(it) }
        rates.forEach { db.currencyDao().upsert(it) }
        usageObjects.forEach { db.usageObjectDao().insert(it) }
        ensureReady()
    }
}
