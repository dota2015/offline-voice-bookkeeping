package com.yimi.ledger.llama

/**
 * Shared on-device llama.cpp limits. n_ctx is a runtime context size, so
 * raising it does not invalidate already downloaded GGUF weights.
 *
 * MiniCPM5-2B uses 2 KV heads, so 4096 context is about 172 MB of KV cache.
 * The full secondary-category catalog is about 960 tokens; 4096 leaves room
 * for custom categories, usage objects, long speech, and JSON decode.
 */
object LlamaRuntime {
    const val N_CTX = 4096
    const val MAX_DECODE_TOKENS = 128
    const val MIN_DECODE_HEADROOM = 32
    const val PROMPT_SAFETY_TOKENS = 64
}
