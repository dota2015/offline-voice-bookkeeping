package com.yimi.ledger.models

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile

class GgufValidatorTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun acceptsGgufMagicAndExpectedSize() {
        val file = tmp.newFile("MiniCPM5-2B-Q4_K_M.gguf")
        RandomAccessFile(file, "rw").use { raf ->
            raf.setLength(1_200_000L)
            raf.seek(0)
            raf.write(byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte()))
        }
        val check = GgufValidator.validate(file, expectedSize = 1_200_000L)
        assertTrue(check.reason, check.ok)
    }

    @Test
    fun rejectsHtmlOrTruncatedPayload() {
        val html = tmp.newFile("bad.gguf")
        html.writeText("<html>not a model</html>")
        assertFalse(GgufValidator.validate(html, minSize = 4L).ok)

        val truncated = File(tmp.root, "short.gguf")
        RandomAccessFile(truncated, "rw").use { raf ->
            raf.setLength(2048L)
            raf.write(byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte()))
        }
        assertFalse(GgufValidator.validate(truncated, expectedSize = 1_561_318_368L).ok)
    }
}
