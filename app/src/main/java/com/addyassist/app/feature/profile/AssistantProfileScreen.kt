package com.addyassist.app.feature.profile

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.addyassist.app.BuildConfig
import com.addyassist.app.core.designsystem.AddyBrandMark
import com.addyassist.app.core.designsystem.AddySectionLabel
import com.addyassist.app.core.designsystem.AddySettingRow
import com.addyassist.app.core.designsystem.GlassBackdrop
import com.addyassist.app.core.designsystem.LiquidGlassCard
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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AssistantSettings())
}

private const val PORTFOLIO_URL = "https://anoopdubey.vercel.app"
private const val LINKEDIN_URL = "https://www.linkedin.com/in/anoop-dubey-4a52a5380"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantProfileScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: AssistantProfileViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showPrivacy by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }

    fun openExternal(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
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
                    title = { Text("About AddyAssist") }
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
                AddyBrandMark(size = 86.dp)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = settings.assistantName,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                ProviderStatusPill(label = "Version ${BuildConfig.VERSION_NAME} · ${settings.activeModeLabel} Mode")
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "A calm, intelligent personal assistant designed for deep answers, structured charts & tables, real-time voice conversations, and effortless daily organization.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))
                AddySectionLabel(text = "Developer", modifier = Modifier.fillMaxWidth())
                LiquidGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF4338CA)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Designed & Built by", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Anoop Dubey", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Clean clickable icon buttons (NO raw URL text displayed!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CreatorLinkButton(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.Language,
                            label = "Portfolio",
                            bgBrush = Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF4338CA))),
                            onClick = { openExternal(PORTFOLIO_URL) }
                        )
                        CreatorLinkButton(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.WorkOutline,
                            label = "LinkedIn",
                            bgBrush = Brush.linearGradient(listOf(Color(0xFF0A66C2), Color(0xFF0284C7))),
                            onClick = { openExternal(LINKEDIN_URL) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                AddySectionLabel(text = "Legal & preferences", modifier = Modifier.fillMaxWidth())
                LiquidGlassCard {
                    AddySettingRow(
                        title = "Privacy Policy",
                        subtitle = "Your conversations and preferences stay private",
                        icon = Icons.Rounded.Shield,
                        onClick = { showPrivacy = true }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AddySettingRow(
                        title = "Terms of Use",
                        subtitle = "Responsible usage guidelines",
                        icon = Icons.Rounded.Description,
                        onClick = { showTerms = true }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Open Settings")
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text("Privacy Policy") },
            text = {
                Text(
                    "• Your conversations, tasks, and memories are stored privately on your device.\n" +
                        "• Zero ads, zero tracking, zero hidden background recording.\n" +
                        "• Voice and reminder permissions are requested strictly when you use them."
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text("Close") } }
        )
    }
    if (showTerms) {
        AlertDialog(
            onDismissRequest = { showTerms = false },
            title = { Text("Terms of Use") },
            text = {
                Text(
                    "AddyAssist provides informational AI assistance. It does not replace certified medical, legal, or financial advice. Avoid storing sensitive passwords or financial secrets inside chats or memories."
                )
            },
            confirmButton = { TextButton(onClick = { showTerms = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun CreatorLinkButton(
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    bgBrush: Brush,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgBrush)
            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
    }
}
