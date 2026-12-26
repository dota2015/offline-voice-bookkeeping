package com.yimi.ledger.nlp

object GbnfGrammar {
    /**
     * llama.cpp GBNF treats a newline as the end of a top-level rule, so each
     * production stays on one line. Nested groups may wrap, but a flat form is
     * easier to keep in sync with assets/bookkeeping.gbnf.
     */
    const val BOOKKEEPING: String = """
root ::= "[" ws (object (ws "," ws object)*)? ws "]"
object ::= "{" ws "\"amount\"" ws ":" ws number ws "," ws "\"type\"" ws ":" ws type ws "," ws "\"category\"" ws ":" ws category ws "," ws "\"date\"" ws ":" ws date ws "," ws "\"note\"" ws ":" ws string ws "," ws "\"subcategory\"" ws ":" ws string ws "," ws "\"detailCategory\"" ws ":" ws string ws "}"
type ::= "\"expense\"" | "\"income\"" | "\"transfer\""
category ::= "\"餐饮\"" | "\"交通\"" | "\"购物\"" | "\"娱乐\"" | "\"居住\"" | "\"医疗\"" | "\"通讯\"" | "\"其他\"" | "\"工资\"" | "\"兼职\"" | "\"红包\"" | "\"理财\"" | "\"转账\""
number ::= "-"? [0-9]+ ("." [0-9]+)?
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
     * GBNF category alternatives must match a JSON string, including the
     * surrounding quotes. assets/bookkeeping.gbnf writes those as \"餐饮\".
     */
    internal fun quoteJsonString(value: String): String {
        val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
        return "\"\\\"$escaped\\\"\""
    }
}
