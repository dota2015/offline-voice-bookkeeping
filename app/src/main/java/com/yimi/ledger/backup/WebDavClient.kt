package com.yimi.ledger.backup

import com.yimi.ledger.data.WebDavConfig
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class WebDavClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build(),
) {
    fun backup(config: WebDavConfig, fileName: String, bytes: ByteArray, mime: String) {
        ensureFolder(config)
        val url = join(config.url, fileName)
        val request = Request.Builder()
            .url(url)
            .header("Authorization", Credentials.basic(config.username, config.password))
            .put(bytes.toRequestBody(mime.toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("WebDAV 备份失败: HTTP ${response.code}")
            }
        }
    }

    fun restore(config: WebDavConfig, fileName: String): ByteArray {
        val url = join(config.url, fileName)
        val request = Request.Builder()
            .url(url)
            .header("Authorization", Credentials.basic(config.username, config.password))
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("WebDAV 恢复失败: HTTP ${response.code}")
            return response.body?.bytes() ?: error("空备份文件")
        }
    }

    private fun ensureFolder(config: WebDavConfig) {
        val request = Request.Builder()
            .url(config.url)
            .header("Authorization", Credentials.basic(config.username, config.password))
            .method("MKCOL", ByteArray(0).toRequestBody(null))
            .build()
        runCatching { client.newCall(request).execute().close() }
    }

    private fun join(base: String, fileName: String): String {
        val prefix = if (base.endsWith("/")) base else "$base/"
        return prefix + fileName
    }
}
