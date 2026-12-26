package com.addyassist.app.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.addyassist.app.core.common.GreetingHelper
import com.addyassist.app.core.common.TimeProvider
import com.addyassist.app.core.designsystem.AddyBrandMark
import com.addyassist.app.core.designsystem.AddySectionLabel
import com.addyassist.app.core.designsystem.AddySettingRow
import com.addyassist.app.core.designsystem.GlassBackdrop
import com.addyassist.app.core.designsystem.LiquidGlassCard
import com.addyassist.app.core.designsystem.LocalIsDarkTheme
import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.model.DashboardCounts
import com.addyassist.app.domain.repository.DashboardRepository
import com.addyassist.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    val greeting: String = "Welcome",
    val settings: AssistantSettings = AssistantSettings(),
    val counts: DashboardCounts = DashboardCounts()
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    dashboardRepository: DashboardRepository,
    timeProvider: TimeProvider
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        settingsRepository.assistantSettings,
        dashboardRepository.observeCounts()
    ) { settings, counts ->
        DashboardUiState(
            greeting = GreetingHelper.timeOfDayGreeting(timeProvider.localDateTime().hour),
            settings = settings,
            counts = counts
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(
            greeting = GreetingHelper.timeOfDayGreeting(timeProvider.localDateTime().hour)
        )
    )

    fun setMode(providerId: String) {
        viewModelScope.launch {
            settingsRepository.updateAssistantSettings { it.copy(activeProviderId = providerId) }
        }
    }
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
    val isDark = LocalIsDarkTheme.current

    GlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AddyBrandMark(size = 42.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.settings.assistantName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${state.settings.activeModeLabel} Mode · Ready",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color(0x88162038) else Color(0xD9FFFFFF))
                        .border(1.dp, if (isDark) Color(0x28FFFFFF) else Color(0xFFFFFFFF), CircleShape)
                        .clickable(onClick = onOpenSettings),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Hero greeting
            Text(
                text = state.greeting,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Your intelligent workspace for deep answers, live voice calls, insights, and daily focus.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Normal / Pro Liquid Glass Mode Switcher
            LiquidGlassCard(
                shape = CircleShape,
                contentPadding = 4.dp
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        Triple(AssistantSettings.NORMAL_MODE_ID, "Normal", "Fast everyday"),
                        Triple(AssistantSettings.PRO_MODE_ID, "Pro", "Deep reasoning")
                    ).forEach { (id, label, sub) ->
                        val selected = state.settings.activeProviderId == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(
                                    if (selected) {
                                        Brush.horizontalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                if (isDark) Color(0xFF818CF8) else Color(0xFF4338CA)
                                            )
                                        )
                                    } else {
                                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                    }
                                )
                                .clickable { viewModel.setMode(id) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (id == AssistantSettings.PRO_MODE_ID) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                        color = if (selected) Color.White.copy(alpha = 0.85f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Primary CTAs — Prominent Call & Chat Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .shadow(16.dp, RoundedCornerShape(24.dp), spotColor = Color(0x552563EB))
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF2563EB), Color(0xFF4338CA))
                            )
                        )
                        .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(24.dp))
                        .clickable(onClick = onOpenChat)
                        .padding(18.dp)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x2EFFFFFF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "Start Chat",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "Tables, charts & code",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .shadow(16.dp, RoundedCornerShape(24.dp), spotColor = Color(0x440EA5E9))
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0284C7), Color(0xFF0EA5E9))
                            )
                        )
                        .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(24.dp))
                        .clickable(onClick = onOpenVoice)
                        .padding(18.dp)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x2EFFFFFF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "Voice Call",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "Bold male live voice",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Activity Overview (Real counts)
            AddySectionLabel("Your activity")
            LiquidGlassCard {
                Row(modifier = Modifier.fillMaxWidth()) {
                    MetricItem(Modifier.weight(1f), state.counts.conversationCount, "Chats", onOpenChat)
                    MetricItem(Modifier.weight(1f), state.counts.openTaskCount, "Tasks", onOpenTasks)
                    MetricItem(Modifier.weight(1f), state.counts.memoryCount, "Memories", onOpenMemory)
                    MetricItem(Modifier.weight(1f), state.counts.voiceSessionCount, "Calls", onOpenVoice)
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            AddySectionLabel("Explore & customize")
            LiquidGlassCard {
                AddySettingRow(
                    title = "Live World Hub",
                    subtitle = "Weather, rates, news, facts & insights",
                    icon = Icons.Rounded.Explore,
                    onClick = onOpenLive
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Tasks & Reminders",
                    subtitle = "Smart scheduling with timely alerts",
                    icon = Icons.Rounded.CheckCircleOutline,
                    onClick = onOpenTasks
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "Personal Memory",
                    subtitle = "Preferences AddyAssist remembers for you",
                    icon = Icons.Rounded.Psychology,
                    onClick = onOpenMemory
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AddySettingRow(
                    title = "About & Credits",
                    subtitle = "Creator links, privacy & terms",
                    icon = Icons.Rounded.Info,
                    onClick = onOpenProfile
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MetricItem(
    modifier: Modifier,
    value: Int,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
