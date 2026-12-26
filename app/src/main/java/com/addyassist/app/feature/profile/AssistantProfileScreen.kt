package com.addyassist.app.feature.profile

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.addyassist.app.core.designsystem.AddyBrandMark
import com.addyassist.app.core.designsystem.AddySectionCard
import com.addyassist.app.core.designsystem.AddySectionLabel
import com.addyassist.app.core.designsystem.AddySettingRow
import com.addyassist.app.core.designsystem.ProviderStatusPill
import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class AssistantProfileViewModel @Inject constructor(
    settingsRepository: SettingsRepository
) : ViewModel() {
    val settings: StateFlow<AssistantSettings> = settingsRepository.assistantSettings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AssistantSettings()
        )
}

private data class PromptAssetInfo(val sections: List<String>, val lineCount: Int)

private fun readPromptAssetInfo(context: Context): PromptAssetInfo = runCatching {
    val lines = context.assets.open("addyassist_system_prompt.txt").bufferedReader().use { it.readLines() }
    val sections = lines
        .filter { it.startsWith("[[SECTION:") && it.endsWith("]]") }
        .map { it.removePrefix("[[SECTION:").removeSuffix("]]") }
    PromptAssetInfo(sections = sections, lineCount = lines.size)
}.getOrDefault(PromptAssetInfo(emptyList(), 0))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantProfileScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: AssistantProfileViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val promptInfo = remember { readPromptAssetInfo(context) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Assistant Profile") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AddyBrandMark(size = 72.dp)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = settings.assistantName,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            ProviderStatusPill(label = "Offline · Local Demo Mode")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Personal AI agent identity configured locally. Real LLM reasoning activates only when you connect a provider later.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))
            AddySectionLabel(text = "Active configuration", modifier = Modifier.fillMaxWidth())
            AddySectionCard {
                AddySettingRow(
                    title = "Personality preset",
                    subtitle = settings.personalityPreset.summary,
                    trailingText = settings.personalityPreset.displayName
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Language mode",
                    subtitle = settings.languagePreference.description,
                    trailingText = settings.languagePreference.displayName
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Voice locale",
                    subtitle = "Speech rate ${java.lang.String.format(java.util.Locale.US, "%.1fx", settings.voiceSpeechRate)} · Pitch ${java.lang.String.format(java.util.Locale.US, "%.1fx", settings.voicePitch)}",
                    trailingText = settings.voiceLocaleTag
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            AddySectionLabel(text = "AI brain prompt asset", modifier = Modifier.fillMaxWidth())
            AddySectionCard {
                Text(
                    text = "addyassist_system_prompt.txt",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${promptInfo.sections.size} modular sections · ${promptInfo.lineCount} lines bundled in assets. (Note: prompt rules are not a locally trained model.)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (promptInfo.sections.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    promptInfo.sections.forEach { section ->
                        Text(
                            text = "• $section",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large
            ) {
                Text("Edit in Settings")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
