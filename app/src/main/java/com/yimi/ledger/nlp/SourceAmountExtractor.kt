package com.yimi.ledger.nlp

/**
 * Pulls money amounts out of a bookkeeping utterance so parsed bills can be
 * grounded against the original speech or typed text.
 *
 * Dates such as 12月26日 / 2026年 and clock times such as 8点 are ignored.
 * Chinese numerals are accepted when they are unambiguous money, for example
 * 三十五、两百、十五块五、一块五.
 */
object SourceAmountExtractor {
    fun extract(sourceText: String): List<Double> {
        if (sourceText.isBlank()) return emptyList()
        val text = maskNonAmountSpans(normalize(sourceText))
        val consumed = BooleanArray(text.length)
        val amounts = mutableListOf<Double>()

        fun mark(range: IntRange) {
            for (index in range) {
                if (index in consumed.indices) consumed[index] = true
            }
        }

        fun free(range: IntRange): Boolean = range.none { index ->
            index in consumed.indices && consumed[index]
        }

        CHINESE_WITH_UNIT.findAll(text).forEach { match ->
            if (!free(match.range)) return@forEach
            val amount = parseChineseMoney(match) ?: return@forEach
            if (amount > 0.0) {
                amounts += amount
                mark(match.range)
            }
        }

        CHINESE_JIAO.findAll(text).forEach { match ->
            if (!free(match.range)) return@forEach
            val digit = parseJiaoDigit(match.groupValues[1]) ?: return@forEach
            amounts += digit / 10.0
            mark(match.range)
        }

        CHINESE_BARE.findAll(text).forEach { match ->
            if (!free(match.range)) return@forEach
            if (match.value.none { it in CHINESE_DIGITS }) return@forEach
            val whole = parseChineseInteger(match.value) ?: return@forEach
            if (whole > 0) {
                amounts += whole.toDouble()
                mark(match.range)
            }
        }

        ARABIC.findAll(text).forEach { match ->
            if (!free(match.range)) return@forEach
            val parsed = parseArabicAmount(text, match) ?: return@forEach
            amounts += parsed.amount
            mark(parsed.range)
        }

        return amounts
    }

    fun matches(sourceText: String, amount: Double): Boolean {
        val mentioned = extract(sourceText)
        if (mentioned.isEmpty()) return true
        if (mentioned.any { equalAmount(it, amount) }) return true
        return mentioned.size >= 2 &&
            TOTAL_HINT.containsMatchIn(sourceText) &&
            equalAmount(mentioned.sum(), amount)
    }

    fun equalAmount(left: Double, right: Double): Boolean {
        return kotlin.math.abs(left - right) < 0.001 || cents(left) == cents(right)
    }

    internal fun normalize(sourceText: String): String {
        return buildString(sourceText.length) {
            sourceText.forEach { ch ->
                append(
                    when (ch) {
                        in '０'..'９' -> '0' + (ch - '０')
                        '．' -> '.'
                        '，' -> ','
                        else -> ch
                    },
                )
            }
        }
    }

    internal fun maskNonAmountSpans(text: String): String {
        val chars = text.toCharArray()
        NON_AMOUNT_PATTERNS.forEach { pattern ->
            pattern.findAll(text).forEach { match ->
                for (index in match.range) {
                    chars[index] = ' '
                }
            }
        }
        return String(chars)
    }

    private fun parseArabicAmount(text: String, match: MatchResult): ParsedSpan? {
        val raw = match.value.toDoubleOrNull() ?: return null
        var end = match.range.last + 1
        var amount = raw
        val afterNumber = skipSpace(text, end)
        val currency = CURRENCY_UNIT.find(text.substring(afterNumber))
        if (currency != null && currency.range.first == 0) {
            end = afterNumber + currency.value.length
            if (!raw.isDecimal()) {
                val afterCurrency = skipSpace(text, end)
                val jiao = JIAO_AFTER_UNIT.find(text.substring(afterCurrency))
                if (jiao != null && jiao.range.first == 0) {
                    val token = jiao.groupValues[1].ifBlank { jiao.groupValues[2] }
                    val digit = parseJiaoDigit(token) ?: return ParsedSpan(amount, match.range.first until end)
                    amount += digit / 10.0
                    end = afterCurrency + jiao.value.length
                }
            }
            return ParsedSpan(amount, match.range.first until end)
        }
        if (isQuantitySuffix(text, afterNumber)) return null
        return ParsedSpan(amount, match.range)
    }

    private fun parseChineseMoney(match: MatchResult): Double? {
        val whole = parseChineseInteger(match.groupValues[1]) ?: return null
        val fractionToken = match.groupValues[2]
        val fraction = when {
            match.value.endsWith("半") && fractionToken.isBlank() -> 0.5
            fractionToken.isBlank() -> 0.0
            else -> (parseJiaoDigit(fractionToken) ?: return null) / 10.0
        }
        return whole + fraction
    }

