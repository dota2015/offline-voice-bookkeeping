package com.yimi.ledger.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.yimi.ledger.data.calc.BalanceCalculator
import com.yimi.ledger.data.calc.BudgetCalculator
import com.yimi.ledger.data.calc.CurrencyConverter
import com.yimi.ledger.data.calc.RecurringEngine
import com.yimi.ledger.data.db.AccountEntity
import com.yimi.ledger.data.db.AccountKind
import com.yimi.ledger.data.db.AppDatabase
import com.yimi.ledger.data.db.BudgetEntity
import com.yimi.ledger.data.db.RecurringFrequency
import com.yimi.ledger.data.db.RecurringKind
import com.yimi.ledger.data.db.RecurringRuleEntity
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.nlp.AccountResolver
import com.yimi.ledger.nlp.L1RegexParser
import com.yimi.ledger.nlp.L1Result
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LedgerCoreTest {
    @Test
    fun transferUpdatesBothAccountBalances() {
        val card = AccountEntity(4, "储蓄卡", AccountKind.FUND, initialBalance = 1000.0)
        val wechat = AccountEntity(1, "微信", AccountKind.FUND, initialBalance = 100.0)
        val txns = listOf(
            TransactionEntity(
                amount = 200.0,
                type = "transfer",
                category = "转账",
                date = "2026-12-23",
                note = "储蓄卡到微信",
                rawText = null,
                accountId = 4,
                targetAccountId = 1,
            ),
        )
        assertEquals(800.0, BalanceCalculator.balanceOf(card, txns), 0.001)
        assertEquals(300.0, BalanceCalculator.balanceOf(wechat, txns), 0.001)
        val overview = BalanceCalculator.overview(listOf(card, wechat), txns)
        assertEquals(1100.0, overview.netWorth, 0.001)
    }

    @Test
    fun budgetRemainingAndDailyAvailable() {
        val snap = BudgetCalculator.snapshot(
            budgets = listOf(BudgetEntity(ledgerId = 1, yearMonth = "2026-12", amount = 3100.0)),
            monthExpense = 1000.0,
            categorySpent = emptyMap(),
            today = LocalDate.of(2026, 12, 23),
        )!!
        assertEquals(2100.0, snap.remaining, 0.001)
        assertEquals(2100.0 / 9.0, snap.dailyAvailable, 0.001)
        assertTrue(!snap.overspent)
    }

    @Test
    fun recurringDoesNotDuplicateSameDay() {
        val rule = RecurringRuleEntity(
            id = 9,
            ledgerId = 1,
            kind = RecurringKind.RECURRING,
            type = "expense",
            amount = 30.0,
            category = "居住",
            note = "会员",
            frequency = RecurringFrequency.MONTHLY,
            nextDate = "2026-12-01",
        )
        val first = RecurringEngine.duePosts(listOf(rule), LocalDate.of(2026, 12, 23))
        assertEquals(1, first.size)
        val again = RecurringEngine.duePosts(listOf(first.first().updatedRule), LocalDate.of(2026, 12, 23))
        assertTrue(again.isEmpty())
    }

    @Test
    fun voiceRecognizesAccountsAndTransfers() {
        val parser = L1RegexParser()
        val today = LocalDate.of(2026, 12, 23)
        val wechat = (parser.parse("微信花了25", today) as L1Result.Hit).items.single()
        assertEquals("微信", wechat.account)
        assertEquals(25.0, wechat.amount, 0.001)
        val transfer = AccountResolver.resolve(
            "支付宝转银行卡 500",
            (parser.parse("支付宝转银行卡 500", today) as L1Result.Hit).items.single(),
        )
        assertEquals("transfer", transfer.type)
        assertEquals("支付宝", transfer.account)
        assertEquals("储蓄卡", transfer.targetAccount)
    }

    @Test
    fun currencyConvertsWithOfflineRates() {
        val rates = DefaultCatalog.currencies()
        assertEquals(72.0, CurrencyConverter.toCny(10.0, "USD", rates), 0.001)
    }

    @Test
    fun roomSeedsDefaultsAndKeepsInsertedRows() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        db.ledgerDao().insert(DefaultCatalog.ledger())
        DefaultCatalog.accounts().forEach { db.accountDao().insert(it) }
        db.transactionDao().insert(
            TransactionEntity(amount = 18.0, type = "expense", category = "餐饮", date = "2026-12-23", note = "咖啡", rawText = "咖啡18"),
        )
        assertEquals("日常账本", db.ledgerDao().getAll().single().name)
        assertTrue(db.accountDao().getAll().any { it.name == "微信" })
        assertEquals(1, db.transactionDao().getAll().size)
        db.close()
    }
}
