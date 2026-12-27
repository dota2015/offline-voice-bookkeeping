package com.yimi.ledger.nlp

import com.yimi.ledger.data.model.ParseOutcome
import com.yimi.ledger.data.AppSettings
import com.yimi.ledger.data.SettingsStore
import com.yimi.ledger.data.db.CategoryEntity
import com.yimi.ledger.llama.LlamaBridge
import com.yimi.ledger.llama.LlamaEngine
import com.yimi.ledger.llama.ModelLifecycleManager
import com.yimi.ledger.models.GgufValidator
import com.yimi.ledger.models.ModelCatalog
import java.io.File
import java.time.LocalDate

class ParsePipeline(
    private val l2: L2SemanticParser,
    private val lifecycle: ModelLifecycleManager,
    private val llama: LlamaEngine,
    private val llmModelFile: () -> File?,
    private val categoryProvider: suspend () -> List<CategoryEntity> = { emptyList() },
    private val usageObjectProvider: suspend () -> List<String> = { emptyList() },
    private val cloudLlm: CloudLlmClient? = null,
    private val parserSettingsProvider: suspend () -> AppSettings = { AppSettings() },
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
                detail = "未找到可用的 MiniCPM5-2B GGUF",
            )
        }
        val expected = if (model.name == ModelCatalog.MINICPM_FILE) ModelCatalog.MINICPM_SIZE else 0L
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
        val (categories, subcategories, usageObjects) = catalog
        val parsed = runCatching {
            l2.parseDetailed(
                text = cleaned,
                modelPath = model.absolutePath,
                today = today,
                categories = categories,
                subcategories = subcategories,
                usageObjects = usageObjects,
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
                engine = "MiniCPM5-2B",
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

    private suspend fun buildCatalog(): Triple<List<String>, Map<String, List<String>>, List<String>> {
        val categoryRows = runCatching { categoryProvider() }.getOrDefault(emptyList())
        val roots = categoryRows.filter { it.parentId == null }
        val categories = roots.map { it.name }.ifEmpty { com.yimi.ledger.data.model.Categories.EXPENSE + com.yimi.ledger.data.model.Categories.INCOME + "转账" }
        val subcategories = linkedMapOf<String, List<String>>()
        categoryRows.filter { it.parentId != null }.groupBy { it.parentId!! }.forEach { (parentId, children) ->
            val parent = roots.firstOrNull { it.id == parentId } ?: return@forEach
            subcategories[parent.name] = children.sortedBy { it.sortOrder }.map { it.name }
        }
        val usageObjects = runCatching { usageObjectProvider() }.getOrDefault(emptyList())
        return Triple(categories, subcategories, usageObjects)
    }

    private suspend fun parseCloud(
        text: String,
        today: LocalDate,
        catalog: Triple<List<String>, Map<String, List<String>>, List<String>>,
        settings: AppSettings,
        onStage: (String) -> Unit,
    ): ParseOutcome {
        val client = cloudLlm ?: return ParseOutcome(emptyList(), text, "cloud", "cloud-unavailable", "云端模型不可用")
        val (categories, subcategories, usageObjects) = catalog
        onStage("请求云端模型")
        val prompt = BookkeepingPrompt.buildParts(
            userText = text,
            dateTable = DateReferenceBuilder().build(today),
            categories = categories,
            subcategories = subcategories,
            usageObjects = usageObjects,
        )
        val result = client.complete(prompt.system, prompt.user, settings.cloudLlm)
        val raw = result.getOrElse {
            return ParseOutcome(emptyList(), text, "cloud", "cloud-error", it.message, rawModelOutput = null)
        }
        val items = TransactionJsonParser().parse(raw, today, text, categories, subcategories, usageObjects)
            .map { AccountResolver.resolve(text, it) }
        return ParseOutcome(
            items = items,
            rawText = text,
            engine = "cloud:${settings.cloudLlm.model}",
            fallbackReason = if (items.isEmpty()) "cloud-empty" else null,
            detail = "云端模型已返回",
            rawModelOutput = raw,
        )
    }
}
