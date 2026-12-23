package com.yimi.ledger.asr

enum class AsrStatus {
    READY,
    MODEL_MISSING,
    NATIVE_MISSING,
    ERROR,
}

data class AsrAvailability(
    val status: AsrStatus,
    val message: String,
    val modelDir: String,
)

interface AsrEngine {
    fun availability(): AsrAvailability
    suspend fun transcribe(samples: FloatArray, sampleRate: Int = 16_000): String
    fun release()
}
