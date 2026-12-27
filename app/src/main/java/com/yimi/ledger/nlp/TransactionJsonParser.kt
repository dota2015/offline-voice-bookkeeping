package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.data.model.ParsedTransaction
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate

class TransactionJsonParser(
    private val dates: DateReferenceBuilder = DateReferenceBuilder(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parse(
        raw: String,
        today: LocalDate = LocalDate.now(),
        sourceText: String? = null,
        allowedCategories: List<String> = emptyList(),
        allowedDetails: Map<String, List<String>> = emptyMap(),
        usageObjects: List<String> = emptyList(),
    ): List<ParsedTransaction> {
        val cleaned = stripThinkBlocks(raw)
        val payload = extractJson(cleaned)
            ?: return recover(cleaned, today, sourceText, allowedCategories, allowedDetails, usageObjects)
        val parsed = runCatching { json.parseToJsonElement(payload) }.getOrNull()
            ?: return recover(cleaned, today, sourceText, allowedCategories, allowedDetails, usageObjects)

        val objects = when (parsed) {
            is JsonArray -> parsed.mapNotNull { it as? JsonObject }
            is JsonObject -> listOf(parsed)
            else -> emptyList()
        }
        val items = objects.mapNotNull {
            toTransaction(
                obj = it,
                today = today,
                sourceText = sourceText,
                allowedCategories = allowedCategories,
                allowedDetails = allowedDetails,
                usageObjects = usageObjects,
                singleBill = objects.size == 1,
            )
        }
        val resolved = items.ifEmpty {
            recoverObjects(cleaned, today, sourceText, allowedCategories, allowedDetails, usageObjects)
        }
        return groundToSource(resolved, sourceText)
    }

    private fun toTransaction(
        obj: JsonObject,
        today: LocalDate,
        sourceText: String? = null,
        allowedCategories: List<String> = emptyList(),
        allowedDetails: Map<String, List<String>> = emptyMap(),
        usageObjects: List<String> = emptyList(),
        singleBill: Boolean = true,
    ): ParsedTransaction? {
        val amount = readAmount(obj) ?: return null
        if (amount <= 0.0) return null
        val typeRaw = readString(obj, "type").orEmpty().lowercase()
        val type = when {
            typeRaw.contains("transfer") || typeRaw.contains("转账") -> Categories.TYPE_TRANSFER
            typeRaw.contains("income") || typeRaw.contains("收入") -> Categories.TYPE_INCOME
            else -> Categories.TYPE_EXPENSE
        }
        val rawCategory = readString(obj, "category").orEmpty().ifBlank { "其他" }
        val category = when {
            type == Categories.TYPE_TRANSFER -> "转账"
            rawCategory in allowedCategories -> rawCategory
            else -> Categories.normalize(type, rawCategory)
        }
        val date = normalizeDate(readString(obj, "date"), today, sourceText, singleBill)
        val note = readString(obj, "note").orEmpty()
        val rawObject = (
            readString(obj, "usageObject")
                ?: readString(obj, "object")
                ?: readString(obj, "subcategory")
            ).orEmpty().trim()
        val objectResolution = resolveUsageObject(rawObject, sourceText, usageObjects, note, singleBill)
        val subcategory = objectResolution.value
        val rawDetailCategory = readString(obj, "detailCategory").orEmpty().trim()
        val catalogDetails = allowedDetails[category].orEmpty().ifEmpty {
            Categories.subcategoriesFor(category)
        }
        val detailCategory = rawDetailCategory.takeIf { candidate ->
            candidate.isNotBlank() && (
                sourceText == null ||
                    sourceText.contains(candidate) ||
                    candidate in catalogDetails
                )
        } ?: guessDetailCategory(
            category,
            if (singleBill) (sourceText ?: "$note ${readString(obj, "rawText").orEmpty()}") else note,
            catalogDetails,
        )
        val sourceNote = note.takeIf {
            it.isNotBlank() && (sourceText == null || sharesText(it, sourceText))
        } ?: if (singleBill) sourceText.orEmpty() else note
        val safeNote = cleanObjectFromNote(sourceNote, objectResolution.value, if (singleBill) sourceText else null)
        return ParsedTransaction(amount, type, category, date, safeNote, subcategory = subcategory, detailCategory = detailCategory).sanitized()
    }

    private fun readAmount(obj: JsonObject): Double? {
        val element = obj["amount"] ?: return null
        val primitive = element as? JsonPrimitive ?: return null
        primitive.doubleOrNull?.let { return it }
        val text = primitive.contentOrNull ?: return null
        return AMOUNT_IN_TEXT.find(text)?.value?.toDoubleOrNull()
    }

    private fun readString(obj: JsonObject, key: String): String? {
        val element = obj[key] ?: return null
        return runCatching { element.jsonPrimitive.contentOrNull }.getOrNull()
            ?: element.toString().trim('"')
    }

    private fun normalizeDate(
        raw: String?,
        today: LocalDate,
        sourceText: String? = null,
        singleBill: Boolean = true,
    ): String {
        val todayIso = today.format(DateReferenceBuilder.ISO)
        val parsedDate = when {
            raw.isNullOrBlank() -> null
            else -> dates.resolveRelative(raw, today)
                ?: runCatching { LocalDate.parse(raw.take(10), DateReferenceBuilder.ISO) }.getOrNull()
        }
        if (singleBill && !sourceText.isNullOrBlank()) {
            val sourceDate = dates.resolveRelative(sourceText, today)
            if (sourceDate != null && (parsedDate == null || parsedDate == today)) {
                return sourceDate.format(DateReferenceBuilder.ISO)
            }
        }
        return parsedDate?.format(DateReferenceBuilder.ISO) ?: todayIso
    }

    fun stripThinkBlocks(raw: String): String {
        return raw
            .replace(THINK_BLOCK, "")
            .replace(GEMMA_THOUGHT_BLOCK, "")
            .replace("<|im_start|>", "")
            .replace("<|im_end|>", "")
            .replace("<|turn>", "")
            .replace("<turn|>", "")
            .replace("<start_of_turn>", "")
            .replace("<end_of_turn>", "")
            .trim()
    }

    fun extractJson(raw: String): String? {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val arrayStart = trimmed.indexOf('[')
        val arrayEnd = trimmed.lastIndexOf(']')
        if (arrayStart >= 0 && arrayEnd > arrayStart) {
            return trimmed.substring(arrayStart, arrayEnd + 1)
        }
        val objStart = trimmed.indexOf('{')
        val objEnd = trimmed.lastIndexOf('}')
        if (objStart >= 0 && objEnd > objStart) {
            return trimmed.substring(objStart, objEnd + 1)
        }
        return null
    }

    /**
     * Recover complete objects from truncated / malformed model output.
     */
    fun recover(
        raw: String,
        today: LocalDate = LocalDate.now(),
        sourceText: String? = null,
        allowedCategories: List<String> = emptyList(),
        allowedDetails: Map<String, List<String>> = emptyMap(),
        usageObjects: List<String> = emptyList(),
    ): List<ParsedTransaction> {
        return groundToSource(
            recoverObjects(raw, today, sourceText, allowedCategories, allowedDetails, usageObjects),
            sourceText,
        )
    }

    private fun recoverObjects(
        raw: String,
        today: LocalDate,
        sourceText: String?,
        allowedCategories: List<String>,
        allowedDetails: Map<String, List<String>>,
        usageObjects: List<String>,
    ): List<ParsedTransaction> {
        val matches = OBJECT_REGEX.findAll(raw).toList()
        if (matches.isEmpty()) return emptyList()
        val singleBill = matches.size == 1
        return matches.mapNotNull { match ->
            runCatching {
                val obj = json.parseToJsonElement(match.value) as? JsonObject ?: return@mapNotNull null
                toTransaction(obj, today, sourceText, allowedCategories, allowedDetails, usageObjects, singleBill)
            }.getOrNull()
        }
    }

    private fun groundToSource(
        items: List<ParsedTransaction>,
        sourceText: String?,
    ): List<ParsedTransaction> {
        if (sourceText.isNullOrBlank() || items.isEmpty()) return items
        val mentioned = SourceAmountExtractor.extract(sourceText)
        if (mentioned.isEmpty()) return items
        return items.filter { item -> SourceAmountExtractor.matches(sourceText, item.amount) }
    }

    private data class ObjectResolution(val value: String)

    private fun resolveUsageObject(
        rawObject: String,
        sourceText: String?,
        usageObjects: List<String>,
        note: String,
        singleBill: Boolean = true,
    ): ObjectResolution {
        val normalizedRaw = normalizeSelfPronoun(rawObject)
        if (sourceText == null) return ObjectResolution(normalizedRaw.ifBlank { "自己" })
        val candidates = (BookkeepingPrompt.selectUsageObjects(usageObjects) + COMMON_OBJECTS)
            .map { it.trim() }
            .filter { it.isNotBlank() && it != "自己" }
            .distinct()
        if (normalizedRaw == "自己") return ObjectResolution("自己")
        if (normalizedRaw in candidates && sourceText.contains(normalizedRaw)) {
            return ObjectResolution(normalizedRaw)
        }
        // In multi-bill utterances, inspect the bill's own note before scanning the full utterance,
        // so one bill's person (e.g. "给女儿买玩具35，自己吃面20") does not leak onto every other bill.
        val scopeText = if (singleBill) sourceText else note
        val mentioned = candidates.filter { scopeText.contains(it) }
            .sortedWith(compareByDescending<String> { it.length }.thenBy { scopeText.indexOf(it) })
        val picked = mentioned.firstOrNull()?.let(::normalizeSelfPronoun)
        return ObjectResolution(picked ?: "自己")
    }

    private fun normalizeSelfPronoun(value: String): String =
        if (value in SELF_PRONOUNS) "自己" else value

    private fun cleanObjectFromNote(note: String, objectValue: String, sourceText: String?): String {
        var cleaned = note
        if (objectValue.isNotBlank() && objectValue != "自己") {
            cleaned = cleaned.replace("给$objectValue", "").replace(objectValue, "")
        }
        if (cleaned.isBlank() && !sourceText.isNullOrBlank()) cleaned = sourceText
        if (cleaned == sourceText.orEmpty() && objectValue.isNotBlank() && objectValue != "自己") {
            cleaned = cleaned.replace("给$objectValue", "").replace(objectValue, "")
        }
        return cleaned
            .replace(Regex("大前天|前天|今天|昨天|明天|上周[一二三四五六日天]|本周[一二三四五六日天]"), "")
            .replace(Regex("\\d+(?:\\.\\d+)?\\s*(?:块钱|元钱|块|元)?"), "")
            .replace(Regex("^[，,、：:。；;\\s]+|[，,、：:。；;\\s]+$"), "")
            .trim()
    }

    private fun guessDetailCategory(
        category: String,
        text: String,
        catalogDetails: List<String>,
    ): String? {
        catalogDetails.firstOrNull { candidate ->
            text.contains(candidate) || (candidate.length >= 2 && (text.contains(candidate.take(2)) || text.contains(candidate.takeLast(2))))
        }?.let { return it }
        return Categories.guessSubcategory(category, text)
    }

    companion object {
        private val OBJECT_REGEX = Regex("""\{[^{}]*\}""")
        private val AMOUNT_IN_TEXT = Regex("""\d+(?:\.\d+)?""")
        private val THINK_BLOCK = Regex("""<think>[\s\S]*?</think>""", RegexOption.IGNORE_CASE)
        private val GEMMA_THOUGHT_BLOCK = Regex("""<\|channel>thought[\s\S]*?<channel\|>""", RegexOption.IGNORE_CASE)
        private val SELF_PRONOUNS = setOf("自己", "本人", "我", "我自己")
        private val COMMON_OBJECTS = listOf(
            "妈妈", "母亲", "爸爸", "父亲", "爸", "妈", "儿子", "女儿", "孩子", "小孩",
            "哥哥", "姐姐", "弟弟", "妹妹", "老公", "老婆", "妻子", "丈夫", "家人", "父母",
            "爷爷", "奶奶", "外公", "外婆", "姥爷", "姥姥", "叔叔", "阿姨", "朋友", "同事",
        )

        private fun sharesText(candidate: String, source: String): Boolean {
            val sourceChars = source.filter { it.isLetterOrDigit() }.toSet()
            val candidateChars = candidate.filter { it.isLetterOrDigit() }
            return candidateChars.any { it in sourceChars }
        }
    }
}
