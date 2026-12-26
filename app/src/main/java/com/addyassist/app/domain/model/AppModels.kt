package com.addyassist.app.domain.model

data class AssistantSettings(
    val assistantName: String = DEFAULT_ASSISTANT_NAME,
    val personalityPreset: PersonalityPreset = PersonalityPreset.BALANCED,
    val languagePreference: LanguagePreference = LanguagePreference.AUTO,
    // Internal routing ID ("groq" = Normal mode, "gemini" = Pro mode)
    val activeProviderId: String = NORMAL_MODE_ID,
    val voiceLocaleTag: String = DEFAULT_VOICE_LOCALE,
    // Deep bold male baritone default tuning
    val voiceSpeechRate: Float = DEFAULT_SPEECH_RATE,
    val voicePitch: Float = DEFAULT_VOICE_PITCH,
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
            GEMINI_PROVIDER_ID, "pro" -> GEMINI_PROVIDER_ID
            LOCAL_DEMO_PROVIDER_ID -> LOCAL_DEMO_PROVIDER_ID
            else -> GROQ_PROVIDER_ID
        }
        return copy(
            assistantName = cleanName,
            activeProviderId = safeProvider,
            voiceSpeechRate = voiceSpeechRate.coerceIn(MIN_SPEECH_RATE, MAX_SPEECH_RATE),
            voicePitch = voicePitch.coerceIn(MIN_PITCH, MAX_PITCH),
            voiceLocaleTag = voiceLocaleTag.trim().ifBlank { DEFAULT_VOICE_LOCALE }
        )
    }

    /** Public consumer-facing mode label (never exposes vendor names). */
    val activeModeLabel: String
        get() = when (activeProviderId) {
            GEMINI_PROVIDER_ID -> "Pro"
            LOCAL_DEMO_PROVIDER_ID -> "Offline"
            else -> "Normal"
        }

    val activeModeSubtitle: String
        get() = when (activeProviderId) {
            GEMINI_PROVIDER_ID -> "Deep reasoning & rich analysis"
            LOCAL_DEMO_PROVIDER_ID -> "Offline assistant fallback"
            else -> "Fast everyday intelligence"
        }

    companion object {
        const val DEFAULT_ASSISTANT_NAME = "AddyAssist"
        const val MAX_ASSISTANT_NAME_LENGTH = 40
        const val LOCAL_DEMO_PROVIDER_ID = "local_demo"
        const val GROQ_PROVIDER_ID = "groq"
        const val GEMINI_PROVIDER_ID = "gemini"
        const val NORMAL_MODE_ID = GROQ_PROVIDER_ID
        const val PRO_MODE_ID = GEMINI_PROVIDER_ID
        const val DEFAULT_VOICE_LOCALE = "en-IN"
        const val DEFAULT_VOICE_PITCH = 0.80f
        const val DEFAULT_SPEECH_RATE = 0.94f
        const val MIN_SPEECH_RATE = 0.65f
        const val MAX_SPEECH_RATE = 1.45f
        const val MIN_PITCH = 0.65f
        const val MAX_PITCH = 1.25f
        const val DEFAULT_BACKEND_URL = "https://addyassist.vercel.app"
    }
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    // Default to gorgeous Liquid Pearl Light Mode per user preference
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val lastConversationId: String? = null,
    val backendBaseUrl: String = AssistantSettings.DEFAULT_BACKEND_URL
)

data class DashboardCounts(
    val conversationCount: Int = 0,
    val openTaskCount: Int = 0,
    val memoryCount: Int = 0,
    val voiceSessionCount: Int = 0
)
