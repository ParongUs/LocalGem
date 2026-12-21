package com.localgem.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AiProfileDao {
    @Query("SELECT * FROM ai_profiles ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AiProfileEntity>>

    @Query("SELECT * FROM ai_profiles ORDER BY createdAt DESC")
    suspend fun getAll(): List<AiProfileEntity>

    @Query("SELECT * FROM ai_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AiProfileEntity?

    @Query("SELECT COUNT(*) FROM ai_profiles WHERE localFilePath = :path")
    suspend fun countByFilePath(path: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: AiProfileEntity)

    @Update
    suspend fun update(profile: AiProfileEntity)

    @Delete
    suspend fun delete(profile: AiProfileEntity)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_sessions ORDER BY updatedAt DESC")
    fun observeSessions(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE id = :id LIMIT 1")
    suspend fun getSession(id: String): ChatSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: ChatSessionEntity)

    @Query("DELETE FROM chat_sessions WHERE id = :id")
    suspend fun deleteSession(id: String)

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun observeMessages(sessionId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    suspend fun getMessages(sessionId: String): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: ChatMessageEntity)

    @Query("UPDATE chat_sessions SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSessionTitle(id: String, title: String, updatedAt: Long)

    @Query("UPDATE chat_sessions SET pinnedProfileId = :profileId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updatePinnedProfile(id: String, profileId: String?, updatedAt: Long)

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: String)
}

@Database(
    entities = [
        AiProfileEntity::class,
        ChatSessionEntity::class,
        ChatMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LocalGemDatabase : RoomDatabase() {
    abstract fun aiProfileDao(): AiProfileDao
    abstract fun chatDao(): ChatDao

    companion object {
        @Volatile
        private var instance: LocalGemDatabase? = null

        fun getInstance(context: Context): LocalGemDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalGemDatabase::class.java,
                    "localgem_v1.db"
                ).build().also { instance = it }
            }
        }
    }
}
