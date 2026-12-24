package com.yimi.ledger.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: String,
    val category: String,
    val date: String,
    val note: String,
    val rawText: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val ledgerId: Long = 1,
    val accountId: Long? = null,
    val targetAccountId: Long? = null,
    val subcategory: String? = null,
    val detailCategory: String? = null,
    val reimburseStatus: String? = null,
    val debtKind: String? = null,
    val debtSettled: Boolean = false,
    val currency: String = "CNY",
    val originalAmount: Double? = null,
    val fxRate: Double = 1.0,
    val attachmentPath: String? = null,
    val recurringRuleId: Long? = null,
    val pendingPost: Boolean = false,
)
