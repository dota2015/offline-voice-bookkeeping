package com.yimi.ledger.nlp

object BookkeepingPrompt {
    /**
     * MiniCPM5-2B ChatML prompt with thinking disabled.
     * Official template prepends BOS (`<s>`) and, when enable_thinking=false,
     * the empty `<think>\n\n</think>` prefix so GBNF can constrain the assistant
     * turn to a JSON array immediately.
     */
    fun build(userText: String, dateTable: DateReferenceTable): String {
        val instruction = """
你是一个完全离线的中文记账助手。请把用户的口语记账内容解析成 JSON 数组。
只输出 JSON，不要解释，不要 Markdown，不要输出思考过程。

规则：
1. 数组中每个对象必须包含字段：amount, type, category, date, note。
2. type 只能是 "expense"、"income" 或 "transfer"。
3. 支出 category 只能是：餐饮、交通、购物、娱乐、居住、医疗、通讯、其他。
4. 收入 category 只能是：工资、兼职、红包、理财、其他。
5. 转账 category 使用 "其他" 或 "转账" 均可，note 写清转出和转入账户。
6. date 必须是 YYYY-MM-DD，并优先使用下面的日期对照表。
7. amount 为数字，单位人民币元。
8. 一句话里有多笔账时，输出多个对象。
9. note 保留简短中文备注，并保留微信、支付宝、现金、储蓄卡、信用卡、花呗等账户名。

${dateTable.asPromptBlock()}

用户说：
$userText
""".trimIndent()

        return buildString {
            append("<s>")
            append("<|im_start|>system\n")
            append("You are a helpful assistant. 关闭思考模式，直接给出最终答案。")
            append("<|im_end|>\n")
            append("<|im_start|>user\n")
            append(instruction)
            append("<|im_end|>\n")
            append("<|im_start|>assistant\n")
            append("<think>\n\n</think>\n\n")
        }
    }
}
