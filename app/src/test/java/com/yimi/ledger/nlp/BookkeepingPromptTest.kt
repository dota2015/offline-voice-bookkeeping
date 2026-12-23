package com.yimi.ledger.nlp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BookkeepingPromptTest {
    @Test
    fun usesChatMlAndDisablesThinking() {
        val table = DateReferenceBuilder().build(LocalDate.of(2026, 12, 23))
        val prompt = BookkeepingPrompt.build("昨天打车25", table)

        assertTrue(prompt.startsWith("<s><|im_start|>system\n"))
        assertTrue(prompt.contains("<|im_start|>user\n"))
        assertTrue(prompt.contains("昨天打车25"))
        assertTrue(prompt.contains("2026-12-22"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n<think>\n\n</think>\n\n"))
        assertFalse(prompt.contains("<|im_start|>assistant\n<think>\n昨天"))
        assertTrue(prompt.contains("只输出 JSON"))
        assertTrue(prompt.contains("今天=2026-12-23"))
        assertTrue(prompt.length < 900)
    }
}
