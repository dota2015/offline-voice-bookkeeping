package com.yimi.ledger.screenshot

import android.content.Intent
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.yimi.ledger.LedgerApp
import com.yimi.ledger.MainActivity
import com.yimi.ledger.data.db.TransactionEntity
import com.yimi.ledger.data.model.ParsedTransaction
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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
            app.container.books.ensureReady()
            app.container.repository.replaceAll(sampleTransactions())
            app.container.books.setBudget(1L, "2026-12", 3000.0)
        }
        seedBundledModels(app)
        app.container.modelManager.refresh()
        composeRule.waitForIdle()
        composeRule.waitUntil(8_000) {
            composeRule.onAllNodesWithTextSafe("午饭")
        }
    }

    @Test
    fun captureHome() {
        composeRule.onNodeWithText("本月支出").assertExists()
        composeRule.onNodeWithText("按住说话").assertExists()
        composeRule.onNodeWithText("日常账本").assertExists()
        assertTrue(composeRule.onAllNodesWithTextSafe("本月预算") || composeRule.onAllNodesWithTextSafe("点击设置本月预算"))
        capture("build/reports/screenshots/screen-1-home.png")
    }

    @Test
    fun captureCalendar() {
        composeRule.onNodeWithText("日历").performClick()
        composeRule.waitUntil(8_000) { composeRule.onAllNodesWithTextSafe("账单日历") }
        capture("build/reports/screenshots/screen-2-calendar.png")
    }

    @Test
    fun captureAssets() {
        composeRule.onNodeWithText("资产").performClick()
        composeRule.waitUntil(8_000) { composeRule.onAllNodesWithTextSafe("净资产") }
        composeRule.onNodeWithText("资金账户").assertExists()
        capture("build/reports/screenshots/screen-3-assets.png")
    }

    @Test
    fun captureStats() {
        composeRule.onNodeWithText("统计").performClick()
        composeRule.waitUntil(8_000) { composeRule.onAllNodesWithTextSafe("分类占比") }
        composeRule.waitUntil(8_000) { composeRule.onAllNodesWithTextSafe("餐饮") }
        composeRule.onNodeWithText("分类排行").assertExists()
        capture("build/reports/screenshots/screen-4-stats.png")
    }

    @Test
    fun captureConfirmSheet() {
        val drafts = listOf(
            ParsedTransaction(25.0, "expense", "交通", "2026-12-22", "打车", account = "微信"),
            ParsedTransaction(18.0, "expense", "餐饮", "2026-12-23", "买咖啡", account = "支付宝"),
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
        composeRule.waitUntil(8_000) { composeRule.onAllNodesWithTextSafe("确认记账") }
        composeRule.onNodeWithText("保存 (2笔)").assertExists()
        assertTrue(composeRule.onAllNodesWithTextSafe("微信") || composeRule.onAllNodesWithTextSafe("账户"))
        composeRule.mainClock.advanceTimeBy(800)
        composeRule.waitForIdle()
        capture("build/reports/screenshots/screen-5-confirm-sheet.png")
    }

    @Test
    fun captureSettingsAndModels() {
        composeRule.onNodeWithText("设置").performClick()
        composeRule.waitUntil(8_000) { composeRule.onAllNodesWithTextSafe("下载与管理") }
        composeRule.onNodeWithText("端侧 AI 模型").assertExists()
        composeRule.onNodeWithText("导出 CSV 表格").assertExists()
        composeRule.onNodeWithText("下载与管理").assertExists()
        capture("build/reports/screenshots/screen-6-settings.png")
        composeRule.onNodeWithText("下载与管理").performClick()
        composeRule.waitUntil(8_000) { composeRule.onAllNodesWithTextSafe("下载源：魔搭社区") }
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(path: String) {
        composeRule.waitForIdle()
        File(path).parentFile?.mkdirs()
        captureScreenRoboImage(path)
        val file = File(path)
        assertTrue("missing screenshot $path", file.exists() && file.length() > 10_000)
    }

    private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onAllNodesWithTextSafe(
        text: String,
    ): Boolean = onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun seedBundledModels(app: LedgerApp) {
        fun place(dest: File, size: Long) {
            dest.parentFile?.mkdirs()
            RandomAccessFile(dest, "rw").use { raf ->
                raf.setLength(size)
                if (dest.extension.equals("gguf", ignoreCase = true)) {
                    raf.seek(0)
                    raf.write(byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte()))
                }
            }
        }
        place(File(app.filesDir, "models/asr/model.int8.onnx"), 239_233_841L)
        place(File(app.filesDir, "models/asr/tokens.txt"), 315_894L)
        place(File(app.filesDir, "models/llm/MiniCPM5-2B-Q4_K_M.gguf"), 1_561_318_368L)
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

    private fun tx(id: Long, amount: Double, type: String, category: String, date: String, note: String) =
        TransactionEntity(id, amount, type, category, date, note, note, id, ledgerId = 1, accountId = 3)
}
