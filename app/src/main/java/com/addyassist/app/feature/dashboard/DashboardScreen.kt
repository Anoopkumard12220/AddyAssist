package com.addyassist.app.feature.dashboard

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.addyassist.app.core.common.GreetingHelper
import com.addyassist.app.core.common.TimeProvider
import com.addyassist.app.core.designsystem.AddyBrandMark
import com.addyassist.app.core.designsystem.AddySectionCard
import com.addyassist.app.core.designsystem.AddySectionLabel
import com.addyassist.app.core.designsystem.AddySettingRow
import com.addyassist.app.core.designsystem.ProviderStatusPill
import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.model.DashboardCounts
import com.addyassist.app.domain.repository.DashboardRepository
import com.addyassist.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class DashboardUiState(
    val greeting: String = "Welcome",
    val settings: AssistantSettings = AssistantSettings(),
    val backendBaseUrl: String = "",
    val counts: DashboardCounts = DashboardCounts()
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    dashboardRepository: DashboardRepository,
    timeProvider: TimeProvider
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        settingsRepository.assistantSettings,
        settingsRepository.userPreferences,
        dashboardRepository.observeCounts()
    ) { settings, prefs, counts ->
        DashboardUiState(
            greeting = GreetingHelper.timeOfDayGreeting(timeProvider.localDateTime().hour),
            settings = settings,
            backendBaseUrl = prefs.backendBaseUrl,
            counts = counts
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(
            greeting = GreetingHelper.timeOfDayGreeting(timeProvider.localDateTime().hour)
        )
    )
}

@Composable
fun DashboardScreen(
    onOpenChat: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hasBackend = state.backendBaseUrl.startsWith("https://")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AddyBrandMark(size = 38.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.settings.assistantName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${state.settings.personalityPreset.displayName} · ${state.settings.languagePreference.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = state.greeting,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        ProviderStatusPill(
            label = if (hasBackend) "${state.settings.activeProviderLabel} · Backend Configured"
            else "${state.settings.activeProviderLabel} · Local Mode"
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (hasBackend) "Connected to your Vercel backend. API keys stay strictly server-side."
            else "Set your deployed Vercel URL in Settings to enable Groq, Gemini & 10 live public APIs.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(22.dp))

        AddySectionLabel("Workspace")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PrimaryActionCard(
                modifier = Modifier.weight(1f),
                title = "Chat",
                subtitle = "Demo · Groq · Gemini",
                icon = Icons.Rounded.ChatBubbleOutline,
                highlighted = true,
                onClick = onOpenChat
            )
            PrimaryActionCard(
                modifier = Modifier.weight(1f),
                title = "Voice Call",
                subtitle = "Native STT & TTS",
                icon = Icons.Rounded.MicNone,
                highlighted = false,
                onClick = onOpenVoice
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        AddySectionLabel("Local database status")
        AddySectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CountCell(modifier = Modifier.weight(1f), value = state.counts.conversationCount, label = "Threads", onClick = onOpenChat)
                CountCell(modifier = Modifier.weight(1f), value = state.counts.openTaskCount, label = "Open tasks", onClick = onOpenTasks)
                CountCell(modifier = Modifier.weight(1f), value = state.counts.memoryCount, label = "Memories", onClick = onOpenMemory)
                CountCell(modifier = Modifier.weight(1f), value = state.counts.voiceSessionCount, label = "Voice logs", onClick = onOpenVoice)
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        AddySectionLabel("Tools & configuration")
        AddySectionCard {
            AddySettingRow(
                title = "Live Public API Hub",
                subtitle = "Weather, Wikipedia, FX, Crypto, Tech News & more",
                icon = Icons.Rounded.Explore,
                onClick = onOpenLive
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            AddySettingRow(
                title = "Assistant Profile",
                subtitle = "Identity, personality, language & prompt asset",
                icon = Icons.Rounded.Psychology,
                onClick = onOpenProfile
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            AddySettingRow(
                title = "Tasks & Reminders",
                subtitle = "Local Room tasks + scheduled notifications",
                icon = Icons.Rounded.CheckCircleOutline,
                onClick = onOpenTasks
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            AddySettingRow(
                title = "Backend, AI Provider & Settings",
                subtitle = "Vercel URL, Keystore token, theme & voice",
                icon = Icons.Rounded.Tune,
                onClick = onOpenSettings
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun PrimaryActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = if (highlighted) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surface,
        border = if (highlighted) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (highlighted) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (highlighted) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CountCell(
    value: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
