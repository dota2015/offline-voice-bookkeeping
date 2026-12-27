package com.yimi.ledger.nlp

import com.yimi.ledger.data.DefaultCatalog
import com.yimi.ledger.data.db.CategoryEntity
import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.llama.LlamaEngine
import com.yimi.ledger.llama.LlamaRuntime
import com.yimi.ledger.llama.ModelLifecycleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.RandomAccessFile
import java.time.LocalDate

class ParsePipelineTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private class FakeEngine(
        override val isNativeAvailable: Boolean,
        private val output: String = """[{"amount":35,"type":"expense","category":"餐饮","date":"2026-12-23","note":"吃饭"}]""",
    ) : LlamaEngine {
        var loaded = false
        var lastPrompt: String = ""
        var lastGrammar: String = ""
        var lastMaxTokens: Int = 0
        override fun isLoaded(): Boolean = loaded
        override suspend fun load(modelPath: String) {
            loaded = true
        }
        override suspend fun generate(prompt: String, grammar: String, maxTokens: Int): String {
            lastPrompt = prompt
            lastGrammar = grammar
            lastMaxTokens = maxTokens
            return output
        }
        override fun release() {
            loaded = false
        }
    }

    private fun ggufFile(name: String = "custom.gguf") = tmp.newFile(name).also { file ->
        RandomAccessFile(file, "rw").use { raf ->
            raf.setLength(1_200_000L)
            raf.seek(0)
            raf.write(byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte()))
        }
    }

    @Test
    fun parsesLunchWhenNativeEngineReturnsJson() = runBlocking {
        val engine = FakeEngine(isNativeAvailable = true)
        val lifecycle = ModelLifecycleManager(engine, CoroutineScope(Dispatchers.Unconfined))
        val pipeline = ParsePipeline(
            l2 = L2SemanticParser(lifecycle),
            lifecycle = lifecycle,
            llama = engine,
            llmModelFile = { ggufFile("custom.gguf") },
        )
        val outcome = pipeline.parse("今天吃饭35。", LocalDate.of(2026, 12, 23))
        assertEquals("custom", outcome.engine)
        assertEquals(1, outcome.items.size)
        assertEquals(35.0, outcome.items[0].amount, 0.0001)
        assertEquals("餐饮", outcome.items[0].category)
        assertEquals("2026-12-23", outcome.items[0].date)
        assertEquals("expense", outcome.items[0].type)
    }

    @Test
    fun nativeMissingDoesNotPretendSuccess() = runBlocking {
        val engine = FakeEngine(isNativeAvailable = false)
        val lifecycle = ModelLifecycleManager(engine, CoroutineScope(Dispatchers.Unconfined))
        val pipeline = ParsePipeline(
            l2 = L2SemanticParser(lifecycle),
            lifecycle = lifecycle,
            llama = engine,
            llmModelFile = { ggufFile() },
        )
        val outcome = pipeline.parse("今天吃饭35。", LocalDate.of(2026, 12, 23))
        assertTrue(outcome.items.isEmpty())
        assertEquals("native-missing", outcome.fallbackReason)
    }

    @Test
    fun parsesUsageObjectWithFullSubcategoryCatalog() = runBlocking {
        val engine = FakeEngine(
            isNativeAvailable = true,
            output = """[{"date":"2026-12-25","note":"买玩具","usageObject":"儿子","amount":30,"type":"expense","category":"购物","detailCategory":""}]""",
        )
        val lifecycle = ModelLifecycleManager(engine, CoroutineScope(Dispatchers.Unconfined))
        val pipeline = ParsePipeline(
            l2 = L2SemanticParser(lifecycle),
            lifecycle = lifecycle,
            llama = engine,
            llmModelFile = { ggufFile("custom.gguf") },
            categoryProvider = { productionCategories() },
            usageObjectProvider = { listOf("自己", "儿子", "女儿") },
        )
        val outcome = pipeline.parse("儿子买玩具30。", LocalDate.of(2026, 12, 25))
        assertEquals("custom", outcome.engine)
        assertEquals(1, outcome.items.size)
        assertEquals(30.0, outcome.items[0].amount, 0.0001)
        assertEquals("购物", outcome.items[0].category)
        assertEquals("儿子", outcome.items[0].subcategory)
        assertEquals("待归类", outcome.items[0].detailCategory)
        assertTrue(engine.lastPrompt.contains("儿子买玩具30。"))
        assertTrue(engine.lastPrompt.contains("常用对象：自己、儿子、女儿"))
        assertTrue(engine.lastPrompt.contains("童装玩具"))
        assertTrue(engine.lastPrompt.contains("烟酒茶叶"))
        assertTrue(engine.lastPrompt.contains("聚餐请客"))
        assertTrue(engine.lastPrompt.contains("宽带流量"))
        assertTrue(engine.lastGrammar.contains("\\\"购物\\\""))
        assertTrue(engine.lastGrammar.contains("\\\"学习教育\\\""))
        assertTrue(engine.lastGrammar.contains("\\\"宠物\\\""))
        assertTrue(engine.lastGrammar.contains("expense-pair"))
        assertEquals(LlamaRuntime.MAX_DECODE_TOKENS, engine.lastMaxTokens)
        assertTrue(PromptBudget.fitsContext(engine.lastPrompt))
        assertTrue(engine.lastPrompt.contains("<|im_start|>user\n儿子买玩具30。<|im_end|>"))
        assertTrue(!engine.lastPrompt.contains("吃火锅88"))
        assertTrue(!engine.lastPrompt.contains("支付宝转微信500"))
    }

    @Test
    fun dropsPhantomExampleBillAndKeepsDaughterUsageObject() = runBlocking {
        val engine = FakeEngine(
            isNativeAvailable = true,
            output = """
                [
                  {"amount":35,"type":"expense","category":"购物","date":"2026-12-26","note":"买玩具","subcategory":"女儿","detailCategory":"待归类"},
                  {"amount":88,"type":"expense","category":"餐饮","date":"2026-12-26","note":"吃饭","subcategory":"","detailCategory":""}
                ]
            """.trimIndent(),
        )
        val lifecycle = ModelLifecycleManager(engine, CoroutineScope(Dispatchers.Unconfined))
        val pipeline = ParsePipeline(
            l2 = L2SemanticParser(lifecycle),
            lifecycle = lifecycle,
            llama = engine,
            llmModelFile = { ggufFile("custom.gguf") },
            categoryProvider = { productionCategories() },
            usageObjectProvider = { listOf("自己", "儿子", "女儿") },
        )
        val outcome = pipeline.parse("女儿买玩具35。", LocalDate.of(2026, 12, 26))
        assertEquals("custom", outcome.engine)
        assertEquals(1, outcome.items.size)
        assertEquals(35.0, outcome.items[0].amount, 0.0001)
        assertEquals("购物", outcome.items[0].category)
        assertEquals("女儿", outcome.items[0].subcategory)
        assertEquals("待归类", outcome.items[0].detailCategory)
        assertTrue(engine.lastPrompt.contains("<|im_start|>user\n女儿买玩具35。<|im_end|>"))
        assertTrue(engine.lastPrompt.contains("常用对象：自己、儿子、女儿"))
        assertTrue(!engine.lastPrompt.contains("儿子买玩具30"))
        assertTrue(!engine.lastPrompt.contains("吃火锅88"))
    }

    @Test
    fun usesModelSpecificTemplateAndReportsRealModelName() = runBlocking {
        val engine = FakeEngine(
            isNativeAvailable = true,
            output = """[{"date":"2026-12-26","note":"吃火锅","usageObject":"","amount":88,"type":"expense","category":"餐饮","detailCategory":"聚餐请客"}]""",
        )
        val lifecycle = ModelLifecycleManager(engine, CoroutineScope(Dispatchers.Unconfined))
        val gemmaFile = ggufFile("gemma-4-test.gguf")
        val qwenFile = ggufFile("qwen3.5-test.gguf")
        var activeFile = gemmaFile
        val pipeline = ParsePipeline(
            l2 = L2SemanticParser(lifecycle),
            lifecycle = lifecycle,
            llama = engine,
            llmModelFile = { activeFile },
            categoryProvider = { productionCategories() },
        )

        val gemmaOutcome = pipeline.parse("吃火锅88", LocalDate.of(2026, 12, 26))
        assertEquals("gemma-4-test", gemmaOutcome.engine)
        assertTrue(engine.lastPrompt.startsWith("<|turn>system\n"))
        assertTrue(engine.lastPrompt.endsWith("<|turn>model\n<|channel>thought\n<channel|>"))

        activeFile = qwenFile
        val qwenOutcome = pipeline.parse("吃火锅88", LocalDate.of(2026, 12, 26))
        assertEquals("qwen3.5-test", qwenOutcome.engine)
        assertTrue(engine.lastPrompt.startsWith("<|im_start|>system\n"))
        assertTrue(!engine.lastPrompt.startsWith("<s>"))

        assertEquals("Gemma-4-E2B", ParsePipeline.engineNameFor(java.io.File("gemma-4-E2B-it-Q4_K_M.gguf")))
        assertEquals("Qwen3.5-0.8B", ParsePipeline.engineNameFor(java.io.File("Qwen3.5-0.8B-Q4_K_M.gguf")))
        assertEquals("MiniCPM5-2B", ParsePipeline.engineNameFor(java.io.File("MiniCPM5-2B-Q4_K_M.gguf")))
    }

    @Test
    fun cloudModeSendsCleanSystemAndUserMessages() = runBlocking {
        val server = okhttp3.mockwebserver.MockWebServer()
        server.enqueue(
            okhttp3.mockwebserver.MockResponse()
                .setResponseCode(200)
                .setBody(
                    """{"choices":[{"message":{"content":"[{\"date\":\"2026-12-26\",\"note\":\"吃饭\",\"usageObject\":\"\",\"amount\":35,\"type\":\"expense\",\"category\":\"餐饮\",\"detailCategory\":\"三餐外卖\"}]"}}]}""",
                ),
        )
        server.start()
        try {
            val engine = FakeEngine(isNativeAvailable = false)
            val lifecycle = ModelLifecycleManager(engine, CoroutineScope(Dispatchers.Unconfined))
            val pipeline = ParsePipeline(
                l2 = L2SemanticParser(lifecycle),
                lifecycle = lifecycle,
                llama = engine,
                llmModelFile = { null },
                categoryProvider = { productionCategories() },
                cloudLlm = CloudLlmClient(),
                parserSettingsProvider = {
                    com.yimi.ledger.data.AppSettings(
                        parserMode = com.yimi.ledger.data.SettingsStore.PARSER_CLOUD,
                        cloudLlm = com.yimi.ledger.data.CloudLlmConfig(
                            baseUrl = server.url("/v1").toString(),
                            apiKey = "test-key",
                            model = "gpt-4o-mini",
                        ),
                    )
                },
            )
            val outcome = pipeline.parse("今天吃饭35。", LocalDate.of(2026, 12, 26))
            assertEquals("cloud:gpt-4o-mini", outcome.engine)
            assertEquals(1, outcome.items.size)
            assertEquals("餐饮", outcome.items[0].category)
            assertEquals("三餐外卖", outcome.items[0].detailCategory)

            val recorded = server.takeRequest()
            val bodyText = recorded.body.readUtf8()
            assertTrue(!bodyText.contains("<|im_start|>"))
            assertTrue(!bodyText.contains("<think>"))
            assertTrue(bodyText.contains("今天吃饭35。"))
        } finally {
            server.shutdown()
        }
    }

    private fun productionCategories(): List<CategoryEntity> {
        val roots = DefaultCatalog.categories().mapIndexed { index, category ->
            category.copy(id = index + 1L)
        }
        val children = mutableListOf<CategoryEntity>()
        var nextId = roots.size + 1L
        roots.forEach { parent ->
            Categories.SUBCATEGORIES[parent.name].orEmpty().forEachIndexed { index, child ->
                children += CategoryEntity(
                    id = nextId++,
                    name = child,
                    type = parent.type,
                    parentId = parent.id,
                    sortOrder = index,
                    builtin = true,
                )
            }
        }
        return roots + children
    }
}
