package com.yimi.ledger.models

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class DownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long,
    val sourceUrl: String,
    val verifying: Boolean = false,
) {
    val fraction: Float
        get() = if (totalBytes <= 0L) 0f else (downloadedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)

    val percent: Int get() = (fraction * 100).toInt()
}

class DownloadPausedException : Exception("已暂停")
class DownloadCancelledException : Exception("已取消")

class DownloadControl {
    private val paused = AtomicBoolean(false)
    private val cancelled = AtomicBoolean(false)

    fun pause() {
        paused.set(true)
    }

    fun cancel() {
        cancelled.set(true)
    }

    fun reset() {
        paused.set(false)
        cancelled.set(false)
    }

    fun isPaused(): Boolean = paused.get()
    fun isCancelled(): Boolean = cancelled.get()

    fun throwIfStopped() {
        if (cancelled.get()) throw DownloadCancelledException()
        if (paused.get()) throw DownloadPausedException()
    }
}

class ModelDownloader(
    private val client: OkHttpClient = defaultClient(),
    private val userAgent: String = "YimiLedger/1.0",
    private val bufferSize: Int = 64 * 1024,
) {
    fun download(
        urls: List<String>,
        dest: File,
        expectedSize: Long = 0L,
        expectedSha256: String? = null,
        control: DownloadControl = DownloadControl(),
        onProgress: (DownloadProgress) -> Unit = {},
    ): File {
        require(urls.isNotEmpty()) { "缺少下载地址" }
        dest.parentFile?.mkdirs()
        if (isComplete(dest, expectedSize, expectedSha256)) {
            val size = dest.length()
            onProgress(DownloadProgress(size, size.coerceAtLeast(expectedSize), 0L, urls.first()))
            return dest
        }

        val part = partFile(dest)
        var lastError: Throwable? = null
        urls.forEachIndexed { index, url ->
            control.throwIfStopped()
            try {
                downloadFrom(url, dest, part, expectedSize, expectedSha256, control, onProgress)
                return dest
            } catch (paused: DownloadPausedException) {
                throw paused
            } catch (cancelled: DownloadCancelledException) {
                throw cancelled
            } catch (t: Throwable) {
                lastError = t
                if (index == urls.lastIndex) {
                    throw t
                }
            }
        }
        throw lastError ?: IllegalStateException("下载失败")
    }

    fun isComplete(file: File, expectedSize: Long, expectedSha256: String?): Boolean {
        if (!file.exists() || file.length() <= 0L) return false
        if (expectedSize > 0L && file.length() != expectedSize) return false
        if (!expectedSha256.isNullOrBlank() && sha256(file) != expectedSha256.lowercase()) return false
        return true
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(bufferSize)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun downloadFrom(
        url: String,
        dest: File,
        part: File,
        expectedSize: Long,
        expectedSha256: String?,
        control: DownloadControl,
        onProgress: (DownloadProgress) -> Unit,
    ) {
        var offset = if (part.exists()) part.length() else 0L
        if (expectedSize > 0L && offset > expectedSize) {
            part.delete()
            offset = 0L
        }

        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "*/*")
        if (offset > 0L) {
            requestBuilder.header("Range", "bytes=$offset-")
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val code = response.code
            if (code == 416) {
                if (expectedSize > 0L && part.exists() && part.length() == expectedSize) {
                    finalizePart(part, dest, expectedSize, expectedSha256, url, onProgress)
                    return
                }
                part.delete()
                error("HTTP 416，断点无效，将重新下载")
            }
            if (code != 200 && code != 206) {
                error("HTTP $code 下载失败")
            }

            val body = response.body ?: error("空响应")
            val append = code == 206 && offset > 0L
            if (!append && offset > 0L) {
                part.delete()
                offset = 0L
            }

            val total = resolveTotal(response.header("Content-Range"), body.contentLength(), offset, expectedSize, append)
            var downloaded = offset
            var windowStart = System.nanoTime()
            var windowBytes = 0L
            var speed = 0L

            body.byteStream().use { input ->
                val output = if (append) {
                    FileOutputStream(part, true)
                } else {
                    FileOutputStream(part, false)
                }
                output.use { out ->
                    val buf = ByteArray(bufferSize)
                    while (true) {
                        control.throwIfStopped()
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        downloaded += n
                        windowBytes += n
                        val elapsed = System.nanoTime() - windowStart
                        if (elapsed >= 200_000_000L) {
                            speed = (windowBytes * 1_000_000_000L) / elapsed
                            windowBytes = 0L
                            windowStart = System.nanoTime()
                        }
                        onProgress(DownloadProgress(downloaded, total, speed, url))
                    }
                    out.flush()
                }
            }
        }

        finalizePart(part, dest, expectedSize, expectedSha256, url, onProgress)
    }

    private fun finalizePart(
        part: File,
        dest: File,
        expectedSize: Long,
        expectedSha256: String?,
        url: String,
        onProgress: (DownloadProgress) -> Unit,
    ) {
        if (!part.exists() || part.length() <= 0L) error("下载文件为空")
        if (expectedSize > 0L && part.length() != expectedSize) {
            error("文件大小不匹配: ${part.length()} != $expectedSize")
        }
        if (!expectedSha256.isNullOrBlank()) {
            onProgress(DownloadProgress(part.length(), part.length(), 0L, url, verifying = true))
            val actual = sha256(part)
            if (actual != expectedSha256.lowercase()) {
                part.delete()
                error("SHA-256 校验失败")
            }
        }
        if (dest.name.endsWith(".gguf", ignoreCase = true) || part.name.contains(".gguf", ignoreCase = true)) {
            val gguf = GgufValidator.validate(part, expectedSize = expectedSize)
            if (!gguf.ok) {
                part.delete()
                error(gguf.reason)
            }
        }
        atomicReplace(part, dest)
        onProgress(DownloadProgress(dest.length(), dest.length(), 0L, url))
    }

    companion object {
        fun partFile(dest: File): File = File(dest.parentFile, dest.name + ".part")

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.MINUTES)
            .writeTimeout(5, TimeUnit.MINUTES)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()

        fun resolveTotal(
            contentRange: String?,
            contentLength: Long,
            offset: Long,
            expectedSize: Long,
            append: Boolean,
        ): Long {
            parseContentRangeTotal(contentRange)?.let { return it }
            if (expectedSize > 0L) return expectedSize
            if (contentLength > 0L) return if (append) offset + contentLength else contentLength
            return 0L
        }

        fun parseContentRangeTotal(contentRange: String?): Long? {
            if (contentRange.isNullOrBlank()) return null
            val slash = contentRange.substringAfterLast('/', missingDelimiterValue = "")
            return slash.toLongOrNull()?.takeIf { it > 0L }
        }

        fun atomicReplace(source: File, dest: File) {
            dest.parentFile?.mkdirs()
            if (dest.exists() && !dest.delete()) {
                error("无法替换 ${dest.name}")
            }
            if (!source.renameTo(dest)) {
                source.copyTo(dest, overwrite = true)
                source.delete()
            }
            if (!dest.exists() || dest.length() <= 0L) {
                error("原子重命名失败: ${dest.name}")
            }
        }
    }
}
