package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.ParseOutcome
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

data class SelfTestResult(
    val timedOut: Boolean,
    val outcome: ParseOutcome?,
    val elapsedMs: Long,
    val stage: String,
    val error: String? = null,
)

class SelfTestRunner(
    private val parse: suspend (String, LocalDate, (String) -> Unit) -> ParseOutcome,
    private val timeoutMs: Long = TIMEOUT_MS,
) {
    private val running = AtomicBoolean(false)

    val isRunning: Boolean get() = running.get()

    suspend fun run(
        text: String = SAMPLE,
        today: LocalDate = LocalDate.now(),
        onStage: (String) -> Unit = {},
    ): SelfTestResult {
        if (!running.compareAndSet(false, true)) {
            return SelfTestResult(
                timedOut = false,
                outcome = null,
                elapsedMs = 0L,
                stage = "忙碌",
                error = "上一次自检仍在进行，请稍后再试",
            )
        }
        val started = System.currentTimeMillis()
        var stage = "准备"
        val deferred = CompletableDeferred<ParseOutcome>()
        thread(name = "xiajie-self-test", isDaemon = true) {
            try {
                val outcome = kotlinx.coroutines.runBlocking {
                    parse(text, today) { next ->
                        stage = next
                        onStage(next)
                    }
                }
                deferred.complete(outcome)
            } catch (error: Throwable) {
                deferred.completeExceptionally(error)
            } finally {
                running.set(false)
            }
        }
        return try {
            val outcome = withTimeoutOrNull(timeoutMs) { deferred.await() }
            val elapsed = System.currentTimeMillis() - started
            if (outcome == null) {
                SelfTestResult(
                    timedOut = true,
                    outcome = null,
                    elapsedMs = elapsed,
                    stage = stage,
                    error = "自检超时（${timeoutMs / 1000} 秒），停在「$stage」。模型可能仍在后台加载或推理。",
                )
            } else {
                SelfTestResult(false, outcome, elapsed, "完成")
            }
        } catch (error: Throwable) {
            SelfTestResult(
                timedOut = false,
                outcome = null,
                elapsedMs = System.currentTimeMillis() - started,
                stage = stage,
                error = error.message ?: error.javaClass.simpleName,
            )
        }
    }

    companion object {
        const val SAMPLE = "今天吃饭35。"
        const val TIMEOUT_MS = 180_000L
    }
}
