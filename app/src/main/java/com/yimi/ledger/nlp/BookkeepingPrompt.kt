package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.Categories

data class BookkeepingPromptParts(
    val system: String,
    val user: String,
)

object BookkeepingPrompt {
    /**
     * MiniCPM5 ChatML prompt. Static rules stay in the system turn and the
     * user turn contains only the utterance, so a 2B model cannot copy
     * few-shot amounts into JSON. Thinking stays off so GBNF can emit JSON
     * immediately. Relative dates are resolved later by DateReferenceBuilder,
     * so the prompt only needs today/yesterday anchors.
     *
     * The full secondary-category catalog stays in the prompt so the model can
     * classify by meaning, for example 吃火锅 → 聚餐请客. Names are serialized
     * with internal primary-category labels to avoid extra display-name tokens.
     *
     * ChatML follows MiniCPM5 tokenizer.chat_template with thinking disabled:
     * bos + system + user + assistant + empty think block.
     */
    fun build(
        userText: String,
        dateTable: DateReferenceTable,
        categories: List<String> = Categories.EXPENSE + Categories.INCOME + "转账",
        subcategories: Map<String, List<String>> = emptyMap(),
        usageObjects: List<String> = emptyList(),
    ): String = buildParts(userText, dateTable, categories, subcategories, usageObjects).toLocalChatMl()

    /** Builds provider-neutral turns for APIs that apply their own chat template. */
    fun buildParts(
        userText: String,
        dateTable: DateReferenceTable,
        categories: List<String> = Categories.EXPENSE + Categories.INCOME + "转账",
        subcategories: Map<String, List<String>> = emptyMap(),
        usageObjects: List<String> = emptyList(),
    ): BookkeepingPromptParts {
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
        val system = buildString {
            append("关闭思考，只输出 JSON。\n")
            append("解析记账，只输出 JSON 数组。字段 amount,type,category,date,note,subcategory,detailCategory。\n")
            append("只解析用户消息里实际提到的账单，有几笔就输出几笔。")
            append("禁止编造用户没有说出的金额、商品、分类或额外账单。")
            append("amount 必须来自用户原话中的金额。\n")
            append("type 为 expense、income 或 transfer。category 必须使用下列名称：")
            append(categoryLine)
            append("。\n")
            append("detailCategory 从对应一级分类的二级分类中选择语义最匹配的一项，没有合适项则填空字符串。")
            append("分类时结合使用对象和消费语义判断，不要只按商品词机械匹配。儿童相关消费优先归入母婴亲子，家庭日常用品归入购物消费，学校培训和学习资料归入学习教育。")
            if (subcategoryLine.isNotBlank()) {
                append("二级分类：")
                append(subcategoryLine)
            }
            append('\n')
            append("subcategory 必须填写用户原话中出现的使用对象原词，没有提到对象则填空字符串。常用对象：")
            append(objectLine)
            append("。\n")
            append("今天=$today，昨天=$yesterday。date 用 YYYY-MM-DD。转账时 note 写清账户。")
        }

        return BookkeepingPromptParts(system = system, user = userText)
    }

    private fun BookkeepingPromptParts.toLocalChatMl(): String = buildString {
        append("<s>")
        append("<|im_start|>system\n")
        append(system)
        append("<|im_end|>\n")
        append("<|im_start|>user\n")
        append(user)
        append("<|im_end|>\n")
        append("<|im_start|>assistant\n")
        append("<think>\n\n</think>\n\n")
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
