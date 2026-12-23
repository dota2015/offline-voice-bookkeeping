package com.yimi.ledger.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {
    @Test
    fun utf8BomAndHeader() {
        val csv = CsvExporter.export(emptyList())
        assertTrue(csv.startsWith(CsvExporter.UTF8_BOM))
        assertTrue(csv.contains(CsvExporter.HEADER))
    }

    @Test
    fun excelFriendlyEscaping() {
        val csv = CsvExporter.export(
            listOf(
                CsvTransaction(
                    id = 1,
                    amount = 18.5,
                    type = "expense",
                    category = "餐饮",
                    date = "2026-12-23",
                    note = "咖啡, 热的",
                    rawText = "昨天买咖啡18.5",
                    createdAt = 1000L,
                ),
            ),
        )
        assertTrue(csv.contains("\"咖啡, 热的\""))
        val parsed = CsvExporter.parse(csv)
        assertEquals(1, parsed.size)
        assertEquals("咖啡, 热的", parsed[0].note)
        assertEquals(18.5, parsed[0].amount, 0.0001)
        assertEquals("餐饮", parsed[0].category)
    }

    @Test
    fun roundTripQuotes() {
        val csv = CsvExporter.export(
            listOf(
                CsvTransaction(2, 10.0, "income", "红包", "2026-12-22", "他说\"谢谢\"", null, 2L),
            ),
        )
        val parsed = CsvExporter.parse(csv)
        assertEquals("他说\"谢谢\"", parsed.single().note)
    }
}
