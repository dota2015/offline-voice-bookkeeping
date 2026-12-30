package com.yimi.ledger

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.yimi.ledger.backup.BackupScheduler
import com.yimi.ledger.di.AppContainer
import com.yimi.ledger.diag.DiagnosticLog
import com.yimi.ledger.models.ModelPaths
import kotlinx.coroutines.launch

class LedgerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        DiagnosticLog.init(this)
        container = AppContainer(this)
        ModelPaths.importFromExternalIfNeeded(this)
        container.modelManager.refresh()
        container.appScope.launch {
            runCatching { container.books.ensureReady() }
            runCatching { container.books.postDueRecurring() }
        }
        if (isRobolectricRuntime()) {
            // Unit-test / screenshot runs must not unpack the 1.8GB bundled weights.
            container.modelManager.finishInitWithoutExtraction()
        } else {
            container.appScope.launch {
                runCatching { container.modelManager.ensureBundledExtracted() }
            }
        }
        createChannels()
        if (!isRobolectricRuntime()) {
            BackupScheduler.ensurePeriodic(this)
        }
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_PAYMENT,
                    "霞姐AI记账 · 支付确认",
                    NotificationManager.IMPORTANCE_HIGH,
                ),
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_BACKUP,
                    "霞姐AI记账 · 备份",
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
    }

    companion object {
        const val CHANNEL_PAYMENT = "payment_confirm"
        const val CHANNEL_BACKUP = "backup"
        lateinit var instance: LedgerApp
            private set

        fun isRobolectricRuntime(): Boolean {
            val fingerprint = Build.FINGERPRINT.orEmpty()
            val model = Build.MODEL.orEmpty()
            return fingerprint.contains("robolectric", ignoreCase = true) ||
                model.contains("robolectric", ignoreCase = true)
        }
    }
}
