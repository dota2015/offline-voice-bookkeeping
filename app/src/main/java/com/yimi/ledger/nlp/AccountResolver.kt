package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.data.model.ParsedTransaction

object AccountResolver {
    private val ALIASES = listOf(
        "微信" to "微信",
        "支付宝" to "支付宝",
        "现金" to "现金",
        "储蓄卡" to "储蓄卡",
        "银行卡" to "储蓄卡",
        "借记卡" to "储蓄卡",
        "信用卡" to "信用卡",
        "花呗" to "花呗",
    )

    fun resolve(text: String, item: ParsedTransaction): ParsedTransaction {
        val found = ALIASES.mapNotNull { (alias, name) ->
            val index = text.indexOf(alias)
            if (index >= 0) Triple(index, alias, name) else null
        }.sortedBy { it.first }.distinctBy { it.third }

        val transfer = item.type == Categories.TYPE_TRANSFER ||
            (text.contains("转") && found.size >= 2) ||
            text.contains("还款") || text.contains("还信用卡") || text.contains("还花呗")

        return if (transfer && found.isNotEmpty()) {
            val from = found.getOrNull(0)?.third
            val to = found.getOrNull(1)?.third ?: when {
                text.contains("信用卡") -> "信用卡"
                text.contains("花呗") -> "花呗"
                else -> found.getOrNull(0)?.third
            }
            item.copy(
                type = Categories.TYPE_TRANSFER,
                category = "转账",
                account = from,
                targetAccount = to,
                note = item.note.ifBlank { "转账" },
            ).sanitized()
        } else {
            item.copy(account = item.account ?: found.firstOrNull()?.third).sanitized()
        }
    }
}
