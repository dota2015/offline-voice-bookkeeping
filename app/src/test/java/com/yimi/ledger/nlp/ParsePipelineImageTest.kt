package com.yimi.ledger.nlp

import com.yimi.ledger.data.AppSettings
import com.yimi.ledger.data.CloudLlmConfig
import com.yimi.ledger.data.SettingsStore
import com.yimi.ledger.llama.LlamaEngine
import com.yimi.ledger.llama.ModelLifecycleManager
import com.yimi.ledger.ocr.MlKitOcrEngine
import com.yimi.ledger.ocr.OcrEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.LocalDate

class ParsePipelineImageTest {
    private val today = LocalDate.of(2026, 12, 27)

    @Test
    fun localModeRunsOfflineOcrThenLocalLlmAndAttachesImage() = runBlocking {
        val tempDir = Files.createTempDirectory("img_local").toFile()
        val image = File(tempDir, "receipt.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val model = File(tempDir, "local-test.gguf").apply {
            outputStream().use { out ->
                out.write("GGUF".toByteArray())
                out.write(ByteArray(1_200_000))
            }
        }
        var ocrCalls = 0
        var recognizedSeen = ""
        val fakeOcr = object : OcrEngine {
            override suspend fun recognize(imageFile: File): String {
                ocrCalls += 1
                return "星巴克咖啡\n微信支付\n实付 32.50"
            }
        }
        val fakeLlama = FakeImageLlama(
            """[{"date":"2026-12-27","note":"星巴克咖啡","usageObject":"自己","amount":32.5,"type":"expense","category":"餐饮","detailCategory":"咖啡饮料"}]""",
        )
        val lifecycle = ModelLifecycleManager(fakeLlama, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))
        val pipeline = ParsePipeline(
            l2 = L2SemanticParser(lifecycle),
            lifecycle = lifecycle,
            llama = fakeLlama,
            llmModelFile = { model },
            parserSettingsProvider = { AppSettings(parserMode = SettingsStore.PARSER_LOCAL) },
            ocrEngine = fakeOcr,
        )

        val outcome = pipeline.parseImage(
            imageFile = image,
            today = today,
            onRecognizedText = { recognizedSeen = it },
        )

        assertEquals(1, ocrCalls)
        assertTrue(recognizedSeen.contains("星巴克咖啡"))
        assertEquals(1, outcome.items.size)
        assertEquals(32.5, outcome.items.single().amount, 0.001)
        assertEquals("餐饮", outcome.items.single().category)
        assertEquals("微信", outcome.items.single().account)
        assertEquals(image.absolutePath, outcome.items.single().attachmentPath)
        assertTrue(outcome.engine.endsWith("+OCR"))
    }

    @Test
    fun cloudModeUploadsImageDirectlyWithoutCallingLocalOcr() = runBlocking {
        val tempDir = Files.createTempDirectory("img_cloud").toFile()
        val image = File(tempDir, "shot.jpg").apply { writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x01, 0x02)) }
        var ocrCalls = 0
        val fakeOcr = object : OcrEngine {
            override suspend fun recognize(imageFile: File): String {
                ocrCalls += 1
                return "should-not-run"
            }
        }
        val server = MockWebServer()
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "[{\"date\":\"2026-12-26\",\"note\":\"盒马鲜生买菜\",\"usageObject\":\"自己\",\"amount\":68.8,\"type\":\"expense\",\"category\":\"餐饮\",\"detailCategory\":\"食材买菜\"}]"
                      }
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )
        server.start()
        try {
            val fakeLlama = FakeImageLlama("[]")
            val lifecycle = ModelLifecycleManager(fakeLlama, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))
            val pipeline = ParsePipeline(
                l2 = L2SemanticParser(lifecycle),
                lifecycle = lifecycle,
                llama = fakeLlama,
                llmModelFile = { null },
                cloudLlm = CloudLlmClient(),
                parserSettingsProvider = {
                    AppSettings(
                        parserMode = SettingsStore.PARSER_CLOUD,
                        cloudLlm = CloudLlmConfig(
                            baseUrl = server.url("/v1").toString(),
                            apiKey = "sk-test",
                            model = "gpt-4o-mini",
                        ),
                    )
                },
                ocrEngine = fakeOcr,
                imageEncoder = { it.readBytes() },
            )

            val outcome = pipeline.parseImage(imageFile = image, today = today)
            val req = server.takeRequest()
            val reqBody = req.body.readUtf8()

            assertEquals(0, ocrCalls)
            assertTrue(reqBody.contains("\"type\":\"image_url\""))
            assertTrue(reqBody.contains("data:image/jpeg;base64,"))
            assertEquals("cloud-vision:gpt-4o-mini", outcome.engine)
            assertEquals(1, outcome.items.size)
            assertEquals(68.8, outcome.items.single().amount, 0.001)
            assertEquals("盒马鲜生买菜", outcome.items.single().note)
            assertEquals("餐饮", outcome.items.single().category)
            assertEquals("食材买菜", outcome.items.single().detailCategory)
            assertEquals(image.absolutePath, outcome.items.single().attachmentPath)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun ocrLineOrderingSortsReceiptTopToBottomAndLeftToRight() {
        val formatted = MlKitOcrEngine.formatLines(
            listOf(
                Triple(200, 10, "合计 35.00"),
                Triple(10, 10, "玩具店"),
                Triple(12, 180, "小票"),
                Triple(100, 10, "积木  35.00"),
            ),
        )
        assertEquals("玩具店\n小票\n积木 35.00\n合计 35.00", formatted)
    }

    @Test
    fun ocrLineFilteringStripsMobileStatusBarAndLongOrderIds() {
        val formatted = MlKitOcrEngine.formatLines(
            listOf(
                Triple(0, 10, "20:21"),
                Triple(0, 200, "5G"),
                Triple(0, 260, "82%"),
                Triple(60, 10, "瑞幸咖啡"),
                Triple(110, 10, "-18.90"),
                Triple(160, 10, "支付方式 微信零钱"),
                Triple(210, 10, "交易单号 4200002481202612289182736451"),
            ),
        )
        assertEquals("瑞幸咖啡\n-18.90\n支付方式 微信零钱", formatted)
    }

    private class FakeImageLlama(private val reply: String) : LlamaEngine {
        private var loaded = false
        override val isNativeAvailable: Boolean = true
        override fun isLoaded(): Boolean = loaded
        override suspend fun load(modelPath: String) {
            loaded = true
        }
        override suspend fun generate(prompt: String, grammar: String, maxTokens: Int): String = reply
        override fun release() {
            loaded = false
        }
    }
}
