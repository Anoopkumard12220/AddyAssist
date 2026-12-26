package com.addyassist.app.domain.model

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class PersonalityPreset(val displayName: String, val summary: String) {
    BALANCED(
        displayName = "Balanced",
        summary = "Calm, thoughtful, concise, and mildly warm."
    ),
    CONCISE(
        displayName = "Direct & Concise",
        summary = "Minimal prose, bullet-first, fast answers."
    ),
    MENTOR(
        displayName = "Mentor",
        summary = "Step-by-step explanations with practical reasoning."
    ),
    WARM(
        displayName = "Warm Companion",
        summary = "Slightly more conversational while staying honest."
    )
}

enum class LanguagePreference(val displayName: String, val description: String) {
    AUTO("Auto-detect", "Matches English, Hindi, or Hinglish automatically"),
    ENGLISH("English", "Respond primarily in clear English"),
    HINDI("Hindi", "Respond in modern Hindi (Devanagari)"),
    HINGLISH("Hinglish", "Natural Romanized Hindi + English")
}

enum class MessageRole { USER, ASSISTANT, SYSTEM, TOOL }

enum class MessageChannel { CHAT, VOICE }

enum class MessageStatus { SENDING, STREAMING, COMPLETE, ERROR, CANCELLED }

enum class MemoryCategory(val displayName: String) {
    PREFERENCE("Preference"),
    PROFILE("Profile"),
    PROJECT("Project"),
    FACT("Fact"),
    CONSTRAINT("Constraint")
}

enum class MemorySource { USER_MANUAL, USER_CONFIRMED_CHAT, IMPORTED }

enum class TaskPriority(val displayName: String) {
    LOW("Low"),
    NORMAL("Normal"),
    HIGH("High"),
    URGENT("Urgent")
}

enum class TaskStatus(val displayName: String) {
    PENDING("Pending"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
}

enum class RepeatRule { NONE, DAILY, WEEKLY }

enum class ReminderDeliveryStatus {
    SCHEDULED,
    TRIGGERED,
    DISMISSED,
    CANCELLED,
    FAILED_PERMISSION
}

enum class VoiceSessionDirection { OUTGOING_USER, INCOMING_ASSISTANT }

enum class VoiceSessionState { ENDED, CANCELLED, FAILED }
