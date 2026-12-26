package com.addyassist.app.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.model.ThemeMode
import com.addyassist.app.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "addyassist_user_prefs"
)

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_CONVERSATION_ID = stringPreferencesKey("last_conversation_id")
        val BACKEND_BASE_URL = stringPreferencesKey("backend_base_url")
    }

    val preferences: Flow<UserPreferences> = context.userPreferencesDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name
            val themeMode = runCatching { ThemeMode.valueOf(themeName) }
                .getOrDefault(ThemeMode.LIGHT)
            val savedUrl = prefs[Keys.BACKEND_BASE_URL]?.trim().orEmpty()
            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                themeMode = themeMode,
                lastConversationId = prefs[Keys.LAST_CONVERSATION_ID],
                backendBaseUrl = savedUrl.ifBlank { AssistantSettings.DEFAULT_BACKEND_URL }
            )
        }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.userPreferencesDataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
    }

    suspend fun setLastConversationId(conversationId: String?) {
        context.userPreferencesDataStore.edit { prefs ->
            if (conversationId.isNullOrBlank()) prefs.remove(Keys.LAST_CONVERSATION_ID)
            else prefs[Keys.LAST_CONVERSATION_ID] = conversationId
        }
    }

    suspend fun setBackendBaseUrl(url: String) {
        val normalized = url.trim().trimEnd('/').ifBlank { AssistantSettings.DEFAULT_BACKEND_URL }
        context.userPreferencesDataStore.edit { it[Keys.BACKEND_BASE_URL] = normalized }
    }
}
