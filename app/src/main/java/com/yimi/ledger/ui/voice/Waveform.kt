package com.yimi.ledger.ui.voice

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.yimi.ledger.ui.theme.Terracotta

@Composable
fun Waveform(
    amplitude: Float,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val bars = remember { mutableStateListOf<Float>().apply { repeat(28) { add(0.08f) } } }
    LaunchedEffect(amplitude, active) {
        if (!active) {
            for (i in bars.indices) bars[i] = 0.08f
        } else {
            bars.removeAt(0)
            bars.add((0.12f + amplitude * 1.8f).coerceIn(0.08f, 1f))
        }
    }
    Canvas(modifier = modifier.fillMaxWidth().height(56.dp)) {
        val gap = size.width / (bars.size * 2f)
        val barWidth = gap
        bars.forEachIndexed { index, value ->
            val h = size.height * value
            val x = gap + index * (barWidth + gap)
            drawRoundRect(
                color = Terracotta.copy(alpha = 0.35f + value * 0.65f),
                topLeft = Offset(x, (size.height - h) / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth, barWidth),
            )
        }
    }
}
