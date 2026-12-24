package com.yimi.ledger.data

import com.yimi.ledger.data.db.AccountEntity
import com.yimi.ledger.data.db.AccountKind
import com.yimi.ledger.data.db.CategoryEntity
import com.yimi.ledger.data.db.CurrencyRateEntity
import com.yimi.ledger.data.db.LedgerEntity
import com.yimi.ledger.data.model.Categories

object DefaultCatalog {
    const val DEFAULT_LEDGER_ID = 1L
    const val DEFAULT_LEDGER_NAME = "日常账本"

    fun ledger(now: Long = System.currentTimeMillis()) = LedgerEntity(
        id = DEFAULT_LEDGER_ID,
        name = DEFAULT_LEDGER_NAME,
        sortOrder = 0,
        createdAt = now,
    )

    fun accounts(now: Long = System.currentTimeMillis()) = listOf(
        AccountEntity(1, "微信", AccountKind.FUND, sortOrder = 0, createdAt = now),
        AccountEntity(2, "支付宝", AccountKind.FUND, sortOrder = 1, createdAt = now),
        AccountEntity(3, "现金", AccountKind.FUND, sortOrder = 2, createdAt = now),
        AccountEntity(4, "储蓄卡", AccountKind.FUND, sortOrder = 3, createdAt = now),
        AccountEntity(5, "信用卡", AccountKind.CREDIT, creditLimit = 20000.0, billDay = 5, repayDay = 25, sortOrder = 4, createdAt = now),
        AccountEntity(6, "花呗", AccountKind.CREDIT, creditLimit = 8000.0, billDay = 1, repayDay = 10, sortOrder = 5, createdAt = now),
        AccountEntity(7, "借出", AccountKind.DEBT, sortOrder = 6, createdAt = now),
        AccountEntity(8, "借入", AccountKind.DEBT, sortOrder = 7, createdAt = now),
    )

    fun categories(): List<CategoryEntity> {
        val expense = listOf(
            Triple("餐饮", "food", "#D97706"),
            Triple("交通", "bus", "#0284C7"),
            Triple("购物", "bag", "#E11D48"),
            Triple("娱乐", "game", "#7C3AED"),
            Triple("居住", "home", "#4F46E5"),
            Triple("医疗", "med", "#0D9488"),
            Triple("通讯", "phone", "#0891B2"),
            Triple("其他", "other", "#6B7280"),
            Triple("学习教育", "book", "#B48752"),
            Triple("人情往来", "gift", "#F06B57"),
            Triple("美容美发", "beauty", "#CB8F76"),
            Triple("母婴亲子", "baby", "#F39A32"),
            Triple("宠物", "pet", "#8EAC45"),
            Triple("金融保险", "wallet", "#7E9B55"),
        )
        val income = listOf(
            Triple("工资", "work", "#059669"),
            Triple("兼职", "work", "#059669"),
            Triple("红包", "gift", "#E11D48"),
            Triple("理财", "wallet", "#0284C7"),
            Triple("其他", "other", "#6B7280"),
            Triple("经营收入", "wallet", "#0284C7"),
            Triple("报销退款", "wallet", "#059669"),
            Triple("红包礼金", "gift", "#E11D48"),
            Triple("其他收入", "other", "#6B7280"),
        )
        val rows = mutableListOf<CategoryEntity>()
        expense.forEachIndexed { index, (name, icon, color) ->
            rows += CategoryEntity(name = name, type = Categories.TYPE_EXPENSE, icon = icon, color = color, sortOrder = index, builtin = true)
        }
        income.forEachIndexed { index, (name, icon, color) ->
            rows += CategoryEntity(name = name, type = Categories.TYPE_INCOME, icon = icon, color = color, sortOrder = index, builtin = true)
        }
        rows += CategoryEntity(name = "转账", type = Categories.TYPE_TRANSFER, icon = "transfer", color = "#6B7280", sortOrder = 0, builtin = true)
        return rows
    }

    fun subcategories(): Map<String, List<String>> = Categories.SUBCATEGORIES

    fun currencies(now: Long = System.currentTimeMillis()) = listOf(
        CurrencyRateEntity("CNY", "人民币", 1.0, now),
        CurrencyRateEntity("USD", "美元", 7.20, now),
        CurrencyRateEntity("HKD", "港币", 0.92, now),
        CurrencyRateEntity("JPY", "日元", 0.048, now),
        CurrencyRateEntity("EUR", "欧元", 7.80, now),
        CurrencyRateEntity("GBP", "英镑", 9.10, now),
        CurrencyRateEntity("KRW", "韩元", 0.0052, now),
        CurrencyRateEntity("SGD", "新加坡元", 5.35, now),
    )
}
