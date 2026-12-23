package com.yimi.ledger.llama

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class LlamaBridge : LlamaEngine {
    private val mutex = Mutex()

    @Volatile
    private var handle: Long = 0L

    @Volatile
    var lastError: String = ""
        private set

    override val isNativeAvailable: Boolean
        get() = nativeReady && nativeIsAvailable()

    override fun isLoaded(): Boolean = handle != 0L

    override suspend fun load(modelPath: String) = withContext(Dispatchers.Default) {
        mutex.withLock {
            if (!nativeReady) {
                lastError = "无法加载 libyimi_llama.so"
                throw IllegalStateException(lastError)
            }
            if (!nativeIsAvailable()) {
                lastError = "当前 APK 未链接 llama.cpp 推理引擎"
                throw IllegalStateException(lastError)
            }
            if (handle != 0L) return@withLock
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
            val ptr = nativeLoadModel(modelPath, 2048, threads)
            if (ptr == 0L) {
                lastError = nativeLastError().ifBlank { "无法加载 GGUF 模型: $modelPath" }
                throw IllegalStateException(lastError)
            }
            handle = ptr
            lastError = ""
        }
    }

    override suspend fun generate(prompt: String, grammar: String, maxTokens: Int): String =
        withContext(Dispatchers.Default) {
            mutex.withLock {
                if (handle == 0L) {
                    lastError = "模型尚未加载"
                    throw IllegalStateException(lastError)
                }
                val output = nativeGenerate(handle, prompt, grammar, maxTokens)
                val nativeError = nativeLastError()
                if (output.isBlank()) {
                    lastError = nativeError.ifBlank { "模型没有生成有效内容" }
                    throw IllegalStateException(lastError)
                }
                if (nativeError.isNotBlank()) {
                    Log.w(TAG, "generate finished with warning: $nativeError")
                }
                lastError = nativeError
                output
            }
        }

    override fun release() {
        val ptr = handle
        handle = 0L
        if (ptr != 0L && nativeReady) {
            nativeRelease(ptr)
        }
    }

    private external fun nativeIsAvailable(): Boolean
    private external fun nativeLastError(): String
    private external fun nativeLoadModel(modelPath: String, nCtx: Int, nThreads: Int): Long
    private external fun nativeGenerate(handle: Long, prompt: String, grammar: String, maxTokens: Int): String
    private external fun nativeRelease(handle: Long)

    companion object {
        private const val TAG = "LlamaBridge"

        @JvmStatic
        val nativeReady: Boolean = try {
            System.loadLibrary("yimi_llama")
            true
        } catch (error: UnsatisfiedLinkError) {
            Log.e(TAG, "yimi_llama not loaded: ${error.message}")
            false
        }

        @JvmStatic
        val nativeLoadError: String? = if (nativeReady) null else "无法加载 libyimi_llama.so"
    }
}
