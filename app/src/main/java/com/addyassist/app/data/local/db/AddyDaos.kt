package com.addyassist.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.addyassist.app.domain.model.TaskStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface AssistantSettingsDao {
    @Query("SELECT * FROM assistant_settings WHERE id = :id LIMIT 1")
    fun observe(id: Int = AssistantSettingsEntity.SINGLETON_ID): Flow<AssistantSettingsEntity?>

    @Query("SELECT * FROM assistant_settings WHERE id = :id LIMIT 1")
    suspend fun get(id: Int = AssistantSettingsEntity.SINGLETON_ID): AssistantSettingsEntity?

    @Upsert
    suspend fun upsert(entity: AssistantSettingsEntity)
}

@Dao
interface ConversationDao {
    @Query("SELECT COUNT(*) FROM conversations")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM conversations ORDER BY is_pinned DESC, updated_at_ms DESC")
    fun observeAll(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ConversationEntity)

    @Query("UPDATE conversations SET title = :title, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun rename(id: String, title: String, updatedAtMs: Long)

    @Query("UPDATE conversations SET updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun touch(id: String, updatedAtMs: Long)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversation_id = :conversationId ORDER BY created_at_ms ASC")
    fun observeForConversation(conversationId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversation_id = :conversationId ORDER BY created_at_ms ASC")
    suspend fun getForConversation(conversationId: String): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MessageEntity)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM messages WHERE conversation_id = :conversationId")
    suspend fun deleteForConversation(conversationId: String)
}

@Dao
interface MemoryDao {
    @Query("SELECT COUNT(*) FROM memories WHERE is_archived = 0")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT * FROM memories WHERE is_archived = 0 ORDER BY is_pinned DESC, updated_at_ms DESC")
    fun observeActive(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE is_archived = 0 ORDER BY is_pinned DESC, updated_at_ms DESC LIMIT :limit")
    suspend fun getActiveSnapshot(limit: Int = 15): List<MemoryEntity>

    @Upsert
    suspend fun upsert(entity: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface TaskDao {
    @Query("SELECT COUNT(*) FROM tasks WHERE status IN (:statuses)")
    fun observeCountByStatuses(
        statuses: List<TaskStatus> = listOf(TaskStatus.PENDING, TaskStatus.IN_PROGRESS)
    ): Flow<Int>

    @Query("SELECT * FROM tasks ORDER BY status ASC, due_at_ms IS NULL, due_at_ms ASC, created_at_ms DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status IN ('PENDING','IN_PROGRESS') ORDER BY due_at_ms IS NULL, due_at_ms ASC LIMIT :limit")
    suspend fun getOpenSnapshot(limit: Int = 15): List<TaskEntity>

    @Upsert
    suspend fun upsert(entity: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY trigger_at_ms ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Upsert
    suspend fun upsert(entity: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface VoiceSessionDao {
    @Query("SELECT COUNT(*) FROM voice_sessions")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM voice_sessions ORDER BY started_at_ms DESC")
    fun observeAll(): Flow<List<VoiceSessionEntity>>

    @Upsert
    suspend fun upsert(entity: VoiceSessionEntity)
}
