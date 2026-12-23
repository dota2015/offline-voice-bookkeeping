package com.yimi.ledger.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ParsedTransaction(
    val amount: Double,
    val type: String,
    val category: String,
    val date: String,
    val note: String,
) {
    fun sanitized(): ParsedTransaction {
        val safeType = if (type == Categories.TYPE_INCOME) Categories.TYPE_INCOME else Categories.TYPE_EXPENSE
        val safeAmount = if (amount.isFinite() && amount > 0) amount else 0.0
        return copy(
            amount = safeAmount,
            type = safeType,
            category = Categories.normalize(safeType, category),
            date = date.ifBlank { "" },
            note = note.trim(),
        )
    }
}

data class ParseOutcome(
    val items: List<ParsedTransaction>,
    val rawText: String,
    val engine: String,
    val fallbackReason: String? = null,
) {
    val success: Boolean get() = items.isNotEmpty()
}
