package com.yimi.ledger.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TransactionJsonParserTest {
    private val parser = TransactionJsonParser()
    private val today = LocalDate.of(2026, 12, 23)

    @Test
    fun parseMultiItemArray() {
        val raw = """
            [
              {"amount":25,"type":"expense","category":"交通","date":"2026-12-22","note":"打车"},
              {"amount":18.5,"type":"expense","category":"餐饮","date":"2026-12-23","note":"咖啡"}
            ]
        """.trimIndent()
        val items = parser.parse(raw, today)
        assertEquals(2, items.size)
        assertEquals(25.0, items[0].amount, 0.0001)
        assertEquals("交通", items[0].category)
        assertEquals(18.5, items[1].amount, 0.0001)
        assertEquals("咖啡", items[1].note)
    }

    @Test
    fun parseSingleObject() {
        val items = parser.parse(
            """{"amount":8000,"type":"income","category":"工资","date":"2026-12-23","note":"工资"}""",
            today,
        )
        assertEquals(1, items.size)
        assertEquals("income", items[0].type)
        assertEquals("工资", items[0].category)
    }

    @Test
    fun recoverFromMarkdownFenceAndTrailingText() {
        val raw = """
            好的，结果如下：
            ```json
            [{"amount":6,"type":"expense","category":"交通","date":"2026-12-21","note":"地铁"}]
            ```
            解析完成
        """.trimIndent()
        val items = parser.parse(raw, today)
        assertEquals(1, items.size)
        assertEquals(6.0, items[0].amount, 0.0001)
    }

    @Test
    fun recoverMalformedTruncatedArray() {
        val raw = """[{"amount":25,"type":"expense","category":"交通","date":"2026-12-22","note":"打车"},{"amount":18"""
        val items = parser.parse(raw, today)
        assertEquals(1, items.size)
        assertEquals("打车", items[0].note)
    }

    @Test
    fun newlySupportedPetCategoryIsPreserved() {
        val items = parser.parse(
            """[{"amount":9,"type":"expense","category":"宠物","date":"2026-12-23","note":"猫粮"}]""",
            today,
        )
        assertEquals("宠物", items[0].category)
    }

    @Test
    fun relativeDateInJson() {
        val items = parser.parse(
            """[{"amount":9,"type":"expense","category":"餐饮","date":"昨天","note":"早餐"}]""",
            today,
        )
        assertEquals("2026-12-22", items[0].date)
    }

    @Test
    fun emptyOnGarbage() {
        assertTrue(parser.parse("完全不是 JSON", today).isEmpty())
    }

    @Test
    fun parsesUsageObjectAndGuessesToySubcategory() {
        val items = parser.parse(
            """[{"amount":30,"type":"expense","category":"购物","date":"2026-12-25","note":"买玩具","subcategory":"儿子","detailCategory":""}]""",
            today,
            sourceText = "儿子买玩具30。",
        )
        assertEquals(1, items.size)
        assertEquals(30.0, items[0].amount, 0.0001)
        assertEquals("购物", items[0].category)
        assertEquals("儿子", items[0].subcategory)
        assertEquals("待归类", items[0].detailCategory)
        assertEquals("买玩具", items[0].note)
    }

    @Test
    fun keepsSemanticSecondaryCategoryFromCatalog() {
        val items = parser.parse(
            raw = """[{"amount":88,"type":"expense","category":"餐饮","date":"2026-12-25","note":"吃火锅","subcategory":"","detailCategory":"聚餐请客"}]""",
            today = today,
            sourceText = "吃火锅88",
            allowedDetails = mapOf("餐饮" to listOf("早餐", "午餐", "聚餐请客")),
        )
        assertEquals("餐饮", items[0].category)
        assertEquals("聚餐请客", items[0].detailCategory)
        assertEquals("吃火锅", items[0].note)
    }

    @Test
    fun dropsUnknownSecondaryCategoryMissingFromCatalogAndSource() {
        val items = parser.parse(
            raw = """[{"amount":88,"type":"expense","category":"餐饮","date":"2026-12-25","note":"吃火锅","subcategory":"","detailCategory":"火星消费"}]""",
            today = today,
            sourceText = "吃火锅88",
            allowedDetails = mapOf("餐饮" to listOf("早餐", "午餐", "聚餐请客")),
        )
        assertEquals("待归类", items[0].detailCategory)
    }

    @Test
    fun dropsHallucinatedUsageObjectMissingFromSource() {
        val items = parser.parse(
            """[{"amount":30,"type":"expense","category":"购物","date":"2026-12-25","note":"买玩具","subcategory":"女儿","detailCategory":""}]""",
            today,
            sourceText = "儿子买玩具30。",
        )
        assertEquals("儿子", items[0].subcategory)
    }

    @Test
    fun recoversUsageObjectFromModelNoteAndRemovesItFromNote() {
        val items = parser.parse(
            raw = """[{"amount":36,"type":"expense","category":"购物","date":"2026-12-26","note":"女儿买玩具","subcategory":"","detailCategory":"待归类"}]""",
            today = today,
            sourceText = "女儿买玩具36",
            usageObjects = listOf("自己", "女儿"),
        )
        assertEquals("女儿", items[0].subcategory)
        assertEquals("买玩具", items[0].note)
    }

    @Test
    fun rejectsNonPersonModelObjectAndUsesPersonFromSource() {
        val items = parser.parse(
            raw = """[{"amount":35,"type":"expense","category":"购物","date":"2026-12-26","note":"女儿","subcategory":"玩具","detailCategory":"待归类"}]""",
            today = today,
            sourceText = "女儿昨天买玩具35。",
            usageObjects = listOf("自己", "儿子", "女儿"),
        )
        assertEquals("女儿", items[0].subcategory)
        assertEquals("买玩具", items[0].note)
    }

    @Test
    fun extractsCommonPersonObjectWhenNotMaintained() {
        val items = parser.parse(
            raw = """[{"amount":50,"type":"expense","category":"购物","date":"2026-12-26","note":"给小孩买书","subcategory":"","detailCategory":"图书文具"}]""",
            today = today,
            sourceText = "给小孩买书50",
        )
        assertEquals("小孩", items[0].subcategory)
        assertEquals("买书", items[0].note)
    }

    @Test
    fun stripsThinkBlocksBeforeParsing() {
        val raw = """
            <think>
            先分析金额和分类
            </think>
            [{"amount":25,"type":"expense","category":"交通","date":"2026-12-22","note":"打车"}]
        """.trimIndent()
        val items = parser.parse(raw, today)
        assertEquals(1, items.size)
        assertEquals(25.0, items[0].amount, 0.0001)
        assertEquals("打车", items[0].note)
    }

    @Test
    fun dropsPhantomBillsWhoseAmountIsMissingFromSource() {
        val items = parser.parse(
            raw = """
                [
                  {"amount":35,"type":"expense","category":"购物","date":"2026-12-26","note":"买玩具","subcategory":"女儿","detailCategory":"待归类"},
                  {"amount":88,"type":"expense","category":"餐饮","date":"2026-12-26","note":"吃饭","subcategory":"","detailCategory":""}
                ]
            """.trimIndent(),
            today = today,
            sourceText = "女儿买玩具35。",
            usageObjects = listOf("自己", "儿子", "女儿"),
        )
        assertEquals(1, items.size)
        assertEquals(35.0, items[0].amount, 0.0001)
        assertEquals("购物", items[0].category)
        assertEquals("女儿", items[0].subcategory)
        assertEquals("待归类", items[0].detailCategory)
    }

    @Test
    fun keepsBothGroundedAmountsInMultiBillUtterance() {
        val items = parser.parse(
            raw = """
                [
                  {"amount":35,"type":"expense","category":"餐饮","date":"2026-12-23","note":"午饭","subcategory":"","detailCategory":""},
                  {"amount":20,"type":"expense","category":"交通","date":"2026-12-23","note":"打车","subcategory":"","detailCategory":""}
                ]
            """.trimIndent(),
            today = today,
            sourceText = "午饭35打车20",
        )
        assertEquals(2, items.size)
        assertEquals(35.0, items[0].amount, 0.0001)
        assertEquals(20.0, items[1].amount, 0.0001)
    }

    @Test
    fun keepsChineseNumeralAmountFromSource() {
        val items = parser.parse(
            raw = """[{"amount":35,"type":"expense","category":"购物","date":"2026-12-26","note":"买玩具","subcategory":"女儿","detailCategory":"待归类"}]""",
            today = today,
            sourceText = "女儿买玩具三十五块",
            usageObjects = listOf("自己", "儿子", "女儿"),
        )
        assertEquals(1, items.size)
        assertEquals(35.0, items[0].amount, 0.0001)
        assertEquals("女儿", items[0].subcategory)
    }

    @Test
    fun recoversDaughterUsageObjectWhenModelCopiesWrongName() {
        val items = parser.parse(
            raw = """[{"amount":35,"type":"expense","category":"购物","date":"2026-12-26","note":"买玩具","subcategory":"儿子","detailCategory":"待归类"}]""",
            today = today,
            sourceText = "女儿买玩具35。",
            usageObjects = listOf("自己", "儿子", "女儿"),
        )
        assertEquals(1, items.size)
        assertEquals("女儿", items[0].subcategory)
    }

    @Test
    fun recoversDaughterUsageObjectWhenModelLeavesItBlank() {
        val items = parser.parse(
            raw = """[{"amount":35,"type":"expense","category":"购物","date":"2026-12-26","note":"买玩具","subcategory":"","detailCategory":""}]""",
            today = today,
            sourceText = "女儿买玩具35。",
            usageObjects = listOf("自己", "儿子", "女儿"),
        )
        assertEquals("女儿", items[0].subcategory)
        assertEquals("待归类", items[0].detailCategory)
    }

    @Test
    fun parsesUsageObjectKeyAndGemmaThoughtChannel() {
        val raw = """
            <|channel>thought
            分析中
            <channel|>[{"date":"2026-12-23","note":"买玩具","usageObject":"女儿","amount":35,"type":"expense","category":"母婴亲子","detailCategory":"童装玩具"}]<turn|>
        """.trimIndent()
        val items = parser.parse(
            raw = raw,
            today = today,
            sourceText = "给女儿买玩具35",
            usageObjects = listOf("自己", "女儿"),
        )
        assertEquals(1, items.size)
        assertEquals("母婴亲子", items[0].category)
        assertEquals("童装玩具", items[0].detailCategory)
        assertEquals("女儿", items[0].subcategory)
        assertEquals("买玩具", items[0].note)
    }

    @Test
    fun doesNotLeakUsageObjectAcrossMultipleBills() {
        val raw = """
            [
              {"date":"2026-12-23","note":"买玩具","usageObject":"女儿","amount":35,"type":"expense","category":"母婴亲子","detailCategory":"童装玩具"},
              {"date":"2026-12-23","note":"吃午饭","usageObject":"","amount":20,"type":"expense","category":"餐饮","detailCategory":"三餐外卖"}
            ]
        """.trimIndent()
        val items = parser.parse(
            raw = raw,
            today = today,
            sourceText = "给女儿买玩具35，自己吃午饭20",
            usageObjects = listOf("自己", "女儿"),
        )
        assertEquals(2, items.size)
        assertEquals("女儿", items[0].subcategory)
        assertEquals("自己", items[1].subcategory)
    }

    @Test
    fun normalizesSelfPronounToSelf() {
        val items = parser.parse(
            raw = """[{"date":"2026-12-23","note":"吃饭","usageObject":"我","amount":35,"type":"expense","category":"餐饮","detailCategory":"三餐外卖"}]""",
            today = today,
            sourceText = "我今天吃饭35",
        )
        assertEquals("自己", items[0].subcategory)
    }

    @Test
    fun recoversRelativeDateFromSourceWhenModelDefaultsToToday() {
        val items = parser.parse(
            raw = """[{"date":"2026-12-23","note":"买菜","usageObject":"","amount":50,"type":"expense","category":"餐饮","detailCategory":"食材买菜"}]""",
            today = today,
            sourceText = "前天买菜50",
        )
        assertEquals("2026-12-21", items[0].date)
    }

    @Test
    fun overridesWrongModelDateWithDeterministicLastWeekday() {
        val sunday = LocalDate.of(2026, 12, 27)
        val items = parser.parse(
            raw = """[{"date":"2026-12-25","note":"看电影","usageObject":"自己","amount":90,"type":"expense","category":"娱乐","detailCategory":"影音演出"}]""",
            today = sunday,
            sourceText = "上周五看电影90",
        )
        assertEquals("2026-12-18", items[0].date)
    }

    @Test
    fun recoversMultiBillUsageObjectFromNoteWhenModelDefaultsToSelf() {
        val items = parser.parse(
            raw = """[{"date":"2026-12-27","note":"给女儿买玩具","usageObject":"自己","amount":35,"type":"expense","category":"母婴亲子","detailCategory":"童装玩具"},{"date":"2026-12-27","note":"吃午饭","usageObject":"自己","amount":20,"type":"expense","category":"餐饮","detailCategory":"三餐外卖"}]""",
            today = LocalDate.of(2026, 12, 27),
            sourceText = "给女儿买玩具35，我自己吃午饭20",
            usageObjects = listOf("自己", "女儿"),
        )
        assertEquals(2, items.size)
        assertEquals("女儿", items[0].subcategory)
        assertEquals("买玩具", items[0].note)
        assertEquals("自己", items[1].subcategory)
    }

    @Test
    fun parsesYesterdaySonToyUtterance() {
        val sunday = LocalDate.of(2026, 12, 27)
        val items = parser.parse(
            raw = """[{"date":"2026-12-27","note":"昨天儿子买玩具","usageObject":"儿子","amount":35,"type":"expense","category":"母婴亲子","detailCategory":"童装玩具"}]""",
            today = sunday,
            sourceText = "昨天儿子买玩具 35",
            usageObjects = listOf("自己", "儿子", "女儿"),
        )
        assertEquals(1, items.size)
        assertEquals("2026-12-26", items[0].date)
        assertEquals("儿子", items[0].subcategory)
        assertEquals("买玩具", items[0].note)
        assertEquals("母婴亲子", items[0].category)
        assertEquals("童装玩具", items[0].detailCategory)
        assertEquals(35.0, items[0].amount, 0.001)
    }
}
