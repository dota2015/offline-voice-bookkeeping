package com.yimi.ledger.nlp

import com.yimi.ledger.backup.ReceiptStore
import com.yimi.ledger.data.AppSettings
import com.yimi.ledger.data.SettingsStore
import com.yimi.ledger.data.db.CategoryEntity
import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.data.model.ParseOutcome
import com.yimi.ledger.llama.LlamaBridge
import com.yimi.ledger.llama.LlamaEngine
import com.yimi.ledger.llama.ModelLifecycleManager
import com.yimi.ledger.models.GgufValidator
import com.yimi.ledger.models.ModelCatalog
import com.yimi.ledger.models.ModelPaths
import com.yimi.ledger.ocr.OcrEngine
import java.io.File
import java.time.LocalDate
import java.util.Base64

class ParsePipeline(
    private val l2: L2SemanticParser,
    private val lifecycle: ModelLifecycleManager,
    private val llama: LlamaEngine,
    private val llmModelFile: () -> File?,
    private val categoryProvider: suspend () -> List<CategoryEntity> = { emptyList() },
    private val usageObjectProvider: suspend () -> List<String> = { emptyList() },
    private val cloudLlm: CloudLlmClient? = null,
    private val parserSettingsProvider: suspend () -> AppSettings = { AppSettings() },
    private val ocrEngine: OcrEngine? = null,
    private val imageEncoder: suspend (File) -> ByteArray = { ReceiptStore.encodeJpegForVision(null, it) },
) {
    fun llmReady(): Boolean = llmModelFile() != null

    suspend fun parse(
        text: String,
        today: LocalDate = LocalDate.now(),
        onStage: (String) -> Unit = {},
    ): ParseOutcome {
        val cleaned = text.trim()
        if (cleaned.isBlank()) {
            return ParseOutcome(emptyList(), cleaned, engine = "none", fallbackReason = "empty")
        }
        val catalog = buildCatalog()
        val appSettings = runCatching { parserSettingsProvider() }.getOrDefault(AppSettings())
        if (appSettings.parserMode == SettingsStore.PARSER_CLOUD) {
            return parseCloud(cleaned, today, catalog, appSettings, onStage)
        }
        onStage("检查模型文件")
        val model = llmModelFile()
        if (model == null) {
            return ParseOutcome(
                items = emptyList(),
                rawText = cleaned,
                engine = "none",
                fallbackReason = "llm-missing",
                detail = "未找到可用的端侧大模型 GGUF",
            )
        }
        val expected = ModelPaths.expectedSizeFor(model.name)
        val gguf = GgufValidator.validate(model, expectedSize = expected)
        if (!gguf.ok) {
            return ParseOutcome(
                items = emptyList(),
                rawText = cleaned,
                engine = "none",
                fallbackReason = "gguf-invalid",
                detail = gguf.reason,
            )
        }
        if (!llama.isNativeAvailable) {
            val detail = (llama as? LlamaBridge)?.let { LlamaBridge.nativeLoadError } ?: "native llama.cpp 不可用"
            return ParseOutcome(
                items = emptyList(),
                rawText = cleaned,
                engine = "none",
                fallbackReason = "native-missing",
                detail = detail,
            )
        }
        val parsed = runCatching {
            l2.parseDetailed(
                text = cleaned,
                modelPath = model.absolutePath,
                today = today,
                categories = catalog.categories,
                subcategories = catalog.subcategories,
                usageObjects = catalog.usageObjects,
                expenseCategories = catalog.expenseCategories,
                incomeCategories = catalog.incomeCategories,
                onStage = onStage,
            )
        }
        lifecycle.scheduleIdleUnload()
        val error = parsed.exceptionOrNull()
        if (error != null) {
            val loadFailed = error.message.orEmpty().contains("加载") || error.message.orEmpty().contains("GGUF")
            return ParseOutcome(
                items = emptyList(),
                rawText = cleaned,
                engine = "none",
                fallbackReason = if (loadFailed) "llm-load-failed" else "llm-error",
                detail = error.message,
                rawModelOutput = (llama as? LlamaBridge)?.lastRawOutput,
            )
        }
        val detailed = parsed.getOrThrow()
        val items = detailed.items.map { AccountResolver.resolve(cleaned, it) }
        return if (items.isNotEmpty()) {
            ParseOutcome(
                items = items,
                rawText = cleaned,
                engine = engineNameFor(model),
                rawModelOutput = detailed.rawOutput,
                loadMs = detailed.loadMs,
                inferMs = detailed.inferMs,
                detail = (llama as? LlamaBridge)?.lastStats(),
            )
        } else {
            ParseOutcome(
                items = emptyList(),
                rawText = cleaned,
                engine = "none",
                fallbackReason = "llm-empty",
                detail = listOfNotNull(
                    (llama as? LlamaBridge)?.lastError,
                    (llama as? LlamaBridge)?.lastStats(),
                ).joinToString(" | ").ifBlank { null },
                rawModelOutput = detailed.rawOutput,
                loadMs = detailed.loadMs,
                inferMs = detailed.inferMs,
            )
        }
    }

    fun preloadLlmAsync() {
        val model = llmModelFile() ?: return
        if (!llama.isNativeAvailable) return
        lifecycle.cancelIdle()
    }

    suspend fun preloadLlm() {
        if (runCatching { parserSettingsProvider().parserMode == SettingsStore.PARSER_CLOUD }.getOrDefault(false)) return
        val model = llmModelFile() ?: return
        if (!llama.isNativeAvailable) return
        runCatching { lifecycle.preload(model.absolutePath) }
    }

    fun scheduleUnload() = lifecycle.scheduleIdleUnload()

    fun drainNativeStages(): String = (llama as? LlamaBridge)?.drainStages().orEmpty()

    fun cancelNative() {
        (llama as? LlamaBridge)?.requestCancel()
    }

    private data class CatalogSnapshot(
        val categories: List<String>,
        val expenseCategories: List<String>,
        val incomeCategories: List<String>,
        val subcategories: Map<String, List<String>>,
        val usageObjects: List<String>,
    )

    private suspend fun buildCatalog(): CatalogSnapshot {
        val categoryRows = runCatching { categoryProvider() }.getOrDefault(emptyList())
        val roots = categoryRows.filter { it.parentId == null }
        val expenseCategories = roots.filter { it.type == Categories.TYPE_EXPENSE }
            .sortedBy { it.sortOrder }.map { it.name }.distinct().ifEmpty { Categories.EXPENSE }
        val incomeCategories = roots.filter { it.type == Categories.TYPE_INCOME }
            .sortedBy { it.sortOrder }.map { it.name }.distinct().ifEmpty { Categories.INCOME }
        val categories = (expenseCategories + incomeCategories + "转账").distinct()
        val subcategories = linkedMapOf<String, List<String>>()
        categoryRows.filter { it.parentId != null }.groupBy { it.parentId!! }.forEach { (parentId, children) ->
            val parent = roots.firstOrNull { it.id == parentId } ?: return@forEach
            subcategories[parent.name] = children.sortedBy { it.sortOrder }.map { it.name }.distinct()
        }
        val usageObjects = runCatching { usageObjectProvider() }.getOrDefault(emptyList())
        return CatalogSnapshot(
            categories = categories,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            subcategories = subcategories,
            usageObjects = usageObjects,
        )
    }

    private suspend fun parseCloud(
        text: String,
        today: LocalDate,
        catalog: CatalogSnapshot,
        settings: AppSettings,
        onStage: (String) -> Unit,
    ): ParseOutcome {
        val client = cloudLlm ?: return ParseOutcome(emptyList(), text, "cloud", "cloud-unavailable", "云端模型不可用")
        onStage("请求云端模型")
        val prompt = BookkeepingPrompt.buildParts(
            userText = text,
            dateTable = DateReferenceBuilder().build(today),
            categories = catalog.categories,
            subcategories = catalog.subcategories,
            usageObjects = catalog.usageObjects,
        )
        val inferStarted = System.currentTimeMillis()
        val result = client.complete(systemPrompt = prompt.system, userText = prompt.user, config = settings.cloudLlm)
        val inferMs = System.currentTimeMillis() - inferStarted
        val raw = result.getOrElse {
            return ParseOutcome(
                items = emptyList(),
                rawText = text,
                engine = "cloud:${settings.cloudLlm.model}",
                fallbackReason = "cloud-error",
                detail = it.message,
                rawModelOutput = null,
                inferMs = inferMs,
            )
        }
        val items = TransactionJsonParser().parse(
            raw = raw,
            today = today,
            sourceText = text,
            allowedCategories = catalog.categories,
            allowedDetails = catalog.subcategories,
            usageObjects = catalog.usageObjects,
        ).map { AccountResolver.resolve(text, it) }
        return ParseOutcome(
            items = items,
            rawText = text,
            engine = "cloud:${settings.cloudLlm.model}",
            fallbackReason = if (items.isEmpty()) "cloud-empty" else null,
            detail = "云端模型已返回",
            rawModelOutput = raw,
            inferMs = inferMs,
        )
    }

    suspend fun parseImage(
        imageFile: File,
        today: LocalDate = LocalDate.now(),
        onStage: (String) -> Unit = {},
        onRecognizedText: (String) -> Unit = {},
    ): ParseOutcome {
        if (!imageFile.exists() || imageFile.length() <= 0L) {
            return ParseOutcome(emptyList(), "", engine = "none", fallbackReason = "ocr-empty", detail = "图片文件不存在")
        }
        val catalog = buildCatalog()
        val appSettings = runCatching { parserSettingsProvider() }.getOrDefault(AppSettings())
        if (appSettings.parserMode == SettingsStore.PARSER_CLOUD) {
            return parseCloudImage(imageFile, today, catalog, appSettings, onStage)
        }
        val ocr = ocrEngine ?: return ParseOutcome(
            items = emptyList(),
            rawText = "",
            engine = "none",
            fallbackReason = "ocr-unavailable",
            detail = "本地 OCR 引擎未初始化",
        )
        onStage("离线识别图片文字")
        val ocrText = runCatching { ocr.recognize(imageFile) }.getOrElse { err ->
            return ParseOutcome(
                items = emptyList(),
                rawText = "",
                engine = "ocr",
                fallbackReason = "ocr-error",
                detail = err.message,
            )
        }.trim()
        if (ocrText.isBlank()) {
            return ParseOutcome(
                items = emptyList(),
                rawText = "",
                engine = "ocr",
                fallbackReason = "ocr-empty",
                detail = "未在图片中识别到文字",
            )
        }
        onRecognizedText(ocrText)
        val promptInput = "$LOCAL_OCR_IMAGE_HINT\n$ocrText"
        val outcome = parse(text = promptInput, today = today, onStage = onStage)
        val attached = outcome.items.map { it.copy(attachmentPath = imageFile.absolutePath) }
        return outcome.copy(
            items = attached,
            rawText = ocrText,
            engine = if (attached.isNotEmpty() && outcome.engine != "none") "${outcome.engine}+OCR" else outcome.engine,
        )
    }

    private suspend fun parseCloudImage(
        imageFile: File,
        today: LocalDate,
        catalog: CatalogSnapshot,
        settings: AppSettings,
        onStage: (String) -> Unit,
    ): ParseOutcome {
        val client = cloudLlm ?: return ParseOutcome(emptyList(), "[图片记账]", "cloud-vision", "cloud-unavailable", "云端模型不可用")
        onStage("压缩并上传图片")
        val encoded = runCatching {
            val bytes = imageEncoder(imageFile)
            Base64.getEncoder().encodeToString(bytes)
        }.getOrElse { err ->
            return ParseOutcome(
                items = emptyList(),
                rawText = "[图片记账]",
                engine = "cloud-vision:${settings.cloudLlm.model}",
                fallbackReason = "cloud-error",
                detail = "图片编码失败：${err.message}",
            )
        }
        val prompt = BookkeepingPrompt.buildParts(
            userText = CLOUD_IMAGE_USER_PROMPT,
            dateTable = DateReferenceBuilder().build(today),
            categories = catalog.categories,
            subcategories = catalog.subcategories,
            usageObjects = catalog.usageObjects,
        )
        onStage("等待云端视觉模型解析")
        val inferStarted = System.currentTimeMillis()
        val result = client.completeWithImage(
            systemPrompt = prompt.system,
            userText = prompt.user,
            imageBase64 = encoded,
            mimeType = "image/jpeg",
            config = settings.cloudLlm,
        )
        val inferMs = System.currentTimeMillis() - inferStarted
        val raw = result.getOrElse {
            return ParseOutcome(
                items = emptyList(),
                rawText = "[图片记账]",
                engine = "cloud-vision:${settings.cloudLlm.model}",
                fallbackReason = "cloud-error",
                detail = it.message,
                rawModelOutput = null,
                inferMs = inferMs,
            )
        }
        val items = TransactionJsonParser().parse(
            raw = raw,
            today = today,
            sourceText = null,
            allowedCategories = catalog.categories,
            allowedDetails = catalog.subcategories,
            usageObjects = catalog.usageObjects,
        ).map { it.copy(attachmentPath = imageFile.absolutePath) }
        return ParseOutcome(
            items = items,
            rawText = "[图片记账]",
            engine = "cloud-vision:${settings.cloudLlm.model}",
            fallbackReason = if (items.isEmpty()) "cloud-empty" else null,
            detail = "云端视觉模型已返回",
            rawModelOutput = raw,
            inferMs = inferMs,
        )
    }

    companion object {
        private const val LOCAL_OCR_IMAGE_HINT =
            "以下是付款订单截图或小票识别文字（同一笔订单只按实付/付款总金额记一笔，忽略原价、优惠立减、状态栏与单号）："
        private const val CLOUD_IMAGE_USER_PROMPT =
            "请识别这张手机付款截图、微信/支付宝账单、外卖/网购订单或纸质小票中的实际消费、收入或转账记录（同一笔订单以实付/付款金额为准，忽略原价、优惠、订单号和顶部状态栏），严格按规则只输出 JSON 数组。"

        internal fun engineNameFor(model: File): String = when (model.name) {
            ModelCatalog.MINICPM_FILE -> "MiniCPM5-2B"
            "Qwen3.5-0.8B-Q4_K_M.gguf" -> "Qwen3.5-0.8B"
            "gemma-4-E2B-it-Q4_K_M.gguf", "gemma-4-2b-it-Q4_K_M.gguf" -> "Gemma-4-E2B"
            else -> model.nameWithoutExtension.ifBlank { "local-llm" }
        }
    }
}
