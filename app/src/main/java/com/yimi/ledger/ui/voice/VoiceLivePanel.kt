package com.yimi.ledger.ui.voice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.ui.theme.BrandAccent
import com.yimi.ledger.ui.theme.FillMuted
import com.yimi.ledger.ui.theme.Hairline
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.InkSecondary
import com.yimi.ledger.ui.theme.InkTertiary
import com.yimi.ledger.ui.theme.SurfaceWhite

/**
 * Floating live transcript & status card displayed during recording, ASR, and LLM parsing,
 * so the user immediately sees what was recognized instead of staring at a blank loading badge.
 */
@Composable
fun VoiceLivePanel(
    state: VoiceUiState,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = state.phase == VoicePhase.WARMING ||
        state.phase == VoicePhase.LISTENING ||
        state.phase == VoicePhase.RECOGNIZING ||
        state.phase == VoicePhase.PARSING
    if (!active) return

    val showSpinner = state.phase == VoicePhase.WARMING ||
        state.phase == VoicePhase.RECOGNIZING ||
        state.phase == VoicePhase.PARSING
    val canCancel = state.phase == VoicePhase.RECOGNIZING || state.phase == VoicePhase.PARSING

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .shadow(10.dp, RoundedCornerShape(20.dp), ambientColor = Color(0x18111827), spotColor = Color(0x24111827))
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceWhite)
            .border(1.dp, Hairline, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showSpinner) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = BrandAccent,
                    )
                } else {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(BrandAccent),
                    )
                }
                Text(
                    text = state.statusText,
                    color = InkSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (canCancel) {
                Text(
                    text = "取消",
                    color = InkTertiary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onCancel)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }

        val transcript = state.rawText.trim()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(FillMuted)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (transcript.isNotEmpty()) {
                Text(
                    text = transcript,
                    color = Ink,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Medium,
                )
            } else {
                Text(
                    text = when (state.phase) {
                        VoicePhase.LISTENING -> "正在听你说话，识别文字将实时显示..."
                        VoicePhase.RECOGNIZING -> "正在转成文字..."
                        VoicePhase.WARMING -> "正在准备麦克风与模型..."
                        else -> "正在处理..."
                    },
                    color = InkTertiary,
                    fontSize = 13.sp,
                )
            }
        }

        if (state.phase == VoicePhase.LISTENING) {
            Waveform(amplitude = state.amplitude, active = true)
        }
    }
}
