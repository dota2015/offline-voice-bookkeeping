package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.llama.ModelLifecycleManager
import java.time.LocalDate

data class L2ParseResult(
    val items: List<ParsedTransaction>,
    val rawOutput: String,
    val loadMs: Long,
    val inferMs: Long,
)

class L2SemanticParser(
    private val lifecycle: ModelLifecycleManager,
    private val jsonParser: TransactionJsonParser = TransactionJsonParser(),
    private val dates: DateReferenceBuilder = DateReferenceBuilder(),
) {
    suspend fun parse(
        text: String,
        modelPath: String,
        today: LocalDate = LocalDate.now(),
        onStage: (String) -> Unit = {},
    ): List<ParsedTransaction> = parseDetailed(text, modelPath, today, onStage).items

    suspend fun parseDetailed(
        text: String,
        modelPath: String,
        today: LocalDate = LocalDate.now(),
        onStage: (String) -> Unit = {},
    ): L2ParseResult {
        val table = dates.build(today)
        val prompt = BookkeepingPrompt.build(text, table)
        onStage("加载模型")
        val loadStarted = System.currentTimeMillis()
        lifecycle.preload(modelPath)
        val loadMs = System.currentTimeMillis() - loadStarted
        onStage("推理中")
        val inferStarted = System.currentTimeMillis()
        val raw = lifecycle.generate(prompt, GbnfGrammar.BOOKKEEPING, maxTokens = 128)
        val inferMs = System.currentTimeMillis() - inferStarted
        onStage("解析结果")
        return L2ParseResult(
            items = jsonParser.parse(raw, today),
            rawOutput = raw,
            loadMs = loadMs,
            inferMs = inferMs,
        )
    }
}
