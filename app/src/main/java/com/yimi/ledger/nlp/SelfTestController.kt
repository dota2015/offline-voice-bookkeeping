package com.yimi.ledger.nlp

import com.yimi.ledger.diag.DiagnosticLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

data class SelfTestUiState(
    val running: Boolean = false,
    val stage: String = "",
    val elapsedMs: Long = 0L,
    val resultText: String = "",
)

class SelfTestController(
    private val scope: CoroutineScope,
    private val pipeline: ParsePipeline,
) {
    private val runner = SelfTestRunner(parse = { text, today, onStage ->
        pipeline.parse(text, today, onStage)
    })
    private val _state = MutableStateFlow(SelfTestUiState())
    val state: StateFlow<SelfTestUiState> = _state.asStateFlow()
    private var job: Job? = null
    private var ticker: Job? = null

    fun start(today: LocalDate = LocalDate.now()) {
        if (_state.value.running || runner.isRunning) return
        job = scope.launch {
            val started = System.currentTimeMillis()
            _state.value = SelfTestUiState(running = true, stage = "准备", resultText = "正在自检")
            DiagnosticLog.append("自检开始")
            ticker = scope.launch {
                while (true) {
                    val stages = pipeline.drainNativeStages()
                    if (stages.isNotBlank()) DiagnosticLog.append(stages.trim())
                    _state.value = _state.value.copy(elapsedMs = System.currentTimeMillis() - started)
                    delay(400)
                }
            }
            try {
                val result = runner.run(today = today) { stage ->
                    DiagnosticLog.append("自检阶段=$stage")
                    _state.value = _state.value.copy(stage = stage)
                }
                val outcome = result.outcome
                val text = when {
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
                val leftover = pipeline.drainNativeStages()
                if (leftover.isNotBlank()) DiagnosticLog.append(leftover.trim())
                if (result.timedOut) pipeline.cancelNative()
                if (outcome != null) {
                    DiagnosticLog.recordParse("自检", outcome, result.elapsedMs)
                } else {
                    DiagnosticLog.append(text)
                }
                _state.value = SelfTestUiState(
                    running = false,
                    stage = if (result.timedOut) "失败" else "完成",
                    elapsedMs = result.elapsedMs,
                    resultText = text,
                )
            } catch (error: Throwable) {
                val text = "自检失败：${error.message ?: error.javaClass.simpleName}"
                DiagnosticLog.appendError("自检异常", error)
                _state.value = SelfTestUiState(running = false, stage = "失败", resultText = text)
            } finally {
                ticker?.cancel()
            }
        }
    }
}
