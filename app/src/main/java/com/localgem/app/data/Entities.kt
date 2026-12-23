package com.localgem.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.localgem.app.models.RouteCategory

@Entity(tableName = "api_providers")
data class ApiProviderEntity(
    @PrimaryKey val id: String,
    val presetId: String,           // "gemini", "groq", "openrouter", "cerebras", "mistral", "github", "nvidia", "custom"
    val displayName: String,        // ör. "Google Gemini (Ücretsiz)", "Groq Hesap 1"
    val baseUrl: String,            // OpenAI-uyumlu base URL (ör. https://api.groq.com/openai/v1)
    val apiKey: String,
    val enabled: Boolean = true,
    val cachedModelsCsv: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun cachedModels(): List<String> =
        cachedModelsCsv.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

    fun isReadyToUse(): Boolean =
        enabled && (apiKey.isNotBlank() || !com.localgem.app.cloud.ApiProviderPresets.byId(presetId).requiresApiKey)

    fun maskedKey(isEnglish: Boolean = false): String {
        val k = apiKey.trim()
        return when {
            k.isEmpty() -> if (isEnglish) "No Key (Free)" else "Anahtarsız (Ücretsiz)"
            k.length <= 8 -> "••••••••"
            else -> "${k.take(4)}••••${k.takeLast(4)}"
        }
    }
}

@Entity(tableName = "ai_profiles")
data class AiProfileEntity(
    @PrimaryKey val id: String,
    val catalogId: String?,
    val baseModelName: String,
    val nickname: String,           // Kullanıcının verdiği lakap (ör. "Kodçu", "Yunus", "Gemini Kod")
    val emoji: String,              // Avatar emojisi
    val accentColorHex: Long,       // Profil vurgu rengi
    val localFilePath: String,      // Yerel .gguf dosya yolu (CLOUD_API için boş "")
    val fileSizeBytes: Long,
    val paramBillions: Float,
    val quantLabel: String,
    val systemPrompt: String,
    val categoriesCsv: String,      // Otomatik yönlendirme kategorileri (ör. "CODE,REASONING")
    val temperature: Float = 0.7f,
    val topP: Float = 0.9f,
    val repeatPenalty: Float = 1.1f,
    val contextSize: Int = 4096,
    val maxTokens: Int = 1024,
    val isReasoningModel: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val sourceType: String = SOURCE_LOCAL,  // "LOCAL" or "CLOUD_API"
    val apiProviderId: String? = null,
    val remoteModelId: String? = null,
    val isFavorite: Boolean = false
) {
    companion object {
        const val SOURCE_LOCAL = "LOCAL"
        const val SOURCE_CLOUD_API = "CLOUD_API"
    }

    fun isCloudApi(): Boolean = sourceType == SOURCE_CLOUD_API && !apiProviderId.isNullOrBlank() && !remoteModelId.isNullOrBlank()

    fun categories(): Set<RouteCategory> {
        return categoriesCsv
            .split(",")
            .mapNotNull { token -> RouteCategory.entries.find { it.name == token.trim() } }
            .toSet()
            .ifEmpty { setOf(RouteCategory.GENERAL) }
    }

    // Cloud API models consume zero local LLM RAM and zero CPU heat on Mi 13 Pro!
    fun isLightweight(): Boolean = isCloudApi() || paramBillions <= 4.5f || fileSizeBytes <= 3_000_000_000L
}

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val pinnedProfileId: String? = null, // null = Otomatik Yönlendirme (Auto-Router)
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String,               // "user" or "assistant"
    val content: String,
    val thinkingContent: String? = null,
    val profileId: String? = null,
    val modelNickname: String? = null,
    val modelEmoji: String? = null,
    val routingBadge: String? = null,
    val tokensPerSec: Float? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val webSourcesJson: String? = null
)
