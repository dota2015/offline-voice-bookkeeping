package com.yimi.ledger.models

data class ModelSpec(
    val id: String,
    val displayName: String,
    val relativeDir: String,
    val files: List<ModelFile>,
    val approxSizeLabel: String,
    val adbHint: String,
) {
    val expectedBytes: Long get() = files.sumOf { it.expectedSize.coerceAtLeast(0L) }
}

data class ModelFile(
    val fileName: String,
    val url: String,
    val fallbackUrls: List<String> = emptyList(),
    val expectedSize: Long = 0L,
    val sha256: String? = null,
    val archiveEntry: String? = null,
) {
    val sources: List<String> get() = (listOf(url) + fallbackUrls).distinct()
}

object ModelCatalog {
    const val SOURCE_LABEL = "魔搭社区 (ModelScope)"

    const val SENSEVOICE_ONNX_SHA256 =
        "c71f0ce00bec95b07744e116345e33d8cbbe08cef896382cf907bf4b51a2cd51"
    const val SENSEVOICE_TOKENS_SHA256 =
        "f449eb28dc567533d7fa59be34e2abca8784f771850c78a47fb731a31429a1dc"
    const val SENSEVOICE_ONNX_SIZE = 239_233_841L
    const val SENSEVOICE_TOKENS_SIZE = 315_894L

    const val MINICPM_SHA256 =
        "ec2d5801640099e97d8d7e8003ad4d81f336e757811f03a26173dddf386602fd"
    const val MINICPM_SIZE = 1_561_318_368L
    const val MINICPM_FILE = "MiniCPM5-2B-Q4_K_M.gguf"

    private const val MODELSCOPE_SENSEVOICE =
        "https://www.modelscope.cn/models/poloniumrock/SenseVoiceSmallOnnx/resolve/master"
    private const val MODELSCOPE_SENSEVOICE_MIRROR =
        "https://www.modelscope.cn/models/chriscrs/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17/resolve/master"

    val ASR = ModelSpec(
        id = "sensevoice-small-int8",
        displayName = "SenseVoice-Small INT8",
        relativeDir = "models/asr",
        files = listOf(
            ModelFile(
                fileName = "model.int8.onnx",
                url = "$MODELSCOPE_SENSEVOICE/model.int8.onnx",
                fallbackUrls = listOf(
                    "$MODELSCOPE_SENSEVOICE_MIRROR/model.int8.onnx",
                ),
                expectedSize = SENSEVOICE_ONNX_SIZE,
                sha256 = SENSEVOICE_ONNX_SHA256,
            ),
            ModelFile(
                fileName = "tokens.txt",
                url = "$MODELSCOPE_SENSEVOICE/tokens.txt",
                fallbackUrls = listOf(
                    "$MODELSCOPE_SENSEVOICE_MIRROR/tokens.txt",
                ),
                expectedSize = SENSEVOICE_TOKENS_SIZE,
                sha256 = SENSEVOICE_TOKENS_SHA256,
            ),
        ),
        approxSizeLabel = "约 228 MB",
        adbHint = "adb push model.int8.onnx /sdcard/Android/data/com.yimi.ledger/files/models/asr/\nadb push tokens.txt /sdcard/Android/data/com.yimi.ledger/files/models/asr/",
    )

    val LLM_MINICPM = ModelSpec(
        id = "minicpm5-2b-q4km",
        displayName = "MiniCPM5-2B (Q4_K_M)",
        relativeDir = "models/llm",
        files = listOf(
            ModelFile(
                fileName = MINICPM_FILE,
                url = "https://www.modelscope.cn/models/OpenBMB/MiniCPM5-2B-GGUF/resolve/master/MiniCPM5-2B-Q4_K_M.gguf",
                fallbackUrls = listOf(
                    "https://www.modelscope.cn/models/OpenBMB/MiniCPM5-2B-gguf/resolve/master/MiniCPM5-2B-Q4_K_M.gguf",
                ),
                expectedSize = MINICPM_SIZE,
                sha256 = MINICPM_SHA256,
            ),
        ),
        approxSizeLabel = "约 1.56 GB",
        adbHint = "adb push MiniCPM5-2B-Q4_K_M.gguf /sdcard/Android/data/com.yimi.ledger/files/models/llm/",
    )

    val LLM_MINICPM_1B = ModelSpec(
        id = "minicpm5-1b-q4km",
        displayName = "MiniCPM5-1B（均衡）",
        relativeDir = "models/llm",
        files = listOf(
            ModelFile(
                fileName = "MiniCPM5-1B-Q4_K_M.gguf",
                url = "https://www.modelscope.cn/models/OpenBMB/MiniCPM5-1B-GGUF/resolve/master/MiniCPM5-1B-Q4_K_M.gguf",
                expectedSize = 688_065_920L,
            ),
        ),
        approxSizeLabel = "约 0.8 GB",
        adbHint = "adb push MiniCPM5-1B-Q4_K_M.gguf /sdcard/Android/data/com.yimi.ledger/files/models/llm/",
    )

    val LLM_QWEN35_0_8B = ModelSpec(
        id = "qwen3.5-0.8b-q4km",
        displayName = "Qwen3.5 0.8B（轻量）",
        relativeDir = "models/llm",
        files = listOf(
            ModelFile(
                fileName = "Qwen3.5-0.8B-Q4_K_M.gguf",
                // Keep the on-device download flow on ModelScope like the other models.
                url = "https://www.modelscope.cn/models/unsloth/Qwen3.5-0.8B-GGUF/resolve/master/Qwen3.5-0.8B-Q4_K_M.gguf",
                expectedSize = 532_517_120L,
            ),
        ),
        approxSizeLabel = "约 0.6 GB",
        adbHint = "adb push Qwen3.5-0.8B-Q4_K_M.gguf /sdcard/Android/data/com.yimi.ledger/files/models/llm/",
    )

    val LLM_QWEN35_2B = ModelSpec(
        id = "qwen3.5-2b-q4km",
        displayName = "Qwen3.5 2B（均衡增强）",
        relativeDir = "models/llm",
        files = listOf(
            ModelFile(
                fileName = "Qwen3.5-2B-Q4_K_M.gguf",
                url = "https://www.modelscope.cn/models/unsloth/Qwen3.5-2B-GGUF/resolve/master/Qwen3.5-2B-Q4_K_M.gguf",
            ),
        ),
        approxSizeLabel = "约 1.5 GB",
        adbHint = "adb push Qwen3.5-2B-Q4_K_M.gguf /sdcard/Android/data/com.yimi.ledger/files/models/llm/",
    )

    val LLM_GEMMA4_2B = ModelSpec(
        id = "gemma4-2b-q4km",
        displayName = "Gemma 4 2B（均衡）",
        relativeDir = "models/llm",
        files = listOf(
            ModelFile(
                fileName = "gemma-4-2b-it-Q4_K_M.gguf",
                url = "https://www.modelscope.cn/models/unsloth/gemma-4-2b-it-GGUF/resolve/master/gemma-4-2b-it-Q4_K_M.gguf",
            ),
        ),
        approxSizeLabel = "约 1.5 GB",
        adbHint = "adb push gemma-4-2b-it-Q4_K_M.gguf /sdcard/Android/data/com.yimi.ledger/files/models/llm/",
    )

    val LLM_CHOICES = listOf(LLM_QWEN35_0_8B, LLM_MINICPM_1B, LLM_QWEN35_2B, LLM_GEMMA4_2B, LLM_MINICPM)
    val ALL = listOf(ASR) + LLM_CHOICES
}
