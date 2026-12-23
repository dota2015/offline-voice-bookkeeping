package com.yimi.ledger.data.calc

import com.yimi.ledger.data.db.CurrencyRateEntity

object CurrencyConverter {
    fun toCny(amount: Double, code: String, rates: List<CurrencyRateEntity>): Double {
        if (code.equals("CNY", true)) return amount
        val rate = rates.find { it.code.equals(code, true) }?.rateToCny ?: 1.0
        return amount * rate
    }

    fun rateOf(code: String, rates: List<CurrencyRateEntity>): Double {
        if (code.equals("CNY", true)) return 1.0
        return rates.find { it.code.equals(code, true) }?.rateToCny ?: 1.0
    }
}
