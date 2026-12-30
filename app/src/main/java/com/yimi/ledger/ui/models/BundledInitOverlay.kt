package com.yimi.ledger.ui.models

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.models.BundledInitState
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.ExpenseRed
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary

@Composable
fun BundledInitOverlay(state: BundledInitState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("霞姐AI记账", fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Ink)
        Text(
            state.message.ifBlank { "正在初始化离线模型..." },
            modifier = Modifier.padding(top = 16.dp, bottom = 16.dp),
            color = InkSecondary,
        )
        LinearProgressIndicator(
            progress = { state.progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = Ink,
        )
        state.error?.let {
            Text(it, color = ExpenseRed, modifier = Modifier.padding(top = 12.dp))
        }
    }
}
