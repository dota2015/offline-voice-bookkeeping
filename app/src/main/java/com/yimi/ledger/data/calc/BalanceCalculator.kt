package com.yimi.ledger.data.calc

import com.yimi.ledger.data.db.AccountEntity
import com.yimi.ledger.data.db.AccountKind
import com.yimi.ledger.data.db.DebtKind
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.data.model.Categories

data class AccountBalance(
    val account: AccountEntity,
    val balance: Double,
)

data class AssetOverview(
    val netWorth: Double,
    val totalAssets: Double,
    val totalLiabilities: Double,
    val accounts: List<AccountBalance>,
)

object BalanceCalculator {
    fun overview(accounts: List<AccountEntity>, transactions: List<TransactionEntity>): AssetOverview {
        val posted = transactions.filter { !it.pendingPost }
        val balances = accounts.filter { !it.archived }.map { account ->
            AccountBalance(account, balanceOf(account, posted))
        }
        var assets = 0.0
        var liabilities = 0.0
        balances.forEach { item ->
            when (item.account.kind) {
                AccountKind.CREDIT -> liabilities += item.balance.coerceAtLeast(0.0)
                AccountKind.DEBT -> {
                    if (item.account.name.contains("借出") || item.balance >= 0 && item.account.name != "借入") {
                        if (item.account.name == "借入") liabilities += (-item.balance).coerceAtLeast(item.balance.coerceAtLeast(0.0))
                        else assets += item.balance.coerceAtLeast(0.0)
                    } else {
                        liabilities += item.balance.coerceAtLeast(0.0)
                    }
                }
                else -> {
                    if (item.balance >= 0) assets += item.balance else liabilities += -item.balance
                }
            }
        }
        // Recalculate debt more clearly.
        val lend = balances.find { it.account.name == "借出" }?.balance ?: 0.0
        val borrow = balances.find { it.account.name == "借入" }?.balance ?: 0.0
        assets = balances.filter { it.account.kind == AccountKind.FUND }.sumOf { it.balance.coerceAtLeast(0.0) } + lend.coerceAtLeast(0.0)
        liabilities = balances.filter { it.account.kind == AccountKind.CREDIT }.sumOf { it.balance.coerceAtLeast(0.0) } +
            borrow.coerceAtLeast(0.0) +
            balances.filter { it.account.kind == AccountKind.FUND }.sumOf { (-it.balance).coerceAtLeast(0.0) }
        return AssetOverview(
            netWorth = assets - liabilities,
            totalAssets = assets,
            totalLiabilities = liabilities,
            accounts = balances,
        )
    }

    fun balanceOf(account: AccountEntity, transactions: List<TransactionEntity>): Double {
        var balance = account.initialBalance
        transactions.forEach { txn ->
            balance += deltaFor(account, txn)
        }
        return balance
    }

    fun deltaFor(account: AccountEntity, txn: TransactionEntity): Double {
        val amount = txn.amount
        val credit = account.kind == AccountKind.CREDIT
        val debtLend = account.name == "借出"
        val debtBorrow = account.name == "借入"
        return when {
            txn.debtKind == DebtKind.LEND && debtLend -> amount
            txn.debtKind == DebtKind.LEND && txn.accountId == account.id -> -amount
            txn.debtKind == DebtKind.BORROW && debtBorrow -> amount
            txn.debtKind == DebtKind.BORROW && txn.accountId == account.id -> amount
            txn.debtSettled && txn.debtKind == DebtKind.LEND && debtLend -> -amount
            txn.debtSettled && txn.debtKind == DebtKind.BORROW && debtBorrow -> -amount
            txn.type == Categories.TYPE_TRANSFER && txn.accountId == account.id -> if (credit) amount else -amount
            txn.type == Categories.TYPE_TRANSFER && txn.targetAccountId == account.id -> if (credit) -amount else amount
            txn.accountId != account.id -> 0.0
            txn.type == Categories.TYPE_EXPENSE -> if (credit) amount else -amount
            txn.type == Categories.TYPE_INCOME -> if (credit) -amount else amount
            else -> 0.0
        }
    }

    fun calibratedInitial(account: AccountEntity, transactions: List<TransactionEntity>, targetBalance: Double): Double {
        val currentWithoutInitial = balanceOf(account.copy(initialBalance = 0.0), transactions)
        return targetBalance - currentWithoutInitial
    }
}
