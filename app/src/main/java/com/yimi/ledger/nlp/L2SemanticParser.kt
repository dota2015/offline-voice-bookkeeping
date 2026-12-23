package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.llama.ModelLifecycleManager
import java.time.LocalDate

class L2SemanticParser(
    private val lifecycle: ModelLifecycleManager,
    private val jsonParser: TransactionJsonParser = TransactionJsonParser(),
    private val dates: DateReferenceBuilder = DateReferenceBuilder(),
) {
    suspend fun parse(
        text: String,
        modelPath: String,
        today: LocalDate = LocalDate.now(),
    ): List<ParsedTransaction> {
        val table = dates.build(today)
        val prompt = BookkeepingPrompt.build(text, table)
        lifecycle.preload(modelPath)
        val raw = lifecycle.generate(prompt, GbnfGrammar.BOOKKEEPING, maxTokens = 320)
        return jsonParser.parse(raw, today)
    }
}
