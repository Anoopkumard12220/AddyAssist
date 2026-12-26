package com.addyassist.app.domain.model

data class AssistantSettings(
    val assistantName: String = DEFAULT_ASSISTANT_NAME,
    val personalityPreset: PersonalityPreset = PersonalityPreset.BALANCED,
    val languagePreference: LanguagePreference = LanguagePreference.AUTO,
    val activeProviderId: String = LOCAL_DEMO_PROVIDER_ID,
    val voiceLocaleTag: String = DEFAULT_VOICE_LOCALE,
    val voiceSpeechRate: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val voiceAutoSpeak: Boolean = true,
    val memorySuggestionsEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val updatedAtMs: Long = 0L
) {
    fun normalized(): AssistantSettings {
        val cleanName = assistantName
            .trim()
            .take(MAX_ASSISTANT_NAME_LENGTH)
            .ifBlank { DEFAULT_ASSISTANT_NAME }
        val safeProvider = when (activeProviderId.lowercase()) {
            GROQ_PROVIDER_ID -> GROQ_PROVIDER_ID
            GEMINI_PROVIDER_ID -> GEMINI_PROVIDER_ID
            else -> LOCAL_DEMO_PROVIDER_ID
        }
        return copy(
            assistantName = cleanName,
            activeProviderId = safeProvider,
            voiceSpeechRate = voiceSpeechRate.coerceIn(MIN_SPEECH_RATE, MAX_SPEECH_RATE),
            voicePitch = voicePitch.coerceIn(MIN_PITCH, MAX_PITCH),
            voiceLocaleTag = voiceLocaleTag.trim().ifBlank { DEFAULT_VOICE_LOCALE }
        )
    }

    val activeProviderLabel: String
        get() = when (activeProviderId) {
            GROQ_PROVIDER_ID -> "Groq"
            GEMINI_PROVIDER_ID -> "Gemini"
            else -> "Local Demo"
        }

    companion object {
        const val DEFAULT_ASSISTANT_NAME = "AddyAssist"
        const val MAX_ASSISTANT_NAME_LENGTH = 40
        const val LOCAL_DEMO_PROVIDER_ID = "local_demo"
        const val GROQ_PROVIDER_ID = "groq"
        const val GEMINI_PROVIDER_ID = "gemini"
        const val DEFAULT_VOICE_LOCALE = "en-IN"
        const val MIN_SPEECH_RATE = 0.6f
        const val MAX_SPEECH_RATE = 1.6f
        const val MIN_PITCH = 0.7f
        const val MAX_PITCH = 1.4f
    }
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val lastConversationId: String? = null,
    val backendBaseUrl: String = ""
)

data class DashboardCounts(
    val conversationCount: Int = 0,
    val openTaskCount: Int = 0,
    val memoryCount: Int = 0,
    val voiceSessionCount: Int = 0
)
