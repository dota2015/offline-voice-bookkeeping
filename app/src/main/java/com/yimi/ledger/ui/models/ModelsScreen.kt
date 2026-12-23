package com.yimi.ledger.ui.models

import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.models.ModelManager
import com.yimi.ledger.models.ModelPaths
import com.yimi.ledger.ui.theme.CreamCard
import com.yimi.ledger.ui.theme.InkSoft
import kotlinx.coroutines.launch

@Composable
fun ModelsScreen(manager: ModelManager) {
    val states by manager.states.collectAsState()
    val init by manager.initState.collectAsState()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("模型管理", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            if (manager.bundledPresent()) {
                "SenseVoice 与 MiniCPM5-2B (Q4_K_M) 已打包进 APK。首次启动会解压到 filesDir/models/，之后可直接离线使用。仍可重新解压，或用自定义文件替换。"
            } else {
                "当前安装包未内置权重。可一键下载，或按 README 运行 scripts/fetch_models.sh 后重新打包。"
            },
            color = InkSoft,
            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        if (init.running) {
            LinearProgressIndicator(progress = { init.progress }, modifier = Modifier.fillMaxWidth())
            Text(init.message, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
        }
        states.forEach { state ->
            Column(
                Modifier.fillMaxWidth().padding(bottom = 12.dp).background(CreamCard, RoundedCornerShape(16.dp)).padding(16.dp),
            ) {
                Text(state.spec.displayName, fontWeight = FontWeight.SemiBold)
                Text(state.spec.approxSizeLabel + " · 已占用 " + ModelPaths.formatSize(state.bytesOnDisk), color = InkSoft, fontSize = 12.sp)
                Text(state.statusLabel.ifBlank { if (state.installed) "已安装" else "未安装" }, color = InkSoft, fontSize = 12.sp)
                if (state.downloading) {
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
                if (state.message.isNotBlank()) {
                    Text(state.message, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    if (state.bundled) {
                        Button(
                            onClick = { scope.launch { runCatching { manager.ensureBundledExtracted(force = true) } } },
                            enabled = !init.running,
                        ) { Text("重新解压") }
                    }
                    Button(
                        onClick = { scope.launch { runCatching { manager.download(state.spec) } } },
                        enabled = !state.downloading && !init.running,
                    ) { Text(if (state.installed) "自定义替换" else "一键下载") }
                    OutlinedButton(onClick = { manager.cancel() }, enabled = state.downloading) { Text("取消") }
                    OutlinedButton(onClick = { manager.delete(state.spec) }, enabled = state.installed && !state.downloading) { Text("删除") }
                }
                Spacer(Modifier.height(8.dp))
                Text("ADB 推送：", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text(state.spec.adbHint, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = InkSoft)
            }
        }
        Text(
            "内部目录：filesDir/models/asr 与 filesDir/models/llm。也可推送到 Android/data/com.yimi.ledger/files/models/ 后重启应用自动导入。",
            color = InkSoft,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(80.dp))
    }
}
