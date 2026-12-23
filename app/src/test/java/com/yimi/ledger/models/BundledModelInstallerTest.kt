package com.yimi.ledger.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream

class BundledModelInstallerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private class MemoryAssets(
        private val files: Map<String, ByteArray>,
    ) : BundledAssetSource {
        override fun exists(assetPath: String): Boolean = files.containsKey(assetPath)
        override fun size(assetPath: String): Long = files[assetPath]?.size?.toLong() ?: 0L
        override fun open(assetPath: String): InputStream =
            ByteArrayInputStream(files[assetPath] ?: error("missing $assetPath"))
    }

    private val specs = listOf(
        BundledAssetSpec("models/asr/model.int8.onnx", "models/asr/model.int8.onnx"),
        BundledAssetSpec("models/asr/tokens.txt", "models/asr/tokens.txt"),
        BundledAssetSpec("models/llm/MiniCPM5-2B-Q4_K_M.gguf", "models/llm/MiniCPM5-2B-Q4_K_M.gguf"),
    )

    @Test
    fun detectsMissingBundledAssets() {
        val installer = BundledModelInstaller(MemoryAssets(emptyMap()), tmp.root, specs)
        assertFalse(installer.bundledPresent())
        assertFalse(installer.needsExtraction())
        assertTrue(installer.extract().isEmpty())
    }

    @Test
    fun extractsWhenMissingAndSkipsWhenSizeMatches() {
        val assets = MemoryAssets(
            mapOf(
                "models/asr/model.int8.onnx" to ByteArray(32) { 1 },
                "models/asr/tokens.txt" to "tok".toByteArray(),
                "models/llm/MiniCPM5-2B-Q4_K_M.gguf" to ByteArray(64) { 2 },
            ),
        )
        val installer = BundledModelInstaller(assets, tmp.root, specs)
        assertTrue(installer.bundledPresent())
        assertTrue(installer.needsExtraction())

        val progress = mutableListOf<Float>()
        val written = installer.extract { progress += it.fraction }
        assertEquals(3, written.size)
        assertTrue(progress.isNotEmpty())
        assertEquals(32, File(tmp.root, "models/asr/model.int8.onnx").length())
        assertEquals("tok", File(tmp.root, "models/asr/tokens.txt").readText())
        assertFalse(installer.needsExtraction())
        assertTrue(installer.alreadyExtracted())

        val again = installer.extract()
        assertEquals(3, again.size)
        assertEquals(64, File(tmp.root, "models/llm/MiniCPM5-2B-Q4_K_M.gguf").length())
    }

    @Test
    fun reextractsWhenSizeDiffers() {
        val assets = MemoryAssets(
            mapOf(
                "models/asr/model.int8.onnx" to ByteArray(16) { 3 },
                "models/asr/tokens.txt" to "abcd".toByteArray(),
                "models/llm/MiniCPM5-2B-Q4_K_M.gguf" to ByteArray(8) { 4 },
            ),
        )
        val dest = File(tmp.root, "models/asr/model.int8.onnx")
        dest.parentFile?.mkdirs()
        dest.writeBytes(ByteArray(4) { 9 })
        File(tmp.root, "models/asr/tokens.txt").apply { parentFile?.mkdirs(); writeText("zz") }
        File(tmp.root, "models/llm/MiniCPM5-2B-Q4_K_M.gguf").apply { parentFile?.mkdirs(); writeBytes(ByteArray(2)) }

        val installer = BundledModelInstaller(assets, tmp.root, specs)
        assertTrue(installer.needsExtraction())
        installer.extract()
        assertEquals(16, dest.length())
        assertEquals("abcd", File(tmp.root, "models/asr/tokens.txt").readText())
        assertTrue(installer.alreadyExtracted())
    }
}
