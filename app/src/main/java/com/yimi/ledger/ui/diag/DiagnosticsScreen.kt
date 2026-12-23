package com.yimi.ledger.ui.diag

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.core.content.FileProvider
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.diag.DiagnosticLog
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.FillMuted
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import java.io.File

@Composable
fun DiagnosticsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as LedgerApp
    var text by remember { mutableStateOf(DiagnosticLog.snapshot(app, app.container.llama)) }
    var hint by remember { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹ 返回",
                color = Ink,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onBack)
                    .padding(end = 12.dp, top = 4.dp, bottom = 4.dp),
            )
            Text("诊断日志", fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Ink)
        }
        Text(
            "日志只保存在本机，不会上传。可复制或分享给自己排查。",
            color = InkSecondary,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionChip("刷新") {
                text = DiagnosticLog.snapshot(app, app.container.llama)
                hint = "已刷新"
            }
            ActionChip("复制全部") {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("霞姐记账诊断日志", text))
                hint = "已复制到剪贴板"
            }
            ActionChip("分享") {
                shareLog(context, text)
                hint = "已打开分享"
            }
        }
        if (hint.isNotBlank()) {
            Text(hint, color = InkSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text,
            color = Ink,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        )
    }
}

@Composable
private fun ActionChip(label: String, onClick: () -> Unit) {
    Text(
        label,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(FillMuted)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        color = Ink,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
    )
}

private fun shareLog(context: Context, text: String) {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "xiajie_diagnostics.txt")
    file.writeText(text)
    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val share = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, text)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(share, "分享诊断日志"))
}
