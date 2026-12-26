package com.addyassist.app.feature.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.addyassist.app.core.common.TimeProvider
import com.addyassist.app.core.designsystem.ProviderStatusPill
import com.addyassist.app.data.ai.LocalDemoProvider
import com.addyassist.app.data.local.db.VoiceSessionDao
import com.addyassist.app.data.local.db.VoiceSessionEntity
import com.addyassist.app.data.remote.AddyBackendClient
import com.addyassist.app.data.remote.RemoteChatMessage
import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.model.VoiceSessionDirection
import com.addyassist.app.domain.model.VoiceSessionState
import com.addyassist.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

data class VoiceSettingsState(
    val settings: AssistantSettings = AssistantSettings(),
    val backendBaseUrl: String = ""
)

@HiltViewModel
class VoiceViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val voiceSessionDao: VoiceSessionDao,
    private val backendClient: AddyBackendClient,
    private val demoProvider: LocalDemoProvider,
    private val timeProvider: TimeProvider
) : ViewModel() {

    val state = combine(
        settingsRepository.assistantSettings,
        settingsRepository.userPreferences
    ) { s, p -> VoiceSettingsState(s, p.backendBaseUrl) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VoiceSettingsState())

    suspend fun processVoiceTurn(text: String): Pair<String, String> {
        val current = state.value
        val useRemote = current.settings.activeProviderId != AssistantSettings.LOCAL_DEMO_PROVIDER_ID &&
            current.backendBaseUrl.startsWith("https://")
        return if (useRemote) {
            backendClient.voiceTurn(
                baseUrl = current.backendBaseUrl,
                settings = current.settings,
                messages = listOf(RemoteChatMessage("user", text))
            ).getOrElse { err ->
                val msg = err.message ?: "Voice request failed."
                msg to msg
            }
        } else {
            val reply = demoProvider.generateDemoReply(text, current.settings.assistantName)
            val clean = reply.replace(Regex("[*`#]+"), "")
            reply to clean
        }
    }

    fun recordSessionEnd(startedAtMs: Long, durationSec: Int, summary: String?) {
        viewModelScope.launch {
            voiceSessionDao.upsert(
                VoiceSessionEntity(
                    id = UUID.randomUUID().toString(),
                    direction = VoiceSessionDirection.OUTGOING_USER,
                    state = VoiceSessionState.ENDED,
                    startedAtMs = startedAtMs,
                    endedAtMs = timeProvider.nowMillis(),
                    durationSeconds = durationSec,
                    providerId = state.value.settings.activeProviderId,
                    isDemoMode = state.value.settings.activeProviderId == AssistantSettings.LOCAL_DEMO_PROVIDER_ID,
                    transcriptSummary = summary?.take(200)
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceCallScreen(
    onBack: () -> Unit,
    viewModel: VoiceViewModel = hiltViewModel()
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val voiceState by viewModel.state.collectAsStateWithLifecycle()

    val startedAtMs = remember { System.currentTimeMillis() }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var statusLabel by remember { mutableStateOf("Tap microphone to speak") }
    var isListening by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var transcript by remember { mutableStateOf("") }
    var replyText by remember { mutableStateOf("") }
    var typedFallback by remember { mutableStateOf("") }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        statusLabel = if (granted) "Ready — tap mic to speak" else "Mic permission denied. Type below."
    }

    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val tag = voiceState.settings.voiceLocaleTag
                instance?.language = Locale.forLanguageTag(tag)
            }
        }
        instance
    }

    val sttAvailable = remember { SpeechRecognizer.isRecognitionAvailable(ctx) }
    val recognizer = remember {
        if (sttAvailable) SpeechRecognizer.createSpeechRecognizer(ctx) else null
    }

    fun handleTurn(spoken: String) {
        if (spoken.isBlank()) return
        transcript = spoken
        statusLabel = "Thinking..."
        scope.launch {
            val (display, speakable) = viewModel.processVoiceTurn(spoken)
            replyText = display
            if (voiceState.settings.voiceAutoSpeak && !isMuted) {
                isSpeaking = true
                statusLabel = "Speaking..."
                tts.setSpeechRate(voiceState.settings.voiceSpeechRate)
                tts.setPitch(voiceState.settings.voicePitch)
                tts.speak(speakable, TextToSpeech.QUEUE_FLUSH, null, "addy_turn")
                delay(1500)
                isSpeaking = false
                statusLabel = "Tap mic to speak again"
            } else {
                statusLabel = "Tap mic to speak"
            }
        }
    }

    DisposableEffect(Unit) {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { statusLabel = "Listening..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) {
                isListening = false
                statusLabel = "Didn't catch that (code $error). Tap mic to retry."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) handleTurn(text)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) transcript = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            recognizer?.destroy()
            tts.stop()
            tts.shutdown()
            viewModel.recordSessionEnd(startedAtMs, elapsedSec, transcript.ifBlank { null })
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            elapsedSec++
        }
    }

    val timerText = String.format(Locale.US, "%02d:%02d", elapsedSec / 60, elapsedSec % 60)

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
                title = { Text("${voiceState.settings.assistantName} · Voice") },
                actions = {
                    Text(
                        text = timerText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(end = 16.dp)
                    )
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ProviderStatusPill(
                label = "In-App Voice · ${voiceState.settings.activeProviderLabel}"
            )
            if (!sttAvailable) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "SpeechRecognizer unavailable on this device. Use typed input below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(128.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isListening -> MaterialTheme.colorScheme.primaryContainer
                            isSpeaking -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                    .clickable {
                        if (!hasAudioPermission) {
                            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else if (recognizer != null) {
                            tts.stop()
                            if (isListening) {
                                recognizer.stopListening()
                                isListening = false
                            } else {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceState.settings.voiceLocaleTag)
                                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                                }
                                isListening = true
                                recognizer.startListening(intent)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Rounded.VolumeUp else Icons.Rounded.Mic,
                    contentDescription = "Speak",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(text = statusLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            if (transcript.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text("You: \"$transcript\"", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            if (replyText.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(replyText, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = typedFallback,
                    onValueChange = { typedFallback = it },
                    placeholder = { Text("Or type a voice turn...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val t = typedFallback
                        typedFallback = ""
                        handleTurn(t)
                    }
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = "Send")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        isMuted = !isMuted
                        if (isMuted) {
                            recognizer?.cancel()
                            tts.stop()
                            isListening = false
                        }
                    },
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic, contentDescription = "Mute")
                }
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFB3261E))
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = "End", tint = Color.White)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
    }
}
