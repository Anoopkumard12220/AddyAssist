package com.addyassist.app.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.model.LanguagePreference
import com.addyassist.app.domain.model.MemoryCategory
import com.addyassist.app.domain.model.MemorySource
import com.addyassist.app.domain.model.MessageChannel
import com.addyassist.app.domain.model.MessageRole
import com.addyassist.app.domain.model.MessageStatus
import com.addyassist.app.domain.model.PersonalityPreset
import com.addyassist.app.domain.model.ReminderDeliveryStatus
import com.addyassist.app.domain.model.RepeatRule
import com.addyassist.app.domain.model.TaskPriority
import com.addyassist.app.domain.model.TaskStatus
import com.addyassist.app.domain.model.VoiceSessionDirection
import com.addyassist.app.domain.model.VoiceSessionState

@Entity(
    tableName = "conversations",
    indices = [Index(value = ["updated_at_ms"])]
)
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val summary: String? = null,
    @ColumnInfo(name = "active_provider_id") val activeProviderId: String = AssistantSettings.LOCAL_DEMO_PROVIDER_ID,
    @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversation_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["conversation_id"]),
        Index(value = ["conversation_id", "created_at_ms"])
    ]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "conversation_id") val conversationId: String,
    val role: MessageRole,
    val content: String,
    @ColumnInfo(name = "source_channel") val sourceChannel: MessageChannel = MessageChannel.CHAT,
    @ColumnInfo(name = "provider_id") val providerId: String? = null,
    @ColumnInfo(name = "is_demo_response") val isDemoResponse: Boolean = false,
    val status: MessageStatus = MessageStatus.COMPLETE,
    @ColumnInfo(name = "error_message") val errorMessage: String? = null,
    @ColumnInfo(name = "metadata_json") val metadataJson: String? = null,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long
)

@Entity(
    tableName = "memories",
    indices = [
        Index(value = ["category"]),
        Index(value = ["updated_at_ms"])
    ]
)
data class MemoryEntity(
    @PrimaryKey val id: String,
    val content: String,
    val category: MemoryCategory,
    @ColumnInfo(name = "tags_csv") val tagsCsv: String = "",
    val source: MemorySource = MemorySource.USER_MANUAL,
    @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
    @ColumnInfo(name = "is_archived") val isArchived: Boolean = false,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["status"]),
        Index(value = ["due_at_ms"])
    ]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notes: String? = null,
    val category: String = "GENERAL",
    val priority: TaskPriority = TaskPriority.NORMAL,
    val status: TaskStatus = TaskStatus.PENDING,
    @ColumnInfo(name = "due_at_ms") val dueAtMs: Long? = null,
    @ColumnInfo(name = "completed_at_ms") val completedAtMs: Long? = null,
    @ColumnInfo(name = "source_conversation_id") val sourceConversationId: String? = null,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["task_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["task_id"]),
        Index(value = ["trigger_at_ms"]),
        Index(value = ["delivery_status"])
    ]
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "task_id") val taskId: String? = null,
    val title: String,
    val message: String? = null,
    @ColumnInfo(name = "trigger_at_ms") val triggerAtMs: Long,
    @ColumnInfo(name = "repeat_rule") val repeatRule: RepeatRule = RepeatRule.NONE,
    @ColumnInfo(name = "delivery_status") val deliveryStatus: ReminderDeliveryStatus = ReminderDeliveryStatus.SCHEDULED,
    @ColumnInfo(name = "notification_id") val notificationId: Int,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Entity(
    tableName = "voice_sessions",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversation_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["conversation_id"]),
        Index(value = ["started_at_ms"])
    ]
)
data class VoiceSessionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "conversation_id") val conversationId: String? = null,
    val direction: VoiceSessionDirection,
    val state: VoiceSessionState,
    @ColumnInfo(name = "started_at_ms") val startedAtMs: Long,
    @ColumnInfo(name = "ended_at_ms") val endedAtMs: Long? = null,
    @ColumnInfo(name = "duration_seconds") val durationSeconds: Int = 0,
    @ColumnInfo(name = "provider_id") val providerId: String = AssistantSettings.LOCAL_DEMO_PROVIDER_ID,
    @ColumnInfo(name = "is_demo_mode") val isDemoMode: Boolean = true,
    @ColumnInfo(name = "transcript_summary") val transcriptSummary: String? = null,
    @ColumnInfo(name = "error_message") val errorMessage: String? = null
)

@Entity(tableName = "assistant_settings")
data class AssistantSettingsEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "assistant_name") val assistantName: String = AssistantSettings.DEFAULT_ASSISTANT_NAME,
    @ColumnInfo(name = "personality_preset") val personalityPreset: PersonalityPreset = PersonalityPreset.BALANCED,
    @ColumnInfo(name = "language_preference") val languagePreference: LanguagePreference = LanguagePreference.AUTO,
    @ColumnInfo(name = "active_provider_id") val activeProviderId: String = AssistantSettings.LOCAL_DEMO_PROVIDER_ID,
    @ColumnInfo(name = "voice_locale_tag") val voiceLocaleTag: String = AssistantSettings.DEFAULT_VOICE_LOCALE,
    @ColumnInfo(name = "voice_speech_rate") val voiceSpeechRate: Float = 1.0f,
    @ColumnInfo(name = "voice_pitch") val voicePitch: Float = 1.0f,
    @ColumnInfo(name = "voice_auto_speak") val voiceAutoSpeak: Boolean = true,
    @ColumnInfo(name = "memory_suggestions_enabled") val memorySuggestionsEnabled: Boolean = true,
    @ColumnInfo(name = "notifications_enabled") val notificationsEnabled: Boolean = true,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long = 0L
) {
    fun toDomain(): AssistantSettings = AssistantSettings(
        assistantName = assistantName,
        personalityPreset = personalityPreset,
        languagePreference = languagePreference,
        activeProviderId = activeProviderId,
        voiceLocaleTag = voiceLocaleTag,
        voiceSpeechRate = voiceSpeechRate,
        voicePitch = voicePitch,
        voiceAutoSpeak = voiceAutoSpeak,
        memorySuggestionsEnabled = memorySuggestionsEnabled,
        notificationsEnabled = notificationsEnabled,
        updatedAtMs = updatedAtMs
    )

    companion object {
        const val SINGLETON_ID = 1

        fun fromDomain(settings: AssistantSettings): AssistantSettingsEntity {
            val clean = settings.normalized()
            return AssistantSettingsEntity(
                id = SINGLETON_ID,
                assistantName = clean.assistantName,
                personalityPreset = clean.personalityPreset,
                languagePreference = clean.languagePreference,
                activeProviderId = clean.activeProviderId,
                voiceLocaleTag = clean.voiceLocaleTag,
                voiceSpeechRate = clean.voiceSpeechRate,
                voicePitch = clean.voicePitch,
                voiceAutoSpeak = clean.voiceAutoSpeak,
                memorySuggestionsEnabled = clean.memorySuggestionsEnabled,
                notificationsEnabled = clean.notificationsEnabled,
                updatedAtMs = clean.updatedAtMs
            )
        }
    }
}
