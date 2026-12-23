package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.data.model.ParsedTransaction
import java.time.LocalDate

sealed class L1Result {
    data class Hit(val items: List<ParsedTransaction>) : L1Result()
    data class Miss(val reason: String) : L1Result()
}

class L1RegexParser(
    private val dates: DateReferenceBuilder = DateReferenceBuilder(),
) {
    fun parse(raw: String, today: LocalDate = LocalDate.now()): L1Result {
        val text = normalize(raw)
        if (text.isBlank()) return L1Result.Miss("empty")
        if (looksComplex(text)) return L1Result.Miss("complex")

        val amounts = AMOUNT.findAll(text).map { it.groupValues[1] }.toList()
        if (amounts.isEmpty()) return L1Result.Miss("no-amount")
        if (amounts.size > 1) return L1Result.Miss("multi-amount")

        val amount = amounts.first().toDoubleOrNull() ?: return L1Result.Miss("bad-amount")
        if (amount <= 0.0) return L1Result.Miss("non-positive")

        val date = dates.resolveRelative(text, today) ?: today
        val income = isIncome(text)
        val transfer = looksTransfer(text)
        val type = when {
            transfer -> Categories.TYPE_TRANSFER
            income -> Categories.TYPE_INCOME
            else -> Categories.TYPE_EXPENSE
        }
        val category = if (transfer) "转账" else resolveCategory(text, type)
        val note = extractNote(text)
        val hasAccount = ACCOUNT_HINTS.any { text.contains(it) }
        if (note.isBlank() && category == "其他" && !income && !transfer && !hasAccount) {
            return L1Result.Miss("ambiguous")
        }

        val parsed = ParsedTransaction(
            amount = amount,
            type = type,
            category = category,
            date = date.format(DateReferenceBuilder.ISO),
            note = note.ifBlank { category },
        )
        return L1Result.Hit(listOf(AccountResolver.resolve(text, parsed)))
    }

    /**
     * Best-effort split for multi-clause utterances when L2 is unavailable.
     * Returns empty if any clause cannot be parsed by L1.
     */
    fun parseClauses(raw: String, today: LocalDate = LocalDate.now()): List<ParsedTransaction> {
        val parts = raw.split(CLAUSE_SPLIT).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size <= 1) return emptyList()
        val items = mutableListOf<ParsedTransaction>()
        for (part in parts) {
            when (val result = parse(part, today)) {
                is L1Result.Hit -> items += result.items
                is L1Result.Miss -> return emptyList()
            }
        }
        return items
    }

    private fun looksComplex(text: String): Boolean {
        if (CLAUSE_SPLIT.containsMatchIn(text) && AMOUNT.findAll(text).count() >= 2) return true
        if (COMPLEX_MARKERS.any { text.contains(it) } && AMOUNT.findAll(text).count() >= 2) return true
        if (text.length > 40 && AMOUNT.findAll(text).count() >= 2) return true
        return false
    }

    private fun looksTransfer(text: String): Boolean {
        if (text.contains("转账") || text.contains("转到") || text.contains("转入")) return true
        if (text.contains("还款") || text.contains("还信用卡") || text.contains("还花呗")) return true
        return text.contains("转") && ACCOUNT_HINTS.count { text.contains(it) } >= 2
    }

    private fun isIncome(text: String): Boolean {
        if (INCOME_HINTS.any { text.contains(it) }) return true
        if (EXPENSE_HINTS.any { text.contains(it) }) return false
        return false
    }

    private fun resolveCategory(text: String, type: String): String {
        val table = if (type == Categories.TYPE_INCOME) INCOME_KEYWORDS else EXPENSE_KEYWORDS
        for ((keyword, category) in table) {
            if (text.contains(keyword)) return category
        }
        return "其他"
    }

    private fun extractNote(text: String): String {
        var note = text
        DATE_TOKENS.sortedByDescending { it.length }.forEach { token ->
            note = note.replace(token, "")
        }
        note = AMOUNT.replace(note, "")
        FILLER.forEach { note = note.replace(it, "") }
        return note.replace(Regex("\\s+"), "").trim('，', ',', '。', '.', '、', ' ')
    }

    companion object {
        private val AMOUNT = Regex("""(\d+(?:\.\d+)?)\s*(?:元|块|圆|块钱|人民币)?""")
        private val CLAUSE_SPLIT = Regex("""[，,；;、]|然后|还有|以及|并且""")
        private val COMPLEX_MARKERS = listOf("然后", "还有", "以及", "并且", "分别")

        private val INCOME_HINTS = listOf(
            "工资", "薪水", "收入", "收到", "收了", "入账", "红包", "兼职", "理财", "利息", "分红", "赚了", "退款",
        )
        private val EXPENSE_HINTS = listOf(
            "花了", "买", "付", "消费", "支出", "打车", "吃饭",
        )

        private val EXPENSE_KEYWORDS = listOf(
            "美团" to "餐饮", "饿了么" to "餐饮", "瑞幸" to "餐饮", "星巴克" to "餐饮",
            "咖啡" to "餐饮", "奶茶" to "餐饮", "午饭" to "餐饮", "午餐" to "餐饮",
            "晚饭" to "餐饮", "晚餐" to "餐饮", "早餐" to "餐饮", "早饭" to "餐饮",
            "吃饭" to "餐饮", "外卖" to "餐饮", "食堂" to "餐饮", "火锅" to "餐饮",
            "烧烤" to "餐饮", "麦当劳" to "餐饮", "肯德基" to "餐饮", "喜茶" to "餐饮",
            "奈雪" to "餐饮", "面包" to "餐饮",
            "滴滴" to "交通", "打车" to "交通", "地铁" to "交通", "公交" to "交通",
            "出租车" to "交通", "高铁" to "交通", "火车" to "交通", "机票" to "交通",
            "加油" to "交通", "停车" to "交通", "单车" to "交通", "哈啰" to "交通",
            "高德" to "交通", "地铁票" to "交通",
            "淘宝" to "购物", "京东" to "购物", "拼多多" to "购物", "超市" to "购物",
            "购物" to "购物", "衣服" to "购物", "日用品" to "购物", "买" to "购物",
            "电影" to "娱乐", "游戏" to "娱乐", "演唱会" to "娱乐", "KTV" to "娱乐",
            "门票" to "娱乐", "视频会员" to "娱乐",
            "房租" to "居住", "水电" to "居住", "物业" to "居住", "燃气" to "居住",
            "电费" to "居住", "水费" to "居住",
            "医院" to "医疗", "药" to "医疗", "挂号" to "医疗", "诊所" to "医疗",
            "话费" to "通讯", "流量" to "通讯", "宽带" to "通讯", "手机费" to "通讯",
        )

        private val INCOME_KEYWORDS = listOf(
            "工资" to "工资", "薪水" to "工资",
            "兼职" to "兼职", "稿费" to "兼职",
            "红包" to "红包",
            "理财" to "理财", "利息" to "理财", "分红" to "理财",
        )

        private val DATE_TOKENS = listOf(
            "大前天", "前天", "昨天", "昨日", "今天", "今日",
            "本周一", "本周二", "本周三", "本周四", "本周五", "本周六", "本周日",
            "上周一", "上周二", "上周三", "上周四", "上周五", "上周六", "上周日",
            "周一", "周二", "周三", "周四", "周五", "周六", "周日",
            "上周", "本周",
        )

        private val ACCOUNT_HINTS = listOf("微信", "支付宝", "现金", "储蓄卡", "银行卡", "信用卡", "花呗")

        private val FILLER = listOf(
            "花了", "花", "用了", "付了", "支付", "消费", "记账", "一笔", "人民币",
            "收到", "收了", "入账", "微信", "支付宝", "现金", "储蓄卡", "银行卡", "信用卡", "花呗",
        )

        fun normalize(raw: String): String {
            val mapped = buildString(raw.length) {
                raw.forEach { ch ->
                    append(
                        when (ch) {
                            in '０'..'９' -> '0' + (ch - '０')
                            '．' -> '.'
                            '，' -> '，'
                            else -> ch
                        },
                    )
                }
            }
            return mapped
                .replace("块钱", "块")
                .replace("圆", "元")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }
}
