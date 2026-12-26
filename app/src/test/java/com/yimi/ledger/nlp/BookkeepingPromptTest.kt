package com.yimi.ledger.nlp

import com.yimi.ledger.data.DefaultCatalog
import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.llama.LlamaRuntime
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
        assertTrue(PromptBudget.fitsContext(prompt))
    }

    @Test
    fun productionCatalogPromptKeepsUsageObjectAndFitsContext() {
        val prompt = productionPrompt("儿子买玩具30。", usageObjects = listOf("自己", "儿子", "女儿"))

        assertTrue(prompt.contains("儿子买玩具30。"))
        assertTrue(prompt.contains("常用对象：自己、儿子、女儿"))
        assertTrue(prompt.contains("category 必须使用下列名称："))
        assertTrue(prompt.contains("购物"))
        assertTrue(prompt.contains("玩具模型"))
        assertTrue(prompt.contains("\"subcategory\":\"儿子\""))
        assertTrue(prompt.contains("烟酒茶叶"))
        assertTrue(prompt.contains("打车网约车"))
        assertTrue(prompt.contains("宽带费"))
        assertTrue(prompt.contains("聚餐请客"))
        assertTrue(prompt.contains("允许按语义归类"))
        assertFalse(prompt.contains("二级分类：餐饮食品="))
        assertTrue(PromptBudget.fitsContext(prompt))
        assertTrue(PromptBudget.estimateTokens(prompt) + LlamaRuntime.MAX_DECODE_TOKENS < LlamaRuntime.N_CTX)
    }

    @Test
    fun semanticUtterancesStillSeeFullSecondaryCatalog() {
        val hotpot = productionPrompt("吃火锅88")
        val taxi = productionPrompt("打车25")
        val broadband = productionPrompt("交宽带费100")
        val english = productionPrompt("给儿子报英语班2000", usageObjects = listOf("自己", "儿子", "女儿"))

        listOf(hotpot, taxi, broadband, english).forEach { prompt ->
            defaultSubcategories.values.flatten().distinct().forEach { name ->
                assertTrue("missing secondary category $name", prompt.contains(name))
            }
            assertTrue(PromptBudget.fitsContext(prompt))
        }
        assertTrue(hotpot.contains("聚餐请客"))
        assertTrue(taxi.contains("打车网约车"))
        assertTrue(broadband.contains("宽带费"))
        assertTrue(english.contains("课外培训"))
        assertTrue(english.contains("常用对象：自己、儿子、女儿"))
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
}
