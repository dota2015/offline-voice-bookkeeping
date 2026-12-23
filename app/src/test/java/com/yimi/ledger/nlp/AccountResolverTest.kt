package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.ParsedTransaction
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountResolverTest {
    @Test
    fun attachesSpokenAccount() {
        val item = AccountResolver.resolve(
            "微信花了25",
            ParsedTransaction(25.0, "expense", "餐饮", "2026-12-23", "午饭"),
        )
        assertEquals("微信", item.account)
        assertEquals("expense", item.type)
    }

    @Test
    fun recognizesTransferAccounts() {
        val item = AccountResolver.resolve(
            "支付宝转银行卡 500",
            ParsedTransaction(500.0, "expense", "其他", "2026-12-23", "转账"),
        )
        assertEquals("transfer", item.type)
        assertEquals("支付宝", item.account)
        assertEquals("储蓄卡", item.targetAccount)
        assertEquals("转账", item.category)
    }
}
