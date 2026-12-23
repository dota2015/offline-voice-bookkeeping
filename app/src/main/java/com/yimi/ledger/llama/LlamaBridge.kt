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

    override val isNativeAvailable: Boolean
        get() = nativeReady && nativeIsAvailable()

    override fun isLoaded(): Boolean = handle != 0L

    override suspend fun load(modelPath: String) = withContext(Dispatchers.Default) {
        mutex.withLock {
            if (!nativeReady) {
                throw IllegalStateException("llama JNI 未加载（当前为编译安全桩，或尚未打包 native .so）")
            }
            if (!nativeIsAvailable()) {
                throw IllegalStateException("当前 APK 使用 llama.cpp 桩实现。请按 README 接入 llama.cpp 子模块后重新编译。")
            }
            if (handle != 0L) return@withLock
            val ptr = nativeLoadModel(modelPath, 2048, 4)
            if (ptr == 0L) {
                throw IllegalStateException("无法加载 GGUF 模型: $modelPath")
            }
            handle = ptr
        }
    }

    override suspend fun generate(prompt: String, grammar: String, maxTokens: Int): String =
        withContext(Dispatchers.Default) {
            mutex.withLock {
                if (handle == 0L) throw IllegalStateException("模型尚未加载")
                nativeGenerate(handle, prompt, grammar, maxTokens)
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
            Log.w(TAG, "yimi_llama not loaded: ${error.message}")
            false
        }
    }
}
