package com.addyassist.app.di

import android.content.Context
import androidx.room.Room
import com.addyassist.app.core.common.SystemTimeProvider
import com.addyassist.app.core.common.TimeProvider
import com.addyassist.app.data.local.db.AddyDatabase
import com.addyassist.app.data.local.db.AssistantSettingsDao
import com.addyassist.app.data.local.db.ConversationDao
import com.addyassist.app.data.local.db.MemoryDao
import com.addyassist.app.data.local.db.MessageDao
import com.addyassist.app.data.local.db.ReminderDao
import com.addyassist.app.data.local.db.TaskDao
import com.addyassist.app.data.local.db.VoiceSessionDao
import com.addyassist.app.data.repository.DashboardRepositoryImpl
import com.addyassist.app.data.repository.SettingsRepositoryImpl
import com.addyassist.app.domain.repository.DashboardRepository
import com.addyassist.app.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAddyDatabase(@ApplicationContext context: Context): AddyDatabase =
        Room.databaseBuilder(
            context,
            AddyDatabase::class.java,
            AddyDatabase.DATABASE_NAME
        ).build()

    @Provides fun provideAssistantSettingsDao(db: AddyDatabase): AssistantSettingsDao = db.assistantSettingsDao()
    @Provides fun provideConversationDao(db: AddyDatabase): ConversationDao = db.conversationDao()
    @Provides fun provideMessageDao(db: AddyDatabase): MessageDao = db.messageDao()
    @Provides fun provideMemoryDao(db: AddyDatabase): MemoryDao = db.memoryDao()
    @Provides fun provideTaskDao(db: AddyDatabase): TaskDao = db.taskDao()
    @Provides fun provideReminderDao(db: AddyDatabase): ReminderDao = db.reminderDao()
    @Provides fun provideVoiceSessionDao(db: AddyDatabase): VoiceSessionDao = db.voiceSessionDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindingsModule {
    @Binds @Singleton abstract fun bindTimeProvider(impl: SystemTimeProvider): TimeProvider
    @Binds @Singleton abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
    @Binds @Singleton abstract fun bindDashboardRepository(impl: DashboardRepositoryImpl): DashboardRepository
}
