package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.llama.LlamaRuntime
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
        categories: List<String> = Categories.EXPENSE + Categories.INCOME + "转账",
        subcategories: Map<String, List<String>> = emptyMap(),
        usageObjects: List<String> = emptyList(),
        expenseCategories: List<String> = Categories.EXPENSE,
        incomeCategories: List<String> = Categories.INCOME,
        onStage: (String) -> Unit = {},
    ): List<ParsedTransaction> = parseDetailed(
        text = text,
        modelPath = modelPath,
        today = today,
        categories = categories,
        subcategories = subcategories,
        usageObjects = usageObjects,
        expenseCategories = expenseCategories,
        incomeCategories = incomeCategories,
        onStage = onStage,
    ).items

    suspend fun parseDetailed(
        text: String,
        modelPath: String,
        today: LocalDate = LocalDate.now(),
        categories: List<String> = Categories.EXPENSE + Categories.INCOME + "转账",
        subcategories: Map<String, List<String>> = emptyMap(),
        usageObjects: List<String> = emptyList(),
        expenseCategories: List<String> = Categories.EXPENSE,
        incomeCategories: List<String> = Categories.INCOME,
        onStage: (String) -> Unit = {},
    ): L2ParseResult {
        val table = dates.build(today)
        val prompt = BookkeepingPrompt.buildForModel(
            userText = text,
            dateTable = table,
            modelPath = modelPath,
            categories = categories,
            subcategories = subcategories,
            usageObjects = usageObjects,
        )
        val effectiveDetails = if (subcategories.isNotEmpty()) subcategories else Categories.SUBCATEGORIES
        val grammar = GbnfGrammar.dynamic(
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            subcategories = effectiveDetails,
            usageObjects = usageObjects,
        )
        onStage("加载模型")
        val loadStarted = System.currentTimeMillis()
        lifecycle.preload(modelPath)
        val loadMs = System.currentTimeMillis() - loadStarted
        onStage("推理中")
        val inferStarted = System.currentTimeMillis()
        val raw = lifecycle.generate(prompt, grammar, maxTokens = LlamaRuntime.MAX_DECODE_TOKENS)
        val inferMs = System.currentTimeMillis() - inferStarted
        onStage("解析结果")
        return L2ParseResult(
            items = jsonParser.parse(
                raw = raw,
                today = today,
                sourceText = text,
                allowedCategories = categories,
                allowedDetails = subcategories,
                usageObjects = usageObjects,
            ),
            rawOutput = raw,
            loadMs = loadMs,
            inferMs = inferMs,
        )
    }
}
