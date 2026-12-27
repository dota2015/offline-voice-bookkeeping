package com.yimi.ledger

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.yimi.ledger.ui.confirm.ConfirmSheet
import com.yimi.ledger.ui.models.BundledInitOverlay
import com.yimi.ledger.ui.theme.Bg
import com.yimi.ledger.ui.theme.Ink
import com.yimi.ledger.ui.theme.SurfaceWhite
import com.yimi.ledger.ui.theme.YimiTheme
import com.yimi.ledger.ui.voice.VoiceLivePanel
import com.yimi.ledger.ui.voice.VoicePhase
import com.yimi.ledger.ui.voice.VoiceSessionViewModel
import kotlinx.coroutines.launch

class QuickVoiceActivity : ComponentActivity() {
    private val container get() = (application as LedgerApp).container
    private val voiceViewModel: VoiceSessionViewModel by viewModels { VoiceSessionViewModel.factory(container) }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) voiceViewModel.onPressStart(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val initialThemeId = androidx.compose.runtime.remember { container.settings.getThemeStyleSync() }
            val appSettings by container.settings.settings.collectAsState(
                initial = com.yimi.ledger.data.AppSettings(themeStyle = initialThemeId),
            )
            YimiTheme(style = com.yimi.ledger.ui.theme.AppThemeStyle.fromId(appSettings.themeStyle)) {
                val voice by voiceViewModel.state.collectAsState()
                val accounts by container.books.observeAccounts().collectAsState(initial = emptyList())
                val categories by container.books.observeCategories().collectAsState(initial = emptyList())
                val usageObjects by container.books.observeUsageObjects().collectAsState(initial = emptyList())
                val init by container.modelManager.initState.collectAsState()
                val scope = rememberCoroutineScope()
                if (!init.done || init.running) {
                    BundledInitOverlay(init)
                    return@YimiTheme
                }
                BackHandler(enabled = voice.phase == VoicePhase.CONFIRM) {
                    voiceViewModel.dismissConfirm()
                    finish()
                }
                Box(
                    Modifier.fillMaxSize().background(Color(0x66000000)),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                            .background(SurfaceWhite)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("语音记一笔")
                        if (voice.phase == VoicePhase.IDLE || voice.phase == VoicePhase.ERROR) {
                            Text(voice.statusText)
                        } else {
                            VoiceLivePanel(
                                state = voice,
                                onCancel = voiceViewModel::cancelActiveSession,
                            )
                        }
                        Box(
                            Modifier
                                .size(84.dp)
                                .clip(CircleShape)
                                .background(Ink)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            if (ContextCompat.checkSelfPermission(
                                                    this@QuickVoiceActivity,
                                                    Manifest.permission.RECORD_AUDIO,
                                                ) != PackageManager.PERMISSION_GRANTED
                                            ) {
                                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            } else {
                                                voiceViewModel.onPressStart(this@QuickVoiceActivity)
                                            }
                                            tryAwaitRelease()
                                            voiceViewModel.onPressEnd()
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Mic, contentDescription = "按住说话", tint = Color.White)
                        }
                        voice.error?.let { Text(it) }
                        if (voice.phase == VoicePhase.CONFIRM) {
                            ConfirmSheet(
                                rawText = voice.rawText,
                                drafts = voice.drafts,
                                parseError = voice.error,
                                accounts = accounts,
                                categoryRows = categories,
                                usageObjects = usageObjects.map { it.name },
                                onChange = voiceViewModel::updateDrafts,
                                onSave = {
                                    scope.launch {
                                        voiceViewModel.saveDrafts()
                                        finish()
                                    }
                                },
                                onDismiss = {
                                    voiceViewModel.dismissConfirm()
                                    finish()
                                },
                            )
                        }
                        TextButton(onClick = {
                            voiceViewModel.dismissConfirm()
                            finish()
                        }) { Text("关闭") }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        voiceViewModel.onHostStopped(isChangingConfigurations)
    }
}

@Suppress("UNUSED")
private val unusedBg = Bg
