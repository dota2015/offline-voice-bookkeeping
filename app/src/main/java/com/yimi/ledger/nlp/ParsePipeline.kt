package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.ParseOutcome
import com.yimi.ledger.llama.LlamaEngine
import com.yimi.ledger.llama.ModelLifecycleManager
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
            )
        }
        if (!llama.isNativeAvailable) {
            return ParseOutcome(
                items = emptyList(),
                rawText = cleaned,
                engine = "none",
                fallbackReason = "native-missing",
            )
        }
        val items = runCatching { l2.parse(cleaned, model.absolutePath, today) }
            .getOrDefault(emptyList())
            .map { AccountResolver.resolve(cleaned, it) }
        lifecycle.scheduleIdleUnload()
        return if (items.isNotEmpty()) {
            ParseOutcome(items, cleaned, engine = "MiniCPM5-2B")
        } else {
            ParseOutcome(
                items = emptyList(),
                rawText = cleaned,
                engine = "none",
                fallbackReason = "llm-empty",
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
    }

    fun scheduleUnload() = lifecycle.scheduleIdleUnload()
}
