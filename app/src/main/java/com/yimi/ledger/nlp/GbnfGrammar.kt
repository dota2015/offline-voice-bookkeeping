package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.Categories

object GbnfGrammar {
    /**
     * llama.cpp GBNF treats a newline as the end of a top-level rule, so each
     * production stays on one line.
     *
     * Fields are ordered fact-first (date, note, usageObject, amount) before
     * classification (type, category, detailCategory), so greedy autoregressive
     * decoding can condition category/detailCategory on the extracted note and
     * usageObject.
     */
    const val BOOKKEEPING: String = """
root ::= "[" ws (object (ws "," ws object)*)? ws "]"
object ::= "{" ws "\"date\"" ws ":" ws date ws "," ws "\"note\"" ws ":" ws string ws "," ws "\"usageObject\"" ws ":" ws string ws "," ws "\"amount\"" ws ":" ws number ws "," ws "\"type\"" ws ":" ws type ws "," ws "\"category\"" ws ":" ws category ws "," ws "\"detailCategory\"" ws ":" ws string ws "}"
type ::= "\"expense\"" | "\"income\"" | "\"transfer\""
category ::= "\"餐饮\"" | "\"交通\"" | "\"购物\"" | "\"娱乐\"" | "\"居住\"" | "\"医疗\"" | "\"通讯\"" | "\"学习教育\"" | "\"人情往来\"" | "\"美容美发\"" | "\"母婴亲子\"" | "\"宠物\"" | "\"金融保险\"" | "\"其他\"" | "\"工资\"" | "\"兼职\"" | "\"红包\"" | "\"理财\"" | "\"经营收入\"" | "\"报销退款\"" | "\"红包礼金\"" | "\"其他收入\"" | "\"转账\""
number ::= [0-9]+ ("." [0-9]+)?
date ::= "\"" [0-9] [0-9] [0-9] [0-9] "-" [0-9] [0-9] "-" [0-9] [0-9] "\""
string ::= "\"" ([^"\\\n] | "\\" ["\\/bfnrt])* "\""
ws ::= [ \t\n]*
"""

    fun dynamic(categories: List<String>): String {
        val options = categories.distinct().filter { it.isNotBlank() }
            .joinToString(" | ") { quoteJsonString(it) }
            .ifBlank { quoteJsonString("其他") }
        return BOOKKEEPING.lineSequence().joinToString("\n") { line ->
            if (line.trimStart().startsWith("category ::=")) "category ::= $options" else line
        }
    }

    /**
     * Build a strictly coupled GBNF grammar that binds:
     *   type -> valid primary categories for that type -> valid secondary categories for that primary category.
     * This prevents small 0.8B-2B local models from ever hallucinating unknown detailCategories
     * or mismatching expense/income categories.
     */
    fun dynamic(
        expenseCategories: List<String>,
        incomeCategories: List<String>,
        subcategories: Map<String, List<String>>,
    ): String {
        val expenseList = expenseCategories.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            .ifEmpty { Categories.EXPENSE }
        val incomeList = incomeCategories.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            .ifEmpty { Categories.INCOME }

        val expensePairs = expenseList.joinToString(" | ") { cat ->
            categoryDetailBranch(cat, subcategories[cat].orEmpty())
        }
        val incomePairs = incomeList.joinToString(" | ") { cat ->
            categoryDetailBranch(cat, subcategories[cat].orEmpty())
        }
        val transferPair = categoryDetailBranch("转账", subcategories["转账"].orEmpty())

        return buildString {
            appendLine("""root ::= "[" ws (object (ws "," ws object)*)? ws "]"""")
            appendLine("""object ::= "{" ws "\"date\"" ws ":" ws date ws "," ws "\"note\"" ws ":" ws string ws "," ws "\"usageObject\"" ws ":" ws string ws "," ws "\"amount\"" ws ":" ws number ws "," ws classification ws "}"""")
            appendLine("""classification ::= "\"type\"" ws ":" ws "\"expense\"" ws "," ws expense-pair | "\"type\"" ws ":" ws "\"income\"" ws "," ws income-pair | "\"type\"" ws ":" ws "\"transfer\"" ws "," ws transfer-pair""")
            appendLine("expense-pair ::= $expensePairs")
            appendLine("income-pair ::= $incomePairs")
            appendLine("transfer-pair ::= $transferPair")
            appendLine("""number ::= [0-9]+ ("." [0-9]+)?""")
            appendLine("date ::= \"\\\"\" [0-9] [0-9] [0-9] [0-9] \"-\" [0-9] [0-9] \"-\" [0-9] [0-9] \"\\\"\"")
            appendLine("string ::= \"\\\"\" ([^\"\\\\\\n] | \"\\\\\" [\"\\\\/bfnrt])* \"\\\"\"")
            appendLine("""ws ::= [ \t\n]*""")
        }.trimEnd()
    }

    private fun categoryDetailBranch(category: String, details: List<String>): String {
        val cleanDetails = details.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val detailAlternatives = (cleanDetails.map { quoteJsonString(it) } + quoteJsonString("")).joinToString(" | ")
        return """("\"category\"" ws ":" ws ${quoteJsonString(category)} ws "," ws "\"detailCategory\"" ws ":" ws ($detailAlternatives))"""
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
