package com.yimi.ledger

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.yimi.ledger.backup.BackupScheduler
import com.yimi.ledger.di.AppContainer
import com.yimi.ledger.models.ModelPaths
import kotlinx.coroutines.launch

class LedgerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        container = AppContainer(this)
        ModelPaths.importFromExternalIfNeeded(this)
        container.modelManager.refresh()
        container.appScope.launch {
            runCatching { container.modelManager.ensureBundledExtracted() }
        }
        createChannels()
        BackupScheduler.ensurePeriodic(this)
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_PAYMENT,
                    "支付确认",
                    NotificationManager.IMPORTANCE_HIGH,
                ),
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_BACKUP,
                    "备份",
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
    }
}
