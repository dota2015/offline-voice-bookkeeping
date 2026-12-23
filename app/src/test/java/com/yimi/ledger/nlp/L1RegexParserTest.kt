package com.yimi.ledger.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class L1RegexParserTest {
    private val parser = L1RegexParser()
    private val today = LocalDate.of(2026, 12, 23)

    private fun hit(text: String) = parser.parse(text, today) as L1Result.Hit

    @Test
    fun lunch25() {
        val item = hit("午饭 25").items.single()
        assertEquals(25.0, item.amount, 0.0001)
        assertEquals("expense", item.type)
        assertEquals("餐饮", item.category)
        assertEquals("2026-12-23", item.date)
    }

    @Test
    fun taxiNoSpace() {
        val item = hit("打车15").items.single()
        assertEquals(15.0, item.amount, 0.0001)
        assertEquals("交通", item.category)
        assertEquals("expense", item.type)
    }

    @Test
    fun yesterdayCoffeeDecimal() {
        val item = hit("昨天买咖啡18.5").items.single()
        assertEquals(18.5, item.amount, 0.0001)
        assertEquals("餐饮", item.category)
        assertEquals("2026-12-22", item.date)
    }

    @Test
    fun salaryIncome() {
        val item = hit("工资8000").items.single()
        assertEquals(8000.0, item.amount, 0.0001)
        assertEquals("income", item.type)
        assertEquals("工资", item.category)
    }

    @Test
    fun redPacketIncome() {
        val item = hit("收红包200").items.single()
        assertEquals(200.0, item.amount, 0.0001)
        assertEquals("income", item.type)
        assertEquals("红包", item.category)
    }

    @Test
    fun dayBeforeYesterdaySubway() {
        val item = hit("前天地铁6块").items.single()
        assertEquals(6.0, item.amount, 0.0001)
        assertEquals("交通", item.category)
        assertEquals("2026-12-21", item.date)
        assertEquals("expense", item.type)
    }

    @Test
    fun merchantKeywords() {
        assertEquals("餐饮", hit("瑞幸12").items.single().category)
        assertEquals("餐饮", hit("星巴克32").items.single().category)
        assertEquals("交通", hit("滴滴28").items.single().category)
        assertEquals("通讯", hit("话费50").items.single().category)
        assertEquals("居住", hit("房租3500").items.single().category)
        assertEquals("餐饮", hit("美团外卖42").items.single().category)
    }

    @Test
    fun weekdayRelativeDate() {
        val item = hit("本周一地铁6").items.single()
        assertEquals("2026-12-21", item.date)
        assertEquals("交通", item.category)
    }

    @Test
    fun multiItemFallsThrough() {
        val result = parser.parse("昨天打车25，今天买咖啡18", today)
        assertTrue(result is L1Result.Miss)
    }

    @Test
    fun noAmountFallsThrough() {
        assertTrue(parser.parse("今天天气不错", today) is L1Result.Miss)
    }

    @Test
    fun clauseSplitWhenL2Unavailable() {
        val items = parser.parseClauses("昨天打车25，今天买咖啡18", today)
        assertEquals(2, items.size)
        assertEquals(25.0, items[0].amount, 0.0001)
        assertEquals("2026-12-22", items[0].date)
        assertEquals(18.0, items[1].amount, 0.0001)
        assertEquals("2026-12-23", items[1].date)
        assertEquals("餐饮", items[1].category)
    }
}
