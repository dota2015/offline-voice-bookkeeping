package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.Categories

object BookkeepingPrompt {
    /**
     * Compact MiniCPM5 ChatML prompt. Thinking stays off so GBNF can emit JSON
     * immediately. Relative dates are resolved later by DateReferenceBuilder,
     * so the prompt only needs today/yesterday anchors.
     */
    fun build(
        userText: String,
        dateTable: DateReferenceTable,
        categories: List<String> = Categories.EXPENSE + Categories.INCOME + "转账",
        subcategories: Map<String, List<String>> = emptyMap(),
        usageObjects: List<String> = emptyList(),
    ): String {
        val today = dateTable.iso("今天") ?: dateTable.today.toString()
        val yesterday = dateTable.iso("昨天") ?: dateTable.today.minusDays(1).toString()
        val instruction = """
解析记账，只输出 JSON 数组。字段 amount,type,category,date,note,subcategory,detailCategory。subcategory 填写用户原话中明确提到的使用对象，没有对象时填空字符串。detailCategory 填写用户原话中明确提到的二级分类，没有匹配时填空字符串。
type 为 expense、income 或 transfer。
可选一级分类：${categories.joinToString("、") { Categories.displayName(it) }}。
二级分类：${subcategories.entries.joinToString("；") { "${Categories.displayName(it.key)}=${it.value.joinToString("、")}" }}
常用使用对象：${usageObjects.joinToString("、").ifBlank { "暂无预设对象" }}。识别到名单中的对象时优先原样填写，未命中时也可从用户原话提取对象。
转账用 transfer，note 写清账户。
今天=$today，昨天=$yesterday。date 用 YYYY-MM-DD。
例：今天吃饭35 → [{"amount":35,"type":"expense","category":"餐饮","date":"$today","note":"吃饭","subcategory":"","detailCategory":"午餐"}]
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
