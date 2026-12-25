package com.yimi.ledger.llama

/**
 * Shared on-device llama.cpp limits. n_ctx is a runtime context size, so
 * raising it does not invalidate already downloaded GGUF weights.
 *
 * MiniCPM5-2B uses 2 KV heads, so 2048 context is only about 86 MB of KV cache.
 */
object LlamaRuntime {
    const val N_CTX = 2048
    const val MAX_DECODE_TOKENS = 128
    const val MIN_DECODE_HEADROOM = 32
    const val PROMPT_SAFETY_TOKENS = 64
}
