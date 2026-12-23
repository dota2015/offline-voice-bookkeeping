package com.yimi.ledger.nlp

object BookkeepingPrompt {
    fun build(userText: String, dateTable: DateReferenceTable): String {
        return """
你是一个完全离线的中文记账助手。请把用户的口语记账内容解析成 JSON 数组。
只输出 JSON，不要解释，不要 Markdown。

规则：
1. 数组中每个对象必须包含字段：amount, type, category, date, note。
2. type 只能是 "expense" 或 "income"。
3. 支出 category 只能是：餐饮、交通、购物、娱乐、居住、医疗、通讯、其他。
4. 收入 category 只能是：工资、兼职、红包、理财、其他。
5. date 必须是 YYYY-MM-DD，并优先使用下面的日期对照表。
6. amount 为数字，单位人民币元。
7. 一句话里有多笔账时，输出多个对象。
8. note 保留简短中文备注。

${dateTable.asPromptBlock()}

用户说：
$userText

JSON：
""".trimIndent()
    }
}
