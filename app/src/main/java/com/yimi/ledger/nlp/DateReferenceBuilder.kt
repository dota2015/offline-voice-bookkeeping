package com.yimi.ledger.nlp

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

data class DateReferenceTable(
    val today: LocalDate,
    val entries: LinkedHashMap<String, LocalDate>,
) {
    fun resolve(token: String): LocalDate? = entries[token]

    fun iso(token: String): String? = entries[token]?.format(DateReferenceBuilder.ISO)

    fun asPromptBlock(): String = buildString {
        appendLine("日期对照表（请严格使用 YYYY-MM-DD）：")
        entries.forEach { (label, date) ->
            appendLine("- $label = ${date.format(DateReferenceBuilder.ISO)}")
        }
    }.trimEnd()
}

class DateReferenceBuilder(
    private val clockDate: () -> LocalDate = { LocalDate.now() },
) {
    fun build(today: LocalDate = clockDate()): DateReferenceTable {
        val entries = linkedMapOf<String, LocalDate>()
        entries["今天"] = today
        entries["今日"] = today
        entries["昨天"] = today.minusDays(1)
        entries["昨日"] = today.minusDays(1)
        entries["前天"] = today.minusDays(2)
        entries["大前天"] = today.minusDays(3)

        val mondayThisWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        WEEKDAY_LABELS.forEachIndexed { index, label ->
            val date = mondayThisWeek.plusDays(index.toLong())
            entries["本$label"] = date
            entries[label] = date
        }

        val mondayLastWeek = mondayThisWeek.minusWeeks(1)
        WEEKDAY_LABELS.forEachIndexed { index, label ->
            val date = mondayLastWeek.plusDays(index.toLong())
            entries["上$label"] = date
        }
        entries["上周"] = mondayLastWeek
        entries["本周"] = mondayThisWeek
        entries["上月"] = today.minusMonths(1).withDayOfMonth(1)
        entries["本月"] = today.withDayOfMonth(1)

        return DateReferenceTable(today = today, entries = entries)
    }

    fun resolveRelative(text: String, today: LocalDate = clockDate()): LocalDate? {
        val table = build(today)
        val keys = table.entries.keys.sortedByDescending { it.length }
        for (key in keys) {
            if (text.contains(key)) return table.entries[key]
        }
        ISO_DATE.find(text)?.value?.let { return LocalDate.parse(it, ISO) }
        CN_DATE.find(text)?.let { match ->
            val month = match.groupValues[1].toInt()
            val day = match.groupValues[2].toInt()
            return runCatching { LocalDate.of(today.year, month, day) }.getOrNull()
        }
        return null
    }

    companion object {
        val ISO: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
        val WEEKDAY_LABELS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        private val ISO_DATE = Regex("""\d{4}-\d{2}-\d{2}""")
        private val CN_DATE = Regex("""(\d{1,2})月(\d{1,2})[日号]""")
    }
}
