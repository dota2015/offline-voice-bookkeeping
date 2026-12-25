package com.yimi.ledger.nlp

import com.yimi.ledger.llama.LlamaRuntime

/**
 * Conservative MiniCPM5 token estimate used on device without shipping the
 * tokenizer. CJK characters are counted as one token each; ASCII is packed.
 * The estimate is intentionally higher than the real tokenizer so prompt
 * budget tests fail before a phone hits n_ctx.
 */
object PromptBudget {
    fun estimateTokens(text: String): Int {
        var tokens = 0
        var asciiRun = 0
        fun flushAscii() {
            if (asciiRun > 0) {
                tokens += (asciiRun + 1) / 2
                asciiRun = 0
            }
        }
        for (ch in text) {
            if (ch.code <= 0x7F) {
                asciiRun += 1
            } else {
                flushAscii()
                tokens += 1
            }
        }
        flushAscii()
        return tokens + 16
    }

    fun reservedDecodeTokens(maxTokens: Int = LlamaRuntime.MAX_DECODE_TOKENS): Int =
        maxTokens + LlamaRuntime.PROMPT_SAFETY_TOKENS

    fun fitsContext(
        prompt: String,
        nCtx: Int = LlamaRuntime.N_CTX,
        maxTokens: Int = LlamaRuntime.MAX_DECODE_TOKENS,
    ): Boolean = estimateTokens(prompt) + reservedDecodeTokens(maxTokens) <= nCtx

    fun headroom(
        prompt: String,
        nCtx: Int = LlamaRuntime.N_CTX,
        maxTokens: Int = LlamaRuntime.MAX_DECODE_TOKENS,
    ): Int = nCtx - estimateTokens(prompt) - maxTokens
}
