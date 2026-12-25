package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.Categories

object BookkeepingPrompt {
    /**
     * Compact MiniCPM5 ChatML prompt. Thinking stays off so GBNF can emit JSON
     * immediately. Relative dates are resolved later by DateReferenceBuilder,
     * so the prompt only needs today/yesterday anchors.
     *
     * The full secondary-category catalog stays in the prompt so the model can
     * classify by meaning, for example 吃火锅 → 聚餐请客. Names are serialized
     * with internal primary-category labels to avoid extra display-name tokens.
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
        val categoryLine = categories
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString("、")
            .ifBlank { (Categories.EXPENSE + Categories.INCOME + "转账").distinct().joinToString("、") }
        val objectLine = selectUsageObjects(usageObjects).joinToString("、")
        val subcategoryLine = formatSubcategories(subcategories)
        val instruction = buildString {
            append("解析记账，只输出 JSON 数组。字段 amount,type,category,date,note,subcategory,detailCategory。\n")
            append("type 为 expense、income 或 transfer。category 必须使用下列名称：")
            append(categoryLine)
            append("。\n")
            append("detailCategory 从对应一级分类的二级分类中选最匹配的一项，允许按语义归类，例如吃火锅可填聚餐请客、打车可填打车网约车；没有合适项则填空字符串。")
            if (subcategoryLine.isNotBlank()) {
                append("二级分类：")
                append(subcategoryLine)
            }
            append('\n')
            append("subcategory 填用户原话中的使用对象，没有则填空字符串。常用对象：")
            append(objectLine)
            append("。\n")
            append("今天=$today，昨天=$yesterday。date 用 YYYY-MM-DD。转账时 note 写清账户。\n")
            append("例：儿子买玩具30 → [{\"amount\":30,\"type\":\"expense\",\"category\":\"购物\",\"date\":\"$today\",\"note\":\"买玩具\",\"subcategory\":\"儿子\",\"detailCategory\":\"玩具模型\"}]\n")
            append("例：吃火锅88 → [{\"amount\":88,\"type\":\"expense\",\"category\":\"餐饮\",\"date\":\"$today\",\"note\":\"吃火锅\",\"subcategory\":\"\",\"detailCategory\":\"聚餐请客\"}]\n")
            append("例：支付宝转微信500 → [{\"amount\":500,\"type\":\"transfer\",\"category\":\"转账\",\"date\":\"$today\",\"note\":\"支付宝转微信\",\"subcategory\":\"\",\"detailCategory\":\"\"}]\n")
            append("用户：$userText")
        }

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

    internal fun selectUsageObjects(usageObjects: List<String>): List<String> {
        return (listOf("自己") + usageObjects)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .ifEmpty { listOf("自己") }
    }

    internal fun formatSubcategories(subcategories: Map<String, List<String>>): String {
        return subcategories.entries
            .mapNotNull { (parent, children) ->
                val parentName = parent.trim()
                val names = children.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                if (parentName.isEmpty() || names.isEmpty()) null
                else "$parentName=${names.joinToString("、")}"
            }
            .joinToString("；")
    }
}
