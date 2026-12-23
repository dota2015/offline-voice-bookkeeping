package com.yimi.ledger.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DateReferenceBuilderTest {
    private val builder = DateReferenceBuilder()
    private val wednesday = LocalDate.of(2026, 12, 23) // Wednesday

    @Test
    fun todayYesterdayDayBefore() {
        val table = builder.build(wednesday)
        assertEquals(wednesday, table.resolve("今天"))
        assertEquals(wednesday.minusDays(1), table.resolve("昨天"))
        assertEquals(wednesday.minusDays(2), table.resolve("前天"))
        assertEquals("2026-12-23", table.iso("今天"))
        assertEquals("2026-12-22", table.iso("昨天"))
        assertEquals("2026-12-21", table.iso("前天"))
    }

    @Test
    fun thisWeekMondayToSunday() {
        val table = builder.build(wednesday)
        assertEquals(LocalDate.of(2026, 12, 21), table.resolve("本周一"))
        assertEquals(LocalDate.of(2026, 12, 22), table.resolve("本周二"))
        assertEquals(LocalDate.of(2026, 12, 23), table.resolve("本周三"))
        assertEquals(LocalDate.of(2026, 12, 27), table.resolve("本周日"))
    }

    @Test
    fun lastWeekDays() {
        val table = builder.build(wednesday)
        assertEquals(LocalDate.of(2026, 12, 14), table.resolve("上周一"))
        assertEquals(LocalDate.of(2026, 12, 20), table.resolve("上周日"))
        assertEquals(LocalDate.of(2026, 12, 14), table.resolve("上周"))
    }

    @Test
    fun promptBlockContainsIsoDates() {
        val block = builder.build(wednesday).asPromptBlock()
        assertTrue(block.contains("今天 = 2026-12-23"))
        assertTrue(block.contains("昨天 = 2026-12-22"))
        assertTrue(block.contains("本周一 = 2026-12-21"))
        assertTrue(block.contains("上周五 = 2026-12-18"))
    }

    @Test
    fun resolveRelativeFromUtterance() {
        assertEquals(wednesday.minusDays(1), builder.resolveRelative("昨天买咖啡18.5", wednesday))
        assertEquals(wednesday.minusDays(2), builder.resolveRelative("前天地铁6块", wednesday))
        assertEquals(LocalDate.of(2026, 12, 21), builder.resolveRelative("本周一打车20", wednesday))
    }
}
