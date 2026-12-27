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
            dateTable.iso("本$label")?.let { "$label=$it" }
        }.joinToString(" ")
        val lastWeekLine = DateReferenceBuilder.WEEKDAY_LABELS.mapNotNull { label ->
            dateTable.iso("上$label")?.let { "$label=$it" }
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
            append("关闭思考，只输出 JSON 数组（无空格），不要解释。\n")
            append("字段顺序：date,note,usageObject,amount,type,category,detailCategory。\n")
            append("1. 只解析用户消息里实际提到的账单，有几笔输出几笔、勿合并金额，禁止编造用户没有说出的金额或账单；amount 必须为纯数字（中文金额转数字）。\n")
            append("2. note 只写消费/收入事项（如买玩具、吃火锅、打车），不含日期、金额和人物；转账写清账户。\n")
            append("3. usageObject 仅填原话明确提到的人物对象，未提到具体人物一律填\"自己\"。常用对象：")
            append(objectLine)
            append("。\n")
            append("4. type：花钱消费一律为 expense；工资、奖金、收红包、报销退款、理财收益为 income；仅本人账户互转或还信用卡/花呗为 transfer。\n")
            append("5. category 必须使用下列名称：")
            append(categoryLine)
            append("。结合对象与语义归类：吃喝/买菜食材/奶茶水果归餐饮（勿因“买”归购物）；水电房租物业归居住；话费宽带归通讯；对象为儿子/女儿/孩子的玩具童装奶粉等归母婴亲子；培训学费文具归学习教育；日常百货归购物。\n")
            append("6. detailCategory 从所选 category 对应二级分类中选语义最匹配的一项。")
            if (subcategoryLine.isNotBlank()) {
                append("二级分类：")
                append(subcategoryLine)
            }
            append('\n')
            append("7. 日期(YYYY-MM-DD)：")
            append("今天=$todayIso($todayWeekday) 昨天=$yesterdayIso 前天=$dayBeforeIso 大前天=$threeDaysAgoIso。")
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
