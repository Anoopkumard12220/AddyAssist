package com.addyassist.app.feature.settings

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.addyassist.app.BuildConfig
import com.addyassist.app.core.designsystem.AddySectionLabel
import com.addyassist.app.core.designsystem.AddySettingRow
import com.addyassist.app.core.designsystem.GlassBackdrop
import com.addyassist.app.core.designsystem.LiquidGlassCard
import com.addyassist.app.data.voice.BoldMaleVoiceOptimizer
import com.addyassist.app.data.voice.VoiceStylePreset
import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.model.LanguagePreference
import com.addyassist.app.domain.model.PersonalityPreset
import com.addyassist.app.domain.model.ThemeMode
import com.addyassist.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class SettingsUiState(
    val settings: AssistantSettings = AssistantSettings(),
    val themeMode: ThemeMode = ThemeMode.LIGHT
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.assistantSettings,
        settingsRepository.userPreferences
    ) { settings, prefs ->
        SettingsUiState(settings = settings, themeMode = prefs.themeMode)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun updateAssistantName(name: String) {
        viewModelScope.launch { settingsRepository.updateAssistantSettings { it.copy(assistantName = name) } }
    }

    fun setPersonality(preset: PersonalityPreset) {
        viewModelScope.launch { settingsRepository.updateAssistantSettings { it.copy(personalityPreset = preset) } }
    }

    fun setLanguage(language: LanguagePreference) {
        viewModelScope.launch { settingsRepository.updateAssistantSettings { it.copy(languagePreference = language) } }
    }

    fun setMode(modeId: String) {
        viewModelScope.launch { settingsRepository.updateAssistantSettings { it.copy(activeProviderId = modeId) } }
    }

    fun applyVoicePreset(preset: VoiceStylePreset) {
        viewModelScope.launch {
            settingsRepository.updateAssistantSettings {
                it.copy(voicePitch = preset.pitch, voiceSpeechRate = preset.rate)
            }
        }
    }

    fun setVoiceLocale(localeTag: String) {
        viewModelScope.launch { settingsRepository.updateAssistantSettings { it.copy(voiceLocaleTag = localeTag) } }
    }

    fun setVoiceSpeechRate(rate: Float) {
        viewModelScope.launch { settingsRepository.updateAssistantSettings { it.copy(voiceSpeechRate = rate) } }
    }

    fun setVoicePitch(pitch: Float) {
        viewModelScope.launch { settingsRepository.updateAssistantSettings { it.copy(voicePitch = pitch) } }
    }

    fun setVoiceAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateAssistantSettings { it.copy(voiceAutoSpeak = enabled) } }
    }

    fun setMemorySuggestions(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateAssistantSettings { it.copy(memorySuggestionsEnabled = enabled) } }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateAssistantSettings { it.copy(notificationsEnabled = enabled) } }
    }

    fun resetOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(false)
            onDone()
        }
    }
}

private enum class SettingsDialog {
    NONE, NAME, MODE, THEME, PERSONALITY, LANGUAGE, VOICE_LOCALE, PRIVACY, TERMS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onReplayOnboarding: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var activeDialog by remember { mutableStateOf(SettingsDialog.NONE) }
    var voiceStatus by remember { mutableStateOf<String?>(null) }

