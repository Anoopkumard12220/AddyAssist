package com.addyassist.app.data.repository

import com.addyassist.app.core.common.TimeProvider
import com.addyassist.app.data.local.db.AssistantSettingsDao
import com.addyassist.app.data.local.db.AssistantSettingsEntity
import com.addyassist.app.data.local.db.ConversationDao
import com.addyassist.app.data.local.db.MemoryDao
import com.addyassist.app.data.local.db.TaskDao
import com.addyassist.app.data.local.db.VoiceSessionDao
import com.addyassist.app.data.local.prefs.UserPreferencesDataStore
import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.model.DashboardCounts
import com.addyassist.app.domain.model.ThemeMode
import com.addyassist.app.domain.model.UserPreferences
import com.addyassist.app.domain.repository.DashboardRepository
import com.addyassist.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val settingsDao: AssistantSettingsDao,
    private val prefsDataStore: UserPreferencesDataStore,
    private val timeProvider: TimeProvider
) : SettingsRepository {

    private val updateMutex = Mutex()

    override val assistantSettings: Flow<AssistantSettings> =
        settingsDao.observe().map { entity -> entity?.toDomain() ?: AssistantSettings() }

    override val userPreferences: Flow<UserPreferences> = prefsDataStore.preferences

    override suspend fun updateAssistantSettings(transform: (AssistantSettings) -> AssistantSettings) {
        updateMutex.withLock {
            val current = settingsDao.get()?.toDomain() ?: AssistantSettings()
            val updated = transform(current)
                .normalized()
                .copy(updatedAtMs = timeProvider.nowMillis())
            settingsDao.upsert(AssistantSettingsEntity.fromDomain(updated))
        }
    }

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        prefsDataStore.setThemeMode(themeMode)
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        prefsDataStore.setOnboardingCompleted(completed)
    }

    override suspend fun setLastConversationId(conversationId: String?) {
        prefsDataStore.setLastConversationId(conversationId)
    }

    override suspend fun setBackendBaseUrl(url: String) {
        prefsDataStore.setBackendBaseUrl(url)
    }
}

@Singleton
class DashboardRepositoryImpl @Inject constructor(
    private val conversationDao: ConversationDao,
    private val taskDao: TaskDao,
    private val memoryDao: MemoryDao,
    private val voiceSessionDao: VoiceSessionDao
) : DashboardRepository {

    override fun observeCounts(): Flow<DashboardCounts> = combine(
        conversationDao.observeCount(),
        taskDao.observeCountByStatuses(),
        memoryDao.observeActiveCount(),
        voiceSessionDao.observeCount()
    ) { conversations, openTasks, memories, voiceSessions ->
        DashboardCounts(
            conversationCount = conversations,
            openTaskCount = openTasks,
            memoryCount = memories,
            voiceSessionCount = voiceSessions
        )
    }
}
