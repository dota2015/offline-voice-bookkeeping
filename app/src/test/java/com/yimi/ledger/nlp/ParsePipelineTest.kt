package com.yimi.ledger.nlp

import com.yimi.ledger.llama.LlamaEngine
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
        override fun isLoaded(): Boolean = loaded
        override suspend fun load(modelPath: String) {
            loaded = true
        }
        override suspend fun generate(prompt: String, grammar: String, maxTokens: Int): String = output
        override fun release() {
            loaded = false
        }
    }

    private fun ggufFile() = tmp.newFile("custom.gguf").also { file ->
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
            llmModelFile = { ggufFile() },
        )
        val outcome = pipeline.parse("今天吃饭35。", LocalDate.of(2026, 12, 23))
        assertEquals("MiniCPM5-2B", outcome.engine)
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
}
