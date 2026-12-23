package com.yimi.ledger.screenshot

import android.content.Intent
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.MainActivity
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.data.model.ParsedTransaction
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.RandomAccessFile

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [34],
    application = LedgerApp::class,
    qualifiers = "w360dp-h920dp-xxhdpi",
)
class UiScreenshotTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun seedLedger() {
        val app = ApplicationProvider.getApplicationContext<LedgerApp>()
        runBlocking {
            app.container.repository.replaceAll(sampleTransactions())
        }
        seedBundledModels(app)
        app.container.modelManager.refresh()
        composeRule.waitForIdle()
        composeRule.waitUntil(8_000) {
            composeRule.onAllNodesWithTextSafe("午饭")
        }
        composeRule.waitUntil(8_000) {
            !composeRule.onAllNodesWithTextSafe("请在「设置 → 端侧 AI 模型」")
        }
    }

    @Test
    fun captureHome() {
        composeRule.onNodeWithText("本月支出").assertExists()
        composeRule.onNodeWithText("按住说话").assertExists()
        composeRule.onNodeWithText("午饭").assertExists()
        capture("/opt/cursor/artifacts/screen-1-home.png")
    }

    @Test
    fun captureConfirmSheet() {
        val drafts = listOf(
            ParsedTransaction(25.0, "expense", "交通", "2026-12-22", "打车"),
            ParsedTransaction(18.0, "expense", "餐饮", "2026-12-23", "买咖啡"),
        )
        val intent = Intent(composeRule.activity, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_CONFIRM_JSON, Json.encodeToString(drafts))
            putExtra(MainActivity.EXTRA_RAW_TEXT, "昨天打车25，今天买咖啡18")
        }
        composeRule.activity.runOnUiThread {
            MainActivity::class.java.getDeclaredMethod("onNewIntent", Intent::class.java).apply {
                isAccessible = true
                invoke(composeRule.activity, intent)
            }
        }
        composeRule.waitUntil(8_000) {
            composeRule.onAllNodesWithTextSafe("确认记账")
        }
        composeRule.onNodeWithText("昨天打车25，今天买咖啡18", substring = true).assertExists()
        composeRule.onNodeWithText("保存 (2笔)").assertExists()
        composeRule.waitUntil(8_000) {
            composeRule.onAllNodesWithTextSafe("买咖啡") && composeRule.onAllNodesWithTextSafe("打车")
        }
        composeRule.mainClock.advanceTimeBy(800)
        composeRule.waitForIdle()
        capture("/opt/cursor/artifacts/screen-2-confirm-sheet.png")
    }

    @Test
    fun captureStats() {
        composeRule.onNodeWithText("统计").performClick()
        composeRule.waitUntil(8_000) {
            composeRule.onAllNodesWithTextSafe("分类占比")
        }
        composeRule.onNodeWithText("分类排行").assertExists()
        capture("/opt/cursor/artifacts/screen-3-stats.png")
    }

    @Test
    fun captureSettingsAndModels() {
        composeRule.onNodeWithText("设置").performClick()
        composeRule.waitUntil(8_000) {
            composeRule.onAllNodesWithTextSafe("下载与管理")
        }
        composeRule.onNodeWithText("端侧 AI 模型").assertExists()
        composeRule.onNodeWithText("导出 CSV 表格").assertExists()
        composeRule.onNodeWithText("WebDAV 自动备份").assertExists()
        composeRule.onNodeWithText("支付通知自动记账（微信 / 支付宝）").assertExists()
        composeRule.onNodeWithText("系统通知权限设置").assertExists()
        assertTrue(composeRule.onAllNodesWithTextSafe("SenseVoice-Small"))
        assertTrue(composeRule.onAllNodesWithTextSafe("MiniCPM5-2B"))
        assertTrue(
            composeRule.onAllNodesWithTextSafe("已就绪") ||
                composeRule.onAllNodesWithTextSafe("已内置就绪"),
        )
        capture("/opt/cursor/artifacts/screen-4-settings-models.png")
        composeRule.onNodeWithText("下载与管理").performClick()
        composeRule.waitUntil(8_000) {
            composeRule.onAllNodesWithTextSafe("下载源：魔搭社区")
        }
        assertTrue(composeRule.onAllNodesWithTextSafe("SenseVoice-Small"))
        assertTrue(composeRule.onAllNodesWithTextSafe("MiniCPM5-2B"))
        assertTrue(
            composeRule.onAllNodesWithTextSafe("已就绪") ||
                composeRule.onAllNodesWithTextSafe("已内置就绪"),
        )
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(path: String) {
        composeRule.waitForIdle()
        captureScreenRoboImage(path)
        val file = File(path)
        assertTrue("missing screenshot $path", file.exists() && file.length() > 10_000)
    }

    private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onAllNodesWithTextSafe(
        text: String,
    ): Boolean = onAllNodes(hasText(text, substring = true))
        .fetchSemanticsNodes()
        .isNotEmpty()

    private fun seedBundledModels(app: LedgerApp) {
        val assets = app.assets
        fun assetSize(path: String): Long = runCatching {
            assets.openFd(path).use { it.length }
        }.getOrElse {
            runCatching { assets.open(path).use { input -> input.readBytes().size.toLong() } }.getOrDefault(0L)
        }

        fun place(assetPath: String, dest: File, fallbackSize: Long) {
            dest.parentFile?.mkdirs()
            val size = assetSize(assetPath).takeIf { it > 0L } ?: fallbackSize
            RandomAccessFile(dest, "rw").use { it.setLength(size) }
        }

        place("models/asr/model.int8.onnx", File(app.filesDir, "models/asr/model.int8.onnx"), 239_233_841L)
        place("models/asr/tokens.txt", File(app.filesDir, "models/asr/tokens.txt"), 315_894L)
        place(
            "models/llm/MiniCPM5-2B-Q4_K_M.gguf",
            File(app.filesDir, "models/llm/MiniCPM5-2B-Q4_K_M.gguf"),
            1_561_318_368L,
        )
    }

    private fun sampleTransactions(): List<TransactionEntity> = listOf(
        tx(1, 32.0, "expense", "餐饮", "2026-12-23", "午饭"),
        tx(2, 18.0, "expense", "餐饮", "2026-12-23", "瑞幸咖啡"),
        tx(3, 25.0, "expense", "交通", "2026-12-22", "打车"),
        tx(4, 86.5, "expense", "购物", "2026-12-21", "超市采购"),
        tx(5, 45.0, "expense", "娱乐", "2026-12-20", "电影票"),
        tx(6, 15000.0, "income", "工资", "2026-12-15", "工资"),
        tx(7, 1200.0, "expense", "居住", "2026-12-10", "水电燃气"),
        tx(8, 68.0, "expense", "通讯", "2026-12-08", "手机话费"),
    )

    private fun tx(
        id: Long,
        amount: Double,
        type: String,
        category: String,
        date: String,
        note: String,
    ) = TransactionEntity(
        id = id,
        amount = amount,
        type = type,
        category = category,
        date = date,
        note = note,
        rawText = note,
        createdAt = id,
    )
}
