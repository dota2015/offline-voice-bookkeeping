package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.ParseOutcome
import com.yimi.ledger.llama.LlamaBridge
import com.yimi.ledger.llama.LlamaEngine
import com.yimi.ledger.llama.ModelLifecycleManager
import com.yimi.ledger.models.GgufValidator
import com.yimi.ledger.models.ModelCatalog
import java.io.File
import java.time.LocalDate

class ParsePipeline(
    private val l2: L2SemanticParser,
    private val lifecycle: ModelLifecycleManager,
    private val llama: LlamaEngine,
    private val llmModelFile: () -> File?,
) {
    fun llmReady(): Boolean = llmModelFile() != null

    suspend fun parse(text: String, today: LocalDate = LocalDate.now()): ParseOutcome {
        val cleaned = text.trim()
        if (cleaned.isBlank()) {
            return ParseOutcome(emptyList(), cleaned, engine = "none", fallbackReason = "empty")
        }
        val model = llmModelFile()
        if (model == null) {
            return ParseOutcome(
                items = emptyList(),
                rawText = cleaned,
                engine = "none",
                fallbackReason = "llm-missing",
                detail = "未找到可用的 MiniCPM5-2B GGUF",
            )
        }
        val expected = if (model.name == ModelCatalog.MINICPM_FILE) ModelCatalog.MINICPM_SIZE else 0L
        val gguf = GgufValidator.validate(model, expectedSize = expected)
        if (!gguf.ok) {
            return ParseOutcome(
                items = emptyList(),
                rawText = cleaned,
                engine = "none",
                fallbackReason = "gguf-invalid",
                detail = gguf.reason,
            )
        }
        if (!llama.isNativeAvailable) {
            val detail = (llama as? LlamaBridge)?.let { LlamaBridge.nativeLoadError } ?: "native llama.cpp 不可用"
            return ParseOutcome(
                items = emptyList(),
                rawText = cleaned,
                engine = "none",
                fallbackReason = "native-missing",
                detail = detail,
            )
        }
        val parsed = runCatching { l2.parse(cleaned, model.absolutePath, today) }
        lifecycle.scheduleIdleUnload()
        val error = parsed.exceptionOrNull()
        if (error != null) {
            val loadFailed = error.message.orEmpty().contains("加载") || error.message.orEmpty().contains("GGUF")
            return ParseOutcome(
                items = emptyList(),
                rawText = cleaned,
                engine = "none",
                fallbackReason = if (loadFailed) "llm-load-failed" else "llm-error",
                detail = error.message,
            )
        }
        val items = parsed.getOrDefault(emptyList()).map { AccountResolver.resolve(cleaned, it) }
        return if (items.isNotEmpty()) {
            ParseOutcome(items, cleaned, engine = "MiniCPM5-2B")
        } else {
            ParseOutcome(
                items = emptyList(),
                rawText = cleaned,
                engine = "none",
                fallbackReason = "llm-empty",
                detail = (llama as? LlamaBridge)?.lastError,
            )
        }
    }

    fun preloadLlmAsync() {
        val model = llmModelFile() ?: return
        if (!llama.isNativeAvailable) return
        lifecycle.cancelIdle()
    }

    suspend fun preloadLlm() {
        val model = llmModelFile() ?: return
        if (!llama.isNativeAvailable) return
        runCatching { lifecycle.preload(model.absolutePath) }
            .onFailure { /* surfaced later by parse() / self-test */ }
    }

    fun scheduleUnload() = lifecycle.scheduleIdleUnload()
}
