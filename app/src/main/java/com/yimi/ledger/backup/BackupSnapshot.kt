package com.yimi.ledger.backup

import com.yimi.ledger.data.db.TransactionEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupSnapshot(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val transactions: List<BackupTxn>,
)

@Serializable
data class BackupTxn(
    val id: Long,
    val amount: Double,
    val type: String,
    val category: String,
    val date: String,
    val note: String,
    val rawText: String? = null,
    val createdAt: Long,
)

object BackupCodec {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun toJson(rows: List<TransactionEntity>): String {
        return toJsonLegacy(rows)
    }

    fun toJsonLegacy(rows: List<TransactionEntity>): String {
        val snap = BackupSnapshot(
            transactions = rows.map {
                BackupTxn(it.id, it.amount, it.type, it.category, it.date, it.note, it.rawText, it.createdAt)
            },
        )
        return json.encodeToString(snap)
    }

    fun fromJson(text: String): List<TransactionEntity> {
        val snap = json.decodeFromString<BackupSnapshot>(text)
        return snap.transactions.map {
            TransactionEntity(it.id, it.amount, it.type, it.category, it.date, it.note, it.rawText, it.createdAt)
        }
    }
}
