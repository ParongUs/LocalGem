package com.localgem.app.cloud

import com.localgem.app.data.ApiProviderEntity
import com.localgem.app.data.ChatMessageEntity
import com.localgem.app.engine.StreamEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Multi-provider OpenAI-compatible SSE streaming client.
 * Works with Google Gemini OpenAI endpoint, Groq, OpenRouter, Cerebras,
 * Mistral, GitHub Models, NVIDIA NIM, and custom/LAN endpoints (Ollama, LM Studio).
 */
class CloudApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val activeCall = AtomicReference<Call?>(null)

    fun abortCurrentRequest() {
        activeCall.getAndSet(null)?.cancel()
    }

    /**
     * Fetches live available models from GET {baseUrl}/models.
     */
    suspend fun fetchModels(baseUrl: String, apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            val cleanBase = baseUrl.trim().trimEnd('/')
            val url = "$cleanBase/models"
            val reqBuilder = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "LocalGem-Android/1.4")
                .get()
            if (apiKey.trim().isNotEmpty()) {
                reqBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
            }
            val req = reqBuilder.build()

            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(formatHttpError(resp.code, bodyStr)))
                }
                val parsed = parseModelsResponse(bodyStr)
                if (parsed.isEmpty()) {
                    Result.failure(IllegalStateException("API boş model listesi döndürdü — manuel model adı girebilirsiniz."))
                } else {
                    Result.success(parsed)
                }
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Model listesi alınamadı: ${t.message ?: "Bağlantı hatası"}"))
        }
    }

    /**
     * Streams a multi-turn chat completion token-by-token via SSE.
     * Supports standard delta.content AND reasoning models (delta.reasoning_content / delta.reasoning).
     */
    fun streamChat(
        provider: ApiProviderEntity,
        modelId: String,
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userPrompt: String,
        temperature: Float,
        topP: Float,
        maxTokens: Int
    ): Flow<StreamEvent> = callbackFlow {
        val cleanBase = provider.baseUrl.trim().trimEnd('/')
        val url = "$cleanBase/chat/completions"

        val messagesJson = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messagesJson.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        // Send recent turns (last 16 messages) for strong coding context without overflowing limits
        history.takeLast(16).forEach { msg ->
            if (msg.role == "user" || msg.role == "assistant") {
                messagesJson.put(JSONObject().put("role", msg.role).put("content", msg.content))
            }
        }
        // Avoid duplicating userPrompt if already appended in history
        val lastHistory = history.lastOrNull()
        if (lastHistory == null || lastHistory.role != "user" || lastHistory.content != userPrompt) {
            messagesJson.put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val payload = JSONObject().apply {
            put("model", modelId.trim())
            put("messages", messagesJson)
            put("stream", true)
            put("temperature", temperature.toDouble().coerceIn(0.0, 2.0))
            put("top_p", topP.toDouble().coerceIn(0.05, 1.0))
            if (maxTokens > 0) {
                put("max_tokens", maxTokens.coerceIn(128, 16384))
            }
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .header("User-Agent", "LocalGem-Android/1.4")

        if (provider.apiKey.trim().isNotEmpty()) {
            reqBuilder.header("Authorization", "Bearer ${provider.apiKey.trim()}")
        }

        if (provider.presetId == "openrouter") {
            reqBuilder.header("HTTP-Referer", "https://github.com/ParongUs/LocalGem")
            reqBuilder.header("X-Title", "LocalGem Android")
        }

        val request = reqBuilder
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val call = client.newCall(request)
        activeCall.set(call)

        val job = launch(Dispatchers.IO) {
            var tokenEstimate = 0
            var aborted = false
            var insideReasoning = false
            val genStart = System.nanoTime()
            try {
                call.execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = resp.body?.string().orEmpty()
                        trySend(StreamEvent.Error(formatHttpError(resp.code, errBody)))
                        close()
                        return@launch
                    }

                    val body = resp.body ?: run {
                        trySend(StreamEvent.Error("API boş yanıt döndürdü."))
                        close()
                        return@launch
                    }

                    val reader = BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8))
                    var line: String? = null
                    while (isActive && reader.readLine().also { line = it } != null) {
                        val rawLine = line?.trim().orEmpty()
                        if (rawLine.isEmpty() || rawLine.startsWith(":")) continue
                        if (!rawLine.startsWith("data:")) continue

                        val data = rawLine.removePrefix("data:").trim()
                        if (data == "[DONE]") break

                        val parsedChunk = parseSseDelta(data)
                        if (parsedChunk.errorMessage != null) {
                            trySend(StreamEvent.Error(parsedChunk.errorMessage))
                            close()
                            return@launch
                        }

                        if (!parsedChunk.reasoning.isNullOrEmpty()) {
                            if (!insideReasoning) {
                                insideReasoning = true
                                trySend(StreamEvent.Token("<think>"))
                            }
                            tokenEstimate++
                            trySend(StreamEvent.Token(parsedChunk.reasoning))
                        }

                        if (!parsedChunk.content.isNullOrEmpty()) {
                            if (insideReasoning) {
                                insideReasoning = false
                                trySend(StreamEvent.Token("</think>\n"))
                            }
                            tokenEstimate++
                            trySend(StreamEvent.Token(parsedChunk.content))
                        }
                    }

                    if (insideReasoning) {
                        trySend(StreamEvent.Token("</think>\n"))
                    }
                }
            } catch (t: Throwable) {
                if (call.isCanceled()) {
                    aborted = true
                } else {
                    trySend(StreamEvent.Error("API bağlantı hatası: ${t.message ?: "Bilinmeyen hata"}"))
                    close()
                    return@launch
                }
            } finally {
                activeCall.compareAndSet(call, null)
            }

            val elapsedSec = ((System.nanoTime() - genStart).coerceAtLeast(1L)) / 1_000_000_000.0f
            val tps = if (tokenEstimate > 0) tokenEstimate / elapsedSec else 0f
            trySend(StreamEvent.Completed(tokenEstimate, tps, aborted))
            close()
        }

        awaitClose {
            if (activeCall.compareAndSet(call, null)) {
                call.cancel()
            }
            job.cancel()
        }
    }

    companion object {
        data class SseDelta(
            val content: String? = null,
            val reasoning: String? = null,
            val errorMessage: String? = null
        )

        /**
         * Pure parser for OpenAI / Gemini / Groq / OpenRouter / Pollinations / Venice / ArliAI /models responses.
         * Supports `{ "data": [...] }`, `{ "models": [...] }`, and bare JSON array `[...]`.
         */
        fun parseModelsResponse(jsonBody: String): List<String> {
            return try {
                val trimmed = jsonBody.trim()
                val arr = when {
                    trimmed.startsWith("[") -> JSONArray(trimmed)
                    trimmed.startsWith("{") -> {
                        val root = JSONObject(trimmed)
                        root.optJSONArray("data") ?: root.optJSONArray("models") ?: return emptyList()
                    }
                    else -> return emptyList()
                }
                val ids = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i)
                    val rawId = if (obj != null) {
                        obj.optString("id").ifBlank { obj.optString("name") }
                    } else {
                        arr.optString(i)
                    }
                    if (rawId.isNotBlank()) {
                        // Google's OpenAI-compat /models sometimes prefixes IDs with "models/"
                        ids.add(rawId.removePrefix("models/"))
                    }
                }
                ids.distinct().sortedWith(
                    compareByDescending<String> { it.endsWith(":free") }
                        .thenByDescending { it.contains("uncensored", ignoreCase = true) || it.contains("dolphin", ignoreCase = true) || it.contains("derestricted", ignoreCase = true) }
                        .thenByDescending { it.contains("coder", ignoreCase = true) || it.contains("pro", ignoreCase = true) }
                        .thenBy { it.lowercase() }
                )
            } catch (_: Throwable) {
                emptyList()
            }
        }

        /**
         * Pure parser for a single OpenAI SSE JSON chunk.
         */
        fun parseSseDelta(jsonStr: String): SseDelta {
            return try {
                val root = JSONObject(jsonStr)
                val err = root.optJSONObject("error")
                if (err != null) {
                    val msg = err.optString("message").ifBlank { err.toString() }
                    return SseDelta(errorMessage = "API Hatası: $msg")
                }
                val choices = root.optJSONArray("choices") ?: return SseDelta()
                if (choices.length() == 0) return SseDelta()
                val first = choices.optJSONObject(0) ?: return SseDelta()
                val delta = first.optJSONObject("delta") ?: first.optJSONObject("message") ?: return SseDelta()

                val content = if (!delta.isNull("content")) delta.optString("content", "") else null
                val reasoning = when {
                    !delta.isNull("reasoning_content") -> delta.optString("reasoning_content", "")
                    !delta.isNull("reasoning") -> delta.optString("reasoning", "")
                    else -> null
                }
                SseDelta(
                    content = content?.takeIf { it.isNotEmpty() },
                    reasoning = reasoning?.takeIf { it.isNotEmpty() }
                )
            } catch (_: Throwable) {
                SseDelta()
            }
        }

        fun formatHttpError(code: Int, body: String): String {
            val apiMsg = try {
                JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
            } catch (_: Throwable) {
                ""
            }
            return when (code) {
                401 -> "API anahtarı geçersiz veya yetkisiz (401). Lütfen anahtarı kontrol edin."
                403 -> "Erişim reddedildi (403). ${apiMsg.ifBlank { "Anahtar yetkilerini kontrol edin." }}"
                404 -> "Model veya uç nokta bulunamadı (404). ${apiMsg.ifBlank { "Seçili model ID'sini değiştirin." }}"
                429 -> "Ücretsiz kota / hız limiti doldu (429). Başka bir API anahtarına veya yerel modele geçebilirsiniz."
                else -> "API hatası (HTTP $code): ${apiMsg.ifBlank { body.take(160) }}"
            }
        }
    }
}
