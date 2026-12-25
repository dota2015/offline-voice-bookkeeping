package com.yimi.ledger.nlp

import com.yimi.ledger.llama.LlamaRuntime
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBudgetTest {
    @Test
    fun estimateIsPositiveAndGrowsWithCjkText() {
        val short = PromptBudget.estimateTokens("儿子买玩具30。")
        val longer = PromptBudget.estimateTokens("儿子买玩具30。".repeat(8))
        assertTrue(short > 0)
        assertTrue(longer > short)
    }

    @Test
    fun oldContextWindowCannotHoldBloatedPromptPlusJson() {
        val bloated = "二级分类：" + "烟酒茶叶、".repeat(180)
        val estimated = PromptBudget.estimateTokens(bloated)
        assertTrue(estimated > 700)
        assertFalse(PromptBudget.fitsContext(bloated, nCtx = 1024, maxTokens = 128))
        assertTrue(LlamaRuntime.N_CTX >= 2048)
        assertTrue(LlamaRuntime.MAX_DECODE_TOKENS >= 128)
        assertTrue(LlamaRuntime.N_CTX - LlamaRuntime.MAX_DECODE_TOKENS >= 1024)
    }
}
