package com.yimi.ledger.data.repo

import com.yimi.ledger.data.db.TransactionDao
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.data.model.ParsedTransaction
import kotlinx.coroutines.flow.Flow

class TransactionRepository(private val dao: TransactionDao) {
    fun observeMonth(monthPrefix: String) = dao.observeMonth(monthPrefix)
    fun observeMonthlyTotals(monthPrefix: String) = dao.observeMonthlyTotals(monthPrefix)
    fun observeCategoryBreakdown(monthPrefix: String) = dao.observeCategoryBreakdown(monthPrefix)
    fun observeDailyTrend(monthPrefix: String) = dao.observeDailyTrend(monthPrefix)
    fun search(query: String) = dao.search(query)
    fun observeAll() = dao.observeAll()
    fun observeDayExpense(date: String): Flow<Double> = dao.observeDayExpense(date)
    fun observeMonthExpense(monthPrefix: String): Flow<Double> = dao.observeMonthExpense(monthPrefix)

    suspend fun insertParsed(items: List<ParsedTransaction>, rawText: String?): List<Long> {
        val now = System.currentTimeMillis()
        val entities = items.map {
            TransactionEntity(
                amount = it.amount,
                type = it.type,
                category = it.category,
                date = it.date,
                note = it.note,
                rawText = rawText,
                createdAt = now,
            )
        }
        return dao.insertAll(entities)
    }

    suspend fun insert(entity: TransactionEntity) = dao.insert(entity)
    suspend fun update(entity: TransactionEntity) = dao.update(entity)
    suspend fun delete(entity: TransactionEntity) = dao.delete(entity)
    suspend fun deleteById(id: Long) = dao.deleteById(id)
    suspend fun getById(id: Long) = dao.getById(id)
    suspend fun getAll() = dao.getAll()
    suspend fun replaceAll(entities: List<TransactionEntity>) {
        dao.deleteAll()
        if (entities.isNotEmpty()) dao.insertAll(entities)
    }
}
