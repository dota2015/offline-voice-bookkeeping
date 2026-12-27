package com.yimi.ledger.llama

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

fun interface TimeSource {
    fun now(): Long
}

class ModelLifecycleManager(
    private val engine: LlamaEngine,
    private val scope: CoroutineScope,
    private val idleTimeoutMs: Long = IDLE_TIMEOUT_MS,
    private val timeSource: TimeSource = TimeSource { System.currentTimeMillis() },
    private val delayFn: suspend (Long) -> Unit = { delay(it) },
) {
    private val mutex = Mutex()
    private var idleJob: Job? = null
    private var loadedAt: Long = 0L
    private var loadedModelPath: String? = null
    var lastReleasedAt: Long = 0L
        private set

    val isLoaded: Boolean get() = engine.isLoaded()
    val currentModelPath: String? get() = if (engine.isLoaded()) loadedModelPath else null

    suspend fun preload(modelPath: String) {
        mutex.withLock {
            cancelIdleLocked()
            if (engine.isLoaded() && loadedModelPath != modelPath) {
                engine.release()
                loadedModelPath = null
                lastReleasedAt = timeSource.now()
            }
            if (!engine.isLoaded()) {
                engine.load(modelPath)
                loadedModelPath = modelPath
                loadedAt = timeSource.now()
            }
        }
    }

    suspend fun generate(prompt: String, grammar: String, maxTokens: Int = 256): String {
        mutex.withLock { cancelIdleLocked() }
        return engine.generate(prompt, grammar, maxTokens)
    }

    fun scheduleIdleUnload() {
        idleJob?.cancel()
        idleJob = scope.launch {
            delayFn(idleTimeoutMs)
            releaseNow()
        }
    }

    suspend fun releaseNow() {
        mutex.withLock {
            cancelIdleLocked()
            if (engine.isLoaded()) {
                engine.release()
                loadedModelPath = null
                lastReleasedAt = timeSource.now()
            }
        }
    }

    fun cancelIdle() {
        idleJob?.cancel()
        idleJob = null
    }

    private fun cancelIdleLocked() {
        idleJob?.cancel()
        idleJob = null
    }

    companion object {
        // 记账场景通常会连续录入多笔。保留热模型 5 分钟，避免每笔确认后重新加载 GGUF。
        const val IDLE_TIMEOUT_MS = 5 * 60_000L
    }
}
