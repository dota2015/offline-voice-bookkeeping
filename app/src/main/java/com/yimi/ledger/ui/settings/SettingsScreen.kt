package com.yimi.ledger.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.backup.BackupCodec
import com.yimi.ledger.backup.FullBackup
import com.yimi.ledger.backup.BackupScheduler
import com.yimi.ledger.backup.CsvExporter
import com.yimi.ledger.backup.CsvTransaction
import com.yimi.ledger.data.WebDavConfig
import com.yimi.ledger.data.CloudLlmConfig
import com.yimi.ledger.data.SettingsStore
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.CjkSans
import com.yimi.ledger.ui.theme.DividerSoft
import com.yimi.ledger.ui.theme.FillMuted
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.InkTertiary
import com.yimi.ledger.ui.theme.StatusPill
import com.yimi.ledger.ui.theme.SurfaceWhite
import com.yimi.ledger.ui.theme.YimiSwitch
import com.yimi.ledger.ui.theme.YimiSectionHeader
import com.yimi.ledger.ui.theme.YimiBanner
import com.yimi.ledger.ui.theme.YimiTextField
import com.yimi.ledger.ui.theme.SegmentedToggle
import com.yimi.ledger.ui.theme.YimiButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenModels: () -> Unit,
    onOpenBudget: () -> Unit = {},
    onOpenCategories: () -> Unit = {},
    onOpenRecurring: () -> Unit = {},
    onOpenCurrency: () -> Unit = {},
    onOpenUsageObjects: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as LedgerApp
    val settings by app.container.settings.settings.collectAsState(initial = com.yimi.ledger.data.AppSettings())
    val modelStates by app.container.modelManager.states.collectAsState()
    val selectedModel = modelStates.firstOrNull { it.spec.id == settings.selectedLlmModelId }
    val scope = rememberCoroutineScope()
    var url by remember(settings.webDav.url) { mutableStateOf(settings.webDav.url) }
    var user by remember(settings.webDav.username) { mutableStateOf(settings.webDav.username) }
    var pass by remember(settings.webDav.password) { mutableStateOf(settings.webDav.password) }
    var cloudUrl by remember(settings.cloudLlm.baseUrl) { mutableStateOf(settings.cloudLlm.baseUrl) }
    var cloudKey by remember(settings.cloudLlm.apiKey) { mutableStateOf(settings.cloudLlm.apiKey) }
    var cloudModel by remember(settings.cloudLlm.model) { mutableStateOf(settings.cloudLlm.model) }
    var cloudStatus by remember { mutableStateOf("") }
    var cloudStatusError by remember { mutableStateOf(false) }
    var cloudTesting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var webDavOpen by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val createJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = withContext(Dispatchers.IO) { com.yimi.ledger.backup.FullBackup.export(app) }
            context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            message = "完整备份已导出"
        }
    }
    val openJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
            }
            runCatching { com.yimi.ledger.backup.FullBackup.restore(app, text) }
                .onSuccess { message = "备份已恢复" }
                .onFailure { message = it.message ?: "恢复失败" }
        }
    }

    val createCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val csv = withContext(Dispatchers.IO) { exportCsv(app) }
            context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
            message = "CSV 已导出"
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp, bottom = 28.dp),
    ) {
        Text("设置", fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Ink)
        YimiBanner(message, Modifier.padding(top = 10.dp))
        YimiSectionHeader("端侧 AI 模型")
        GroupCard {
            SettingsRow(
                title = "当前模型",
                subtitle = selectedModel?.spec?.displayName ?: "MiniCPM5-2B（效果优先）",
                trailing = { Text("更换", color = InkSecondary, fontSize = 13.sp) },
                onClick = onOpenModels,
            )
            HairlineDivider()
            SettingsRow(
                title = "下载与管理",
                subtitle = "MiniCPM5-2B、Gemma 4 E2B、Qwen3.5 0.8B · 魔搭社区",
                showChevron = true,
                onClick = onOpenModels,
            )
            HairlineDivider()
            SettingsRow(
                title = "自检 / 测试解析",
                subtitle = "加载 ${selectedModel?.spec?.displayName ?: "当前模型"}，解析「今天吃饭35。」并显示耗时",
                showChevron = true,
                onClick = onOpenModels,
            )
            HairlineDivider()
            SettingsRow(
                title = "诊断日志",
                subtitle = "查看、复制或分享本机推理日志，不会上传",
                showChevron = true,
                onClick = onOpenDiagnostics,
            )
        }
        YimiSectionHeader("解析方式")
        GroupCard {
            SegmentedToggle(
                "本地端侧",
                "云端模型",
                settings.parserMode == SettingsStore.PARSER_LOCAL,
                { scope.launch { app.container.settings.setParserMode(SettingsStore.PARSER_LOCAL) } },
                { scope.launch { app.container.settings.setParserMode(SettingsStore.PARSER_CLOUD) } },
            )
            if (settings.parserMode == SettingsStore.PARSER_CLOUD) {
                Text("只上传语音转出的文字，以及本地分类和使用对象目录。", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                Text("Base URL", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                YimiTextField(cloudUrl, { cloudUrl = it }, "https://your-gateway.example/v1")
                Text("API Key", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                YimiTextField(cloudKey, { cloudKey = it }, "sk-...", password = true)
                Text("模型名称", color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                YimiTextField(cloudModel, { cloudModel = it }, "例如 gpt-4o-mini")
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    YimiButton(
                        label = "保存云端配置",
                        onClick = {
                            scope.launch {
                                val cfg = CloudLlmConfig(cloudUrl.trim(), cloudKey.trim(), cloudModel.trim())
                                app.container.settings.updateCloudLlm(cfg)
                                cloudStatusError = !cfg.isConfigured
                                cloudStatus = if (cfg.isConfigured) {
                                    "云端模型配置已保存（${cfg.model}）"
                                } else {
                                    "已保存，但请补全 Base URL、API Key 和模型名称"
                                }
                                android.widget.Toast.makeText(context, cloudStatus, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        filled = false,
                    )
                    YimiButton(
                        label = if (cloudTesting) "测试中…" else "测试解析",
                        onClick = {
                            scope.launch {
                                val cfg = CloudLlmConfig(cloudUrl.trim(), cloudKey.trim(), cloudModel.trim())
                                app.container.settings.updateCloudLlm(cfg)
                                if (!cfg.isConfigured) {
                                    cloudStatusError = true
                                    cloudStatus = "请先填写 Base URL、API Key 和模型名称"
                                    android.widget.Toast.makeText(context, cloudStatus, android.widget.Toast.LENGTH_SHORT).show()
                                    return@launch
                                }
                                cloudTesting = true
                                cloudStatusError = false
                                cloudStatus = "正在请求 ${cfg.model} 测试解析「今天吃饭35。」…"
                                try {
                                    val outcome = app.container.pipeline.parse("今天吃饭35。")
                                    if (outcome.items.isNotEmpty()) {
                                        val first = outcome.items.first()
                                        cloudStatusError = false
                                        cloudStatus = "测试成功（${outcome.inferMs ?: 0} ms）：${first.category} / ${first.detailCategory} ¥${first.amount}（${first.note}）"
                                    } else {
                                        cloudStatusError = true
                                        cloudStatus = com.yimi.ledger.nlp.ParseFailure.message(outcome.fallbackReason, outcome.detail)
                                    }
                                } catch (t: Throwable) {
                                    cloudStatusError = true
                                    cloudStatus = "测试异常：${t.message ?: t.javaClass.simpleName}"
                                } finally {
                                    cloudTesting = false
                                    android.widget.Toast.makeText(context, cloudStatus, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        filled = true,
                        enabled = !cloudTesting,
                    )
                }
                if (cloudStatus.isNotBlank()) {
                    Text(
                        cloudStatus,
                        color = if (cloudStatusError) com.yimi.ledger.ui.theme.ExpenseRed else com.yimi.ledger.ui.theme.ReadyGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (cloudStatusError) Color(0xFFFFF1F2) else com.yimi.ledger.ui.theme.ReadyGreenBg)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }

        YimiSectionHeader("账本与分类")
        GroupCard {
            SettingsRow(title = "自定义分类", showChevron = true, onClick = onOpenCategories)
            HairlineDivider()
            SettingsRow(
                title = "使用对象",
                subtitle = "维护自己、妹妹、孩子等常用对象",
                showChevron = true,
                onClick = onOpenUsageObjects,
            )
            HairlineDivider()
            SettingsRow(title = "月度与分类预算", showChevron = true, onClick = onOpenBudget)
            HairlineDivider()
            SettingsRow(title = "周期账单与分期", showChevron = true, onClick = onOpenRecurring)
            HairlineDivider()
            SettingsRow(title = "多币种汇率", showChevron = true, onClick = onOpenCurrency)
        }

        YimiSectionHeader("数据与备份")
        GroupCard {
            SettingsRow(
                title = "导出完整 JSON 备份",
                subtitle = "账本、账户、分类、预算、周期规则与全部交易",
                showChevron = true,
                onClick = { createJson.launch("xiajie_bookkeeping_full.json") },
            )
            HairlineDivider()
            SettingsRow(
                title = "导入 JSON 备份",
                showChevron = true,
                onClick = { openJson.launch(arrayOf("application/json", "text/*")) },
            )
            HairlineDivider()
            SettingsRow(
                title = "导出 CSV 表格",
                subtitle = "UTF-8 BOM，Excel 可直接打开",
                showChevron = true,
                onClick = { createCsv.launch("xiajie_bookkeeping.csv") },
            )
            HairlineDivider()
            SettingsRow(
                title = "分享 CSV",
                showChevron = true,
                onClick = {
                    scope.launch {
                        val csv = withContext(Dispatchers.IO) { exportCsv(app) }
                        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                        val file = File(dir, "xiajie_bookkeeping.csv")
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
            )
            HairlineDivider()
            SettingsRow(
                title = "WebDAV 自动备份",
                subtitle = if (settings.webDav.autoBackup) "已开启定期备份" else "点按配置服务器与账号",
                trailing = {
                    YimiSwitch(
                        checked = settings.webDav.autoBackup,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                app.container.settings.updateWebDav(WebDavConfig(url, user, pass, enabled))
                                if (enabled) BackupScheduler.ensurePeriodic(context) else BackupScheduler.cancel(context)
                            }
                        },
                    )
                },
                onClick = { webDavOpen = true },
            )
        }

        YimiSectionHeader("外观主题")
        GroupCard {
            val activeTheme = com.yimi.ledger.ui.theme.AppThemeStyle.fromId(settings.themeStyle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                com.yimi.ledger.ui.theme.AppThemeStyle.entries.forEach { style ->
                    val swatch = com.yimi.ledger.ui.theme.paletteFor(style)
                    val selected = activeTheme == style
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(swatch.bg)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) swatch.brandAccent else swatch.hairline,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable {
                                scope.launch { app.container.settings.setThemeStyle(style.id) }
                            }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Mini header + card + accent pill preview
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(swatch.surface)
                                .border(1.dp, swatch.hairline, RoundedCornerShape(8.dp)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .background(
                                        when (style) {
                                            com.yimi.ledger.ui.theme.AppThemeStyle.PROFESSIONAL -> Color(0xFF1E3150)
                                            com.yimi.ledger.ui.theme.AppThemeStyle.LIGHTWEIGHT -> Color(0xFFEAF6F0)
                                            com.yimi.ledger.ui.theme.AppThemeStyle.WARM -> Color(0xFFFFE5D1)
                                        },
                                    ),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(6.dp)
                                        .weight(1f)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(swatch.fillMuted),
                                )
                                Spacer(Modifier.size(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(swatch.brandAccent),
                                )
                            }
                        }
                        Text(
                            text = style.title,
                            color = swatch.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 7.dp),
                        )
                        Text(
                            text = if (selected) "当前使用" else style.subtitle.substringBefore(" ·"),
                            color = if (selected) swatch.brandAccent else swatch.inkSecondary,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }

        YimiSectionHeader("安全与隐私")
        GroupCard {
            val deviceSecure = remember(context) { com.yimi.ledger.security.AppLockAuth.isDeviceSecure(context) }
            SettingsRow(
                title = "启动解锁（跟随手机锁屏）",
                subtitle = if (deviceSecure) {
                    "开启后，冷启动或离开超过 1 分钟时使用手机指纹/人脸或锁屏密码验证"
                } else {
                    "当前手机未设置锁屏密码，将自动跳过验证"
                },
                trailing = {
                    YimiSwitch(
                        checked = settings.appLockEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch { app.container.settings.setAppLockEnabled(enabled) }
                        },
                    )
                },
            )
        }

        YimiSectionHeader("快捷记账")
        GroupCard {
            SettingsRow(
                title = "支付通知识别（微信 / 支付宝）",
                subtitle = "是真实的通知监听功能。识别到金额后只生成待确认草稿，不会自动入账",
                trailing = {
                    YimiSwitch(
                        checked = settings.paymentListenerEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch { app.container.settings.setPaymentListener(enabled) }
                        },
                    )
                },
            )
            HairlineDivider()
            SettingsRow(
                title = "系统通知权限设置",
                showChevron = true,
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                },
            )
        }
    }

    if (webDavOpen) {
        ModalBottomSheet(
            onDismissRequest = { webDavOpen = false },
            sheetState = sheetState,
            containerColor = SurfaceWhite,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 0.dp,
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("WebDAV 备份", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Ink)
                Text("数据仍以本地账本为准。", color = InkSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                SheetField("服务器 URL", url, { url = it }, placeholder = "https://dav.jianguoyun.com/dav/")
                SheetField("用户名", user, { user = it })
                SheetField("应用密码", pass, { pass = it }, password = true)
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SheetButton("立即备份", filled = true, modifier = Modifier.weight(1f)) {
                        scope.launch {
                            val config = WebDavConfig(url, user, pass, settings.webDav.autoBackup)
                            app.container.settings.updateWebDav(config)
                            message = runCatching {
                                withContext(Dispatchers.IO) {
                                    val rows = app.container.repository.getAll()
                                    app.container.webDav.backup(config, "xiajie_bookkeeping_backup.json", FullBackup.export(app).toByteArray(Charsets.UTF_8), "application/json")
                                }
                                "备份完成"
                            }.getOrElse { it.message ?: "备份失败" }
                            webDavOpen = false
                        }
                    }
                    SheetButton("恢复", filled = false, modifier = Modifier.weight(1f)) {
                        scope.launch {
                            val config = WebDavConfig(url, user, pass, settings.webDav.autoBackup)
                            app.container.settings.updateWebDav(config)
                            message = runCatching {
                                withContext(Dispatchers.IO) {
                                    val bytes = runCatching { app.container.webDav.restore(config, "xiajie_bookkeeping_backup.json") }
                                        .getOrElse { app.container.webDav.restore(config, "yimi-ledger-backup.json") }
                                    val text = bytes.toString(Charsets.UTF_8)
                                    runCatching { com.yimi.ledger.backup.FullBackup.restore(app, text) }
                                        .getOrElse {
                                            val rows = BackupCodec.fromJson(text)
                                            app.container.repository.replaceAll(rows)
                                        }
                                }
                                "恢复完成"
                            }.getOrElse { it.message ?: "恢复失败" }
                            webDavOpen = false
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceWhite)
            .border(1.dp, Hairline, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        content()
    }
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String? = null,
    showChevron: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = Ink, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = InkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 2.dp))
            }
        }
        trailing?.invoke()
        if (showChevron) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "进入", tint = InkSecondary, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun HairlineDivider() {
    HorizontalDivider(color = DividerSoft)
}

@Composable
private fun SheetField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    password: Boolean = false,
) {
    Text(label, color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
    YimiTextField(value, onValueChange, placeholder, Modifier.fillMaxWidth(), password = password)
}

@Composable
private fun SheetButton(label: String, filled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        label,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (filled) Ink else FillMuted)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        color = if (filled) Color.White else Ink,
        fontWeight = FontWeight.SemiBold,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

private suspend fun exportCsv(app: LedgerApp): String {
    val rows = app.container.repository.getAll()
    return CsvExporter.export(rows.map { it.toCsv() })
}

private fun TransactionEntity.toCsv() = CsvTransaction(id, amount, type, category, date, note, rawText, createdAt)
