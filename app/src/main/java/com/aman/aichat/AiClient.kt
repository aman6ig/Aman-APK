package com.aman.aichat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiReply(val text: String, val latencyMs: Long)

object AiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    suspend fun sendChat(
        config: AppConfig,
        systemPrompt: String,
        history: List<ChatMessage>,
        userPrompt: String,
        overrideProvider: Provider? = null
    ): Result<AiReply> = withContext(Dispatchers.IO) {
        val activeProvider = overrideProvider ?: config.provider
        val start = System.currentTimeMillis()
        try {
            val text = when (activeProvider) {
                Provider.GEMINI -> callGemini(
                    apiKey = config.geminiApiKey.trim(),
                    model = config.geminiModel.trim().ifEmpty { "gemini-2.5-flash" },
                    systemPrompt = systemPrompt,
                    history = history,
                    userPrompt = userPrompt,
                    temperature = config.temperature,
                    maxTokens = config.maxTokens
                )
                Provider.OPENROUTER -> callOpenRouter(
                    apiKey = config.openRouterApiKey.trim(),
                    model = config.openRouterModel.trim().ifEmpty { "deepseek/deepseek-chat" },
                    systemPrompt = systemPrompt,
                    history = history,
                    userPrompt = userPrompt,
                    temperature = config.temperature,
                    maxTokens = config.maxTokens
                )
            }
            Result.success(AiReply(text, System.currentTimeMillis() - start))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun callGemini(
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        userPrompt: String,
        temperature: Float,
        maxTokens: Int
    ): String {
        if (apiKey.isBlank()) throw IllegalStateException("Gemini API key missing! Tap [API] to set it.")

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val contents = JSONArray()

        history.takeLast(12).forEach { msg ->
            val role = if (msg.isUser) "user" else "model"
            contents.put(JSONObject().apply {
                put("role", role)
                put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
            })
        }
        contents.put(JSONObject().apply {
            put("role", "user")
            put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
        })

        val bodyJson = JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put("system_instruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                })
            }
            put("contents", contents)
            put("generationConfig", JSONObject().apply {
                put("temperature", temperature.toDouble())
                put("maxOutputTokens", maxTokens)
            })
        }

        val req = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody(JSON_MEDIA))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw RuntimeException("Gemini HTTP ${resp.code}: $raw")
            }
            val json = JSONObject(raw)
            val candidates = json.optJSONArray("candidates")
                ?: throw RuntimeException("No candidates in Gemini response")
            val parts = candidates.getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
            return parts.getJSONObject(0).getString("text").trim()
        }
    }

    private fun callOpenRouter(
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        userPrompt: String,
        temperature: Float,
        maxTokens: Int
    ): String {
        if (apiKey.isBlank()) throw IllegalStateException("OpenRouter API key missing! Tap [API] to set it.")

        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
        }
        history.takeLast(12).forEach { msg ->
            messages.put(JSONObject().apply {
                put("role", if (msg.isUser) "user" else "assistant")
                put("content", msg.text)
            })
        }
        messages.put(JSONObject().apply {
            put("role", "user")
            put("content", userPrompt)
        })

        val bodyJson = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", temperature.toDouble())
            put("max_tokens", maxTokens)
        }

        val req = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("HTTP-Referer", "https://github.com/aman6ig")
            .header("X-Title", "AMAN AI Terminal")
            .post(bodyJson.toString().toRequestBody(JSON_MEDIA))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw RuntimeException("OpenRouter HTTP ${resp.code}: $raw")
            }
            val json = JSONObject(raw)
            val choices = json.optJSONArray("choices")
                ?: throw RuntimeException("No choices in OpenRouter response")
            return choices.getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
        }
    }
}
