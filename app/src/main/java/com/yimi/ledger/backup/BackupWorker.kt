package com.yimi.ledger.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.backup.CsvExporter
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class BackupWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? LedgerApp ?: LedgerApp.instance
        val settings = app.container.settings.settings.first()
        if (!settings.webDav.autoBackup) return Result.success()
        if (settings.webDav.username.isBlank()) return Result.success()
        return try {
            val rows = app.container.repository.getAll()
            val json = FullBackup.export(app)
            app.container.webDav.backup(
                settings.webDav,
                "xiajie_bookkeeping_backup.json",
                json.toByteArray(Charsets.UTF_8),
                "application/json",
            )
            val csv = CsvExporter.export(
                rows.map {
                    CsvTransaction(it.id, it.amount, it.type, it.category, it.date, it.note, it.rawText, it.createdAt)
                },
            )
            app.container.webDav.backup(
                settings.webDav,
                "xiajie_bookkeeping_backup.csv",
                csv.toByteArray(Charsets.UTF_8),
                "text/csv",
            )
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object BackupScheduler {
    private const val UNIQUE = "yimi-webdav-backup"

    fun ensurePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<BackupWorker>(12, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE)
    }
}
