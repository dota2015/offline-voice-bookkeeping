package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.ParseOutcome
import com.yimi.ledger.nlp.AccountResolver
import com.yimi.ledger.llama.LlamaEngine
import com.yimi.ledger.llama.ModelLifecycleManager
import java.io.File
import java.time.LocalDate

class ParsePipeline(
    private val l1: L1RegexParser = L1RegexParser(),
    private val l2: L2SemanticParser,
    private val lifecycle: ModelLifecycleManager,
    private val llama: LlamaEngine,
    private val llmModelFile: () -> File?,
) {
    suspend fun parse(text: String, today: LocalDate = LocalDate.now()): ParseOutcome {
        val cleaned = text.trim()
        when (val l1Result = l1.parse(cleaned, today)) {
            is L1Result.Hit -> return ParseOutcome(l1Result.items, cleaned, engine = "L1")
            is L1Result.Miss -> {
                val model = llmModelFile()
                if (model != null && llama.isNativeAvailable) {
                    val items = runCatching { l2.parse(cleaned, model.absolutePath, today) }.getOrDefault(emptyList())
                        .map { AccountResolver.resolve(cleaned, it) }
                    lifecycle.scheduleIdleUnload()
                    if (items.isNotEmpty()) {
                        return ParseOutcome(items, cleaned, engine = "L2")
                    }
                }
                val clauses = l1.parseClauses(cleaned, today)
                if (clauses.isNotEmpty()) {
                    return ParseOutcome(clauses, cleaned, engine = "L1-clauses")
                }
                return ParseOutcome(
                    items = emptyList(),
                    rawText = cleaned,
                    engine = "none",
                    fallbackReason = l1Result.reason,
                )
            }
        }
    }

    fun preloadLlmAsync() {
        val model = llmModelFile() ?: return
        if (!llama.isNativeAvailable) return
        lifecycle.cancelIdle()
        // Caller launches coroutine.
    }

    suspend fun preloadLlm() {
        val model = llmModelFile() ?: return
        if (!llama.isNativeAvailable) return
        runCatching { lifecycle.preload(model.absolutePath) }
    }

    fun scheduleUnload() = lifecycle.scheduleIdleUnload()
}
