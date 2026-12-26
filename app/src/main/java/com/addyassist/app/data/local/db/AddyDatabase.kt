package com.addyassist.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        MemoryEntity::class,
        TaskEntity::class,
        ReminderEntity::class,
        VoiceSessionEntity::class,
        AssistantSettingsEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(AddyTypeConverters::class)
abstract class AddyDatabase : RoomDatabase() {
    abstract fun assistantSettingsDao(): AssistantSettingsDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun memoryDao(): MemoryDao
    abstract fun taskDao(): TaskDao
    abstract fun reminderDao(): ReminderDao
    abstract fun voiceSessionDao(): VoiceSessionDao

    companion object {
        const val DATABASE_NAME = "addyassist.db"
    }
}
