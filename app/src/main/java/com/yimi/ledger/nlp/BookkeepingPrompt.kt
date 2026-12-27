package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.Categories

data class BookkeepingPromptParts(
    val system: String,
    val user: String,
)

enum class PromptStyle {
    MINICPM,
    QWEN,
    GEMMA4,
    ;

    companion object {
        fun fromModelPath(modelPath: String?): PromptStyle {
            val lower = modelPath.orEmpty().lowercase()
            return when {
                lower.contains("gemma") -> GEMMA4
                lower.contains("qwen") -> QWEN
                else -> MINICPM
            }
        }
    }
}

object BookkeepingPrompt {
    /**
     * Build pure system instructions without model-specific chat tokens.
     * Shared by both on-device GGUF models and OpenAI-compatible cloud LLMs.
     */
    fun buildSystemPrompt(
        dateTable: DateReferenceTable,
        categories: List<String> = Categories.EXPENSE + Categories.INCOME + "转账",
        subcategories: Map<String, List<String>> = emptyMap(),
        usageObjects: List<String> = emptyList(),
    ): String {
        val today = dateTable.today
        val todayIso = dateTable.iso("今天") ?: today.toString()
        val yesterdayIso = dateTable.iso("昨天") ?: today.minusDays(1).toString()
        val dayBeforeIso = dateTable.iso("前天") ?: today.minusDays(2).toString()
        val threeDaysAgoIso = dateTable.iso("大前天") ?: today.minusDays(3).toString()
        val todayWeekday = DateReferenceBuilder.WEEKDAY_LABELS[today.dayOfWeek.value - 1]
        val thisWeekLine = DateReferenceBuilder.WEEKDAY_LABELS.mapNotNull { label ->
            dateTable.iso("本$label")?.let { "$label=${it.substring(5)}" }
        }.joinToString(" ")
        val lastWeekLine = DateReferenceBuilder.WEEKDAY_LABELS.mapNotNull { label ->
            dateTable.iso("上$label")?.let { "上$label=${it.substring(5)}" }
        }.joinToString(" ")

        val categoryLine = categories
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString("、")
            .ifBlank { (Categories.EXPENSE + Categories.INCOME + "转账").distinct().joinToString("、") }
        val objectLine = selectUsageObjects(usageObjects).joinToString("、")
        val subcategoryLine = formatSubcategories(subcategories)

        return buildString {
            append("关闭思考，只输出 JSON 数组，不要输出解释或多余文字。\n")
            append("将用户的记账话语解析为 JSON 数组，字段顺序固定为：date,note,usageObject,amount,type,category,detailCategory。\n")
            append("严格遵守：\n")
            append("1. 只解析用户消息里实际提到的账单，有几笔就输出几笔；禁止编造用户没有说出的金额、商品、对象或额外账单。\n")
            append("2. amount 必须严格来自用户原话中的数字或中文金额（纯数字）。\n")
            append("3. note 只写消费或收入事项本身（如买玩具、吃火锅、打车），不要包含日期、金额和人物对象；转账时 note 写清账户。\n")
            append("4. usageObject 填写用户原话中出现的使用对象原词（谁用/给谁花），未提到对象则填空字符串\"\"。常用对象：")
            append(objectLine)
            append("。\n")
            append("5. type 为 expense（支出）、income（收入）或 transfer（转账）。\n")
            append("6. category 必须使用下列名称：")
            append(categoryLine)
            append("。分类时结合使用对象和消费语义判断，不要机械按商品词归类：儿童相关消费归入母婴亲子，家庭日用和普通商品归入购物，学校培训和学习资料归入学习教育。\n")
            append("7. detailCategory 必须从所选 category 对应的二级分类中选择语义最匹配的一项，没有合适项则填空字符串\"\"。")
            if (subcategoryLine.isNotBlank()) {
                append("二级分类：")
                append(subcategoryLine)
            }
            append('\n')
            append("8. 日期参考（date 严格用 YYYY-MM-DD）：")
            append("今天=$todayIso（$todayWeekday），昨天=$yesterdayIso，前天=$dayBeforeIso，大前天=$threeDaysAgoIso。")
            if (thisWeekLine.isNotBlank()) {
                append("本周：$thisWeekLine。")
            }
            if (lastWeekLine.isNotBlank()) {
                append("上周：$lastWeekLine。")
            }
        }
    }

    /** Builds provider-neutral turns for APIs that apply their own chat template. */
    fun buildParts(
        userText: String,
        dateTable: DateReferenceTable,
        categories: List<String> = Categories.EXPENSE + Categories.INCOME + "转账",
        subcategories: Map<String, List<String>> = emptyMap(),
        usageObjects: List<String> = emptyList(),
    ): BookkeepingPromptParts = BookkeepingPromptParts(
        system = buildSystemPrompt(dateTable, categories, subcategories, usageObjects),
        user = userText,
    )

    /**
     * Format the bookkeeping prompt with the chat template matching the loaded GGUF model.
     */
    fun buildForModel(
        userText: String,
        dateTable: DateReferenceTable,
        modelPath: String? = null,
        categories: List<String> = Categories.EXPENSE + Categories.INCOME + "转账",
        subcategories: Map<String, List<String>> = emptyMap(),
        usageObjects: List<String> = emptyList(),
    ): String {
        val style = PromptStyle.fromModelPath(modelPath)
        val parts = buildParts(userText, dateTable, categories, subcategories, usageObjects)
        return wrap(parts.system, parts.user, style)
    }

    /**
     * MiniCPM5 ChatML prompt (default). Kept for direct callers and unit tests.
     */
    fun build(
        userText: String,
        dateTable: DateReferenceTable,
        categories: List<String> = Categories.EXPENSE + Categories.INCOME + "转账",
        subcategories: Map<String, List<String>> = emptyMap(),
        usageObjects: List<String> = emptyList(),
    ): String = buildForModel(
        userText = userText,
        dateTable = dateTable,
        modelPath = null,
        categories = categories,
        subcategories = subcategories,
        usageObjects = usageObjects,
    )

    internal fun wrap(system: String, userText: String, style: PromptStyle): String = when (style) {
        PromptStyle.MINICPM -> buildString {
            append("<s>")
            append("<|im_start|>system\n")
            append(system)
            append("<|im_end|>\n")
            append("<|im_start|>user\n")
            append(userText)
            append("<|im_end|>\n")
            append("<|im_start|>assistant\n")
            append("<think>\n\n</think>\n\n")
        }
        PromptStyle.QWEN -> buildString {
            // Qwen3 / Qwen3.5 uses ChatML without a leading <s> token.
            append("<|im_start|>system\n")
            append(system)
            append("<|im_end|>\n")
            append("<|im_start|>user\n")
            append(userText)
            append("<|im_end|>\n")
            append("<|im_start|>assistant\n")
            append("<think>\n\n</think>\n\n")
        }
        PromptStyle.GEMMA4 -> buildString {
            // Gemma 4 IT uses <|turn>/<turn|> delimiters and <|channel>thought<channel|> for thinking.
            // BOS (<bos>) is added automatically by llama_tokenize(add_special=true).
            append("<|turn>system\n")
            append(system)
            append("<turn|>\n")
            append("<|turn>user\n")
            append(userText)
            append("<turn|>\n")
            append("<|turn>model\n")
            append("<|channel>thought\n<channel|>")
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
