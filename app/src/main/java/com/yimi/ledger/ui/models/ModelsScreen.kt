package com.yimi.ledger.ui.models

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.diag.DiagnosticLog
import com.yimi.ledger.models.ModelCatalog
import com.yimi.ledger.models.ModelManager
import com.yimi.ledger.models.ModelPaths
import com.yimi.ledger.models.ModelPhase
import com.yimi.ledger.models.ModelUiState
import com.yimi.ledger.nlp.ParseFailure
import com.yimi.ledger.nlp.SelfTestRunner
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.FillMuted
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.StatusPill
import com.yimi.ledger.ui.theme.SurfaceWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun ModelsScreen(
    manager: ModelManager,
    onBack: (() -> Unit)? = null,
    onOpenDiagnostics: (() -> Unit)? = null,
) {
    val states by manager.states.collectAsState()
    val init by manager.initState.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val app = context.applicationContext as LedgerApp
    var selfTestText by remember { mutableStateOf("") }
    var selfTesting by remember { mutableStateOf(false) }
    var selfTestStage by remember { mutableStateOf("") }
    var selfTestElapsed by remember { mutableLongStateOf(0L) }
    val selfTestRunner = remember {
        SelfTestRunner(parse = { text, today, onStage ->
            app.container.pipeline.parse(text, today, onStage)
        })
    }
    LaunchedEffect(selfTesting) {
        if (!selfTesting) return@LaunchedEffect
        val started = System.currentTimeMillis()
        while (selfTesting) {
            selfTestElapsed = System.currentTimeMillis() - started
            delay(400)
        }
    }
    val anyDownloading = states.any { it.downloading }
    val allReady = states.all { it.installed }
    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Text(
                    "‹ 返回",
                    color = Ink,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onBack)
                        .padding(end = 12.dp, top = 4.dp, bottom = 4.dp),
                )
            }
            Text("端侧 AI 模型", fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Ink)
        }
        Text(
            if (manager.bundledPresent()) {
                "当前安装包已内置权重。首次启动会解压到本地；也可改为在线下载或自定义替换。"
            } else {
                "默认安装包为瘦身版，不含 1.8GB 权重。下载完成后，语音识别与记账全程离线。"
            },
            color = InkSecondary,
            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
        )
        Text(
            "下载源：${ModelCatalog.SOURCE_LABEL}",
            color = InkSecondary,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        if (init.running) {
            LinearProgressIndicator(
                progress = { init.progress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = Ink,
                trackColor = Hairline,
            )
            Text(init.message, fontSize = 12.sp, color = InkSecondary, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
        }
        YimiActionButton(
            label = if (allReady) "模型已全部就绪" else "一键从魔搭下载全部模型",
            filled = true,
            enabled = !allReady && !anyDownloading && !init.running,
            modifier = Modifier.fillMaxWidth(),
        ) {
            scope.launch { runCatching { manager.downloadAll() } }
        }
        Spacer(Modifier.height(10.dp))
        YimiActionButton(
            label = if (selfTesting) "自检中…" else "自检 / 测试解析",
            filled = false,
            enabled = !selfTesting && manager.llmReady(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            scope.launch {
                selfTesting = true
                selfTestStage = "准备"
                selfTestText = "正在加载 MiniCPM5-2B 并解析「今天吃饭35。」"
                DiagnosticLog.append("自检开始")
                try {
                    val result = selfTestRunner.run(today = LocalDate.now()) { stage ->
                        DiagnosticLog.append("自检阶段=$stage")
                        scope.launch {
                            selfTestStage = stage
                            selfTestText = "$stage · 已用 ${selfTestElapsed} ms"
                        }
                    }
                    val outcome = result.outcome
                    selfTestText = when {
                        result.error != null && outcome == null ->
                            "自检失败（${result.elapsedMs} ms）：${result.error}"
                        outcome != null && outcome.items.isNotEmpty() -> {
                            val item = outcome.items.first()
                            "自检成功（${result.elapsedMs} ms）：${item.type} / ${"%.2f".format(item.amount)} / ${item.category} / ${item.date} / ${item.note}"
                        }
                        outcome != null ->
                            "自检失败（${result.elapsedMs} ms）：${ParseFailure.message(outcome.fallbackReason, outcome.detail)}"
                        else -> "自检失败（${result.elapsedMs} ms）：未知错误"
                    }
                    if (outcome != null) {
                        DiagnosticLog.recordParse("自检", outcome, result.elapsedMs)
                    } else {
                        DiagnosticLog.append(selfTestText)
                    }
                } catch (error: Throwable) {
                    selfTestText = "自检失败：${error.message ?: error.javaClass.simpleName}"
                    DiagnosticLog.appendError("自检异常", error)
                } finally {
                    selfTesting = false
                }
            }
        }
        if (selfTesting) {
            Text(
                "${selfTestStage.ifBlank { "自检中" }} · 已用 ${selfTestElapsed} ms",
                color = InkSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (selfTestText.isNotBlank()) {
            Text(
                selfTestText,
                color = InkSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (onOpenDiagnostics != null) {
            Spacer(Modifier.height(8.dp))
            YimiActionButton(
                label = "诊断日志",
                filled = false,
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenDiagnostics,
            )
        }
        Spacer(Modifier.height(14.dp))
        states.forEach { state ->
            ModelCard(
                state = state,
                initRunning = init.running,
                onDownload = { scope.launch { runCatching { manager.download(state.spec) } } },
                onPause = { manager.pause() },
                onDelete = { manager.delete(state.spec) },
                onReextract = { scope.launch { runCatching { manager.ensureBundledExtracted(force = true) } } },
            )
        }
        Text(
            "内部目录：filesDir/models/asr 与 filesDir/models/llm。也可推送到 Android/data/com.yimi.ledger/files/models/ 后重启应用自动导入。",
            color = InkSecondary,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun ModelCard(
    state: ModelUiState,
    initRunning: Boolean,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onDelete: () -> Unit,
    onReextract: () -> Unit,
) {
    val ready = state.installed || state.statusLabel == "已内置就绪" || state.statusLabel == "已就绪"
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceWhite)
            .border(1.dp, Hairline, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(state.spec.displayName, fontWeight = FontWeight.SemiBold, color = Ink)
            StatusPill(
                state.statusLabel.ifBlank { if (state.installed) "已就绪" else "未下载" },
                ready = ready,
            )
        }
        Text(
            state.spec.approxSizeLabel + " · 已占用 " + ModelPaths.formatSize(state.bytesOnDisk),
            color = InkSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (state.downloading || state.paused || state.phase == ModelPhase.FAILED) {
            LinearProgressIndicator(
                progress = { state.progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(3.dp),
                color = Ink,
                trackColor = Hairline,
            )
        }
        if (state.message.isNotBlank()) {
            Text(state.message, fontSize = 12.sp, color = InkSecondary, modifier = Modifier.padding(top = 6.dp))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 12.dp),
        ) {
            if (state.bundled) {
                YimiActionButton("重新解压", filled = true, enabled = !initRunning && !state.downloading, onClick = onReextract)
            }
            when {
                state.downloading -> {
                    YimiActionButton("暂停", filled = false, onClick = onPause)
                }
                state.installed -> {
                    YimiActionButton("删除重下", filled = false, enabled = !state.downloading, onClick = onDelete)
                }
                state.paused || state.failed || state.phase == ModelPhase.PAUSED || state.phase == ModelPhase.FAILED -> {
                    YimiActionButton("重试", filled = true, enabled = !initRunning, onClick = onDownload)
                    YimiActionButton("删除", filled = false, onClick = onDelete)
                }
                else -> {
                    YimiActionButton("下载", filled = true, enabled = !initRunning, onClick = onDownload)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("ADB 推送：", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Ink)
        Text(state.spec.adbHint, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = InkSecondary)
    }
}

@Composable
private fun YimiActionButton(
    label: String,
    filled: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Text(
        label,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (!enabled) FillMuted else if (filled) Ink else FillMuted)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        color = if (!enabled) InkSecondary else if (filled) Color.White else Ink,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
    )
}
