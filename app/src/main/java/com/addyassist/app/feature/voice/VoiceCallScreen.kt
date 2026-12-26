package com.addyassist.app.feature.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.addyassist.app.R
import com.addyassist.app.core.common.TimeProvider
import com.addyassist.app.data.ai.LocalDemoProvider
import com.addyassist.app.data.local.db.VoiceSessionDao
import com.addyassist.app.data.local.db.VoiceSessionEntity
import com.addyassist.app.data.remote.AddyBackendClient
import com.addyassist.app.data.remote.RemoteChatMessage
import com.addyassist.app.data.voice.BoldMaleVoiceOptimizer
import com.addyassist.app.data.voice.VoiceStylePreset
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
    val backendBaseUrl: String = AssistantSettings.DEFAULT_BACKEND_URL
)

@HiltViewModel
class VoiceViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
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

    fun applyVoicePreset(preset: VoiceStylePreset) {
        viewModelScope.launch {
            settingsRepository.updateAssistantSettings {
                it.copy(voicePitch = preset.pitch, voiceSpeechRate = preset.rate)
            }
        }
    }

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
                val msg = err.message ?: "Unable to connect right now."
                msg to msg
            }
        } else {
            val reply = demoProvider.generateDemoReply(text, current.settings.assistantName)
            reply to reply.replace(Regex("[*`#]+"), "")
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
    var statusLabel by remember { mutableStateOf("Tap the orb to speak") }
    var isListening by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var isThinking by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var rmsScale by remember { mutableFloatStateOf(1f) }
    var activePreset by remember { mutableStateOf(VoiceStylePreset.BOLD_MALE) }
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
        statusLabel = if (granted) "Ready — tap orb to speak" else "Mic permission needed. Type below."
    }

    val tts = remember {
        var holder: TextToSpeech? = null
        holder = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                holder?.let {
                    BoldMaleVoiceOptimizer.applyBestBoldMaleVoice(
                        tts = it,
                        localeTag = voiceState.settings.voiceLocaleTag,
                        pitch = voiceState.settings.voicePitch,
                        rate = voiceState.settings.voiceSpeechRate
                    )
                }
            }
        }
        holder
    }

    val sttAvailable = remember { SpeechRecognizer.isRecognitionAvailable(ctx) }
    val recognizer = remember {
        if (sttAvailable) SpeechRecognizer.createSpeechRecognizer(ctx) else null
    }

    val pulseTransition = rememberInfiniteTransition(label = "orb_pulse")
    val ambientPulse by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    fun speakOut(speakable: String) {
        BoldMaleVoiceOptimizer.applyBestBoldMaleVoice(
            tts = tts,
            localeTag = voiceState.settings.voiceLocaleTag,
            pitch = voiceState.settings.voicePitch,
            rate = voiceState.settings.voiceSpeechRate
        )
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                isSpeaking = true
                statusLabel = "Speaking…"
            }
            override fun onDone(utteranceId: String?) {
                isSpeaking = false
                statusLabel = "Tap orb to reply"
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                isSpeaking = false
                statusLabel = "Tap orb to speak"
            }
        })
        tts.speak(speakable, TextToSpeech.QUEUE_FLUSH, null, "addy_bold_${System.currentTimeMillis()}")
    }

    fun handleTurn(spoken: String) {
        if (spoken.isBlank()) return
        transcript = spoken
        isThinking = true
        statusLabel = "Thinking…"
        scope.launch {
            val (display, speakable) = viewModel.processVoiceTurn(spoken)
            isThinking = false
            replyText = display
            if (voiceState.settings.voiceAutoSpeak && !isMuted) {
                speakOut(speakable)
            } else {
                statusLabel = "Tap orb to speak"
            }
        }
    }

    DisposableEffect(Unit) {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { statusLabel = "Listening…" }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                rmsScale = (1f + (rmsdB.coerceIn(0f, 10f) / 36f))
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
                rmsScale = 1f
            }
            override fun onError(error: Int) {
                isListening = false
                rmsScale = 1f
                statusLabel = "Didn't catch that. Tap orb to try again."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                rmsScale = 1f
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

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF050811))) {
        Image(
            painter = painterResource(id = R.drawable.bg_voice_call),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0x40050811), Color(0x22050811), Color(0xCC050811))))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top call header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = voiceState.settings.assistantName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = "${voiceState.settings.activeModeLabel} · ${activePreset.displayName} Voice",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF93C5FD)
                    )
                }
                Text(
                    text = timerText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = Color(0xFFCBD5E1),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x441E293B))
                        .border(1.dp, Color(0x33FFFFFF), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Multi-ring Animated Voice Orb
            val orbScale = when {
                isListening -> rmsScale
                isSpeaking || isThinking -> ambientPulse * 0.94f
                else -> 1f
            }
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(230.dp)) {
                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .scale(if (isListening || isSpeaking) ambientPulse else 1.02f)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    if (isSpeaking) Color(0x4438BDF8) else Color(0x442563EB),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(168.dp)
                        .scale(orbScale)
                        .clip(CircleShape)
                        .border(1.5.dp, Color(0x5593C5FD), CircleShape)
                        .background(Color(0x220EA5E9))
                )
                Box(
                    modifier = Modifier
                        .size(134.dp)
                        .scale(orbScale)
                        .shadow(24.dp, CircleShape, spotColor = Color(0xAA2563EB))
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                if (isSpeaking) listOf(Color(0xFF0284C7), Color(0xFF38BDF8))
                                else if (isListening) listOf(Color(0xFF2563EB), Color(0xFF4F46E5))
                                else listOf(Color(0xFF1E3A8A), Color(0xFF2563EB))
                            )
                        )
                        .border(1.5.dp, Color(0x88FFFFFF), CircleShape)
                        .clickable {
                            if (!hasAudioPermission) {
                                permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else if (recognizer != null) {
                                tts.stop()
                                isSpeaking = false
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
                        imageVector = when {
                            isSpeaking -> Icons.AutoMirrored.Rounded.VolumeUp
                            isListening -> Icons.Rounded.GraphicEq
                            else -> Icons.Rounded.Mic
                        },
                        contentDescription = "Speak",
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFF93C5FD)
            )

            // Live captions
            if (transcript.isNotBlank() || replyText.isNotBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0x8811192E))
                        .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (transcript.isNotBlank()) {
                        Text("“$transcript”", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    }
                    if (replyText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(replyText, color = Color.White, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp), textAlign = TextAlign.Center)
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Voice Style Quick Switcher (Bold Male default!)
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x8811192E))
                    .border(1.dp, Color(0x28FFFFFF), CircleShape)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VoiceStylePreset.entries.forEach { preset ->
                    val selected = activePreset == preset
                    Text(
                        text = preset.displayName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) Color.White else Color(0xFF94A3B8),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) Color(0xFF2563EB) else Color.Transparent)
                            .clickable {
                                activePreset = preset
                                viewModel.applyVoicePreset(preset)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Typed fallback
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0x9911192E))
                    .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(24.dp))
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = typedFallback,
                    onValueChange = { typedFallback = it },
                    placeholder = { Text("Type a turn…", color = Color(0xFF94A3B8)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val t = typedFallback
                        typedFallback = ""
                        handleTurn(t)
                    }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = Color(0xFF60A5FA))
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Bottom call action bar
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(if (isMuted) Color(0x44F59E0B) else Color(0x881E293B))
                        .border(1.dp, Color(0x33FFFFFF), CircleShape)
                        .clickable {
                            isMuted = !isMuted
                            if (isMuted) {
                                recognizer?.cancel()
                                tts.stop()
                                isListening = false
                                isSpeaking = false
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = "Mute",
                        tint = if (isMuted) Color(0xFFFCD34D) else Color.White
                    )
                }

                Box(
                    modifier = Modifier
                        .height(58.dp)
                        .shadow(16.dp, CircleShape, spotColor = Color(0x88DC2626))
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(Color(0xFFDC2626), Color(0xFFB91C1C))))
                        .clickable(onClick = onBack)
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CallEnd, contentDescription = "End Call", tint = Color.White)
                        Text("End Call", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
