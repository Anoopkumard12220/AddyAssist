package com.addyassist.app.domain.repository

import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.model.DashboardCounts
import com.addyassist.app.domain.model.ThemeMode
import com.addyassist.app.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val assistantSettings: Flow<AssistantSettings>
    val userPreferences: Flow<UserPreferences>
    suspend fun updateAssistantSettings(transform: (AssistantSettings) -> AssistantSettings)
    suspend fun setThemeMode(themeMode: ThemeMode)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setLastConversationId(conversationId: String?)
    suspend fun setBackendBaseUrl(url: String)
}

interface DashboardRepository {
    fun observeCounts(): Flow<DashboardCounts>
}
