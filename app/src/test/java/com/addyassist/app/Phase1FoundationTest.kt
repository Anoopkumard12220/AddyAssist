package com.addyassist.app

import com.addyassist.app.core.common.GreetingHelper
import com.addyassist.app.data.local.db.AddyTypeConverters
import com.addyassist.app.data.local.db.AssistantSettingsEntity
import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.model.LanguagePreference
import com.addyassist.app.domain.model.MemoryCategory
import com.addyassist.app.domain.model.MessageRole
import com.addyassist.app.domain.model.PersonalityPreset
import com.addyassist.app.domain.model.TaskPriority
import com.addyassist.app.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class Phase1FoundationTest {

    @Test
    fun `assistant settings normalizes blank name and out-of-range speech values`() {
        val raw = AssistantSettings(
            assistantName = "   ",
            voiceSpeechRate = 5.0f,
            voicePitch = 0.1f,
            voiceLocaleTag = " "
        )
        val normalized = raw.normalized()

        assertEquals(AssistantSettings.DEFAULT_ASSISTANT_NAME, normalized.assistantName)
        assertEquals(AssistantSettings.MAX_SPEECH_RATE, normalized.voiceSpeechRate, 0.0001f)
        assertEquals(AssistantSettings.MIN_PITCH, normalized.voicePitch, 0.0001f)
        assertEquals(AssistantSettings.DEFAULT_VOICE_LOCALE, normalized.voiceLocaleTag)
    }

    @Test
    fun `assistant settings entity round trips domain model accurately`() {
        val domain = AssistantSettings(
            assistantName = "  Addy Pro  ",
            personalityPreset = PersonalityPreset.CONCISE,
            languagePreference = LanguagePreference.HINGLISH,
            voiceLocaleTag = "hi-IN",
            voiceSpeechRate = 1.2f,
            voicePitch = 0.95f,
            voiceAutoSpeak = false,
            memorySuggestionsEnabled = false,
            notificationsEnabled = true,
            updatedAtMs = 1_700_000_000_000L
        )
        val roundTripped = AssistantSettingsEntity.fromDomain(domain).toDomain()

        assertEquals("Addy Pro", roundTripped.assistantName)
        assertEquals(PersonalityPreset.CONCISE, roundTripped.personalityPreset)
        assertEquals(LanguagePreference.HINGLISH, roundTripped.languagePreference)
        assertEquals("hi-IN", roundTripped.voiceLocaleTag)
        assertEquals(1.2f, roundTripped.voiceSpeechRate, 0.0001f)
        assertEquals(0.95f, roundTripped.voicePitch, 0.0001f)
        assertEquals(false, roundTripped.voiceAutoSpeak)
        assertEquals(false, roundTripped.memorySuggestionsEnabled)
        assertEquals(true, roundTripped.notificationsEnabled)
    }

    @Test
    fun `type converters safely fall back on unknown enum names`() {
        val converters = AddyTypeConverters()

        assertEquals(MessageRole.USER, converters.toMessageRole("UNKNOWN_ROLE"))
        assertEquals(MemoryCategory.FACT, converters.toMemoryCategory("FUTURE_CAT"))
        assertEquals(TaskPriority.NORMAL, converters.toTaskPriority("BOGUS"))
        assertEquals(TaskStatus.PENDING, converters.toTaskStatus("SOMETHING_ELSE"))
        assertEquals(PersonalityPreset.BALANCED, converters.toPersonality("INVALID"))
        assertEquals(LanguagePreference.AUTO, converters.toLanguage("INVALID"))
    }

    @Test
    fun `greeting helper maps hours to natural time-of-day greetings`() {
        assertEquals("Good morning", GreetingHelper.timeOfDayGreeting(8))
        assertEquals("Good afternoon", GreetingHelper.timeOfDayGreeting(14))
        assertEquals("Good evening", GreetingHelper.timeOfDayGreeting(19))
        assertEquals("Working late", GreetingHelper.timeOfDayGreeting(2))
    }
}
