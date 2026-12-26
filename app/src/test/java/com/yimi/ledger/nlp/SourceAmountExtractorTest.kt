package com.yimi.ledger.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceAmountExtractorTest {
    @Test
    fun extractsArabicAmountsWithCurrencyUnits() {
        assertEquals(listOf(35.0), SourceAmountExtractor.extract("女儿买玩具35。"))
        assertEquals(listOf(35.0), SourceAmountExtractor.extract("35块"))
        assertEquals(listOf(35.0), SourceAmountExtractor.extract("35元"))
        assertEquals(listOf(35.5), SourceAmountExtractor.extract("35.5"))
        assertEquals(listOf(35.5), SourceAmountExtractor.extract("35块5"))
        assertEquals(listOf(35.0), SourceAmountExtractor.extract("３５元"))
    }

    @Test
    fun extractsChineseNumerals() {
        assertEquals(listOf(35.0), SourceAmountExtractor.extract("三十五"))
        assertEquals(listOf(35.0), SourceAmountExtractor.extract("三十五块"))
        assertEquals(listOf(200.0), SourceAmountExtractor.extract("两百"))
        assertEquals(listOf(15.5), SourceAmountExtractor.extract("十五块五"))
        assertEquals(listOf(1.5), SourceAmountExtractor.extract("一块五"))
        assertEquals(listOf(328.5), SourceAmountExtractor.extract("三百二十八块五毛"))
        assertEquals(listOf(0.5), SourceAmountExtractor.extract("五毛"))
    }

    @Test
    fun ignoresDatesAndClockTimes() {
        assertEquals(listOf(35.0), SourceAmountExtractor.extract("12月26日吃饭35"))
        assertEquals(listOf(35.0), SourceAmountExtractor.extract("2026年吃饭35"))
        assertEquals(listOf(35.0), SourceAmountExtractor.extract("2026-12-26吃饭35"))
        assertEquals(listOf(35.0), SourceAmountExtractor.extract("8点吃饭35"))
        assertEquals(listOf(35.0), SourceAmountExtractor.extract("晚上8点半吃饭35"))
        assertTrue(SourceAmountExtractor.extract("12月26日").isEmpty())
        assertTrue(SourceAmountExtractor.extract("2026年").isEmpty())
        assertTrue(SourceAmountExtractor.extract("8点开会").isEmpty())
    }

    @Test
    fun keepsMultipleMentionedAmounts() {
        assertEquals(listOf(35.0, 20.0), SourceAmountExtractor.extract("午饭35打车20"))
    }

    @Test
    fun skipsQuantitiesThatAreNotMoney() {
        assertEquals(listOf(35.0), SourceAmountExtractor.extract("买了3个玩具35"))
    }

    @Test
    fun matchesGroundedAmountsAndOptionalTotals() {
        assertTrue(SourceAmountExtractor.matches("女儿买玩具35。", 35.0))
        assertFalse(SourceAmountExtractor.matches("女儿买玩具35。", 88.0))
        assertFalse(SourceAmountExtractor.matches("女儿买玩具35。", 30.0))
        assertTrue(SourceAmountExtractor.matches("午饭35打车20一共55", 55.0))
        assertFalse(SourceAmountExtractor.matches("午饭35打车20", 55.0))
    }
}
