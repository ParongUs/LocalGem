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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface ApiProviderDao {
    @Query("SELECT * FROM api_providers ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ApiProviderEntity>>

    @Query("SELECT * FROM api_providers ORDER BY createdAt DESC")
    suspend fun getAll(): List<ApiProviderEntity>

    @Query("SELECT * FROM api_providers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ApiProviderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(provider: ApiProviderEntity)

    @Update
    suspend fun update(provider: ApiProviderEntity)

    @Delete
    suspend fun delete(provider: ApiProviderEntity)
}

@Dao
interface AiProfileDao {
    @Query("SELECT * FROM ai_profiles ORDER BY isFavorite DESC, createdAt DESC")
    fun observeAll(): Flow<List<AiProfileEntity>>

    @Query("SELECT * FROM ai_profiles ORDER BY isFavorite DESC, createdAt DESC")
    suspend fun getAll(): List<AiProfileEntity>

    @Query("SELECT * FROM ai_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AiProfileEntity?

    @Query("UPDATE ai_profiles SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("SELECT COUNT(*) FROM ai_profiles WHERE localFilePath = :path AND sourceType = 'LOCAL'")
    suspend fun countByFilePath(path: String): Int

    @Query("DELETE FROM ai_profiles WHERE apiProviderId = :providerId")
    suspend fun deleteByProviderId(providerId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: AiProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(profiles: List<AiProfileEntity>)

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
        ApiProviderEntity::class,
        AiProfileEntity::class,
        ChatSessionEntity::class,
        ChatMessageEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class LocalGemDatabase : RoomDatabase() {
    abstract fun apiProviderDao(): ApiProviderDao
    abstract fun aiProfileDao(): AiProfileDao
    abstract fun chatDao(): ChatDao

    companion object {
        @Volatile
        private var instance: LocalGemDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `api_providers` (
                        `id` TEXT NOT NULL,
                        `presetId` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `baseUrl` TEXT NOT NULL,
                        `apiKey` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL DEFAULT 1,
                        `cachedModelsCsv` TEXT NOT NULL DEFAULT '',
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `ai_profiles` ADD COLUMN `sourceType` TEXT NOT NULL DEFAULT 'LOCAL'")
                db.execSQL("ALTER TABLE `ai_profiles` ADD COLUMN `apiProviderId` TEXT")
                db.execSQL("ALTER TABLE `ai_profiles` ADD COLUMN `remoteModelId` TEXT")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `webSourcesJson` TEXT")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `ai_profiles` ADD COLUMN `isFavorite` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): LocalGemDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalGemDatabase::class.java,
                    "localgem_v1.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
