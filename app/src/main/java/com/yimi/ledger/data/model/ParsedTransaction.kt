package com.yimi.ledger.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ParsedTransaction(
    val amount: Double,
    val type: String,
    val category: String,
    val date: String,
    val note: String,
    val account: String? = null,
    val targetAccount: String? = null,
    val subcategory: String? = null,
    val currency: String = "CNY",
    val reimburseStatus: String? = null,
    val attachmentPath: String? = null,
    val debtKind: String? = null,
    val detailCategory: String? = null,
) {
    fun sanitized(): ParsedTransaction {
        val safeType = when (type) {
            Categories.TYPE_INCOME -> Categories.TYPE_INCOME
            Categories.TYPE_TRANSFER -> Categories.TYPE_TRANSFER
            else -> Categories.TYPE_EXPENSE
        }
        val safeAmount = if (amount.isFinite() && amount > 0) amount else 0.0
        return copy(
            amount = safeAmount,
            type = safeType,
            category = Categories.normalize(safeType, category),
            date = date.ifBlank { "" },
            note = note.trim(),
            subcategory = subcategory?.trim()?.ifBlank { "自己" } ?: "自己",
            detailCategory = detailCategory?.trim()?.ifBlank { "待归类" } ?: "待归类",
            account = account?.trim()?.ifBlank { null },
            targetAccount = targetAccount?.trim()?.ifBlank { null },
            currency = currency.ifBlank { "CNY" }.uppercase(),
        )
    }
}

data class ParseOutcome(
    val items: List<ParsedTransaction>,
    val rawText: String,
    val engine: String,
    val fallbackReason: String? = null,
    val detail: String? = null,
    val rawModelOutput: String? = null,
    val loadMs: Long? = null,
    val inferMs: Long? = null,
) {
    val success: Boolean get() = items.isNotEmpty()
}