    val tts = remember {
        var holder: TextToSpeech? = null
        holder = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                holder?.let {
                    BoldMaleVoiceOptimizer.applyBestBoldMaleVoice(
                        it, state.settings.voiceLocaleTag, state.settings.voicePitch, state.settings.voiceSpeechRate
                    )
                }
            }
        }
        holder
    }
    DisposableEffect(Unit) {
        onDispose { tts.stop(); tts.shutdown() }
    }

    val voiceLocales = remember {
        listOf("en-IN" to "English (India)", "en-US" to "English (US)", "hi-IN" to "Hindi (India)")
    }

    GlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = { Text("Settings") }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                AddySectionLabel("Intelligence & style")
                LiquidGlassCard {
                    AddySettingRow(
                        title = "Assistant Mode",
                        subtitle = state.settings.activeModeSubtitle,
                        icon = Icons.Rounded.AutoAwesome,
                        trailingText = state.settings.activeModeLabel,
                        onClick = { activeDialog = SettingsDialog.MODE }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AddySettingRow(
                        title = "Assistant Name",
                        subtitle = "Shown in chat headers and voice calls",
                        icon = Icons.Rounded.Badge,
                        trailingText = state.settings.assistantName,
                        onClick = { activeDialog = SettingsDialog.NAME }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AddySettingRow(
                        title = "Tone & Personality",
                        subtitle = state.settings.personalityPreset.summary,
                        icon = Icons.Rounded.Psychology,
                        trailingText = state.settings.personalityPreset.displayName,
                        onClick = { activeDialog = SettingsDialog.PERSONALITY }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AddySettingRow(
                        title = "Language",
                        subtitle = state.settings.languagePreference.description,
                        icon = Icons.Rounded.Translate,
                        trailingText = state.settings.languagePreference.displayName,
                        onClick = { activeDialog = SettingsDialog.LANGUAGE }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                AddySectionLabel("Appearance")
                LiquidGlassCard {
                    AddySettingRow(
                        title = "Theme",
                        subtitle = "Liquid Pearl Light, Obsidian Dark, or System",
                        icon = Icons.Rounded.Palette,
                        trailingText = state.themeMode.label,
                        onClick = { activeDialog = SettingsDialog.THEME }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                AddySectionLabel("Bold male voice studio")
                LiquidGlassCard {
                    AddySettingRow(
                        title = "Auto-speak replies",
                        subtitle = "Natural voice playback during calls",
                        icon = Icons.Rounded.RecordVoiceOver,
                        trailingContent = {
                            Switch(checked = state.settings.voiceAutoSpeak, onCheckedChange = viewModel::setVoiceAutoSpeak)
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AddySettingRow(
                        title = "Voice Accent",
                        subtitle = "Best matching bold male voice selected automatically",
                        trailingText = state.settings.voiceLocaleTag,
                        onClick = { activeDialog = SettingsDialog.VOICE_LOCALE }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        VoiceStylePreset.entries.forEach { preset ->
                            OutlinedButton(
                                onClick = { viewModel.applyVoicePreset(preset) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(preset.displayName.split(" ").first(), maxLines = 1)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Voice depth (pitch)", style = MaterialTheme.typography.titleSmall)
                        Text(String.format(Locale.US, "%.2fx", state.settings.voicePitch), style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(
                        value = state.settings.voicePitch,
                        onValueChange = viewModel::setVoicePitch,
                        valueRange = AssistantSettings.MIN_PITCH..AssistantSettings.MAX_PITCH
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Speaking speed", style = MaterialTheme.typography.titleSmall)
                        Text(String.format(Locale.US, "%.2fx", state.settings.voiceSpeechRate), style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(
                        value = state.settings.voiceSpeechRate,
                        onValueChange = viewModel::setVoiceSpeechRate,
                        valueRange = AssistantSettings.MIN_SPEECH_RATE..AssistantSettings.MAX_SPEECH_RATE
                    )
                    Button(
                        onClick = {
                            val voiceName = BoldMaleVoiceOptimizer.applyBestBoldMaleVoice(
                                tts, state.settings.voiceLocaleTag, state.settings.voicePitch, state.settings.voiceSpeechRate
                            )
                            voiceStatus = "Active voice profile optimized."
                            tts.speak(
                                "Hello, I am ${state.settings.assistantName}. Ready whenever you are.",
                                TextToSpeech.QUEUE_FLUSH,
                                null,
                                "voice_test_${voiceName.hashCode()}"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Test Voice")
                    }
                    voiceStatus?.let {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                AddySectionLabel("Notifications & memory")
                LiquidGlassCard {
                    AddySettingRow(
                        title = "Smart memory prompts",
                        subtitle = "Ask before saving important personal context",
                        trailingContent = {
                            Switch(checked = state.settings.memorySuggestionsEnabled, onCheckedChange = viewModel::setMemorySuggestions)
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AddySettingRow(
                        title = "Task reminders",
                        subtitle = "Timely local alerts for scheduled tasks",
                        icon = Icons.Rounded.NotificationsNone,
                        trailingContent = {
                            Switch(checked = state.settings.notificationsEnabled, onCheckedChange = viewModel::setNotificationsEnabled)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                AddySectionLabel("About & legal")
                LiquidGlassCard {
                    AddySettingRow(
                        title = "About AddyAssist & Credits",
                        subtitle = "Version ${BuildConfig.VERSION_NAME} · Created by Anoop Dubey",
                        icon = Icons.Rounded.Info,
                        onClick = onOpenProfile
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AddySettingRow(
                        title = "Privacy Policy",
                        subtitle = "How your data is handled and protected",
                        icon = Icons.Rounded.Shield,
                        onClick = { activeDialog = SettingsDialog.PRIVACY }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AddySettingRow(
                        title = "Terms of Use",
                        subtitle = "Usage guidelines and service terms",
                        icon = Icons.Rounded.Description,
                        onClick = { activeDialog = SettingsDialog.TERMS }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AddySettingRow(
                        title = "Replay Welcome Guide",
                        subtitle = "Re-open initial setup walkthrough",
                        icon = Icons.Rounded.RestartAlt,
                        onClick = { viewModel.resetOnboarding(onReplayOnboarding) }
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    when (activeDialog) {
        SettingsDialog.NONE -> Unit
        SettingsDialog.NAME -> {
            var draft by remember(state.settings.assistantName) { mutableStateOf(state.settings.assistantName) }
            AlertDialog(
                onDismissRequest = { activeDialog = SettingsDialog.NONE },
                title = { Text("Assistant Name") },
                text = { OutlinedTextField(value = draft, onValueChange = { draft = it.take(40) }, singleLine = true, label = { Text("Name") }) },
                confirmButton = { TextButton(onClick = { viewModel.updateAssistantName(draft); activeDialog = SettingsDialog.NONE }) { Text("Save") } },
                dismissButton = { TextButton(onClick = { activeDialog = SettingsDialog.NONE }) { Text("Cancel") } }
            )
        }
        SettingsDialog.MODE -> SingleChoiceDialog(
            title = "Intelligence Mode",
            options = listOf(
                AssistantSettings.NORMAL_MODE_ID to "Normal — Fast everyday intelligence",
                AssistantSettings.PRO_MODE_ID to "Pro — Deep reasoning & rich structured synthesis",
                AssistantSettings.LOCAL_DEMO_PROVIDER_ID to "Offline — Local fallback mode"
            ),
            selected = state.settings.activeProviderId,
            onSelect = { viewModel.setMode(it); activeDialog = SettingsDialog.NONE },
            onDismiss = { activeDialog = SettingsDialog.NONE }
        )
        SettingsDialog.THEME -> SingleChoiceDialog(
            title = "Appearance Theme",
            options = ThemeMode.entries.map { it to it.label },
            selected = state.themeMode,
            onSelect = { viewModel.setThemeMode(it); activeDialog = SettingsDialog.NONE },
            onDismiss = { activeDialog = SettingsDialog.NONE }
        )
        SettingsDialog.PERSONALITY -> SingleChoiceDialog(
            title = "Tone & Personality",
            options = PersonalityPreset.entries.map { it to "${it.displayName} — ${it.summary}" },
            selected = state.settings.personalityPreset,
            onSelect = { viewModel.setPersonality(it); activeDialog = SettingsDialog.NONE },
            onDismiss = { activeDialog = SettingsDialog.NONE }
        )
        SettingsDialog.LANGUAGE -> SingleChoiceDialog(
            title = "Preferred Language",
            options = LanguagePreference.entries.map { it to "${it.displayName} — ${it.description}" },
            selected = state.settings.languagePreference,
            onSelect = { viewModel.setLanguage(it); activeDialog = SettingsDialog.NONE },
            onDismiss = { activeDialog = SettingsDialog.NONE }
        )
        SettingsDialog.VOICE_LOCALE -> SingleChoiceDialog(
            title = "Voice Accent",
            options = voiceLocales.map { it.first to "${it.second} (${it.first})" },
            selected = state.settings.voiceLocaleTag,
            onSelect = { viewModel.setVoiceLocale(it); activeDialog = SettingsDialog.NONE },
            onDismiss = { activeDialog = SettingsDialog.NONE }
        )
        SettingsDialog.PRIVACY -> AlertDialog(
            onDismissRequest = { activeDialog = SettingsDialog.NONE },
            title = { Text("Privacy Policy") },
            text = {
                Text(
                    "Your conversations, tasks, and approved memories stay stored privately on your device.\n\n" +
                        "• Zero ads or third-party tracking SDKs.\n" +
                        "• Microphone access is used strictly during active voice sessions.\n" +
                        "• Notifications are used only for reminders you schedule.\n" +
                        "• Online queries transmit only the context required to answer your request securely over HTTPS."
                )
            },
            confirmButton = { TextButton(onClick = { activeDialog = SettingsDialog.NONE }) { Text("Close") } }
        )
        SettingsDialog.TERMS -> AlertDialog(
            onDismissRequest = { activeDialog = SettingsDialog.NONE },
            title = { Text("Terms of Use") },
            text = {
                Text(
                    "AddyAssist is provided as a personal productivity and intelligence assistant.\n\n" +
                        "• AI-generated responses are informational and do not constitute medical, legal, or financial advice.\n" +
                        "• Do not store passwords, OTPs, or sensitive financial credentials in chat or memory.\n" +
                        "• Use the assistant responsibly and in compliance with applicable laws."
                )
            },
            confirmButton = { TextButton(onClick = { activeDialog = SettingsDialog.NONE }) { Text("Close") } }
        )
    }
}

@Composable
private fun <T> SingleChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = value == selected, onClick = { onSelect(value) })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
