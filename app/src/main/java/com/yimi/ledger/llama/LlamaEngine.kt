package com.yimi.ledger.llama

interface LlamaEngine {
    val isNativeAvailable: Boolean
    fun isLoaded(): Boolean
    suspend fun load(modelPath: String)
    suspend fun generate(prompt: String, grammar: String, maxTokens: Int = 256): String
    fun release()
}
