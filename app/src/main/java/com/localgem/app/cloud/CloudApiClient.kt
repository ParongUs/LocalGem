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
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.TimeUnit

/**
 * Multi-provider OpenAI-compatible SSE streaming client.
 * Supports concurrent parallel streams (for AI Swarm collaboration) across
 * Google Gemini, Groq, OpenRouter, Hugging Face Router, SambaNova, Cerebras,
 * Mistral, Pollinations, Arli AI, Venice AI, NVIDIA NIM, and custom/LAN servers.
 */
class CloudApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    // Track all in-flight calls so multiple Swarm workers can stream simultaneously
    private val activeCalls = CopyOnWriteArraySet<Call>()

    fun abortCurrentRequest() {
        val snapshot = activeCalls.toList()
        activeCalls.clear()
        snapshot.forEach { runCatching { it.cancel() } }
    }

    /**
     * Fetches live available models from GET {baseUrl}/models.
     */
    suspend fun fetchModels(baseUrl: String, apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            val cleanBase = baseUrl.trim().trimEnd('/')
            if (isRetiredGitHubModelsUrl(cleanBase)) {
                return@withContext Result.failure(IllegalStateException(RETIRED_GITHUB_MODELS_MSG))
            }
            if (cleanBase.contains("ACCOUNT_ID")) {
                return@withContext Result.failure(IllegalStateException("Cloudflare Base URL içindeki ACCOUNT_ID kısmını kendi Cloudflare Hesap ID'niz ile değiştirin."))
            }
            val url = "$cleanBase/models"
            val reqBuilder = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "LocalGem-Android/1.9")
                .get()
            val effectiveKey = resolveAuthToken(cleanBase, apiKey)
            if (effectiveKey != null) {
                reqBuilder.header("Authorization", "Bearer $effectiveKey")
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
     * Thread-safe and safe to invoke concurrently from multiple Swarm workers.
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
        if (isRetiredGitHubModelsUrl(cleanBase)) {
            trySend(StreamEvent.Error(RETIRED_GITHUB_MODELS_MSG))
            close()
            return@callbackFlow
        }
        if (cleanBase.contains("ACCOUNT_ID")) {
            trySend(StreamEvent.Error("Cloudflare Base URL içindeki ACCOUNT_ID kısmını kendi Cloudflare Hesap ID'niz ile değiştirin."))
            close()
            return@callbackFlow
        }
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
            .header("User-Agent", "LocalGem-Android/1.9")

        val effectiveKey = resolveAuthToken(cleanBase, provider.apiKey)
        if (effectiveKey != null) {
            reqBuilder.header("Authorization", "Bearer $effectiveKey")
        }

        if (provider.presetId == "openrouter" || provider.presetId == "kilo") {
            reqBuilder.header("HTTP-Referer", "https://github.com/ParongUs/LocalGem")
            reqBuilder.header("X-Title", "LocalGem Android")
        }

        val request = reqBuilder
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val call = client.newCall(request)
        activeCalls.add(call)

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
                activeCalls.remove(call)
            }

            val elapsedSec = ((System.nanoTime() - genStart).coerceAtLeast(1L)) / 1_000_000_000.0f
            val tps = if (tokenEstimate > 0) tokenEstimate / elapsedSec else 0f
            trySend(StreamEvent.Completed(tokenEstimate, tps, aborted))
            close()
        }

        awaitClose {
            activeCalls.remove(call)
            runCatching { call.cancel() }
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
         * Resolves effective Bearer token. LLM7.io accepts literal "unused" for anonymous keyless calls.
         */
        fun resolveAuthToken(baseUrl: String, rawKey: String): String? {
            val trimmed = rawKey.trim()
            if (trimmed.isNotEmpty()) return trimmed
            val lower = baseUrl.lowercase()
            return if ("llm7.io" in lower) "unused" else null
        }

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

        const val RETIRED_GITHUB_MODELS_MSG =
            "GitHub Models API (models.inference.ai.azure.com & models.github.ai) 30 Temmuz 2026'da GitHub tarafından kalıcı olarak kapatıldı. " +
                "Bunun yerine ücretsiz Hugging Face Router, SambaNova Cloud, OpenRouter (:free), Google Gemini, Groq veya Pollinations AI kullanabilirsiniz."

        fun isRetiredGitHubModelsUrl(baseUrl: String): Boolean {
            val lower = baseUrl.trim().lowercase()
            return lower.contains("models.inference.ai.azure.com") ||
                lower.contains("models.github.ai")
        }

        fun formatHttpError(code: Int, body: String): String {
            val apiMsg = try {
                val root = JSONObject(body)
                root.optJSONObject("error")?.optString("message").orEmpty()
                    .ifBlank { root.optString("message").orEmpty() }
            } catch (_: Throwable) {
                ""
            }
            return when (code) {
                401 -> "API anahtarı geçersiz veya yetkisiz (401). Lütfen anahtarı kontrol edin."
                403 -> "Erişim reddedildi (403). ${apiMsg.ifBlank { "Anahtar yetkilerini kontrol edin." }}"
                404 -> "Model veya uç nokta bulunamadı (404). ${apiMsg.ifBlank { "Seçili model ID'sini veya API adresini kontrol edin." }}"
                410 -> "Bu API servisi artık kullanımdan kaldırılmış (410 Gone). ${apiMsg.ifBlank { "Lütfen başka bir ücretsiz sağlayıcı seçin." }}"
                429 -> "Ücretsiz kota / hız limiti doldu (429). Başka bir API anahtarına veya yerel modele geçebilirsiniz."
                else -> "API hatası (HTTP $code): ${apiMsg.ifBlank { body.take(160) }}"
            }
        }
    }
}
