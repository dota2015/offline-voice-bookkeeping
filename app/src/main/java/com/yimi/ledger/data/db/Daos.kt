package com.yimi.ledger.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LedgerEntity): Long

    @Update
    suspend fun update(entity: LedgerEntity)

    @Query("SELECT * FROM ledgers WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<LedgerEntity>>

    @Query("SELECT * FROM ledgers ORDER BY sortOrder, id")
    suspend fun getAll(): List<LedgerEntity>

    @Query("SELECT * FROM ledgers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LedgerEntity?

    @Query("DELETE FROM ledgers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM ledgers")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM ledgers")
    suspend fun count(): Int
}

@Dao
interface AccountDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AccountEntity): Long

    @Update
    suspend fun update(entity: AccountEntity)

    @Query("SELECT * FROM accounts WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder, id")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): AccountEntity?

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun count(): Int
}

@Dao
interface CategoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CategoryEntity): Long

    @Update
    suspend fun update(entity: CategoryEntity)

    @Query("SELECT * FROM categories ORDER BY type, sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY type, sortOrder, id")
    suspend fun getAll(): List<CategoryEntity>

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int
}

@Dao
interface BudgetDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BudgetEntity): Long

    @Update
    suspend fun update(entity: BudgetEntity)

    @Query("SELECT * FROM budgets WHERE ledgerId = :ledgerId AND yearMonth = :yearMonth")
    fun observeMonth(ledgerId: Long, yearMonth: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE ledgerId = :ledgerId AND yearMonth = :yearMonth")
    suspend fun getMonth(ledgerId: Long, yearMonth: String): List<BudgetEntity>

    @Query("SELECT * FROM budgets")
    suspend fun getAll(): List<BudgetEntity>

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM budgets")
    suspend fun deleteAll()
}

@Dao
interface RecurringDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecurringRuleEntity): Long

    @Update
    suspend fun update(entity: RecurringRuleEntity)

    @Query("SELECT * FROM recurring_rules WHERE ledgerId = :ledgerId ORDER BY id DESC")
    fun observeLedger(ledgerId: Long): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules WHERE enabled = 1")
    suspend fun getEnabled(): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules")
    suspend fun getAll(): List<RecurringRuleEntity>

    @Query("DELETE FROM recurring_rules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_rules")
    suspend fun deleteAll()
}

@Dao
interface CurrencyDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CurrencyRateEntity)

    @Query("SELECT * FROM currency_rates ORDER BY code")
    fun observeAll(): Flow<List<CurrencyRateEntity>>

    @Query("SELECT * FROM currency_rates ORDER BY code")
    suspend fun getAll(): List<CurrencyRateEntity>

    @Query("SELECT * FROM currency_rates WHERE code = :code LIMIT 1")
    suspend fun get(code: String): CurrencyRateEntity?

    @Query("DELETE FROM currency_rates")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM currency_rates")
    suspend fun count(): Int
}

@Dao
interface UsageObjectDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: UsageObjectEntity): Long

    @Update
    suspend fun update(entity: UsageObjectEntity)

    @Query("SELECT * FROM usage_objects ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<UsageObjectEntity>>

    @Query("SELECT * FROM usage_objects ORDER BY sortOrder, id")
    suspend fun getAll(): List<UsageObjectEntity>

    @Query("DELETE FROM usage_objects WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM usage_objects")
    suspend fun deleteAll()
}
