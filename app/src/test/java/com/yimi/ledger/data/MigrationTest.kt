package com.yimi.ledger.data

import android.content.Context
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.yimi.ledger.data.db.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {
    @Test
    fun migrateV1TransactionsIntoDefaultLedgerAndCashAccount() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("migrate_test.db")
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("migrate_test.db")
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS transactions (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                amount REAL NOT NULL,
                                type TEXT NOT NULL,
                                category TEXT NOT NULL,
                                date TEXT NOT NULL,
                                note TEXT NOT NULL,
                                rawText TEXT,
                                createdAt INTEGER NOT NULL
                            )
                            """.trimIndent(),
                        )
                    }
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        helper.writableDatabase.execSQL(
            "INSERT INTO transactions (amount, type, category, date, note, rawText, createdAt) VALUES (25, 'expense', '交通', '2026-12-22', '打车', '打车25', 1)",
        )
        AppDatabase.MIGRATION_1_2.migrate(helper.writableDatabase)
        helper.writableDatabase.query("SELECT note, ledgerId, accountId, currency FROM transactions").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("打车", cursor.getString(0))
            assertEquals(1, cursor.getInt(1))
            assertEquals(3, cursor.getInt(2))
            assertEquals("CNY", cursor.getString(3))
        }
        helper.writableDatabase.query("SELECT name FROM ledgers").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("日常账本", cursor.getString(0))
        }
        helper.close()
    }

    @Test
    fun migrateV5UsageObjectsAddsAvatarPathColumn() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("migrate_v5_v6.db")
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("migrate_v5_v6.db")
                .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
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
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        helper.writableDatabase.execSQL(
            "INSERT INTO usage_objects (name, sortOrder, createdAt) VALUES ('儿子', 0, 1)",
        )
        AppDatabase.MIGRATION_5_6.migrate(helper.writableDatabase)
        helper.writableDatabase.query("SELECT name, avatarPath FROM usage_objects").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("儿子", cursor.getString(0))
            assertTrue(cursor.isNull(1))
        }
        helper.close()
    }
}
