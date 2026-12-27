package com.yimi.ledger.nlp

import org.junit.Assert.assertTrue
import org.junit.Test

class ParseFailureTest {
    @Test
    fun nativeMissingMentionsEngine() {
        val text = ParseFailure.message("native-missing", "无法加载 libyimi_llama.so")
        assertTrue(text.contains("推理引擎"))
        assertTrue(text.contains("libyimi_llama.so"))
    }

    @Test
    fun ggufInvalidAsksRedownload() {
        val text = ParseFailure.message("gguf-invalid")
        assertTrue(text.contains("重新下载"))
    }

    @Test
    fun cloudErrorsShowCloudMessage() {
        val text = ParseFailure.message("cloud-error", "HTTP 401")
        assertTrue(text.contains("云端模型请求失败"))
        assertTrue(text.contains("HTTP 401"))
    }
}