    private fun parseChineseInteger(text: String): Int? {
        if (text.isEmpty()) return null
        var total = 0
        var current = 0
        var sawDigitOrUnit = false
        text.forEach { ch ->
            when (ch) {
                in CHINESE_DIGIT_VALUES -> {
                    current = CHINESE_DIGIT_VALUES.getValue(ch)
                    sawDigitOrUnit = true
                }
                '十' -> {
                    if (current == 0) current = 1
                    total += current * 10
                    current = 0
                    sawDigitOrUnit = true
                }
                '百' -> {
                    if (current == 0) current = 1
                    total += current * 100
                    current = 0
                    sawDigitOrUnit = true
                }
                '千' -> {
                    if (current == 0) current = 1
                    total += current * 1000
                    current = 0
                    sawDigitOrUnit = true
                }
                '万' -> {
                    val section = total + current
                    total = (if (section == 0) 1 else section) * 10_000
                    current = 0
                    sawDigitOrUnit = true
                }
                else -> return null
            }
        }
        if (!sawDigitOrUnit) return null
        return total + current
    }

    private fun parseJiaoDigit(token: String): Int? {
        if (token.length != 1) return token.toIntOrNull()?.takeIf { it in 1..9 }
        val ch = token[0]
        if (ch in '1'..'9') return ch - '0'
        return CHINESE_DIGIT_VALUES[ch]?.takeIf { it in 1..9 }
    }

    private fun isQuantitySuffix(text: String, index: Int): Boolean {
        val next = text.getOrNull(index) ?: return false
        return next in QUANTITY_SUFFIXES
    }

    private fun skipSpace(text: String, index: Int): Int {
        var cursor = index
        while (cursor < text.length && text[cursor].isWhitespace()) cursor += 1
        return cursor
    }

    private fun cents(value: Double): Long = kotlin.math.round(value * 100.0).toLong()

    private fun Double.isDecimal(): Boolean = cents(this) % 100L != 0L

    private data class ParsedSpan(
        val amount: Double,
        val range: IntRange,
    )

    private const val CHINESE_NUMERAL = "零〇一二两三四五六七八九十百千万"
    private val CHINESE_DIGITS = setOf('零', '〇', '一', '二', '两', '三', '四', '五', '六', '七', '八', '九')
    private val CHINESE_DIGIT_VALUES = mapOf(
        '零' to 0,
        '〇' to 0,
        '一' to 1,
        '二' to 2,
        '两' to 2,
        '三' to 3,
        '四' to 4,
        '五' to 5,
        '六' to 6,
        '七' to 7,
        '八' to 8,
        '九' to 9,
    )
    private val QUANTITY_SUFFIXES = setOf(
        '个', '件', '次', '人', '位', '号', '楼', '路', '岁', '斤', '吨',
        '米', '页', '张', '份', '套', '双', '条', '只', '台', '部', '辆',
        '本', '杯', '碗', '瓶', '袋', '盒', '包', '名',
    )
    private val ARABIC = Regex("""\d+(?:\.\d+)?""")
    private val CURRENCY_UNIT = Regex("""(?:块钱|元钱|块|元)""")
    private val JIAO_AFTER_UNIT = Regex("""(?:([0-9一二两三四五六七八九])(?:毛|角)|([1-9])(?!\d))""")
    private val CHINESE_WITH_UNIT = Regex(
        """([$CHINESE_NUMERAL]{1,12})(?:块钱|块|元钱|元)(?:([一二两三四五六七八九])(?:毛|角)?|半)?""",
    )
    private val CHINESE_JIAO = Regex("""([一二两三四五六七八九])(?:毛|角)""")
    private val CHINESE_BARE = Regex("""[$CHINESE_NUMERAL]{2,12}""")
    private val TOTAL_HINT = Regex("""一共|合计|总共|总计|加起来|共计""")
    private val NON_AMOUNT_PATTERNS = listOf(
        Regex("""\d{4}[-/.年]\d{1,2}[-/.月]\d{1,2}日?"""),
        Regex("""\d{4}年(?:\d{1,2}月(?:\d{1,2}[日号])?)?"""),
        Regex("""\d{1,2}月\d{1,2}[日号]?"""),
        Regex("""\d{1,2}月"""),
        Regex("""\d{1,2}[日号]"""),
        Regex("""\d{1,2}[:：]\d{2}(?::\d{2})?"""),
        Regex("""\d{1,2}点(?:半|\d{1,2}分?)?"""),
        Regex("""[$CHINESE_NUMERAL]{1,4}年(?:[$CHINESE_NUMERAL]{1,3}月(?:[$CHINESE_NUMERAL]{1,3}[日号])?)?"""),
        Regex("""[$CHINESE_NUMERAL]{1,3}月[$CHINESE_NUMERAL]{1,3}[日号]?"""),
        Regex("""[$CHINESE_NUMERAL]{1,3}月"""),
        Regex("""[$CHINESE_NUMERAL]{1,3}点(?:半|[$CHINESE_NUMERAL]{1,3}分?)?"""),
    )
}
