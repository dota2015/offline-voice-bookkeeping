package com.yimi.ledger.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.yimi.ledger.data.DefaultCatalog

@Database(
    entities = [
        TransactionEntity::class,
        LedgerEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        RecurringRuleEntity::class,
        CurrencyRateEntity::class,
        UsageObjectEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringDao(): RecurringDao
    abstract fun currencyDao(): CurrencyDao
    abstract fun usageObjectDao(): UsageObjectDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN ledgerId INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE transactions ADD COLUMN accountId INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN targetAccountId INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN subcategory TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN reimburseStatus TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN debtKind TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN debtSettled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN currency TEXT NOT NULL DEFAULT 'CNY'")
                db.execSQL("ALTER TABLE transactions ADD COLUMN originalAmount REAL")
                db.execSQL("ALTER TABLE transactions ADD COLUMN fxRate REAL NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE transactions ADD COLUMN attachmentPath TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN recurringRuleId INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN pendingPost INTEGER NOT NULL DEFAULT 0")
                createNewTables(db)
                seedDefaults(db)
                db.execSQL("UPDATE transactions SET accountId = 3 WHERE accountId IS NULL")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN detailCategory TEXT")
                seedRootCategories(db)
                seedSubcategories(db)
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS usage_objects (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DELETE FROM categories")
                seedRootCategories(db)
                seedSubcategories(db)
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE usage_objects ADD COLUMN avatarPath TEXT")
            }
        }

        fun get(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "yimi_ledger.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            seedDefaults(db)
                        }
                    })
                    .build()
                    .also { instance = it }
            }
        }

        fun resetInstanceForTests() {
            instance?.close()
            instance = null
        }

        fun createNewTables(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS ledgers (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    archived INTEGER NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS accounts (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    kind TEXT NOT NULL,
                    initialBalance REAL NOT NULL,
                    creditLimit REAL,
                    billDay INTEGER,
                    repayDay INTEGER,
                    archived INTEGER NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS categories (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    type TEXT NOT NULL,
                    parentId INTEGER,
                    icon TEXT NOT NULL,
                    color TEXT NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    builtin INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS budgets (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    ledgerId INTEGER NOT NULL,
                    yearMonth TEXT NOT NULL,
                    category TEXT,
                    amount REAL NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS recurring_rules (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    ledgerId INTEGER NOT NULL,
                    kind TEXT NOT NULL,
                    type TEXT NOT NULL,
                    amount REAL NOT NULL,
                    category TEXT NOT NULL,
                    accountId INTEGER,
                    note TEXT NOT NULL,
                    frequency TEXT NOT NULL,
                    dayOfMonth INTEGER,
                    dayOfWeek INTEGER,
                    totalAmount REAL,
                    totalPeriods INTEGER,
                    postedPeriods INTEGER NOT NULL,
                    installmentAmount REAL,
                    nextDate TEXT NOT NULL,
                    lastPostedKey TEXT,
                    autoPost INTEGER NOT NULL,
                    enabled INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS currency_rates (
                    code TEXT NOT NULL PRIMARY KEY,
                    name TEXT NOT NULL,
                    rateToCny REAL NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
                """.trimIndent(),
            )
        }

        fun seedDefaults(db: SupportSQLiteDatabase) {
            val now = System.currentTimeMillis()
            db.execSQL(
                "INSERT OR IGNORE INTO ledgers (id, name, archived, sortOrder, createdAt) VALUES (1, '${DefaultCatalog.DEFAULT_LEDGER_NAME}', 0, 0, $now)",
            )
            DefaultCatalog.accounts(now).forEach { account ->
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO accounts
                    (id, name, kind, initialBalance, creditLimit, billDay, repayDay, archived, sortOrder, createdAt)
                    VALUES (${account.id}, '${account.name}', '${account.kind}', ${account.initialBalance},
                    ${account.creditLimit ?: "NULL"}, ${account.billDay ?: "NULL"}, ${account.repayDay ?: "NULL"},
                    0, ${account.sortOrder}, $now)
                    """.trimIndent(),
                )
            }
            seedRootCategories(db)
            seedSubcategories(db)
            DefaultCatalog.currencies(now).forEach { rate ->
                db.execSQL(
                    "INSERT OR IGNORE INTO currency_rates (code, name, rateToCny, updatedAt) VALUES ('${rate.code}', '${rate.name}', ${rate.rateToCny}, $now)",
                )
            }
        }

        private fun seedRootCategories(db: SupportSQLiteDatabase) {
            DefaultCatalog.categories().filter { it.parentId == null }.forEach { category ->
                db.execSQL(
                    """
                    INSERT INTO categories (name, type, parentId, icon, color, sortOrder, builtin)
                    SELECT '${category.name}', '${category.type}', NULL, '${category.icon}', '${category.color}', ${category.sortOrder}, 1
                    WHERE NOT EXISTS (
                        SELECT 1 FROM categories WHERE name = '${category.name}' AND type = '${category.type}' AND parentId IS NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        private fun seedSubcategories(db: SupportSQLiteDatabase) {
            val colors = mapOf(
                "餐饮" to "#D97706", "交通" to "#0284C7", "购物" to "#E11D48", "居住" to "#4F46E5",
                "通讯" to "#0891B2", "娱乐" to "#7C3AED", "医疗" to "#0D9488", "金融保险" to "#7E9B55",
            )
            DefaultCatalog.subcategories().forEach { (parentName, children) ->
                val parent = db.query(
                    "SELECT id, type FROM categories WHERE name = ? AND parentId IS NULL LIMIT 1",
                    arrayOf(parentName),
                ).use { cursor ->
                    if (!cursor.moveToFirst()) null else cursor.getLong(0) to cursor.getString(1)
                } ?: return@forEach
                children.forEachIndexed { index, child ->
                    db.execSQL(
                        """
                        INSERT INTO categories (name, type, parentId, icon, color, sortOrder, builtin)
                        SELECT ?, ?, ?, 'other', ?, ?, 1
                        WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = ? AND parentId = ?)
                        """.trimIndent(),
                        arrayOf(child, parent.second, parent.first, colors[parentName] ?: "#A68C78", index, child, parent.first),
                    )
                }
            }
        }
    }
}
