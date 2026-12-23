package com.yimi.ledger.models

import java.io.File
import java.io.RandomAccessFile

data class GgufCheck(
    val ok: Boolean,
    val reason: String = "",
)

object GgufValidator {
    private val MAGIC = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte())

    fun hasMagic(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val header = ByteArray(4)
                raf.readFully(header)
                header.contentEquals(MAGIC)
            }
        }.getOrDefault(false)
    }

    fun validate(
        file: File,
        expectedSize: Long = 0L,
        minSize: Long = 1_000_000L,
    ): GgufCheck {
        if (!file.exists()) return GgufCheck(false, "模型文件不存在")
        val size = file.length()
        if (size < minSize) return GgufCheck(false, "模型文件过小（${size} 字节），请重新下载")
        if (expectedSize > 0L && size != expectedSize) {
            return GgufCheck(false, "模型大小不匹配（${size} != ${expectedSize}），请重新下载")
        }
        if (!hasMagic(file)) return GgufCheck(false, "模型不是合法 GGUF 文件，请重新下载")
        return GgufCheck(true)
    }

    fun writeMagic(file: File) {
        file.parentFile?.mkdirs()
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(MAGIC)
        }
    }
}
