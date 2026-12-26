package com.addyassist.app.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.addyassist.app.core.common.TimeProvider
import com.addyassist.app.core.designsystem.AddyBrandMark
import com.addyassist.app.core.designsystem.GlassBackdrop
import com.addyassist.app.core.designsystem.LiquidGlassCard
import com.addyassist.app.core.designsystem.LocalIsDarkTheme
import com.addyassist.app.core.designsystem.RichMarkdownView
import com.addyassist.app.data.ai.LocalDemoProvider
import com.addyassist.app.data.local.db.ConversationDao
import com.addyassist.app.data.local.db.ConversationEntity
import com.addyassist.app.data.local.db.MemoryDao
import com.addyassist.app.data.local.db.MessageDao
import com.addyassist.app.data.local.db.MessageEntity
import com.addyassist.app.data.local.db.TaskDao
import com.addyassist.app.data.remote.AddyBackendClient
import com.addyassist.app.data.remote.BackendStreamEvent
import com.addyassist.app.data.remote.RemoteChatMessage
import com.addyassist.app.domain.model.AssistantSettings
import com.addyassist.app.domain.model.MessageChannel
import com.addyassist.app.domain.model.MessageRole
import com.addyassist.app.domain.model.MessageStatus
import com.addyassist.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

data class ChatUiState(
    val conversations: List<ConversationEntity> = emptyList(),
    val activeConversationId: String? = null,
    val messages: List<MessageEntity> = emptyList(),
    val settings: AssistantSettings = AssistantSettings(),
    val backendBaseUrl: String = AssistantSettings.DEFAULT_BACKEND_URL,
    val isStreaming: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChatViewModel @Inject constructor(
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao,
    private val memoryDao: MemoryDao,
    private val taskDao: TaskDao,
    private val settingsRepository: SettingsRepository,
    private val backendClient: AddyBackendClient,
    private val demoProvider: LocalDemoProvider,
    private val timeProvider: TimeProvider
) : ViewModel() {

    private val activeConvId = MutableStateFlow<String?>(null)
    private val isStreaming = MutableStateFlow(false)
    private var generationJob: Job? = null

    private val activeMessages = activeConvId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else messageDao.observeForConversation(id)
    }

    val uiState: StateFlow<ChatUiState> = combine(
        conversationDao.observeAll(),
        activeConvId,
        activeMessages,
        settingsRepository.assistantSettings,
        combine(settingsRepository.userPreferences, isStreaming) { prefs, streaming -> prefs to streaming }
    ) { convs, selectedId, msgs, settings, (prefs, streaming) ->
        val resolvedId = selectedId ?: convs.firstOrNull()?.id
        ChatUiState(
            conversations = convs,
            activeConversationId = resolvedId,
            messages = if (resolvedId == selectedId) msgs else emptyList(),
            settings = settings,
            backendBaseUrl = prefs.backendBaseUrl,
            isStreaming = streaming
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChatUiState())

    init {
        viewModelScope.launch {
            conversationDao.observeAll().collect { list ->
                if (activeConvId.value == null && list.isNotEmpty()) {
                    activeConvId.value = list.first().id
                }
            }
        }
    }

    fun selectConversation(id: String) { activeConvId.value = id }

    fun createNewConversation() {
        viewModelScope.launch {
            val now = timeProvider.nowMillis()
            val id = UUID.randomUUID().toString()
            conversationDao.insert(
                ConversationEntity(
                    id = id,
                    title = "New conversation",
                    activeProviderId = uiState.value.settings.activeProviderId,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
            activeConvId.value = id
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            conversationDao.deleteById(id)
            if (activeConvId.value == id) activeConvId.value = null
        }
    }

    fun clearActiveConversation() {
        val id = activeConvId.value ?: return
        viewModelScope.launch { messageDao.deleteForConversation(id) }
    }

    fun selectMode(providerId: String) {
        viewModelScope.launch {
            settingsRepository.updateAssistantSettings { it.copy(activeProviderId = providerId) }
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        isStreaming.value = false
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || isStreaming.value) return

        generationJob = viewModelScope.launch {
            val now = timeProvider.nowMillis()
            val state = uiState.value
            val convId = activeConvId.value ?: run {
                val newId = UUID.randomUUID().toString()
                conversationDao.insert(
                    ConversationEntity(
                        id = newId,
                        title = text.take(44),
                        activeProviderId = state.settings.activeProviderId,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )
                activeConvId.value = newId
                newId
            }

            val existing = messageDao.getForConversation(convId)
            if (existing.isEmpty()) conversationDao.rename(convId, text.take(44), now)

            val userMsg = MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = convId,
                role = MessageRole.USER,
                content = text,
                sourceChannel = MessageChannel.CHAT,
                status = MessageStatus.COMPLETE,
                createdAtMs = now
            )
            messageDao.insert(userMsg)
            conversationDao.touch(convId, now)

            val assistantId = UUID.randomUUID().toString()
            val modeId = state.settings.activeProviderId
            val useRemote = modeId != AssistantSettings.LOCAL_DEMO_PROVIDER_ID &&
                state.backendBaseUrl.startsWith("https://")

            val placeholder = MessageEntity(
                id = assistantId,
                conversationId = convId,
                role = MessageRole.ASSISTANT,
                content = "",
                sourceChannel = MessageChannel.CHAT,
                providerId = modeId,
                isDemoResponse = !useRemote,
                status = MessageStatus.STREAMING,
                createdAtMs = now + 1
            )
            messageDao.insert(placeholder)
            isStreaming.value = true

            val buffer = StringBuilder()
            try {
                if (useRemote) {
                    val history = (existing + userMsg)
                        .filter { it.status != MessageStatus.ERROR && it.content.isNotBlank() }
                        .takeLast(20)
                        .map {
                            RemoteChatMessage(
                                role = if (it.role == MessageRole.ASSISTANT) "assistant" else "user",
                                content = it.content
                            )
                        }
                    val memories = memoryDao.getActiveSnapshot(12).map { it.category.name to it.content }
                    val tasks = taskDao.getOpenSnapshot(12).map { it.title }

                    backendClient.streamChat(
                        baseUrl = state.backendBaseUrl,
                        settings = state.settings,
                        messages = history,
                        memories = memories,
                        tasks = tasks
                    ).collect { ev ->
                        when (ev) {
                            is BackendStreamEvent.Meta -> Unit
                            is BackendStreamEvent.Delta -> {
                                buffer.append(ev.text)
                                messageDao.insert(placeholder.copy(content = buffer.toString(), status = MessageStatus.STREAMING))
                            }
                            is BackendStreamEvent.Done -> {
                                val finalText = ev.fullText.ifBlank { buffer.toString() }
                                messageDao.insert(
                                    placeholder.copy(
                                        content = finalText,
                                        providerId = ev.provider.ifBlank { modeId },
                                        isDemoResponse = false,
                                        status = MessageStatus.COMPLETE
                                    )
                                )
                            }
                            is BackendStreamEvent.Failed -> {
                                messageDao.insert(
                                    placeholder.copy(
                                        content = ev.message,
                                        status = MessageStatus.ERROR,
                                        errorMessage = ev.message
                                    )
                                )
                            }
                        }
                    }
                } else {
                    demoProvider.streamDemo(text, state.settings.assistantName).collect { chunk ->
                        buffer.append(chunk)
                        messageDao.insert(
                            placeholder.copy(content = buffer.toString(), isDemoResponse = true, status = MessageStatus.STREAMING)
                        )
                    }
                    messageDao.insert(
                        placeholder.copy(content = buffer.toString(), isDemoResponse = true, status = MessageStatus.COMPLETE)
                    )
                }
            } catch (_: CancellationException) {
                messageDao.insert(
                    placeholder.copy(
                        content = buffer.toString().ifBlank { "Stopped." },
                        status = MessageStatus.CANCELLED
                    )
                )
            } finally {
                isStreaming.value = false
                conversationDao.touch(convId, timeProvider.nowMillis())
            }
        }
    }

    fun regenerateLast() {
        val last = uiState.value.messages.lastOrNull() ?: return
        val prevUser = uiState.value.messages.dropLast(1).lastOrNull { it.role == MessageRole.USER } ?: return
        viewModelScope.launch {
            if (last.role == MessageRole.ASSISTANT) {
                messageDao.deleteById(last.id)
                messageDao.deleteById(prevUser.id)
            }
            sendMessage(prevUser.content)
        }
    }
}

private val STARTER_PROMPTS = listOf(
    "Compare top productivity apps with a table & chart",
    "Weather in New Delhi right now",
    "Convert 100 USD to INR",
    "Explain Zero Trust security in Hinglish"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    onOpenVoice: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val isDark = LocalIsDarkTheme.current
    var input by remember { mutableStateOf("") }
    var showThreadsSheet by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.content?.length) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex)
    }

    GlassBackdrop {
        Column(modifier = Modifier.fillMaxSize()) {
            // Floating liquid-glass header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isDark) Color(0x990A1120) else Color(0xB8FFFFFF))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showThreadsSheet = true }) {
                    Icon(Icons.Rounded.Forum, contentDescription = "Chats")
                }

                // Sleek Normal / Pro glass pill
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isDark) Color(0x88162038) else Color(0x202563EB))
                        .border(1.dp, if (isDark) Color(0x2EFFFFFF) else Color(0x40FFFFFF), CircleShape)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(
                        AssistantSettings.NORMAL_MODE_ID to "Normal",
                        AssistantSettings.PRO_MODE_ID to "Pro"
                    ).forEach { (id, label) ->
                        val selected = state.settings.activeProviderId == id
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                                .clickable { viewModel.selectMode(id) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (id == AssistantSettings.PRO_MODE_ID) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (state.messages.isNotEmpty()) {
                    TextButton(onClick = { showClearConfirm = true }) {
                        Text("Clear", style = MaterialTheme.typography.labelMedium)
                    }
                }

                // Prominent Liquid Call Button
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .shadow(8.dp, CircleShape, spotColor = Color(0x550EA5E9))
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF0EA5E9))))
                        .clickable(onClick = onOpenVoice),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Call,
                        contentDescription = "Voice Call",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(onClick = { viewModel.createNewConversation() }) {
                    Icon(Icons.Rounded.Add, contentDescription = "New Chat")
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Messages or Welcome Screen
            Box(modifier = Modifier.weight(1f)) {
                if (state.messages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        AddyBrandMark(size = 72.dp)
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "How can I help today?",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${state.settings.activeModeLabel} Mode · Rich answers, tables, charts & code",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            STARTER_PROMPTS.forEach { prompt ->
                                LiquidGlassCard(
                                    shape = RoundedCornerShape(18.dp),
                                    contentPadding = 14.dp,
                                    onClick = { viewModel.sendMessage(prompt) }
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(state.messages, key = { it.id }) { msg ->
                            ProMessageBubble(
                                msg = msg,
                                isLast = msg.id == state.messages.lastOrNull()?.id,
                                onCopy = { clipboard.setText(AnnotatedString(msg.content)) },
                                onRegenerate = { viewModel.regenerateLast() }
                            )
                        }
                    }
                }
            }

            // Floating Glass Composer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(14.dp, RoundedCornerShape(26.dp), spotColor = Color(0x282563EB))
                        .clip(RoundedCornerShape(26.dp))
                        .background(if (isDark) Color(0xCC11192E) else Color(0xEAFFFFFF))
                        .border(1.dp, if (isDark) Color(0x33FFFFFF) else Color(0xFFFFFFFF), RoundedCornerShape(26.dp))
                        .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Ask ${state.settings.assistantName}...") },
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    if (state.isStreaming) {
                        IconButton(
                            onClick = { viewModel.stopGeneration() },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop", tint = Color.White)
                        }
                    } else {
                        IconButton(
                            onClick = {
                                val t = input
                                input = ""
                                viewModel.sendMessage(t)
                            },
                            enabled = input.isNotBlank(),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (input.isNotBlank()) Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF4338CA)))
                                    else Brush.linearGradient(listOf(Color(0x3394A3B8), Color(0x3394A3B8)))
                                )
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send",
                                tint = if (input.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showThreadsSheet) {
        ModalBottomSheet(onDismissRequest = { showThreadsSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Conversations", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Spacer(modifier = Modifier.height(10.dp))
                if (state.conversations.isEmpty()) {
                    Text("No saved conversations yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 18.dp))
                } else {
                    state.conversations.forEach { conv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.selectConversation(conv.id)
                                    showThreadsSheet = false
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(conv.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear conversation?") },
            text = { Text("All messages in this chat will be permanently removed.") },
            confirmButton = {
                TextButton(onClick = { viewModel.clearActiveConversation(); showClearConfirm = false }) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProMessageBubble(
    msg: MessageEntity,
    isLast: Boolean,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit
) {
    val isUser = msg.role == MessageRole.USER
    val isError = msg.status == MessageStatus.ERROR
    val isDark = LocalIsDarkTheme.current
    val timeStr = remember(msg.createdAtMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.createdAtMs))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            Box(
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .shadow(10.dp, RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp), spotColor = Color(0x402563EB))
                    .clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF4338CA))))
                    .padding(horizontal = 15.dp, vertical = 11.dp)
            ) {
                Column {
                    Text(
                        text = msg.content,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .shadow(if (isDark) 6.dp else 12.dp, RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp), spotColor = Color(0x180F172A))
                    .clip(RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp))
                    .background(
                        when {
                            isError -> Color(0x22DC2626)
                            isDark -> Color(0xC2121B31)
                            else -> Color(0xE8FFFFFF)
                        }
                    )
                    .border(
                        1.dp,
                        when {
                            isError -> Color(0x66DC2626)
                            isDark -> Color(0x2EFFFFFF)
                            else -> Color(0xFFFFFFFF)
                        },
                        RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)
                    )
                    .padding(horizontal = 15.dp, vertical = 12.dp)
            ) {
                Column {
                    if (isError) {
                        Text(msg.content, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    } else if (msg.content.isEmpty() && msg.status == MessageStatus.STREAMING) {
                        Text("Thinking…", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        RichMarkdownView(content = msg.content)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val modeLabel = when {
                            msg.isDemoResponse -> "Offline"
                            msg.providerId == AssistantSettings.GEMINI_PROVIDER_ID -> "Pro"
                            else -> "Normal"
                        }
                        Text(
                            text = "$modeLabel · $timeStr",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (msg.status != MessageStatus.STREAMING) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp).clickable(onClick = onCopy)
                            )
                            if (isLast) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Regenerate",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp).clickable(onClick = onRegenerate)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
