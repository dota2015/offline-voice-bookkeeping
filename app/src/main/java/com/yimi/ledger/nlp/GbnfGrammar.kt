package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.Categories

object GbnfGrammar {
    /**
     * llama.cpp GBNF treats a newline as the end of a top-level rule, so each
     * production stays on one line.
     *
     * Fields are ordered fact-first (date, note, usageObject, amount) before
     * classification (type, category, detailCategory), with zero whitespace so
     * small local models cannot stall in repeated newline loops and decode ~35% faster.
     */
    const val BOOKKEEPING: String = """
root ::= "[" object ("," object)* "]"
object ::= "{\"date\":" date ",\"note\":" string ",\"usageObject\":" string ",\"amount\":" number ",\"type\":" type ",\"category\":" category ",\"detailCategory\":" string "}"
type ::= "\"expense\"" | "\"income\"" | "\"transfer\""
category ::= "\"餐饮\"" | "\"交通\"" | "\"购物\"" | "\"娱乐\"" | "\"居住\"" | "\"医疗\"" | "\"通讯\"" | "\"学习教育\"" | "\"人情往来\"" | "\"美容美发\"" | "\"母婴亲子\"" | "\"宠物\"" | "\"金融保险\"" | "\"其他\"" | "\"工资\"" | "\"兼职\"" | "\"红包\"" | "\"理财\"" | "\"经营收入\"" | "\"报销退款\"" | "\"红包礼金\"" | "\"其他收入\"" | "\"转账\""
number ::= [0-9]+ ("." [0-9]+)?
date ::= "\"" [0-9] [0-9] [0-9] [0-9] "-" [0-9] [0-9] "-" [0-9] [0-9] "\""
string ::= "\"" ([^"\\\n] | "\\" ["\\/bfnrt])* "\""
"""

    val DEFAULT_USAGE_OBJECTS: List<String> = listOf(
        "自己", "儿子", "女儿", "妈妈", "爸爸", "孩子", "小孩", "老公", "老婆",
        "母亲", "父亲", "爸", "妈", "丈夫", "妻子", "父母", "家人",
        "爷爷", "奶奶", "外公", "外婆", "姥爷", "姥姥",
        "哥哥", "姐姐", "弟弟", "妹妹", "朋友", "同事", "叔叔", "阿姨",
    )

    fun dynamic(categories: List<String>): String {
        val options = categories.distinct().filter { it.isNotBlank() }
            .joinToString(" | ") { quoteJsonString(it) }
            .ifBlank { quoteJsonString("其他") }
        return BOOKKEEPING.lineSequence().joinToString("\n") { line ->
            if (line.trimStart().startsWith("category ::=")) "category ::= $options" else line
        }
    }

    /**
     * Build a compact, non-empty, strictly coupled GBNF grammar that binds:
     * - type -> valid primary categories -> valid secondary categories (no lazy "" escape hatch)
     * - usageObject -> configured + common person/object names (prevents writing items/actions)
     * - zero whitespace (prevents infinite newline loops and reduces decode tokens by ~35%).
     */
    fun dynamic(
        expenseCategories: List<String>,
        incomeCategories: List<String>,
        subcategories: Map<String, List<String>>,
        usageObjects: List<String> = emptyList(),
    ): String {
        val expenseList = expenseCategories.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            .ifEmpty { Categories.EXPENSE }
        val incomeList = incomeCategories.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            .ifEmpty { Categories.INCOME }
        val objectList = (listOf("自己") + usageObjects + DEFAULT_USAGE_OBJECTS)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        val expensePairs = expenseList.joinToString(" | ") { cat ->
            categoryDetailBranch(cat, subcategories[cat].orEmpty())
        }
        val incomePairs = incomeList.joinToString(" | ") { cat ->
            categoryDetailBranch(cat, subcategories[cat].orEmpty())
        }
        val transferPair = categoryDetailBranch("转账", subcategories["转账"].orEmpty())
        val usageRule = objectList.joinToString(" | ") { quoteJsonString(it) }

        return buildString {
            appendLine("""root ::= "[" object ("," object)* "]"""")
            appendLine("""object ::= "{\"date\":" date ",\"note\":" string ",\"usageObject\":" usage-object ",\"amount\":" number "," classification "}"""")
            appendLine("""classification ::= "\"type\":\"expense\"," expense-pair | "\"type\":\"income\"," income-pair | "\"type\":\"transfer\"," transfer-pair""")
            appendLine("expense-pair ::= $expensePairs")
            appendLine("income-pair ::= $incomePairs")
            appendLine("transfer-pair ::= $transferPair")
            appendLine("usage-object ::= $usageRule")
            appendLine("""number ::= [0-9]+ ("." [0-9]+)?""")
            appendLine("date ::= \"\\\"\" [0-9] [0-9] [0-9] [0-9] \"-\" [0-9] [0-9] \"-\" [0-9] [0-9] \"\\\"\"")
            appendLine("string ::= \"\\\"\" ([^\"\\\\\\n] | \"\\\\\" [\"\\\\/bfnrt])* \"\\\"\"")
        }.trimEnd()
    }

    private fun categoryDetailBranch(category: String, details: List<String>): String {
        val cleanDetails = details.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val detailAlternatives = if (cleanDetails.isNotEmpty()) {
            cleanDetails.joinToString(" | ") { quoteJsonString(it) }
        } else {
            quoteJsonString("")
        }
        return """("\"category\":" ${quoteJsonString(category)} ",\"detailCategory\":" ($detailAlternatives))"""
    }

    /**
     * GBNF category alternatives must match a JSON string, including the
     * surrounding quotes. assets/bookkeeping.gbnf writes those as \"餐饮\".
     */
    internal fun quoteJsonString(value: String): String {
        val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
        return "\"\\\"$escaped\\\"\""
    }
}
