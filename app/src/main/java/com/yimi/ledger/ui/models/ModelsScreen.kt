package com.yimi.ledger.ui.models

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.models.ModelManager
import com.yimi.ledger.models.ModelPaths
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.StatusPill
import com.yimi.ledger.ui.theme.SurfaceWhite
import kotlinx.coroutines.launch

@Composable
fun ModelsScreen(manager: ModelManager) {
    val states by manager.states.collectAsState()
    val init by manager.initState.collectAsState()
    val scope = rememberCoroutineScope()
    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("模型管理", fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Ink)
        Text(
            if (manager.bundledPresent()) {
                "SenseVoice 与 MiniCPM5-2B (Q4_K_M) 已打包进 APK。首次启动会解压到本地，之后可直接离线使用。"
            } else {
                "当前安装包未内置权重。可一键下载，或按 README 运行 scripts/fetch_models.sh 后重新打包。"
            },
            color = InkSecondary,
            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        if (init.running) {
            LinearProgressIndicator(progress = { init.progress }, modifier = Modifier.fillMaxWidth(), color = Ink)
            Text(init.message, fontSize = 12.sp, color = InkSecondary, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
        }
        states.forEach { state ->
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
                        state.statusLabel.ifBlank { if (state.installed) "已安装" else "未安装" },
                        ready = state.statusLabel == "已内置就绪",
                    )
                }
                Text(
                    state.spec.approxSizeLabel + " · 已占用 " + ModelPaths.formatSize(state.bytesOnDisk),
                    color = InkSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (state.downloading) {
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        color = Ink,
                    )
                }
                if (state.message.isNotBlank()) {
                    Text(state.message, fontSize = 12.sp, color = InkSecondary, modifier = Modifier.padding(top = 4.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                    if (state.bundled) {
                        Button(
                            onClick = { scope.launch { runCatching { manager.ensureBundledExtracted(force = true) } } },
                            enabled = !init.running,
                            colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Color.White),
                        ) { Text("重新解压") }
                    }
                    Button(
                        onClick = { scope.launch { runCatching { manager.download(state.spec) } } },
                        enabled = !state.downloading && !init.running,
                        colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Color.White),
                    ) { Text(if (state.installed) "自定义替换" else "一键下载") }
                    OutlinedButton(onClick = { manager.cancel() }, enabled = state.downloading) { Text("取消") }
                    OutlinedButton(onClick = { manager.delete(state.spec) }, enabled = state.installed && !state.downloading) { Text("删除") }
                }
                Spacer(Modifier.height(8.dp))
                Text("ADB 推送：", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Ink)
                Text(state.spec.adbHint, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = InkSecondary)
            }
        }
        Text(
            "内部目录：filesDir/models/asr 与 filesDir/models/llm。也可推送到 Android/data/com.yimi.ledger/files/models/ 后重启应用自动导入。",
            color = InkSecondary,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(80.dp))
    }
}
