package com.addyassist.app.feature.settings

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
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.addyassist.app.BuildConfig
import com.addyassist.app.core.designsystem.AddySectionCard
import com.addyassist.app.core.designsystem.AddySectionLabel
import com.addyassist.app.core.designsystem.AddySettingRow
import com.addyassist.app.core.security.SecretStorage
import com.addyassist.app.data.remote.AddyBackendClient
import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.model.LanguagePreference
import com.addyassist.app.domain.model.PersonalityPreset
import com.addyassist.app.domain.model.ThemeMode
import com.addyassist.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class SettingsUiState(
    val settings: AssistantSettings = AssistantSettings(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val backendBaseUrl: String = "",
    val hasAccessToken: Boolean = false,
    val connectionStatus: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val secretStorage: SecretStorage,
    private val backendClient: AddyBackendClient
) : ViewModel() {

    private val hasToken = MutableStateFlow(secretStorage.hasAccessToken())
    private val statusMsg = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.assistantSettings,
        settingsRepository.userPreferences,
        hasToken,
        statusMsg
    ) { settings, prefs, tokenPresent, msg ->
        SettingsUiState(
            settings = settings,
            themeMode = prefs.themeMode,
            backendBaseUrl = prefs.backendBaseUrl,
            hasAccessToken = tokenPresent,
            connectionStatus = msg
        )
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

    fun setProvider(providerId: String) {
        viewModelScope.launch { settingsRepository.updateAssistantSettings { it.copy(activeProviderId = providerId) } }
    }

    fun setBackendBaseUrl(url: String) {
        viewModelScope.launch {
            settingsRepository.setBackendBaseUrl(url)
            statusMsg.value = "Backend URL saved."
        }
    }

    fun saveAccessToken(token: String) {
        secretStorage.saveAccessToken(token)
        hasToken.value = secretStorage.hasAccessToken()
        statusMsg.value = if (hasToken.value) "Token encrypted in Android Keystore." else "Token cleared."
    }

    fun testBackendHealth() {
        val url = uiState.value.backendBaseUrl
        statusMsg.value = "Testing backend health..."
        viewModelScope.launch {
            val res = backendClient.checkHealth(url)
            statusMsg.value = "${res.message} · Providers configured: ${res.configuredProviders} · Auth: ${if (res.authRequired) "On" else "Open Preview"}"
        }
    }

    fun testActiveProvider() {
        val state = uiState.value
        if (state.settings.activeProviderId == AssistantSettings.LOCAL_DEMO_PROVIDER_ID) {
            statusMsg.value = "Local Demo works offline without any backend."
            return
        }
        statusMsg.value = "Testing ${state.settings.activeProviderLabel}..."
        viewModelScope.launch {
            val res = backendClient.testProvider(state.backendBaseUrl, state.settings.activeProviderId)
            statusMsg.value = if (res.ok) "✓ ${res.message} (${res.latencyMs}ms)" else "✗ ${res.message}"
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

private enum class ActiveSettingsDialog {
    NONE,
    NAME,
    THEME,
    PERSONALITY,
    LANGUAGE,
    PROVIDER,
    BACKEND_URL,
    ACCESS_TOKEN,
    VOICE_LOCALE,
    PRIVACY,
    ABOUT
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
    var activeDialog by remember { mutableStateOf(ActiveSettingsDialog.NONE) }

    val voiceLocales = remember {
        listOf(
            "en-IN" to "English (India)",
            "en-US" to "English (US)",
            "hi-IN" to "Hindi (India)"
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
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
            AddySectionLabel("Backend & AI providers")
            AddySectionCard {
                AddySettingRow(
                    title = "Active AI Provider",
                    subtitle = "No silent fallback on failure",
                    icon = Icons.Rounded.Psychology,
                    trailingText = state.settings.activeProviderLabel,
                    onClick = { activeDialog = ActiveSettingsDialog.PROVIDER }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Vercel Backend URL",
                    subtitle = state.backendBaseUrl.ifBlank { "Not configured (https://...)" },
                    icon = Icons.Rounded.Cloud,
                    onClick = { activeDialog = ActiveSettingsDialog.BACKEND_URL }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Access Token (Keystore)",
                    subtitle = if (state.hasAccessToken) "Stored encrypted via Android Keystore" else "Optional (matches ADDYASSIST_ACCESS_TOKEN)",
                    icon = Icons.Rounded.Key,
                    onClick = { activeDialog = ActiveSettingsDialog.ACCESS_TOKEN }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { viewModel.testBackendHealth() }, modifier = Modifier.weight(1f)) {
                        Text("Test Backend")
                    }
                    Button(onClick = { viewModel.testActiveProvider() }, modifier = Modifier.weight(1f)) {
                        Text("Test Provider")
                    }
                }
                state.connectionStatus?.let { status ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            AddySectionLabel("Assistant")
            AddySectionCard {
                AddySettingRow(
                    title = "Assistant Name",
                    subtitle = "Displayed across workspace headers",
                    icon = Icons.Rounded.Badge,
                    trailingText = state.settings.assistantName,
                    onClick = { activeDialog = ActiveSettingsDialog.NAME }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Personality Preset",
                    subtitle = state.settings.personalityPreset.summary,
                    trailingText = state.settings.personalityPreset.displayName,
                    onClick = { activeDialog = ActiveSettingsDialog.PERSONALITY }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Language Preference",
                    subtitle = state.settings.languagePreference.description,
                    icon = Icons.Rounded.Translate,
                    trailingText = state.settings.languagePreference.displayName,
                    onClick = { activeDialog = ActiveSettingsDialog.LANGUAGE }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Assistant Profile & Prompt",
                    subtitle = "View modular system prompt asset",
                    icon = Icons.Rounded.Info,
                    onClick = onOpenProfile
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            AddySectionLabel("Appearance")
            AddySectionCard {
                AddySettingRow(
                    title = "Theme",
                    subtitle = "Choose light, dark, or match system",
                    icon = Icons.Rounded.Palette,
                    trailingText = state.themeMode.label,
                    onClick = { activeDialog = ActiveSettingsDialog.THEME }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            AddySectionLabel("Voice preferences")
            AddySectionCard {
                AddySettingRow(
                    title = "Auto-speak replies",
                    subtitle = "Read assistant replies aloud during voice calls",
                    icon = Icons.Rounded.RecordVoiceOver,
                    trailingContent = {
                        Switch(checked = state.settings.voiceAutoSpeak, onCheckedChange = viewModel::setVoiceAutoSpeak)
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Preferred voice locale",
                    subtitle = "Fallback applies if unavailable on device",
                    trailingText = state.settings.voiceLocaleTag,
                    onClick = { activeDialog = ActiveSettingsDialog.VOICE_LOCALE }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Speech rate", style = MaterialTheme.typography.titleSmall)
                        Text(String.format(Locale.US, "%.1fx", state.settings.voiceSpeechRate), style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(
                        value = state.settings.voiceSpeechRate,
                        onValueChange = viewModel::setVoiceSpeechRate,
                        valueRange = AssistantSettings.MIN_SPEECH_RATE..AssistantSettings.MAX_SPEECH_RATE
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Voice pitch", style = MaterialTheme.typography.titleSmall)
                        Text(String.format(Locale.US, "%.1fx", state.settings.voicePitch), style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(
                        value = state.settings.voicePitch,
                        onValueChange = viewModel::setVoicePitch,
                        valueRange = AssistantSettings.MIN_PITCH..AssistantSettings.MAX_PITCH
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            AddySectionLabel("Memory, notifications & privacy")
            AddySectionCard {
                AddySettingRow(
                    title = "Memory suggestions",
                    subtitle = "Never auto-saves every chat message silently",
                    trailingContent = {
                        Switch(checked = state.settings.memorySuggestionsEnabled, onCheckedChange = viewModel::setMemorySuggestions)
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Reminder notifications",
                    subtitle = "Local AlarmManager task alerts",
                    icon = Icons.Rounded.NotificationsNone,
                    trailingContent = {
                        Switch(checked = state.settings.notificationsEnabled, onCheckedChange = viewModel::setNotificationsEnabled)
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Privacy & Security",
                    subtitle = "Keys stay server-side; HTTPS-only traffic",
                    icon = Icons.Rounded.Shield,
                    onClick = { activeDialog = ActiveSettingsDialog.PRIVACY }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Replay onboarding",
                    subtitle = "Preview first-run setup again",
                    icon = Icons.Rounded.RestartAlt,
                    onClick = { viewModel.resetOnboarding(onReplayOnboarding) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "About AddyAssist",
                    subtitle = "Version ${BuildConfig.VERSION_NAME} · Room v1",
                    icon = Icons.Rounded.Info,
                    onClick = { activeDialog = ActiveSettingsDialog.ABOUT }
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    when (activeDialog) {
        ActiveSettingsDialog.NONE -> Unit
        ActiveSettingsDialog.NAME -> TextEditDialog(
            title = "Assistant name",
            initial = state.settings.assistantName,
            label = "Display name",
            onSave = { viewModel.updateAssistantName(it); activeDialog = ActiveSettingsDialog.NONE },
            onDismiss = { activeDialog = ActiveSettingsDialog.NONE }
        )
        ActiveSettingsDialog.BACKEND_URL -> TextEditDialog(
            title = "Vercel Backend URL",
            initial = state.backendBaseUrl,
            label = "https://your-addyassist.vercel.app",
            onSave = { viewModel.setBackendBaseUrl(it); activeDialog = ActiveSettingsDialog.NONE },
            onDismiss = { activeDialog = ActiveSettingsDialog.NONE }
        )
        ActiveSettingsDialog.ACCESS_TOKEN -> {
            var draft by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { activeDialog = ActiveSettingsDialog.NONE },
                title = { Text("Backend Access Token") },
                text = {
                    Column {
                        Text(
                            "Encrypted locally using Android Keystore AES-256-GCM. Leave blank and tap Save to clear.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            label = { Text("ADDYASSIST_ACCESS_TOKEN") }
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.saveAccessToken(draft); activeDialog = ActiveSettingsDialog.NONE }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = ActiveSettingsDialog.NONE }) { Text("Cancel") }
                }
            )
        }
        ActiveSettingsDialog.PROVIDER -> SingleChoiceDialog(
            title = "Active AI Provider",
            options = listOf(
                AssistantSettings.LOCAL_DEMO_PROVIDER_ID to "Local Demo (Offline placeholder)",
                AssistantSettings.GROQ_PROVIDER_ID to "Groq (via Vercel backend)",
                AssistantSettings.GEMINI_PROVIDER_ID to "Google Gemini (via Vercel backend)"
            ),
            selected = state.settings.activeProviderId,
            onSelect = { viewModel.setProvider(it); activeDialog = ActiveSettingsDialog.NONE },
            onDismiss = { activeDialog = ActiveSettingsDialog.NONE }
        )
        ActiveSettingsDialog.THEME -> SingleChoiceDialog(
            title = "Appearance theme",
            options = ThemeMode.entries.map { it to it.label },
            selected = state.themeMode,
            onSelect = { viewModel.setThemeMode(it); activeDialog = ActiveSettingsDialog.NONE },
            onDismiss = { activeDialog = ActiveSettingsDialog.NONE }
        )
        ActiveSettingsDialog.PERSONALITY -> SingleChoiceDialog(
            title = "Personality preset",
            options = PersonalityPreset.entries.map { it to "${it.displayName} — ${it.summary}" },
            selected = state.settings.personalityPreset,
            onSelect = { viewModel.setPersonality(it); activeDialog = ActiveSettingsDialog.NONE },
            onDismiss = { activeDialog = ActiveSettingsDialog.NONE }
        )
        ActiveSettingsDialog.LANGUAGE -> SingleChoiceDialog(
            title = "Language preference",
            options = LanguagePreference.entries.map { it to "${it.displayName} — ${it.description}" },
            selected = state.settings.languagePreference,
            onSelect = { viewModel.setLanguage(it); activeDialog = ActiveSettingsDialog.NONE },
            onDismiss = { activeDialog = ActiveSettingsDialog.NONE }
        )
        ActiveSettingsDialog.VOICE_LOCALE -> SingleChoiceDialog(
            title = "Preferred voice locale",
            options = voiceLocales.map { it.first to "${it.second} (${it.first})" },
            selected = state.settings.voiceLocaleTag,
            onSelect = { viewModel.setVoiceLocale(it); activeDialog = ActiveSettingsDialog.NONE },
            onDismiss = { activeDialog = ActiveSettingsDialog.NONE }
        )
        ActiveSettingsDialog.PRIVACY -> AlertDialog(
            onDismissRequest = { activeDialog = ActiveSettingsDialog.NONE },
            title = { Text("Privacy & Security") },
            text = {
                Text(
                    "• Groq & Gemini API keys are NEVER inside this APK — they stay strictly on your Vercel backend.\n" +
                        "• Optional access token is encrypted with Android Keystore AES-256-GCM.\n" +
                        "• Uses HTTPS-only traffic (cleartext disabled).\n" +
                        "• Microphone & Notifications are requested only when you use Voice or Reminders."
                )
            },
            confirmButton = {
                TextButton(onClick = { activeDialog = ActiveSettingsDialog.NONE }) { Text("Close") }
            }
        )
        ActiveSettingsDialog.ABOUT -> AlertDialog(
            onDismissRequest = { activeDialog = ActiveSettingsDialog.NONE },
            title = { Text("About AddyAssist") },
            text = {
                Text(
                    "AddyAssist ${BuildConfig.VERSION_NAME}\n" +
                        "Package: ${BuildConfig.APPLICATION_ID}\n\n" +
                        "Dual-platform Android + Web PWA assistant powered by Vercel serverless functions, Groq, Google Gemini, and 10 live public APIs."
                )
            },
            confirmButton = {
                TextButton(onClick = { activeDialog = ActiveSettingsDialog.NONE }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun TextEditDialog(
    title: String,
    initial: String,
    label: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value = draft, onValueChange = { draft = it }, singleLine = true, label = { Text(label) })
        },
        confirmButton = { TextButton(onClick = { onSave(draft) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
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
                        Text(text = label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
