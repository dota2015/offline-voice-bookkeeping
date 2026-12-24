package com.yimi.ledger.nlp

object BookkeepingPrompt {
    /**
     * Compact MiniCPM5 ChatML prompt. Thinking stays off so GBNF can emit JSON
     * immediately. Relative dates are resolved later by DateReferenceBuilder,
     * so the prompt only needs today/yesterday anchors.
     */
    fun build(userText: String, dateTable: DateReferenceTable): String {
        val today = dateTable.iso("今天") ?: dateTable.today.toString()
        val yesterday = dateTable.iso("昨天") ?: dateTable.today.minusDays(1).toString()
        val instruction = """
解析记账，只输出 JSON 数组。字段 amount,type,category,date,note,subcategory。subcategory 填写使用对象，例如“妹妹买玩具36”中的“妹妹”，没有对象时填空字符串。
type 为 expense、income 或 transfer。
支出分类：餐饮、交通、购物、娱乐、居住、医疗、通讯、其他。
收入分类：工资、兼职、红包、理财、其他。
转账用 transfer，note 写清账户。
今天=$today，昨天=$yesterday。date 用 YYYY-MM-DD。
例：今天吃饭35 → [{"amount":35,"type":"expense","category":"餐饮","date":"$today","note":"吃饭"}]
例：支付宝转微信500 → [{"amount":500,"type":"transfer","category":"转账","date":"$today","note":"支付宝转微信"}]
用户：$userText
""".trimIndent()

        return buildString {
            append("<s>")
            append("<|im_start|>system\n")
            append("关闭思考，只输出 JSON。")
            append("<|im_end|>\n")
            append("<|im_start|>user\n")
            append(instruction)
            append("<|im_end|>\n")
            append("<|im_start|>assistant\n")
            append("<think>\n\n</think>\n\n")
        }
    }
}
