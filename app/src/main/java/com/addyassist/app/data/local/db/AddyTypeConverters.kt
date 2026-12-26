package com.addyassist.app.data.local.db

import androidx.room.TypeConverter
import com.addyassist.app.domain.model.LanguagePreference
import com.addyassist.app.domain.model.MemoryCategory
import com.addyassist.app.domain.model.MemorySource
import com.addyassist.app.domain.model.MessageChannel
import com.addyassist.app.domain.model.MessageRole
import com.addyassist.app.domain.model.MessageStatus
import com.addyassist.app.domain.model.PersonalityPreset
import com.addyassist.app.domain.model.ReminderDeliveryStatus
import com.addyassist.app.domain.model.RepeatRule
import com.addyassist.app.domain.model.TaskPriority
import com.addyassist.app.domain.model.TaskStatus
import com.addyassist.app.domain.model.VoiceSessionDirection
import com.addyassist.app.domain.model.VoiceSessionState

class AddyTypeConverters {
    @TypeConverter fun fromMessageRole(v: MessageRole): String = v.name
    @TypeConverter fun toMessageRole(v: String): MessageRole = enumValueOfOrDefault(v, MessageRole.USER)

    @TypeConverter fun fromMessageChannel(v: MessageChannel): String = v.name
    @TypeConverter fun toMessageChannel(v: String): MessageChannel = enumValueOfOrDefault(v, MessageChannel.CHAT)

    @TypeConverter fun fromMessageStatus(v: MessageStatus): String = v.name
    @TypeConverter fun toMessageStatus(v: String): MessageStatus = enumValueOfOrDefault(v, MessageStatus.COMPLETE)

    @TypeConverter fun fromMemoryCategory(v: MemoryCategory): String = v.name
    @TypeConverter fun toMemoryCategory(v: String): MemoryCategory = enumValueOfOrDefault(v, MemoryCategory.FACT)

    @TypeConverter fun fromMemorySource(v: MemorySource): String = v.name
    @TypeConverter fun toMemorySource(v: String): MemorySource = enumValueOfOrDefault(v, MemorySource.USER_MANUAL)

    @TypeConverter fun fromTaskPriority(v: TaskPriority): String = v.name
    @TypeConverter fun toTaskPriority(v: String): TaskPriority = enumValueOfOrDefault(v, TaskPriority.NORMAL)

    @TypeConverter fun fromTaskStatus(v: TaskStatus): String = v.name
    @TypeConverter fun toTaskStatus(v: String): TaskStatus = enumValueOfOrDefault(v, TaskStatus.PENDING)

    @TypeConverter fun fromRepeatRule(v: RepeatRule): String = v.name
    @TypeConverter fun toRepeatRule(v: String): RepeatRule = enumValueOfOrDefault(v, RepeatRule.NONE)

    @TypeConverter fun fromReminderStatus(v: ReminderDeliveryStatus): String = v.name
    @TypeConverter fun toReminderStatus(v: String): ReminderDeliveryStatus =
        enumValueOfOrDefault(v, ReminderDeliveryStatus.SCHEDULED)

    @TypeConverter fun fromVoiceDirection(v: VoiceSessionDirection): String = v.name
    @TypeConverter fun toVoiceDirection(v: String): VoiceSessionDirection =
        enumValueOfOrDefault(v, VoiceSessionDirection.OUTGOING_USER)

    @TypeConverter fun fromVoiceState(v: VoiceSessionState): String = v.name
    @TypeConverter fun toVoiceState(v: String): VoiceSessionState =
        enumValueOfOrDefault(v, VoiceSessionState.ENDED)

    @TypeConverter fun fromPersonality(v: PersonalityPreset): String = v.name
    @TypeConverter fun toPersonality(v: String): PersonalityPreset =
        enumValueOfOrDefault(v, PersonalityPreset.BALANCED)

    @TypeConverter fun fromLanguage(v: LanguagePreference): String = v.name
    @TypeConverter fun toLanguage(v: String): LanguagePreference =
        enumValueOfOrDefault(v, LanguagePreference.AUTO)

    private inline fun <reified T : Enum<T>> enumValueOfOrDefault(value: String, fallback: T): T =
        runCatching { enumValueOf<T>(value) }.getOrDefault(fallback)
}
