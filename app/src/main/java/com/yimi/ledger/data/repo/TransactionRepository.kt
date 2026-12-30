package com.yimi.ledger.data.repo

import com.yimi.ledger.data.DefaultCatalog
import com.yimi.ledger.data.calc.CurrencyConverter
import com.yimi.ledger.data.db.AccountDao
import com.yimi.ledger.data.db.TransactionDao
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.data.model.ParsedTransaction
import kotlinx.coroutines.flow.Flow

class TransactionRepository(
    private val dao: TransactionDao,
    private val accountDao: AccountDao? = null,
    private val currencyLookup: (suspend () -> List<com.yimi.ledger.data.db.CurrencyRateEntity>)? = null,
) {
    fun observeMonth(monthPrefix: String, ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID) =
        dao.observeMonth(ledgerId, monthPrefix)

    fun observeInDateRange(
        startDate: String,
        endDate: String,
        ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID,
    ) = dao.observeInDateRange(ledgerId, startDate, endDate)

    fun observeMonthlyTotals(monthPrefix: String, ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID) =
        dao.observeMonthlyTotals(ledgerId, monthPrefix)

    fun observeCategoryBreakdown(monthPrefix: String, ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID) =
        dao.observeCategoryBreakdown(ledgerId, monthPrefix)

    fun observeDailyTrend(monthPrefix: String, ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID) =
        dao.observeDailyTrend(ledgerId, monthPrefix)

    fun observeYearMonthly(yearPrefix: String, ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID) =
        dao.observeYearMonthly(ledgerId, yearPrefix)

    fun observeYearCategoryBreakdown(yearPrefix: String, ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID) =
        dao.observeYearCategoryBreakdown(ledgerId, yearPrefix)
    fun observeDetailBreakdown(monthPrefix: String, ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID) =
        dao.observeDetailBreakdown(ledgerId, monthPrefix)
    fun observeUsageObjectBreakdown(monthPrefix: String, ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID) =
        dao.observeUsageObjectBreakdown(ledgerId, monthPrefix)
    fun observeYearDetailBreakdown(yearPrefix: String, ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID) =
        dao.observeYearDetailBreakdown(ledgerId, yearPrefix)
    fun observeYearUsageObjectBreakdown(yearPrefix: String, ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID) =
        dao.observeYearUsageObjectBreakdown(ledgerId, yearPrefix)

    fun search(query: String, ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID) = dao.search(ledgerId, query)
    fun observeAll() = dao.observeAll()
    fun observeDayExpense(date: String): Flow<Double> = dao.observeDayExpense(date)
    fun observeMonthExpense(monthPrefix: String): Flow<Double> = dao.observeMonthExpense(monthPrefix)

    suspend fun insertParsed(
        items: List<ParsedTransaction>,
        rawText: String?,
        ledgerId: Long = DefaultCatalog.DEFAULT_LEDGER_ID,
    ): List<Long> {
        val now = System.currentTimeMillis()
        val rates = currencyLookup?.invoke().orEmpty()
        val entities = items.map { rawItem ->
            val item = rawItem.sanitized()
            val accountId = resolveAccountId(item.account)
            val targetId = resolveAccountId(item.targetAccount)
            val rate = CurrencyConverter.rateOf(item.currency, rates)
            val original = item.amount
            val cny = CurrencyConverter.toCny(original, item.currency, rates)
            TransactionEntity(
                amount = cny,
                type = item.type,
                category = item.category,
                date = item.date,
                note = item.note,
                rawText = rawText,
                createdAt = now,
                ledgerId = ledgerId,
                accountId = accountId,
                targetAccountId = targetId,
                subcategory = item.subcategory,
                detailCategory = item.detailCategory,
                reimburseStatus = item.reimburseStatus,
                debtKind = item.debtKind,
                currency = item.currency,
                originalAmount = original,
                fxRate = rate,
                attachmentPath = item.attachmentPath,
            )
        }
        return dao.insertAll(entities)
    }

    suspend fun insert(entity: TransactionEntity) = dao.insert(entity)
    suspend fun update(entity: TransactionEntity) = dao.update(
        entity.copy(
            subcategory = entity.subcategory?.trim()?.ifBlank { "自己" } ?: "自己",
            detailCategory = entity.detailCategory?.trim()?.ifBlank { "待归类" } ?: "待归类",
        ),
    )
    suspend fun delete(entity: TransactionEntity) = dao.delete(entity)
    suspend fun deleteById(id: Long) = dao.deleteById(id)
    suspend fun getById(id: Long) = dao.getById(id)
    suspend fun getAll() = dao.getAll()
    suspend fun getByLedger(ledgerId: Long) = dao.getByLedger(ledgerId)
    suspend fun countPosted(ruleId: Long, date: String) = dao.countPosted(ruleId, date)
    suspend fun replaceAll(entities: List<TransactionEntity>) {
        dao.deleteAll()
        if (entities.isNotEmpty()) dao.insertAll(entities)
    }

    private suspend fun resolveAccountId(name: String?): Long? {
        if (name.isNullOrBlank()) return accountDao?.getByName("现金")?.id ?: 3L
        return accountDao?.getByName(name)?.id
            ?: accountDao?.getAll()?.find { it.name.contains(name) || name.contains(it.name) }?.id
    }
}
