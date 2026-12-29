package com.yimi.ledger.nlp

import com.yimi.ledger.data.CloudLlmConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class CloudLlmClient(
    private val client: OkHttpClient = defaultClient(),
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun complete(
        systemPrompt: String,
        userText: String,
        config: CloudLlmConfig,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(config.baseUrl.isNotBlank()) { "请填写云端模型 Base URL" }
            require(config.apiKey.isNotBlank()) { "请填写云端模型 API Key" }
            require(config.model.isNotBlank()) { "请填写云端模型名称" }
            val endpoint = config.baseUrl.trimEnd('/').let {
                if (it.endsWith("/chat/completions")) it else "$it/chat/completions"
            }
            val body = buildJsonObject {
                put("model", JsonPrimitive(config.model))
                put("temperature", JsonPrimitive(0.1))
                put("max_tokens", JsonPrimitive(512))
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", JsonPrimitive("system"))
                        put("content", JsonPrimitive(systemPrompt))
                    })
                    add(buildJsonObject {
                        put("role", JsonPrimitive("user"))
                        put("content", JsonPrimitive(userText))
                    })
                })
            }
            executeChat(endpoint, config.apiKey, body)
        }
    }

    suspend fun completeWithImage(
        systemPrompt: String,
        userText: String,
        imageBase64: String,
        mimeType: String = "image/jpeg",
        config: CloudLlmConfig,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(config.baseUrl.isNotBlank()) { "请填写云端模型 Base URL" }
            require(config.apiKey.isNotBlank()) { "请填写云端模型 API Key" }
            require(config.model.isNotBlank()) { "请填写云端模型名称" }
            require(imageBase64.isNotBlank()) { "图片数据为空" }
            val endpoint = config.baseUrl.trimEnd('/').let {
                if (it.endsWith("/chat/completions")) it else "$it/chat/completions"
            }
            val body = buildJsonObject {
                put("model", JsonPrimitive(config.model))
                put("temperature", JsonPrimitive(0.1))
                put("max_tokens", JsonPrimitive(512))
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", JsonPrimitive("system"))
                        put("content", JsonPrimitive(systemPrompt))
                    })
                    add(buildJsonObject {
                        put("role", JsonPrimitive("user"))
                        put("content", buildJsonArray {
                            add(buildJsonObject {
                                put("type", JsonPrimitive("text"))
                                put("text", JsonPrimitive(userText))
                            })
                            add(buildJsonObject {
                                put("type", JsonPrimitive("image_url"))
                                put("image_url", buildJsonObject {
                                    put("url", JsonPrimitive("data:$mimeType;base64,$imageBase64"))
                                })
                            })
                        })
                    })
                })
            }
            executeChat(endpoint, config.apiKey, body)
        }
    }

    private fun executeChat(endpoint: String, apiKey: String, body: JsonObject): String {
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(json.encodeToString(JsonObject.serializer(), body).toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val snippet = text.trim().take(120)
                error(if (snippet.isBlank()) "HTTP ${response.code}" else "HTTP ${response.code}：$snippet")
            }
            val root = json.parseToJsonElement(text).jsonObject
            return root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
                ?: error("云端模型没有返回可解析内容")
        }
    }

    suspend fun complete(prompt: String, config: CloudLlmConfig): Result<String> =
        complete(
            systemPrompt = "只输出符合要求的 JSON 数组，不要解释，不要补充用户没有说出的账单。",
            userText = prompt,
            config = config,
        )

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
