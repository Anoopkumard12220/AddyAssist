package com.addyassist.app.data.ai

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Explicitly labeled offline placeholder provider.
 * NEVER claims to be a trained local LLM or to execute external actions.
 */
@Singleton
class LocalDemoProvider @Inject constructor() {

    fun generateDemoReply(userText: String, assistantName: String): String {
        val lower = userText.lowercase()
        return when {
            Regex("\\b(hi|hello|hey|namaste)\\b").containsMatchIn(lower) ->
                "[DEMO MODE] Hello! I am $assistantName running offline with `LocalDemoProvider`.\n\n" +
                    "To enable live **Groq** or **Google Gemini** responses (and 10 public APIs), open **Settings → Backend Server** and enter your deployed Vercel URL."

            Regex("\\b(remind|task|yaad|kal|tomorrow)\\b").containsMatchIn(lower) ->
                "[DEMO MODE] This looks like a task or reminder request. Open the **Tasks** tab to save it locally to Room and schedule a real Android notification."

            Regex("\\b(weather|mausam|usd|inr|bitcoin|news|wikipedia)\\b").containsMatchIn(lower) ->
                "[DEMO MODE] Live public-API lookups (weather, FX, crypto, news, Wikipedia) require your deployed Vercel backend URL in **Settings → Backend Server**."

            else ->
                "[DEMO MODE] You said: \"${userText.take(180)}\"\n\n" +
                    "This is a deterministic local placeholder (no LLM is running on-device). " +
                    "Connect your Vercel backend in **Settings** and select **Groq** or **Gemini** for real AI answers."
        }
    }

    fun streamDemo(userText: String, assistantName: String): Flow<String> = flow {
        val full = generateDemoReply(userText, assistantName)
        val chunks = full.chunked(18)
        for (chunk in chunks) {
            emit(chunk)
            delay(28)
        }
    }
}
