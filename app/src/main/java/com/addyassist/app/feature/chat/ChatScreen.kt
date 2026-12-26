package com.addyassist.app.feature.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.addyassist.app.core.common.TimeProvider
import com.addyassist.app.core.designsystem.AddyBrandMark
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
    val backendBaseUrl: String = "",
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

    fun selectConversation(id: String) {
        activeConvId.value = id
    }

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

    fun renameConversation(id: String, title: String) {
        val clean = title.trim().take(60)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            conversationDao.rename(id, clean, timeProvider.nowMillis())
        }
    }

    fun selectProvider(providerId: String) {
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
                        title = text.take(42),
                        activeProviderId = state.settings.activeProviderId,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )
                activeConvId.value = newId
                newId
            }

            val existing = messageDao.getForConversation(convId)
            if (existing.isEmpty()) {
                conversationDao.rename(convId, text.take(42), now)
            }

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
            val providerId = state.settings.activeProviderId
            val useRemote = providerId != AssistantSettings.LOCAL_DEMO_PROVIDER_ID &&
                state.backendBaseUrl.startsWith("https://")

            val placeholder = MessageEntity(
                id = assistantId,
                conversationId = convId,
                role = MessageRole.ASSISTANT,
                content = "",
                sourceChannel = MessageChannel.CHAT,
                providerId = providerId,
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
                                        providerId = ev.provider.ifBlank { providerId },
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
                } else if (providerId != AssistantSettings.LOCAL_DEMO_PROVIDER_ID) {
                    val err = "Backend URL is not configured yet. Open Settings → Backend Server to enter your deployed Vercel https:// URL, or switch to Local Demo."
                    messageDao.insert(placeholder.copy(content = err, status = MessageStatus.ERROR, errorMessage = err))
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
            } catch (e: kotlinx.coroutines.CancellationException) {
                messageDao.insert(
                    placeholder.copy(
                        content = buffer.toString().ifBlank { "Generation stopped." },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    onOpenVoice: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    var input by remember { mutableStateOf("") }
    var showThreadsSheet by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.content?.length) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header with thread switcher & provider selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { showThreadsSheet = true }) {
                Icon(Icons.Rounded.Forum, contentDescription = "Conversations")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.conversations.firstOrNull { it.id == state.activeConversationId }?.title
                        ?: state.settings.assistantName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.settings.activeProviderLabel}${if (state.settings.activeProviderId == AssistantSettings.LOCAL_DEMO_PROVIDER_ID) " · Offline" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onOpenVoice) {
                Icon(Icons.Rounded.MicNone, contentDescription = "Voice Call")
            }
            IconButton(onClick = { viewModel.createNewConversation() }) {
                Icon(Icons.Rounded.Add, contentDescription = "New Chat")
            }
        }

        // Provider switching strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                AssistantSettings.LOCAL_DEMO_PROVIDER_ID to "Demo",
                AssistantSettings.GROQ_PROVIDER_ID to "Groq",
                AssistantSettings.GEMINI_PROVIDER_ID to "Gemini"
            ).forEach { (id, label) ->
                FilterChip(
                    selected = state.settings.activeProviderId == id,
                    onClick = { viewModel.selectProvider(id) },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            if (state.messages.isNotEmpty()) {
                TextButton(onClick = { showClearConfirm = true }) {
                    Text("Clear", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Messages Timeline
        Box(modifier = Modifier.weight(1f)) {
            if (state.messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AddyBrandMark(size = 56.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Start a conversation",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Switch between Offline Demo, Groq, and Google Gemini anytime above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.messages, key = { it.id }) { msg ->
                        MessageBubble(
                            msg = msg,
                            isLast = msg.id == state.messages.lastOrNull()?.id,
                            onCopy = { clipboard.setText(AnnotatedString(msg.content)) },
                            onRegenerate = { viewModel.regenerateLast() }
                        )
                    }
                }
            }
        }

        // Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Message ${state.settings.assistantName}...") },
                        maxLines = 4,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f)
                    )
                    if (state.isStreaming) {
                        IconButton(
                            onClick = { viewModel.stopGeneration() },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop", tint = MaterialTheme.colorScheme.onError)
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
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (input.isNotBlank()) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        ) {
                            Icon(
                                Icons.Rounded.Send,
                                contentDescription = "Send",
                                tint = if (input.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showThreadsSheet) {
        ModalBottomSheet(onDismissRequest = { showThreadsSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Conversations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(10.dp))
                if (state.conversations.isEmpty()) {
                    Text("No saved threads yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
                } else {
                    state.conversations.forEach { conv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable {
                                    viewModel.selectConversation(conv.id)
                                    showThreadsSheet = false
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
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
            text = { Text("All messages in this thread will be deleted permanently.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearActiveConversation()
                    showClearConfirm = false
                }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MessageBubble(
    msg: MessageEntity,
    isLast: Boolean,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit
) {
    val isUser = msg.role == MessageRole.USER
    val isError = msg.status == MessageStatus.ERROR
    val timeStr = remember(msg.createdAtMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.createdAtMs))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = RoundedCornerShape(16.dp),
            color = when {
                isUser -> MaterialTheme.colorScheme.primary
                isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                else -> MaterialTheme.colorScheme.surface
            },
            border = if (isUser) null else BorderStroke(
                1.dp,
                if (isError) MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text = msg.content.ifEmpty { if (msg.status == MessageStatus.STREAMING) "Thinking…" else "" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        isUser -> MaterialTheme.colorScheme.onPrimary
                        isError -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = buildString {
                            if (msg.sourceChannel == MessageChannel.VOICE) append("VOICE · ")
                            if (msg.isDemoResponse) append("DEMO · ")
                            else if (!isUser && !msg.providerId.isNullOrBlank()) append("${msg.providerId.uppercase()} · ")
                            append(timeStr)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isUser && msg.status != MessageStatus.STREAMING) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable(onClick = onCopy)
                        )
                        if (isLast) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Regenerate",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable(onClick = onRegenerate)
                            )
                        }
                    }
                }
            }
        }
    }
}
