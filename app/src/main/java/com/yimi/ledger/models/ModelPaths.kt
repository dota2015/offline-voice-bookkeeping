package com.yimi.ledger.models

import android.content.Context
import com.yimi.ledger.data.SettingsStore
import java.io.File

object ModelPaths {
    fun asrDir(context: Context): File = File(context.filesDir, "models/asr").apply { mkdirs() }
    fun llmDir(context: Context): File = File(context.filesDir, "models/llm").apply { mkdirs() }

    fun asrModel(context: Context) = File(asrDir(context), "model.int8.onnx")
    fun asrTokens(context: Context) = File(asrDir(context), "tokens.txt")

    fun llmModel(context: Context): File? {
        val dir = llmDir(context)
        val selected = context.getSharedPreferences(SettingsStore.MODEL_PREFS, Context.MODE_PRIVATE)
            .getString(SettingsStore.MODEL_KEY, SettingsStore.DEFAULT_LLM)
        val selectedFile = ModelCatalog.LLM_CHOICES.firstOrNull { it.id == selected }
            ?.files?.firstOrNull()?.fileName
        val preferred = listOfNotNull(
            selectedFile,
            "MiniCPM5-2B-Q4_K_M.gguf",
            "MiniCPM5-1B-Q4_K_M.gguf",
            "Qwen3.5-0.8B-Q4_K_M.gguf",
            "Qwen3.5-2B-Q4_K_M.gguf",
            "gemma-4-2b-it-Q4_K_M.gguf",
        )
        preferred.map { File(dir, it) }.firstOrNull { file ->
            val expected = if (file.name == "MiniCPM5-2B-Q4_K_M.gguf") ModelCatalog.MINICPM_SIZE else 0L
            GgufValidator.validate(file, expectedSize = expected).ok
        }?.let { return it }
        return dir.listFiles()?.firstOrNull { file ->
            file.extension.equals("gguf", true) && GgufValidator.validate(file).ok
        }
    }

    fun asrReady(context: Context): Boolean =
        asrModel(context).let { it.exists() && it.length() == 239_233_841L } &&
            asrTokens(context).let { it.exists() && it.length() == 315_894L }

    fun importFromExternalIfNeeded(context: Context) {
        val ext = context.getExternalFilesDir(null) ?: return
        copyIfMissing(File(ext, "models/asr/model.int8.onnx"), asrModel(context))
        copyIfMissing(File(ext, "models/asr/tokens.txt"), asrTokens(context))
        val extLlm = File(ext, "models/llm")
        extLlm.listFiles()?.filter { it.extension.equals("gguf", true) }?.forEach { src ->
            copyIfMissing(src, File(llmDir(context), src.name))
        }
    }

    private fun copyIfMissing(src: File, dest: File) {
        if (src.exists() && src.length() > 0 && (!dest.exists() || dest.length() == 0L)) {
            dest.parentFile?.mkdirs()
            src.copyTo(dest, overwrite = true)
        }
    }

    fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format("%.1f MB", mb)
        return String.format("%.2f GB", mb / 1024.0)
    }
}
