package com.addyassist.app.data.voice

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale

enum class VoiceStylePreset(
    val displayName: String,
    val description: String,
    val pitch: Float,
    val rate: Float
) {
    BOLD_MALE("Bold Male", "Deep, confident baritone presence", 0.80f, 0.94f),
    DEEP_EXEC("Deep Executive", "Ultra-calm low studio voice", 0.72f, 0.89f),
    NATURAL("Natural", "Balanced everyday cadence", 0.94f, 1.00f)
}

/**
 * Automatically selects the richest, deepest male voice available on the device
 * and applies studio pitch/rate tuning without robotic distortion.
 */
object BoldMaleVoiceOptimizer {

    private val maleHints = listOf(
        "male", "en-in-x-end", "en-in-x-ene", "en-in-x-enc",
        "en-us-x-tpd", "en-us-x-iom", "en-us-x-tpf",
        "en-gb-x-gbd", "en-gb-x-rjs", "en-gb-x-fis",
        "hi-in-x-hie", "hi-in-x-hid",
        "rishi", "daniel", "arthur", "oliver", "ryan", "guy", "matthew", "andrew"
    )

    private val femaleHints = listOf(
        "female", "sfg", "tpc", "samantha", "karen", "moira", "tessa",
        "en-in-x-ena", "en-in-x-enb", "en-gb-x-gba", "en-gb-x-gbc",
        "en-us-x-sfg", "en-us-x-iob", "hi-in-x-hia", "hi-in-x-hib"
    )

    fun applyBestBoldMaleVoice(
        tts: TextToSpeech,
        localeTag: String,
        pitch: Float,
        rate: Float
    ): String {
        val targetLocale = Locale.forLanguageTag(localeTag)
        val voices = runCatching { tts.voices?.toList().orEmpty() }.getOrDefault(emptyList())

        val chosen = voices
            .filter { v ->
                val langMatch = v.locale.language.equals(targetLocale.language, ignoreCase = true)
                langMatch || v.locale.language.equals("en", ignoreCase = true)
            }
            .maxByOrNull { scoreVoice(it, targetLocale) }

        if (chosen != null) {
            runCatching { tts.voice = chosen }
        } else {
            tts.language = targetLocale
        }

        tts.setPitch(pitch.coerceIn(0.65f, 1.25f))
        tts.setSpeechRate(rate.coerceIn(0.65f, 1.45f))

        return chosen?.name ?: targetLocale.displayName
    }

    private fun scoreVoice(voice: Voice, targetLocale: Locale): Int {
        var score = 0
        val name = voice.name.lowercase(Locale.ROOT)
        if (voice.locale.language.equals(targetLocale.language, ignoreCase = true)) score += 35
        if (voice.locale.country.equals(targetLocale.country, ignoreCase = true)) score += 20
        if (maleHints.any { name.contains(it) }) score += 80
        if (femaleHints.any { name.contains(it) }) score -= 90
        if (voice.quality >= Voice.QUALITY_VERY_HIGH) score += 25
        else if (voice.quality >= Voice.QUALITY_HIGH) score += 15
        if (!voice.isNetworkConnectionRequired) score += 10 // Fast, reliable offline playback
        return score
    }
}
