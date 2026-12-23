package com.yimi.ledger.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.backup.BackupCodec
import com.yimi.ledger.backup.BackupScheduler
import com.yimi.ledger.backup.CsvExporter
import com.yimi.ledger.backup.CsvTransaction
import com.yimi.ledger.data.WebDavConfig
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.ui.theme.CreamCard
import com.yimi.ledger.ui.theme.InkSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SettingsScreen(onOpenModels: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as LedgerApp
    val settings by app.container.settings.settings.collectAsState(initial = com.yimi.ledger.data.AppSettings())
    val modelStates by app.container.modelManager.states.collectAsState()
    val scope = rememberCoroutineScope()
    var url by remember(settings.webDav.url) { mutableStateOf(settings.webDav.url) }
    var user by remember(settings.webDav.username) { mutableStateOf(settings.webDav.username) }
    var pass by remember(settings.webDav.password) { mutableStateOf(settings.webDav.password) }
    var message by remember { mutableStateOf("") }

    val createCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val csv = withContext(Dispatchers.IO) { exportCsv(app) }
            context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
            message = "CSV 已导出"
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("设置", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Block {
            Text("模型", fontWeight = FontWeight.SemiBold)
            Text("SenseVoice 与 MiniCPM5-2B (Q4_K_M)", color = InkSoft, fontSize = 12.sp)
            modelStates.forEach { state ->
                Text(
                    "${state.spec.displayName} · ${state.statusLabel.ifBlank { if (state.installed) "已安装" else "未安装" }}",
                    color = InkSoft,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Button(onClick = onOpenModels, modifier = Modifier.padding(top = 6.dp)) { Text("打开模型管理") }
        }
        Spacer(Modifier.height(6.dp))
        Block {
            Text("CSV 导出", fontWeight = FontWeight.SemiBold)
            Text("UTF-8 BOM，Excel 可直接打开", color = InkSoft, fontSize = 12.sp, maxLines = 1)
            Row(Modifier.padding(top = 8.dp)) {
                Button(onClick = { createCsv.launch("yimi-ledger.csv") }) { Text("导出 CSV") }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val csv = withContext(Dispatchers.IO) { exportCsv(app) }
                            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                            val file = File(dir, "yimi-ledger.csv")
                            file.writeText(csv, Charsets.UTF_8)
                            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "分享账单 CSV"))
                        }
                    },
                    modifier = Modifier.padding(start = 8.dp),
                ) { Text("分享") }
            }
        }
        Spacer(Modifier.height(6.dp))
        Block {
            Text("WebDAV 备份 / 恢复", fontWeight = FontWeight.SemiBold)
            Text("可选，数据仍以本地 Room 为准。", color = InkSoft, fontSize = 12.sp, maxLines = 1)
            OutlinedTextField(url, { url = it }, label = { Text("服务器 URL") }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp), placeholder = { Text("https://dav.jianguoyun.com/dav/") }, singleLine = true)
            OutlinedTextField(user, { user = it }, label = { Text("用户名") }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp), singleLine = true)
            OutlinedTextField(pass, { pass = it }, label = { Text("应用密码") }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp), singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Text("定期自动备份", modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.webDav.autoBackup,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            app.container.settings.updateWebDav(WebDavConfig(url, user, pass, enabled))
                            if (enabled) BackupScheduler.ensurePeriodic(context) else BackupScheduler.cancel(context)
                        }
                    },
                )
            }
            Row(Modifier.padding(top = 8.dp)) {
                Button(onClick = {
                    scope.launch {
                        val config = WebDavConfig(url, user, pass, settings.webDav.autoBackup)
                        app.container.settings.updateWebDav(config)
                        message = runCatching {
                            withContext(Dispatchers.IO) {
                                val rows = app.container.repository.getAll()
                                app.container.webDav.backup(config, "yimi-ledger-backup.json", BackupCodec.toJson(rows).toByteArray(), "application/json")
                            }
                            "备份完成"
                        }.getOrElse { it.message ?: "备份失败" }
                    }
                }) { Text("立即备份") }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val config = WebDavConfig(url, user, pass, settings.webDav.autoBackup)
                            app.container.settings.updateWebDav(config)
                            message = runCatching {
                                withContext(Dispatchers.IO) {
                                    val bytes = app.container.webDav.restore(config, "yimi-ledger-backup.json")
                                    val rows = BackupCodec.fromJson(bytes.toString(Charsets.UTF_8))
                                    app.container.repository.replaceAll(rows)
                                }
                                "恢复完成"
                            }.getOrElse { it.message ?: "恢复失败" }
                        }
                    },
                    modifier = Modifier.padding(start = 8.dp),
                ) { Text("恢复") }
            }
        }
        Spacer(Modifier.height(6.dp))
        Block {
            Text("支付通知监听（默认关闭）", fontWeight = FontWeight.SemiBold)
            Text("开启后读取微信/支付宝支付通知并弹出确认，不会自动入账。", color = InkSoft, fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Text("启用通知解析", modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.paymentListenerEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch { app.container.settings.setPaymentListener(enabled) }
                    },
                )
            }
            OutlinedButton(
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                },
                modifier = Modifier.padding(top = 8.dp),
            ) { Text("打开系统通知使用权设置") }
        }
        if (message.isNotBlank()) {
            Text(message, modifier = Modifier.padding(top = 12.dp))
        }
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun Block(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(CreamCard, RoundedCornerShape(16.dp)).padding(10.dp)) {
        content()
    }
}

private suspend fun exportCsv(app: LedgerApp): String {
    val rows = app.container.repository.getAll()
    return CsvExporter.export(rows.map { it.toCsv() })
}

private fun TransactionEntity.toCsv() = CsvTransaction(id, amount, type, category, date, note, rawText, createdAt)

@Suppress("UNUSED")
private suspend fun unusedFirst(app: LedgerApp) = app.container.settings.settings.first()
