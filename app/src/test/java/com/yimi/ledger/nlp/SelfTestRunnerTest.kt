package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.ParseOutcome
import com.yimi.ledger.data.model.ParsedTransaction
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SelfTestRunnerTest {
    @Test
    fun returnsParsedLunch() = runBlocking {
        val runner = SelfTestRunner(
            parse = { text, today, onStage ->
                onStage("推理中")
                ParseOutcome(
                    items = listOf(ParsedTransaction(35.0, "expense", "餐饮", today.toString(), "吃饭")),
                    rawText = text,
                    engine = "fake",
                )
            },
            timeoutMs = 2_000L,
        )
        val result = runner.run(today = LocalDate.of(2026, 12, 23))
        assertTrue(result.outcome?.items?.isNotEmpty() == true)
        assertEquals(35.0, result.outcome!!.items[0].amount, 0.0)
        assertEquals("餐饮", result.outcome!!.items[0].category)
    }

    @Test
    fun timesOutInsteadOfHanging() = runBlocking {
        val runner = SelfTestRunner(
            parse = { text, _, onStage ->
                onStage("加载模型")
                delay(2_000)
                ParseOutcome(emptyList(), text, engine = "none", fallbackReason = "llm-empty")
            },
            timeoutMs = 200L,
        )
        val result = runner.run()
        assertTrue(result.timedOut)
        assertTrue(result.error.orEmpty().contains("超时"))
        assertTrue(result.elapsedMs < 1_500L)
    }
}
