package com.yimi.ledger.backup

data class CsvTransaction(
    val id: Long,
    val amount: Double,
    val type: String,
    val category: String,
    val date: String,
    val note: String,
    val rawText: String?,
    val createdAt: Long,
)

object CsvExporter {
    const val UTF8_BOM = "\uFEFF"
    const val HEADER = "id,amount,type,category,date,note,rawText,createdAt"

    fun export(rows: List<CsvTransaction>, withBom: Boolean = true): String {
        val body = buildString {
            append(HEADER)
            append('\n')
            rows.forEach { row ->
                append(row.id)
                append(',')
                append(formatAmount(row.amount))
                append(',')
                append(escape(row.type))
                append(',')
                append(escape(row.category))
                append(',')
                append(escape(row.date))
                append(',')
                append(escape(row.note))
                append(',')
                append(escape(row.rawText.orEmpty()))
                append(',')
                append(row.createdAt)
                append('\n')
            }
        }
        return if (withBom) UTF8_BOM + body else body
    }

    fun parse(csv: String): List<CsvTransaction> {
        val text = csv.removePrefix(UTF8_BOM).trim()
        if (text.isEmpty()) return emptyList()
        val lines = splitLines(text)
        if (lines.isEmpty()) return emptyList()
        val start = if (lines.first().startsWith("id,")) 1 else 0
        return lines.drop(start).mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val cols = parseLine(line)
            if (cols.size < 8) return@mapNotNull null
            CsvTransaction(
                id = cols[0].toLongOrNull() ?: 0L,
                amount = cols[1].toDoubleOrNull() ?: return@mapNotNull null,
                type = cols[2],
                category = cols[3],
                date = cols[4],
                note = cols[5],
                rawText = cols[6].ifBlank { null },
                createdAt = cols[7].toLongOrNull() ?: 0L,
            )
        }
    }

    private fun formatAmount(amount: Double): String {
        return if (amount % 1.0 == 0.0) amount.toLong().toString() else amount.toString()
    }

    fun escape(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuote) "\"$escaped\"" else escaped
    }

    private fun splitLines(text: String): List<String> {
        val lines = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == '"' -> {
                    inQuotes = !inQuotes
                    current.append(c)
                }
                (c == '\n' || c == '\r') && !inQuotes -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    lines += current.toString()
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        if (current.isNotEmpty()) lines += current.toString()
        return lines
    }

    fun parseLine(line: String): List<String> {
        val cols = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    cols += current.toString()
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        cols += current.toString()
        return cols
    }
}
