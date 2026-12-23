package com.yimi.ledger.notify

import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.MainActivity
import com.yimi.ledger.R
import com.yimi.ledger.data.model.ParsedTransaction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PaymentNotificationListenerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val app = application as? LedgerApp ?: return
        app.container.appScope.launch {
            val enabled = app.container.settings.settings.first().paymentListenerEnabled
            if (!enabled) return@launch
            val extras = sbn.notification.extras
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            val big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
            val parsed = PaymentNotificationParser.parse(
                PaymentNotification(sbn.packageName, title, listOf(text, big).joinToString(" ")),
            ) ?: return@launch
            val txn = PaymentNotificationParser.toTransaction(parsed)
            showConfirm(txn, "${parsed.source} ${parsed.merchant} ${parsed.amount}")
        }
    }

    private fun showConfirm(txn: ParsedTransaction, raw: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_CONFIRM_JSON, Json.encodeToString(listOf(txn)))
            putExtra(MainActivity.EXTRA_RAW_TEXT, raw)
        }
        val pending = PendingIntent.getActivity(
            this,
            txn.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, LedgerApp.CHANNEL_PAYMENT)
            .setSmallIcon(R.drawable.ic_tile_voice)
            .setContentTitle("确认记账 ${txn.amount} 元")
            .setContentText("${txn.category} · ${txn.note}")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(this).notify(txn.hashCode(), notification)
        }
    }
}
