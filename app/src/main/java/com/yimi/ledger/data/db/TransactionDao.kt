package com.yimi.ledger.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class TypeTotal(
    val type: String,
    val total: Double,
)

data class CategoryTotal(
    val category: String,
    val type: String,
    val total: Double,
    val count: Int,
)

data class DimensionTotal(
    val label: String,
    val type: String,
    val total: Double,
    val count: Int,
)

data class DailyTotal(
    val date: String,
    val expense: Double,
    val income: Double,
)

data class MonthTotal(
    val month: String,
    val expense: Double,
    val income: Double,
)

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<TransactionEntity>): List<Long>

    @Update
    suspend fun update(entity: TransactionEntity)

    @Delete
    suspend fun delete(entity: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE ledgerId = :ledgerId AND date LIKE :monthPrefix || '%'
        ORDER BY date DESC, createdAt DESC
        """,
    )
    fun observeMonth(ledgerId: Long, monthPrefix: String): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE ledgerId = :ledgerId AND date >= :startDate AND date <= :endDate AND pendingPost = 0
          AND type != 'transfer'
        ORDER BY date DESC, createdAt DESC
        """,
    )
    fun observeInDateRange(ledgerId: Long, startDate: String, endDate: String): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT type, COALESCE(SUM(amount), 0) AS total
        FROM transactions
        WHERE ledgerId = :ledgerId AND date LIKE :monthPrefix || '%' AND pendingPost = 0
        GROUP BY type
        """,
    )
    fun observeMonthlyTotals(ledgerId: Long, monthPrefix: String): Flow<List<TypeTotal>>

    @Query(
        """
        SELECT category, type, COALESCE(SUM(amount), 0) AS total, COUNT(*) AS count
        FROM transactions
        WHERE ledgerId = :ledgerId AND date LIKE :monthPrefix || '%' AND pendingPost = 0
          AND type != 'transfer'
        GROUP BY category, type
        ORDER BY total DESC
        """,
    )
    fun observeCategoryBreakdown(ledgerId: Long, monthPrefix: String): Flow<List<CategoryTotal>>

    @Query(
        """
        SELECT date,
               COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) AS expense,
               COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0) AS income
        FROM transactions
        WHERE ledgerId = :ledgerId AND date LIKE :monthPrefix || '%' AND pendingPost = 0
        GROUP BY date
        ORDER BY date ASC
        """,
    )
    fun observeDailyTrend(ledgerId: Long, monthPrefix: String): Flow<List<DailyTotal>>

    @Query(
        """
        SELECT substr(date, 1, 7) AS month,
               COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) AS expense,
               COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0) AS income
        FROM transactions
        WHERE ledgerId = :ledgerId AND date LIKE :yearPrefix || '%' AND pendingPost = 0
        GROUP BY substr(date, 1, 7)
        ORDER BY month ASC
        """,
    )
    fun observeYearMonthly(ledgerId: Long, yearPrefix: String): Flow<List<MonthTotal>>

    @Query(
        """
        SELECT category, type, COALESCE(SUM(amount), 0) AS total, COUNT(*) AS count
        FROM transactions
        WHERE ledgerId = :ledgerId AND date LIKE :yearPrefix || '%' AND pendingPost = 0
          AND type != 'transfer'
        GROUP BY category, type
        ORDER BY total DESC
        """,
    )
    fun observeYearCategoryBreakdown(ledgerId: Long, yearPrefix: String): Flow<List<CategoryTotal>>

    @Query(
        """
        SELECT COALESCE(NULLIF(detailCategory, ''), '待归类') AS label, type,
               COALESCE(SUM(amount), 0) AS total, COUNT(*) AS count
        FROM transactions
        WHERE ledgerId = :ledgerId AND date LIKE :monthPrefix || '%' AND pendingPost = 0
          AND type != 'transfer'
        GROUP BY label, type
        ORDER BY total DESC
        """,
    )
    fun observeDetailBreakdown(ledgerId: Long, monthPrefix: String): Flow<List<DimensionTotal>>

    @Query(
        """
        SELECT COALESCE(NULLIF(subcategory, ''), '自己') AS label, type,
               COALESCE(SUM(amount), 0) AS total, COUNT(*) AS count
        FROM transactions
        WHERE ledgerId = :ledgerId AND date LIKE :monthPrefix || '%' AND pendingPost = 0
          AND type != 'transfer'
        GROUP BY label, type
        ORDER BY total DESC
        """,
    )
    fun observeUsageObjectBreakdown(ledgerId: Long, monthPrefix: String): Flow<List<DimensionTotal>>

    @Query(
        """
        SELECT COALESCE(NULLIF(detailCategory, ''), '待归类') AS label, type,
               COALESCE(SUM(amount), 0) AS total, COUNT(*) AS count
        FROM transactions
        WHERE ledgerId = :ledgerId AND date LIKE :yearPrefix || '%' AND pendingPost = 0
          AND type != 'transfer'
        GROUP BY label, type
        ORDER BY total DESC
        """,
    )
    fun observeYearDetailBreakdown(ledgerId: Long, yearPrefix: String): Flow<List<DimensionTotal>>

    @Query(
        """
        SELECT COALESCE(NULLIF(subcategory, ''), '自己') AS label, type,
               COALESCE(SUM(amount), 0) AS total, COUNT(*) AS count
        FROM transactions
        WHERE ledgerId = :ledgerId AND date LIKE :yearPrefix || '%' AND pendingPost = 0
          AND type != 'transfer'
        GROUP BY label, type
        ORDER BY total DESC
        """,
    )
    fun observeYearUsageObjectBreakdown(ledgerId: Long, yearPrefix: String): Flow<List<DimensionTotal>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE ledgerId = :ledgerId AND (
            note LIKE '%' || :query || '%'
            OR category LIKE '%' || :query || '%'
            OR IFNULL(rawText, '') LIKE '%' || :query || '%'
        )
        ORDER BY date DESC, createdAt DESC
        """,
    )
    fun search(ledgerId: Long, query: String): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT COALESCE(SUM(amount), 0) FROM transactions
        WHERE type = 'expense' AND date = :date AND pendingPost = 0
        """,
    )
    fun observeDayExpense(date: String): Flow<Double>

    @Query(
        """
        SELECT COALESCE(SUM(amount), 0) FROM transactions
        WHERE type = 'expense' AND date LIKE :monthPrefix || '%' AND pendingPost = 0
        """,
    )
    fun observeMonthExpense(monthPrefix: String): Flow<Double>

    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE ledgerId = :ledgerId")
    suspend fun getByLedger(ledgerId: Long): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE recurringRuleId = :ruleId AND date = :date")
    suspend fun countPosted(ruleId: Long, date: String): Int

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query("DELETE FROM transactions WHERE ledgerId = :ledgerId")
    suspend fun deleteByLedger(ledgerId: Long)
}
