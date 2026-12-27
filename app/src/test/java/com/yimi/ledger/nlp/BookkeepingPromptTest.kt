package com.yimi.ledger.nlp

import com.yimi.ledger.data.DefaultCatalog
import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.llama.LlamaRuntime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BookkeepingPromptTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val table = DateReferenceBuilder().build(today)
    private val roots = DefaultCatalog.categories().map { it.name }.distinct()
    private val defaultSubcategories = Categories.SUBCATEGORIES.filterKeys { it in roots.toSet() }

    @Test
    fun usesChatMlAndDisablesThinking() {
        val prompt = BookkeepingPrompt.build("昨天打车25", table)

        assertTrue(prompt.startsWith("<s><|im_start|>system\n"))
        assertTrue(prompt.contains("<|im_start|>user\n"))
        assertTrue(prompt.contains("昨天打车25"))
        assertTrue(prompt.contains("2026-12-24"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n<think>\n\n</think>\n\n"))
        assertFalse(prompt.contains("<|im_start|>assistant\n<think>\n昨天"))
        assertTrue(prompt.contains("只输出 JSON"))
        assertTrue(prompt.contains("今天=2026-12-25"))
        assertEquals("昨天打车25", userTurn(prompt))
        assertTrue(systemTurn(prompt).contains("禁止编造用户没有说出的金额"))
        assertTrue(PromptBudget.fitsContext(prompt))
    }

    @Test
    fun cloudPromptPartsKeepRulesAndUserTextSeparate() {
        val parts = BookkeepingPrompt.buildParts("女儿买玩具35。", table)

        assertEquals("女儿买玩具35。", parts.user)
        assertTrue(parts.system.contains("只输出 JSON"))
        assertTrue(parts.system.contains("category 必须使用下列名称"))
        assertFalse(parts.system.contains("女儿买玩具35。"))
        assertFalse(parts.system.contains("<|im_start|>"))
        assertFalse(parts.user.contains("<|im_start|>"))
    }

    @Test
    fun productionCatalogPromptKeepsUsageObjectAndFitsContext() {
        val prompt = productionPrompt("女儿买玩具35。", usageObjects = listOf("自己", "儿子", "女儿"))

        assertTrue(prompt.contains("女儿买玩具35。"))
        assertTrue(prompt.contains("常用对象：自己、儿子、女儿"))
        assertTrue(prompt.contains("category 必须使用下列名称："))
        assertTrue(prompt.contains("购物"))
        assertTrue(prompt.contains("童装玩具"))
        assertTrue(prompt.contains("烟酒茶叶"))
        assertTrue(prompt.contains("打车网约车"))
        assertTrue(prompt.contains("宽带流量"))
        assertTrue(prompt.contains("聚餐请客"))
        assertTrue(prompt.contains("语义最匹配"))
        assertFalse(prompt.contains("二级分类：餐饮食品="))
        assertEquals("女儿买玩具35。", userTurn(prompt))
        assertFalse(systemTurn(prompt).contains("女儿买玩具35。"))
        assertTrue(PromptBudget.fitsContext(prompt))
        assertTrue(PromptBudget.estimateTokens(prompt) + LlamaRuntime.MAX_DECODE_TOKENS < LlamaRuntime.N_CTX)
    }

    @Test
    fun promptDoesNotEmbedConcreteFewShotBills() {
        val prompt = productionPrompt("女儿买玩具35。", usageObjects = listOf("自己", "儿子", "女儿"))

        assertFalse(prompt.contains("儿子买玩具30"))
        assertFalse(prompt.contains("吃火锅88"))
        assertFalse(prompt.contains("支付宝转微信500"))
        assertFalse(prompt.contains("\"amount\":30"))
        assertFalse(prompt.contains("\"amount\":88"))
        assertFalse(prompt.contains("\"amount\":500"))
        assertFalse(systemTurn(prompt).contains("30"))
        assertFalse(systemTurn(prompt).contains("88"))
        assertFalse(systemTurn(prompt).contains("500"))
        assertTrue(prompt.contains("童装玩具"))
        assertTrue(prompt.contains("聚餐请客"))
        assertTrue(prompt.contains("常用对象：自己、儿子、女儿"))
        assertTrue(prompt.contains("只解析用户消息里实际提到的账单"))
        assertTrue(PromptBudget.fitsContext(prompt))
        assertTrue(LlamaRuntime.N_CTX == 4096)
    }

    @Test
    fun semanticUtterancesStillSeeFullSecondaryCatalog() {
        val hotpot = productionPrompt("吃火锅88")
        val taxi = productionPrompt("打车25")
        val broadband = productionPrompt("交宽带流量100")
        val english = productionPrompt("给儿子报英语班2000", usageObjects = listOf("自己", "儿子", "女儿"))

        listOf(hotpot, taxi, broadband, english).forEach { prompt ->
            defaultSubcategories.values.flatten().distinct().forEach { name ->
                assertTrue("missing secondary category $name", prompt.contains(name))
            }
            assertTrue(PromptBudget.fitsContext(prompt))
        }
        assertTrue(hotpot.contains("聚餐请客"))
        assertTrue(taxi.contains("打车网约车"))
        assertTrue(broadband.contains("宽带流量"))
        assertTrue(english.contains("培训课程"))
        assertTrue(english.contains("常用对象：自己、儿子、女儿"))
        assertEquals("吃火锅88", userTurn(hotpot))
        assertFalse(systemTurn(hotpot).contains("吃火锅88"))
    }

    @Test
    fun extendedCustomCatalogStillFitsContext() {
        val extraCategories = (1..40).map { "自定义分类$it" }
        val extraObjects = (1..30).map { "家人$it" }
        val extraSubs = defaultSubcategories + extraCategories.associateWith { parent ->
            (1..3).map { "$parent-二级$it" }
        } + mapOf(
            "购物" to (defaultSubcategories.getValue("购物") + (1..20).map { "定制二级$it" }),
        )
        val prompt = BookkeepingPrompt.build(
            userText = "昨天晚上和儿子还有女儿一起在超市买了很多玩具和零食一共花了三百二十八块五毛钱还用支付宝付的。",
            dateTable = table,
            categories = roots + extraCategories,
            subcategories = extraSubs,
            usageObjects = listOf("自己", "儿子", "女儿") + extraObjects,
        )

        assertTrue(prompt.contains("儿子"))
        assertTrue(prompt.contains("女儿"))
        assertTrue(prompt.contains("自定义分类1"))
        assertTrue(prompt.contains("自定义分类40-二级3"))
        assertTrue(prompt.contains("定制二级20"))
        assertTrue(prompt.contains("家人30"))
        assertTrue(prompt.contains("烟酒茶叶"))
        assertTrue(PromptBudget.fitsContext(prompt))
        assertTrue(PromptBudget.headroom(prompt) >= LlamaRuntime.MIN_DECODE_HEADROOM)
    }

    @Test
    fun fullSubcategoryCatalogIsIncludedInDefaultPrompt() {
        val prompt = productionPrompt("今天吃饭35。")
        defaultSubcategories.values.flatten().distinct().forEach { name ->
            assertTrue("missing secondary category $name", prompt.contains(name))
        }
        assertTrue(prompt.contains("二级分类：餐饮="))
        assertFalse(prompt.contains("原话相关二级分类"))
    }

    @Test
    fun usesQwenTemplateWithoutLeadingBosToken() {
        val prompt = BookkeepingPrompt.buildForModel(
            userText = "昨天打车25",
            dateTable = table,
            modelPath = "/files/models/llm/Qwen3.5-0.8B-Q4_K_M.gguf",
            categories = roots,
            subcategories = defaultSubcategories,
        )
        assertTrue(prompt.startsWith("<|im_start|>system\n"))
        assertFalse(prompt.startsWith("<s>"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n<think>\n\n</think>\n\n"))
        assertTrue(PromptBudget.fitsContext(prompt))
    }

    @Test
    fun usesGemma4TurnAndThoughtChannelTemplate() {
        val prompt = BookkeepingPrompt.buildForModel(
            userText = "前天买菜50",
            dateTable = table,
            modelPath = "/files/models/llm/gemma-4-2b-it-Q4_K_M.gguf",
            categories = roots,
            subcategories = defaultSubcategories,
        )
        assertTrue(prompt.startsWith("<|turn>system\n"))
        assertTrue(prompt.contains("<|turn>user\n前天买菜50<turn|>"))
        assertTrue(prompt.endsWith("<|turn>model\n<|channel>thought\n<channel|>"))
        assertFalse(prompt.contains("<|im_start|>"))
        assertFalse(prompt.contains("<s>"))
        assertTrue(prompt.contains("前天=2026-12-23"))
        assertTrue(prompt.contains("上周："))
        assertTrue(PromptBudget.fitsContext(prompt))
    }

    @Test
    fun buildSystemPromptHasNoChatControlTokens() {
        val sys = BookkeepingPrompt.buildSystemPrompt(
            dateTable = table,
            categories = roots,
            subcategories = defaultSubcategories,
            usageObjects = listOf("女儿"),
        )
        assertFalse(sys.contains("<s>"))
        assertFalse(sys.contains("<|im_start|>"))
        assertFalse(sys.contains("<think>"))
        assertFalse(sys.contains("<|turn>"))
        assertTrue(sys.contains("usageObject"))
        assertTrue(sys.contains("前天=2026-12-23"))
    }

    private fun productionPrompt(
        userText: String,
        usageObjects: List<String> = listOf("自己"),
    ): String = BookkeepingPrompt.build(
        userText = userText,
        dateTable = table,
        categories = roots,
        subcategories = defaultSubcategories,
        usageObjects = usageObjects,
    )

    private fun systemTurn(prompt: String): String {
        return prompt.substringAfter("<|im_start|>system\n").substringBefore("<|im_end|>")
    }

    private fun userTurn(prompt: String): String {
        return prompt.substringAfter("<|im_start|>user\n").substringBefore("<|im_end|>")
    }
}
