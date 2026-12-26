package com.addyassist.app.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.addyassist.app.core.designsystem.AddyBrandMark
import com.addyassist.app.core.designsystem.AddySectionCard
import com.addyassist.app.core.designsystem.AddySectionLabel
import com.addyassist.app.core.designsystem.ProviderStatusPill
import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.model.LanguagePreference
import com.addyassist.app.domain.model.PersonalityPreset
import com.addyassist.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    fun completeOnboarding(
        assistantName: String,
        language: LanguagePreference,
        personality: PersonalityPreset,
        onCompleted: () -> Unit
    ) {
        viewModelScope.launch {
            settingsRepository.updateAssistantSettings { current ->
                current.copy(
                    assistantName = assistantName,
                    languagePreference = language,
                    personalityPreset = personality
                )
            }
            settingsRepository.setOnboardingCompleted(true)
            onCompleted()
        }
    }
}

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    var step by remember { mutableIntStateOf(0) }
    var assistantName by remember { mutableStateOf(AssistantSettings.DEFAULT_ASSISTANT_NAME) }
    var selectedLanguage by remember { mutableStateOf(LanguagePreference.AUTO) }
    var selectedPersonality by remember { mutableStateOf(PersonalityPreset.BALANCED) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(2) { index ->
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(if (index == step) 28.dp else 12.dp)
                            .clip(CircleShape)
                            .background(
                                if (index <= step) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                }
            }
            if (step == 1) {
                TextButton(onClick = { step = 0 }) {
                    Text("Back")
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            label = "onboarding_step"
        ) { currentStep ->
            if (currentStep == 0) {
                WelcomeStep()
            } else {
                PersonalizeStep(
                    assistantName = assistantName,
                    onNameChange = {
                        assistantName = it.take(AssistantSettings.MAX_ASSISTANT_NAME_LENGTH)
                    },
                    selectedLanguage = selectedLanguage,
                    onLanguageChange = { selectedLanguage = it },
                    selectedPersonality = selectedPersonality,
                    onPersonalityChange = { selectedPersonality = it }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                if (step == 0) {
                    step = 1
                } else {
                    viewModel.completeOnboarding(
                        assistantName = assistantName,
                        language = selectedLanguage,
                        personality = selectedPersonality,
                        onCompleted = onFinished
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                text = if (step == 0) "Configure Assistant" else "Enter Workspace",
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
}

@Composable
private fun WelcomeStep() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        AddyBrandMark(size = 64.dp)
        Spacer(modifier = Modifier.height(24.dp))
        ProviderStatusPill(label = "Local-First · Offline Demo Ready")
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Meet AddyAssist",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "A calm personal AI agent workspace designed to live on your device—ready for offline use today and provider upgrades when you choose.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(28.dp))

        FeatureHighlightRow(
            icon = Icons.Rounded.Lock,
            title = "Private local storage",
            subtitle = "No required account, tracking, or paid API. Conversations, tasks, and memories stay on your device."
        )
        Spacer(modifier = Modifier.height(16.dp))
        FeatureHighlightRow(
            icon = Icons.Rounded.Translate,
            title = "English, Hindi & Hinglish",
            subtitle = "Built around a modular AI brain specification ready for multilingual conversations."
        )
        Spacer(modifier = Modifier.height(16.dp))
        FeatureHighlightRow(
            icon = Icons.Rounded.RecordVoiceOver,
            title = "Voice & automation ready",
            subtitle = "Architected for in-app voice sessions, reminders, and future Groq / n8n integrations."
        )
    }
}

@Composable
private fun FeatureHighlightRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PersonalizeStep(
    assistantName: String,
    onNameChange: (String) -> Unit,
    selectedLanguage: LanguagePreference,
    onLanguageChange: (LanguagePreference) -> Unit,
    selectedPersonality: PersonalityPreset,
    onPersonalityChange: (PersonalityPreset) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Personalize your assistant",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "You can change these preferences anytime in Settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(24.dp))

        AddySectionLabel("Assistant name")
        OutlinedTextField(
            value = assistantName,
            onValueChange = onNameChange,
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            placeholder = { Text(AssistantSettings.DEFAULT_ASSISTANT_NAME) },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(22.dp))
        AddySectionLabel("Language preference")
        AddySectionCard {
            LanguagePreference.entries.forEachIndexed { index, lang ->
                val isSelected = lang == selectedLanguage
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.surface
                        )
                        .clickable { onLanguageChange(lang) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = lang.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = lang.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                if (index < LanguagePreference.entries.lastIndex) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
        AddySectionLabel("Tone preset")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PersonalityPreset.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { preset ->
                        val isSelected = preset == selectedPersonality
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onPersonalityChange(preset) },
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = preset.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = preset.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
