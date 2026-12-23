package com.yimi.ledger.diag

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.yimi.ledger.BuildConfig
import com.yimi.ledger.data.model.ParseOutcome
import com.yimi.ledger.llama.LlamaBridge
import com.yimi.ledger.models.GgufValidator
import com.yimi.ledger.models.ModelPaths
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DiagnosticLog {
    private const val MAX_BYTES = 512 * 1024
    private val lock = Any()
    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.CHINA)

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        logFile().parentFile?.mkdirs()
        append("诊断日志已启动")
    }

    fun logFile(): File {
        val ctx = appContext ?: error("DiagnosticLog 尚未初始化")
        return File(ctx.filesDir, "logs/xiajie-diagnostics.log")
    }

    fun append(message: String) {
        val ctx = appContext ?: return
        val line = "${timeFormat.format(Date())}  $message\n"
        synchronized(lock) {
            val file = File(ctx.filesDir, "logs/xiajie-diagnostics.log")
            file.parentFile?.mkdirs()
            file.appendText(line)
            trimIfNeeded(file)
        }
    }

    fun appendError(message: String, error: Throwable) {
        append(message)
        append(stackTrace(error))
    }

    fun recordParse(source: String, outcome: ParseOutcome, elapsedMs: Long, error: Throwable? = null) {
        append("---- $source ----")
        append("input=${outcome.rawText}")
        append("elapsedMs=$elapsedMs engine=${outcome.engine} reason=${outcome.fallbackReason ?: "ok"}")
        append("detail=${outcome.detail ?: ""}")
        append("loadMs=${outcome.loadMs ?: -1} inferMs=${outcome.inferMs ?: -1}")
        append("inferStats=${outcome.detail ?: ""}")
        append("rawModelOutput=${outcome.rawModelOutput ?: ""}")
        append(
            "parsed=" + outcome.items.joinToString(" | ") {
                "${it.type}/${it.amount}/${it.category}/${it.date}/${it.note}"
            }.ifBlank { "(empty)" },
        )
        if (error != null) append(stackTrace(error))
    }

    fun snapshot(context: Context, llama: LlamaBridge): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mem)
        val model = ModelPaths.llmModel(context)
        val gguf = model?.let { GgufValidator.validate(it, expectedSize = com.yimi.ledger.models.ModelCatalog.MINICPM_SIZE) }
        val header = buildString {
            appendLine("霞姐记账诊断日志")
            appendLine("version=${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("device=${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("android=${Build.VERSION.RELEASE} sdk=${Build.VERSION.SDK_INT}")
            appendLine("abi=${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine("availMemMb=${mem.availMem / (1024 * 1024)} totalMemMb=${mem.totalMem / (1024 * 1024)} lowMemory=${mem.lowMemory}")
            appendLine(llama.nativeLibraryReport(context))
            if (model == null) {
                appendLine("gguf=missing")
            } else {
                appendLine("ggufPath=${model.absolutePath}")
                appendLine("ggufSize=${model.length()}")
                appendLine("ggufMagic=${GgufValidator.hasMagic(model)}")
                appendLine("ggufCheck=${gguf?.ok} ${gguf?.reason.orEmpty()}")
            }
            appendLine("---- persisted ----")
        }
        val persisted = synchronized(lock) {
            val file = File(context.filesDir, "logs/xiajie-diagnostics.log")
            if (file.exists()) file.readText() else "(empty)"
        }
        return header + persisted
    }

    private fun trimIfNeeded(file: File) {
        if (file.length() <= MAX_BYTES) return
        val text = file.readText()
        file.writeText(text.takeLast(MAX_BYTES / 2))
    }

    private fun stackTrace(error: Throwable): String {
        val writer = StringWriter()
        error.printStackTrace(PrintWriter(writer))
        return writer.toString()
    }
}
