package com.localgem.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.localgem.app.models.RouteCategory

@Entity(tableName = "ai_profiles")
data class AiProfileEntity(
    @PrimaryKey val id: String,
    val catalogId: String?,
    val baseModelName: String,
    val nickname: String,           // Kullanıcının verdiği lakap (ör. "Kodçu", "Yunus", "Felsefeci")
    val emoji: String,              // Avatar emojisi
    val accentColorHex: Long,       // Profil vurgu rengi
    val localFilePath: String,      // İndirilen .gguf dosya yolu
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
    val createdAt: Long = System.currentTimeMillis()
) {
    fun categories(): Set<RouteCategory> {
        return categoriesCsv
            .split(",")
            .mapNotNull { token -> RouteCategory.entries.find { it.name == token.trim() } }
            .toSet()
            .ifEmpty { setOf(RouteCategory.GENERAL) }
    }

    fun isLightweight(): Boolean = paramBillions <= 4.5f || fileSizeBytes <= 3_000_000_000L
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
    val timestamp: Long = System.currentTimeMillis()
)
