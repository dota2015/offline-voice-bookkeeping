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
            toTransaction(it, today, sourceText, allowedCategories, allowedDetails, usageObjects)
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
        val parsedCategory = when {
            type == Categories.TYPE_TRANSFER -> "转账"
            rawCategory in allowedCategories -> rawCategory
            else -> Categories.normalize(type, rawCategory)
        }
        val category = parsedCategory
        val date = normalizeDate(readString(obj, "date"), today)
        val note = readString(obj, "note").orEmpty()
        val rawObject = readString(obj, "subcategory").orEmpty().trim()
        val objectResolution = resolveUsageObject(rawObject, sourceText, usageObjects, note)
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
        } ?: guessDetailCategory(category, sourceText ?: "$note ${readString(obj, "rawText").orEmpty()}", catalogDetails)
        val sourceNote = note.takeIf { sourceText == null || sharesText(it, sourceText) } ?: sourceText.orEmpty()
        val safeNote = cleanObjectFromNote(sourceNote, objectResolution.value, sourceText)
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

    private fun normalizeDate(raw: String?, today: LocalDate): String {
        if (raw.isNullOrBlank()) return today.format(DateReferenceBuilder.ISO)
        dates.resolveRelative(raw, today)?.let { return it.format(DateReferenceBuilder.ISO) }
        return runCatching { LocalDate.parse(raw.take(10), DateReferenceBuilder.ISO) }
            .getOrElse { today }
            .format(DateReferenceBuilder.ISO)
    }

    fun stripThinkBlocks(raw: String): String {
        return raw
            .replace(THINK_BLOCK, "")
            .replace("<|im_start|>", "")
            .replace("<|im_end|>", "")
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
        return matches.mapNotNull { match ->
            runCatching {
                val obj = json.parseToJsonElement(match.value) as? JsonObject ?: return@mapNotNull null
                toTransaction(obj, today, sourceText, allowedCategories, allowedDetails, usageObjects)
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
    ): ObjectResolution {
        val source = sourceText.orEmpty()
        if (sourceText == null) return ObjectResolution(rawObject.ifBlank { "自己" })
        val candidates = (BookkeepingPrompt.selectUsageObjects(usageObjects) + COMMON_OBJECTS)
            .map { it.trim() }
            .filter { it.isNotBlank() && it != "自己" }
            .distinct()
        if (rawObject in candidates && source.contains(rawObject)) return ObjectResolution(rawObject)
        val mentioned = candidates.filter { source.contains(it) }
            .sortedWith(compareByDescending<String> { it.length }.thenBy { source.indexOf(it) })
        return ObjectResolution(mentioned.firstOrNull() ?: "自己")
    }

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
            .replace(Regex("今天|昨天|前天|明天"), "")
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
        private val COMMON_OBJECTS = listOf(
            "本人", "我", "妈妈", "母亲", "爸爸", "父亲", "爸", "妈", "儿子", "女儿", "孩子", "小孩",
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
