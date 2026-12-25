package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.Categories

object BookkeepingPrompt {
    /**
     * Compact MiniCPM5 ChatML prompt. Thinking stays off so GBNF can emit JSON
     * immediately. Relative dates are resolved later by DateReferenceBuilder,
     * so the prompt only needs today/yesterday anchors.
     *
     * Do not dump the full secondary-category catalog here. That list is
     * hundreds of tokens and previously pushed promptTokens to 964 with
     * n_ctx=1024, leaving too little room to finish the JSON object.
     */
    const val MAX_USAGE_OBJECTS = 16
    const val MAX_SUBCATEGORY_HINTS = 8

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
        val objectLine = selectUsageObjects(userText, usageObjects).joinToString("、")
        val hintLine = relevantSubcategoryHints(userText, subcategories)
        val instruction = buildString {
            append("解析记账，只输出 JSON 数组。字段 amount,type,category,date,note,subcategory,detailCategory。\n")
            append("type 为 expense、income 或 transfer。category 必须使用下列名称：")
            append(categoryLine)
            append("。\n")
            append("subcategory 填用户原话中的使用对象，没有则填空字符串。常用对象：")
            append(objectLine)
            append("。\n")
            append("detailCategory 填用户原话中的二级分类，没有则填空字符串。")
            if (hintLine.isNotBlank()) {
                append("原话相关二级分类：")
                append(hintLine)
                append("。")
            }
            append('\n')
            append("今天=$today，昨天=$yesterday。date 用 YYYY-MM-DD。转账时 note 写清账户。\n")
            append("例：儿子买玩具30 → [{\"amount\":30,\"type\":\"expense\",\"category\":\"购物\",\"date\":\"$today\",\"note\":\"买玩具\",\"subcategory\":\"儿子\",\"detailCategory\":\"\"}]\n")
            append("例：今天吃饭35 → [{\"amount\":35,\"type\":\"expense\",\"category\":\"餐饮\",\"date\":\"$today\",\"note\":\"吃饭\",\"subcategory\":\"\",\"detailCategory\":\"\"}]\n")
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

    internal fun selectUsageObjects(userText: String, usageObjects: List<String>): List<String> {
        val cleaned = (listOf("自己") + usageObjects)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .ifEmpty { listOf("自己") }
        if (cleaned.size <= MAX_USAGE_OBJECTS) return cleaned
        val mentioned = cleaned.filter { userText.contains(it) }.toSet()
        val selected = linkedSetOf<String>()
        mentioned.forEach { selected += it }
        cleaned.forEach { name ->
            if (name in mentioned || selected.size < MAX_USAGE_OBJECTS) selected += name
        }
        return selected.toList()
    }

    internal fun relevantSubcategoryHints(
        userText: String,
        subcategories: Map<String, List<String>>,
    ): String {
        if (userText.isBlank() || subcategories.isEmpty()) return ""
        val hints = mutableListOf<String>()
        var kept = 0
        for ((parent, children) in subcategories) {
            if (kept >= MAX_SUBCATEGORY_HINTS) break
            val matched = children.filter { child -> mentionsSubcategory(userText, child) }
            if (matched.isEmpty()) continue
            val room = MAX_SUBCATEGORY_HINTS - kept
            val clipped = matched.take(room)
            hints += "${parent}=${clipped.joinToString("、")}"
            kept += clipped.size
        }
        return hints.joinToString("；")
    }

    internal fun mentionsSubcategory(userText: String, candidate: String): Boolean {
        val name = candidate.trim()
        if (name.isEmpty()) return false
        if (userText.contains(name)) return true
        val prefix = name.take(2)
        return prefix.length == 2 && userText.contains(prefix)
    }
}
