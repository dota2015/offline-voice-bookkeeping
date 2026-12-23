package com.yimi.ledger.backup

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID

object ReceiptStore {
    fun receiptsDir(context: Context): File = File(context.filesDir, "receipts").apply { mkdirs() }

    fun copyFromUri(context: Context, uri: Uri): String {
        val dest = File(receiptsDir(context), "${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        }
        return dest.absolutePath
    }

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}
