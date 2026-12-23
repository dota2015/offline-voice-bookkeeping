package com.yimi.ledger.models

data class ModelSpec(
    val id: String,
    val displayName: String,
    val relativeDir: String,
    val files: List<ModelFile>,
    val approxSizeLabel: String,
    val adbHint: String,
)

data class ModelFile(
    val fileName: String,
    val url: String,
    val archiveEntry: String? = null,
)

object ModelCatalog {
    val ASR = ModelSpec(
        id = "sensevoice-small-int8",
        displayName = "SenseVoice-Small INT8",
        relativeDir = "models/asr",
        files = listOf(
            ModelFile(
                fileName = "model.int8.onnx",
                url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17.tar.bz2",
                archiveEntry = "model.int8.onnx",
            ),
            ModelFile(
                fileName = "tokens.txt",
                url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17.tar.bz2",
                archiveEntry = "tokens.txt",
            ),
        ),
        approxSizeLabel = "约 228 MB",
        adbHint = "adb push model.int8.onnx /sdcard/Android/data/com.yimi.ledger/files/models/asr/\nadb push tokens.txt /sdcard/Android/data/com.yimi.ledger/files/models/asr/",
    )

    val LLM_15B = ModelSpec(
        id = "qwen2.5-1.5b-q4km",
        displayName = "Qwen2.5 1.5B Instruct Q4_K_M",
        relativeDir = "models/llm",
        files = listOf(
            ModelFile(
                fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
                url = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            ),
        ),
        approxSizeLabel = "约 1.1 GB",
        adbHint = "adb push qwen2.5-1.5b-instruct-q4_k_m.gguf /sdcard/Android/data/com.yimi.ledger/files/models/llm/",
    )

    val LLM_3B = ModelSpec(
        id = "qwen2.5-3b-q4km",
        displayName = "Qwen2.5 3B Instruct Q4_K_M（可选）",
        relativeDir = "models/llm",
        files = listOf(
            ModelFile(
                fileName = "qwen2.5-3b-instruct-q4_k_m.gguf",
                url = "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf",
            ),
        ),
        approxSizeLabel = "约 2.0 GB",
        adbHint = "adb push qwen2.5-3b-instruct-q4_k_m.gguf /sdcard/Android/data/com.yimi.ledger/files/models/llm/",
    )

    val ALL = listOf(ASR, LLM_15B, LLM_3B)
}
