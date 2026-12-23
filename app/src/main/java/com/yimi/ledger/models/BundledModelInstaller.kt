package com.yimi.ledger.models

import java.io.File
import java.io.FileOutputStream

data class BundledAssetSpec(
    val assetPath: String,
    val relativeDest: String,
)

data class ExtractProgress(
    val fileName: String,
    val copiedBytes: Long,
    val totalBytes: Long,
    val fileIndex: Int,
    val fileCount: Int,
) {
    val fraction: Float
        get() {
            if (fileCount <= 0) return 1f
            val fileFrac = if (totalBytes <= 0L) 1f else (copiedBytes.toDouble() / totalBytes.toDouble()).toFloat()
            return ((fileIndex + fileFrac) / fileCount).coerceIn(0f, 1f)
        }
}

class BundledModelInstaller(
    private val assets: BundledAssetSource,
    private val filesDir: File,
    private val specs: List<BundledAssetSpec> = DEFAULT_SPECS,
) {
    fun bundledPresent(): Boolean = specs.all { assets.exists(it.assetPath) && assets.size(it.assetPath) > 0L }

    fun alreadyExtracted(): Boolean = specs.all { spec ->
        val dest = File(filesDir, spec.relativeDest)
        dest.exists() && dest.length() > 0L && dest.length() == assets.size(spec.assetPath)
    }

    fun needsExtraction(): Boolean = bundledPresent() && !alreadyExtracted()

    fun extract(onProgress: (ExtractProgress) -> Unit = {}): List<File> {
        if (!bundledPresent()) return emptyList()
        val written = mutableListOf<File>()
        specs.forEachIndexed { index, spec ->
            val dest = File(filesDir, spec.relativeDest)
            dest.parentFile?.mkdirs()
            val expected = assets.size(spec.assetPath)
            if (dest.exists() && dest.length() == expected && expected > 0L) {
                written += dest
                onProgress(ExtractProgress(dest.name, expected, expected, index, specs.size))
                return@forEachIndexed
            }
            val tmp = File(dest.parentFile, dest.name + ".extracting")
            assets.open(spec.assetPath).use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(256 * 1024)
                    var copied = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        copied += n
                        onProgress(ExtractProgress(dest.name, copied, expected.coerceAtLeast(copied), index, specs.size))
                    }
                }
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            if (expected > 0L && dest.length() != expected) {
                dest.delete()
                error("提取 ${dest.name} 后大小不匹配: ${dest.length()} != $expected")
            }
            written += dest
        }
        return written
    }

    companion object {
        val DEFAULT_SPECS = listOf(
            BundledAssetSpec("models/asr/model.int8.onnx", "models/asr/model.int8.onnx"),
            BundledAssetSpec("models/asr/tokens.txt", "models/asr/tokens.txt"),
            BundledAssetSpec(
                "models/llm/qwen2.5-1.5b-instruct-q4_k_m.gguf",
                "models/llm/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            ),
        )
    }
}
