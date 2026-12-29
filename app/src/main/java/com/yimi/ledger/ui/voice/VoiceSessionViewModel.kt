package com.yimi.ledger.ui.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yimi.ledger.asr.AsrStatus
import com.yimi.ledger.audio.AudioCapture
import com.yimi.ledger.data.model.ParseOutcome
import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.di.AppContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class VoicePhase {
    IDLE, WARMING, LISTENING, RECOGNIZING, PARSING, CONFIRM, ERROR
}

data class VoiceUiState(
    val phase: VoicePhase = VoicePhase.IDLE,
    val statusText: String = "按住说话",
    val amplitude: Float = 0f,
    val rawText: String = "",
    val drafts: List<ParsedTransaction> = emptyList(),
    val error: String? = null,
    val asrHint: String? = null,
    val needsModelDownload: Boolean = false,
)

class VoiceSessionViewModel(
    private val container: AppContainer,
    private val parseUtterance: suspend (String) -> ParseOutcome = { container.pipeline.parse(it) },
    private val llmReady: () -> Boolean = { container.modelManager.llmReady() },
    private val asrReady: () -> Boolean = { container.modelManager.asrReady() },
    private val transcribeSamples: suspend (FloatArray) -> String = { container.asr.transcribe(it) },
) : ViewModel() {
    private val audio: AudioCapture = container.newAudioCapture()
    private val _state = MutableStateFlow(VoiceUiState())
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private var ampJob: Job? = null
    private var liveAsrJob: Job? = null
    private var recognizeJob: Job? = null
    private var preloadJob: Job? = null
    private var parseJob: Job? = null
    private var sessionGeneration = 0
    private var pickingAttachment = false

    init {
        viewModelScope.launch {
            audio.amplitude.collect { amp ->
                if (_state.value.phase == VoicePhase.LISTENING) {
                    _state.value = _state.value.copy(amplitude = amp)
                }
            }
        }
        refreshAsrHint()
        viewModelScope.launch {
            container.modelManager.states.collect { refreshAsrHint() }
        }
    }

    fun refreshAsrHint() {
        val avail = container.asr.availability()
        _state.value = _state.value.copy(
            asrHint = if (avail.status == AsrStatus.READY) null else avail.message,
        )
    }

    fun onPressStart(context: Context) {
        if (!asrReady()) {
            _state.value = _state.value.copy(
                phase = VoicePhase.ERROR,
                error = "请先下载语音识别模型",
                statusText = "模型未就绪",
                asrHint = "请先下载端侧模型",
                needsModelDownload = true,
            )
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            _state.value = _state.value.copy(phase = VoicePhase.ERROR, error = "需要麦克风权限", statusText = "需要麦克风权限")
            return
        }
        discardUnconfirmed(unloadModel = false)
        val generation = sessionGeneration
        viewModelScope.launch {
            _state.value = _state.value.copy(
                phase = VoicePhase.WARMING,
                statusText = "正在预热模型",
                rawText = "",
                error = null,
            )
            // 预热和录音并行，结束录音后会等待这个任务，避免首笔短句把加载时间误认为推理慢。
            preloadJob?.cancel()
            preloadJob = viewModelScope.launch { container.pipeline.preloadLlm() }
            try {
                audio.start(viewModelScope)
                if (generation != sessionGeneration) {
                    audio.stop()
                    return@launch
                }
                _state.value = _state.value.copy(
                    phase = VoicePhase.LISTENING,
                    statusText = "正在聆听",
                    rawText = "",
                )
                startLivePreview(generation)
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    phase = VoicePhase.ERROR,
                    error = t.message,
                    statusText = "录音失败",
                )
            }
        }
    }

    private fun startLivePreview(generation: Int) {
        liveAsrJob?.cancel()
        liveAsrJob = viewModelScope.launch {
            var lastSampleCount = 0
            delay(LIVE_PREVIEW_INITIAL_DELAY_MS)
            while (isActive && generation == sessionGeneration && _state.value.phase == VoicePhase.LISTENING) {
                if (container.asr.availability().status == AsrStatus.READY) {
                    val snapshot = audio.snapshotFloats()
                    val grewEnough = snapshot.size - lastSampleCount >= LIVE_PREVIEW_STEP_SAMPLES
                    if (snapshot.size >= LIVE_PREVIEW_MIN_SAMPLES &&
                        snapshot.size <= LIVE_PREVIEW_MAX_SAMPLES &&
                        grewEnough
                    ) {
                        lastSampleCount = snapshot.size
                        val partial = runCatching { transcribeSamples(snapshot) }.getOrNull()?.trim().orEmpty()
                        if (partial.isNotEmpty() &&
                            generation == sessionGeneration &&
                            _state.value.phase == VoicePhase.LISTENING
                        ) {
                            _state.value = _state.value.copy(rawText = partial)
                        }
                    }
                }
                delay(LIVE_PREVIEW_INTERVAL_MS)
            }
        }
    }

    fun onPressEnd() {
        if (_state.value.phase != VoicePhase.LISTENING && _state.value.phase != VoicePhase.WARMING) return
        liveAsrJob?.cancel()
        liveAsrJob = null
        val samples = AudioCapture.shortsToFloats(audio.stop())
        val previewText = _state.value.rawText
        val generation = ++sessionGeneration
        recognizeJob?.cancel()
        recognizeJob = viewModelScope.launch {
            _state.value = _state.value.copy(
                phase = VoicePhase.RECOGNIZING,
                statusText = if (previewText.isBlank()) "正在识别语音..." else "正在确认识别文字...",
                amplitude = 0f,
                rawText = previewText,
            )
            val avail = container.asr.availability()
            if (avail.status != AsrStatus.READY) {
                if (generation != sessionGeneration) return@launch
                _state.value = _state.value.copy(
                    phase = VoicePhase.ERROR,
                    error = avail.message,
                    statusText = "模型未就绪",
                    asrHint = avail.message,
                )
                return@launch
            }
            val text = runCatching { transcribeSamples(samples) }.getOrElse {
                if (generation != sessionGeneration) return@launch
                _state.value = _state.value.copy(
                    phase = VoicePhase.ERROR,
                    error = it.message,
                    statusText = "识别失败",
                )
                return@launch
            }.trim()
            if (generation != sessionGeneration) return@launch
            if (text.isBlank()) {
                _state.value = _state.value.copy(
                    phase = VoicePhase.ERROR,
                    statusText = "未听清",
                    error = "未识别到语音内容，请按住说话重试",
                    rawText = "",
                )
                return@launch
            }
            // 识别文字立刻展示在界面上，不再等模型加载和解析完成才看到自己说了什么。
            val waitingPreload = preloadJob?.isActive == true
            _state.value = _state.value.copy(
                phase = VoicePhase.PARSING,
                statusText = if (waitingPreload) "已识别，正在加载模型..." else "正在智能解析...",
                rawText = text,
                drafts = emptyList(),
                error = null,
                needsModelDownload = false,
            )
            preloadJob?.join()
            preloadJob = null
            if (generation != sessionGeneration) return@launch
            parseText(text)
        }
    }

    internal fun recognizeAndParseForTests(samples: FloatArray, awaitPreload: suspend () -> Unit = {}) {
        val generation = ++sessionGeneration
        recognizeJob?.cancel()
        recognizeJob = viewModelScope.launch {
            _state.value = _state.value.copy(
                phase = VoicePhase.RECOGNIZING,
                statusText = "正在识别语音...",
                amplitude = 0f,
            )
            val text = runCatching { transcribeSamples(samples) }.getOrElse {
                _state.value = _state.value.copy(phase = VoicePhase.ERROR, error = it.message, statusText = "识别失败")
                return@launch
            }.trim()
            if (generation != sessionGeneration) return@launch
            if (text.isBlank()) {
                _state.value = _state.value.copy(
                    phase = VoicePhase.ERROR,
                    statusText = "未听清",
                    error = "未识别到语音内容，请按住说话重试",
                    rawText = "",
                )
                return@launch
            }
            _state.value = _state.value.copy(
                phase = VoicePhase.PARSING,
                statusText = "已识别，正在加载模型...",
                rawText = text,
                drafts = emptyList(),
                error = null,
                needsModelDownload = false,
            )
            awaitPreload()
            if (generation != sessionGeneration) return@launch
            parseText(text)
        }
    }

    fun parseText(text: String) {
        parseJob?.cancel()
        val generation = ++sessionGeneration
        parseJob = viewModelScope.launch {
            _state.value = _state.value.copy(
                phase = VoicePhase.PARSING,
                statusText = "正在智能解析...",
                rawText = text,
                drafts = emptyList(),
                error = null,
                needsModelDownload = false,
            )
            val parseStarted = System.currentTimeMillis()
            val outcome: ParseOutcome = parseUtterance(text)
            if (generation != sessionGeneration) return@launch
            if (outcome.items.isEmpty()) {
                com.yimi.ledger.diag.DiagnosticLog.recordParse(
                    "语音/文字解析失败",
                    outcome,
                    System.currentTimeMillis() - parseStarted,
                )
            }
            if (outcome.fallbackReason == "llm-missing" || outcome.fallbackReason == "gguf-invalid") {
                _state.value = _state.value.copy(
                    phase = VoicePhase.ERROR,
                    statusText = "模型未就绪",
                    error = com.yimi.ledger.nlp.ParseFailure.message(outcome.fallbackReason, outcome.detail),
                    needsModelDownload = true,
                    drafts = emptyList(),
                )
                return@launch
            }
            if (outcome.items.isEmpty()) {
                _state.value = _state.value.copy(
                    phase = VoicePhase.CONFIRM,
                    statusText = "请手动确认",
                    error = com.yimi.ledger.nlp.ParseFailure.message(outcome.fallbackReason, outcome.detail),
                    drafts = listOf(
                        ParsedTransaction(
                            amount = 0.0,
                            type = "expense",
                            category = "其他",
                            date = java.time.LocalDate.now().toString(),
                            note = text,
                            subcategory = "自己",
                            detailCategory = "待归类",
                        ),
                    ),
                    rawText = text,
                )
            } else {
                _state.value = _state.value.copy(
                    phase = VoicePhase.CONFIRM,
                    statusText = "请确认",
                    error = null,
                    drafts = outcome.items,
                    rawText = text,
                )
            }
        }
    }

    fun parseImage(imageFile: java.io.File, isCloudMode: Boolean) {
        liveAsrJob?.cancel()
        liveAsrJob = null
        recognizeJob?.cancel()
        recognizeJob = null
        parseJob?.cancel()
        val generation = ++sessionGeneration
        parseJob = viewModelScope.launch {
            _state.value = _state.value.copy(
                phase = VoicePhase.PARSING,
                statusText = if (isCloudMode) "正在上传图片至云端解析..." else "正在离线识别图片文字...",
                rawText = if (isCloudMode) "已选择小票/账单截图，等待云端视觉模型解析..." else "",
                drafts = emptyList(),
                error = null,
                needsModelDownload = false,
            )
            val parseStarted = System.currentTimeMillis()
            val outcome = container.pipeline.parseImage(
                imageFile = imageFile,
                onStage = { stage ->
                    if (generation == sessionGeneration && _state.value.phase == VoicePhase.PARSING) {
                        _state.value = _state.value.copy(statusText = stage)
                    }
                },
                onRecognizedText = { ocrText ->
                    if (generation == sessionGeneration && _state.value.phase == VoicePhase.PARSING) {
                        _state.value = _state.value.copy(
                            rawText = ocrText,
                            statusText = "已识别图片文字，正在智能解析...",
                        )
                    }
                },
            )
            if (generation != sessionGeneration) return@launch
            if (outcome.items.isEmpty()) {
                com.yimi.ledger.diag.DiagnosticLog.recordParse(
                    "图片记账解析失败",
                    outcome,
                    System.currentTimeMillis() - parseStarted,
                )
            }
            if (outcome.fallbackReason == "llm-missing" || outcome.fallbackReason == "gguf-invalid") {
                _state.value = _state.value.copy(
                    phase = VoicePhase.ERROR,
                    statusText = "模型未就绪",
                    error = com.yimi.ledger.nlp.ParseFailure.message(outcome.fallbackReason, outcome.detail),
                    needsModelDownload = true,
                    drafts = emptyList(),
                )
                return@launch
            }
            val displayRaw = outcome.rawText.ifBlank { "[图片记账]" }
            if (outcome.items.isEmpty()) {
                _state.value = _state.value.copy(
                    phase = VoicePhase.CONFIRM,
                    statusText = "请手动确认",
                    error = com.yimi.ledger.nlp.ParseFailure.message(outcome.fallbackReason, outcome.detail),
                    drafts = listOf(
                        ParsedTransaction(
                            amount = 0.0,
                            type = "expense",
                            category = "其他",
                            date = java.time.LocalDate.now().toString(),
                            note = outcome.rawText.take(40),
                            subcategory = "自己",
                            detailCategory = "待归类",
                            attachmentPath = imageFile.absolutePath,
                        ),
                    ),
                    rawText = displayRaw,
                )
            } else {
                _state.value = _state.value.copy(
                    phase = VoicePhase.CONFIRM,
                    statusText = "请确认",
                    error = null,
                    drafts = outcome.items,
                    rawText = displayRaw,
                )
            }
        }
    }

    fun updateDrafts(items: List<ParsedTransaction>) {
        if (_state.value.phase != VoicePhase.CONFIRM) return
        _state.value = _state.value.copy(drafts = items)
    }

    fun openManualForm() {
        discardUnconfirmed(unloadModel = false)
        _state.value = _state.value.copy(
            phase = VoicePhase.CONFIRM,
            statusText = "手动记账",
            error = null,
            needsModelDownload = false,
            rawText = "",
            drafts = listOf(
                ParsedTransaction(
                    amount = 0.0,
                    type = "expense",
                    category = "其他",
                    date = java.time.LocalDate.now().toString(),
                    note = "",
                    subcategory = "自己",
                    detailCategory = "待归类",
                ),
            ),
        )
    }

    fun clearModelPrompt() {
        _state.value = _state.value.copy(
            needsModelDownload = false,
            error = null,
            phase = VoicePhase.IDLE,
            statusText = "按住说话",
            drafts = emptyList(),
            rawText = "",
        )
    }

    fun dismissConfirm() {
        discardUnconfirmed()
    }

    fun cancelActiveSession() {
        discardUnconfirmed(unloadModel = false)
    }

    fun discardUnconfirmed(unloadModel: Boolean = true) {
        liveAsrJob?.cancel()
        liveAsrJob = null
        recognizeJob?.cancel()
        recognizeJob = null
        parseJob?.cancel()
        parseJob = null
        sessionGeneration += 1
        pickingAttachment = false
        val asrHint = _state.value.asrHint
        _state.value = VoiceUiState(
            phase = VoicePhase.IDLE,
            statusText = "按住说话",
            asrHint = asrHint,
        )
        if (unloadModel) {
            container.pipeline.scheduleUnload()
        }
    }

    fun beginAttachmentPick() {
        pickingAttachment = true
    }

    fun endAttachmentPick() {
        pickingAttachment = false
    }

    fun onHostStopped(changingConfigurations: Boolean) {
        if (changingConfigurations || pickingAttachment) return
        if (_state.value.phase == VoicePhase.CONFIRM || _state.value.drafts.isNotEmpty()) {
            discardUnconfirmed()
        }
    }

    fun onHostLeftPage() {
        if (_state.value.phase == VoicePhase.CONFIRM || _state.value.drafts.isNotEmpty()) {
            discardUnconfirmed()
        }
    }

    suspend fun saveDrafts(): Boolean {
        val drafts = _state.value.drafts.filter { it.amount > 0 }
        if (drafts.isEmpty()) return false
        val rawText = _state.value.rawText
        val ledgerId = container.settings.settings.first().currentLedgerId
        container.repository.insertParsed(drafts, rawText, ledgerId)
        discardUnconfirmed()
        return true
    }

    fun openConfirm(items: List<ParsedTransaction>, raw: String) {
        parseJob?.cancel()
        parseJob = null
        sessionGeneration += 1
        _state.value = _state.value.copy(
            phase = VoicePhase.CONFIRM,
            drafts = items,
            rawText = raw,
            statusText = "请确认",
            error = null,
            needsModelDownload = false,
        )
    }

    override fun onCleared() {
        discardUnconfirmed(unloadModel = false)
        audio.stop()
        super.onCleared()
    }

    companion object {
        private const val LIVE_PREVIEW_INITIAL_DELAY_MS = 450L
        private const val LIVE_PREVIEW_INTERVAL_MS = 550L
        private const val LIVE_PREVIEW_MIN_SAMPLES = AudioCapture.SAMPLE_RATE / 2
        private const val LIVE_PREVIEW_STEP_SAMPLES = AudioCapture.SAMPLE_RATE / 3
        private const val LIVE_PREVIEW_MAX_SAMPLES = AudioCapture.SAMPLE_RATE * 15

        fun factory(container: AppContainer) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return VoiceSessionViewModel(container) as T
            }
        }

        internal fun factoryForTests(
            container: AppContainer,
            parseUtterance: suspend (String) -> ParseOutcome,
            llmReady: () -> Boolean = { true },
            asrReady: () -> Boolean = { true },
            transcribeSamples: suspend (FloatArray) -> String = { container.asr.transcribe(it) },
        ) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return VoiceSessionViewModel(
                    container = container,
                    parseUtterance = parseUtterance,
                    llmReady = llmReady,
                    asrReady = asrReady,
                    transcribeSamples = transcribeSamples,
                ) as T
            }
        }
    }
}
