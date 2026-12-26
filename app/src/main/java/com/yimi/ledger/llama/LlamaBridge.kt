package com.yimi.ledger.llama

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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

    @Volatile
    var lastRawOutput: String = ""
        private set

    @Volatile
    var lastLoadMs: Long = 0L
        private set

    @Volatile
    var lastInferMs: Long = 0L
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
            val threads = 4
            val started = System.currentTimeMillis()
            val ptr = nativeLoadModel(modelPath, LlamaRuntime.N_CTX, threads)
            lastLoadMs = System.currentTimeMillis() - started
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
                val started = System.currentTimeMillis()
                val cancelHook = coroutineContext[Job]?.invokeOnCompletion { cause ->
                    if (cause != null && nativeReady) nativeRequestCancel()
                }
                val output = try {
                    String(nativeGenerate(handle, prompt, grammar, maxTokens), Charsets.UTF_8)
                } finally {
                    cancelHook?.dispose()
                }
                lastInferMs = System.currentTimeMillis() - started
                lastRawOutput = output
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
        // Native generate/load hold g_mutex; release waits for that lock inside JNI.
        val ptr = handle
        handle = 0L
        if (ptr != 0L && nativeReady) {
            nativeRelease(ptr)
        }
    }

    fun nativeLibraryReport(context: android.content.Context): String {
        val abi = android.os.Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        val so = java.io.File(context.applicationInfo.nativeLibraryDir, "libyimi_llama.so")
        val bytes = if (so.exists()) so.readBytes() else ByteArray(0)
        val stub = bytes.toString(Charsets.ISO_8859_1).contains("llama.cpp stub")
        return buildString {
            appendLine("nativeReady=$nativeReady")
            appendLine("nativeAvailable=$isNativeAvailable")
            appendLine("nativeLoadError=${nativeLoadError ?: "none"}")
            appendLine("abi=$abi")
            appendLine("libPath=${so.absolutePath}")
            appendLine("libExists=${so.exists()}")
            appendLine("libSize=${so.length()}")
            appendLine("libStub=$stub")
            appendLine("loaded=${isLoaded()}")
            appendLine("lastLoadMs=$lastLoadMs")
            appendLine("lastInferMs=$lastInferMs")
            appendLine("buildInfo=${buildInfo()}")
            appendLine("lastStats=${lastStats().ifBlank { "none" }}")
            appendLine("lastError=${lastError.ifBlank { "none" }}")
        }.trimEnd()
    }

    fun lastStats(): String = if (nativeReady) nativeLastStats() else ""

    fun drainStages(): String = if (nativeReady) nativeDrainStages() else ""

    fun requestCancel() {
        if (nativeReady) nativeRequestCancel()
    }

    fun buildInfo(): String = if (nativeReady) nativeBuildInfo() else "native library not loaded"

    private external fun nativeIsAvailable(): Boolean
    private external fun nativeLastError(): String
    private external fun nativeLastStats(): String
    private external fun nativeBuildInfo(): String
    private external fun nativeRequestCancel()
    private external fun nativeDrainStages(): String
    private external fun nativeLoadModel(modelPath: String, nCtx: Int, nThreads: Int): Long
    private external fun nativeGenerate(handle: Long, prompt: String, grammar: String, maxTokens: Int): ByteArray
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
