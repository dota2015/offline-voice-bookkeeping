package com.yimi.ledger.ui.models

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yimi.ledger.models.BundledInitState
import com.yimi.ledger.ui.theme.Cream
import com.yimi.ledger.ui.theme.InkSoft

@Composable
fun BundledInitOverlay(state: BundledInitState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Cream)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("一米记账", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            state.message.ifBlank { "正在初始化离线模型..." },
            modifier = Modifier.padding(top = 16.dp, bottom = 16.dp),
            color = InkSoft,
        )
        LinearProgressIndicator(
            progress = { state.progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
        )
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp))
        }
    }
}
