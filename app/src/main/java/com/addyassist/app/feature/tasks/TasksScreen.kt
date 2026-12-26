package com.addyassist.app.feature.tasks

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.addyassist.app.core.common.TimeProvider
import com.addyassist.app.core.designsystem.AddySectionCard
import com.addyassist.app.data.local.db.ReminderDao
import com.addyassist.app.data.local.db.ReminderEntity
import com.addyassist.app.data.local.db.TaskDao
import com.addyassist.app.data.local.db.TaskEntity
import com.addyassist.app.data.notification.ReminderScheduler
import com.addyassist.app.data.remote.AddyBackendClient
import com.addyassist.app.domain.model.TaskPriority
import com.addyassist.app.domain.model.TaskStatus
import com.addyassist.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

data class TasksUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val notice: String? = null
)

@HiltViewModel
class TasksViewModel @Inject constructor(
    private val taskDao: TaskDao,
    private val reminderDao: ReminderDao,
    private val reminderScheduler: ReminderScheduler,
    private val backendClient: AddyBackendClient,
    private val settingsRepository: SettingsRepository,
    private val timeProvider: TimeProvider
) : ViewModel() {

    private val noticeFlow = MutableStateFlow<String?>(null)
    private var backendUrl = ""
    private var providerId = "local_demo"

    val uiState = combine(taskDao.observeAll(), noticeFlow) { tasks, notice ->
        TasksUiState(tasks, notice)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TasksUiState())

    init {
        viewModelScope.launch {
            settingsRepository.userPreferences.collect { backendUrl = it.backendBaseUrl }
        }
        viewModelScope.launch {
            settingsRepository.assistantSettings.collect { providerId = it.activeProviderId }
        }
    }

    fun addTask(rawInput: String, notificationsAllowed: Boolean) {
        val text = rawInput.trim()
        if (text.isEmpty()) return

        viewModelScope.launch {
            val now = timeProvider.nowMillis()
            var title = text
            var priority = TaskPriority.NORMAL
            var category = "GENERAL"
            var dueAtMs: Long? = null

            if (backendUrl.startsWith("https://")) {
                backendClient.extractTaskRemote(backendUrl, text, providerId).onSuccess { extracted ->
                    title = extracted.title
                    priority = runCatching { TaskPriority.valueOf(extracted.priority) }.getOrDefault(TaskPriority.NORMAL)
                    category = extracted.category
                    dueAtMs = extracted.dueIso?.let { iso -> runCatching { Instant.parse(iso).toEpochMilli() }.getOrNull() }
                }
            } else {
                // Local offline heuristic for common English/Hinglish keywords
                val lower = text.lowercase()
                if (lower.contains("urgent") || lower.contains("abhi")) priority = TaskPriority.URGENT
                else if (lower.contains("important") || lower.contains("zaroori")) priority = TaskPriority.HIGH
                if (lower.contains("security") || lower.contains("cyber")) category = "SECURITY"
                if (lower.contains("tomorrow") || lower.contains("kal")) {
                    dueAtMs = now + 24 * 60 * 60 * 1000L
                }
            }

            val taskId = UUID.randomUUID().toString()
            taskDao.upsert(
                TaskEntity(
                    id = taskId,
                    title = title,
                    category = category,
                    priority = priority,
                    status = TaskStatus.PENDING,
                    dueAtMs = dueAtMs,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )

            if (dueAtMs != null && dueAtMs!! > now) {
                val notifId = (now % 1_000_000L).toInt()
                val scheduled = if (notificationsAllowed) {
                    reminderScheduler.scheduleInexact(notifId, "AddyAssist Reminder", title, dueAtMs!!)
                } else false
                reminderDao.upsert(
                    ReminderEntity(
                        id = UUID.randomUUID().toString(),
                        taskId = taskId,
                        title = title,
                        triggerAtMs = dueAtMs!!,
                        notificationId = notifId,
                        createdAtMs = now,
                        updatedAtMs = now
                    )
                )
                noticeFlow.value = if (scheduled) "Task saved & reminder scheduled." else "Task saved. Grant notification permission for alerts."
            } else {
                noticeFlow.value = "Task saved locally ($category · ${priority.displayName})."
            }
        }
    }

    fun toggleComplete(task: TaskEntity) {
        viewModelScope.launch {
            val now = timeProvider.nowMillis()
            val nextStatus = if (task.status == TaskStatus.COMPLETED) TaskStatus.PENDING else TaskStatus.COMPLETED
            taskDao.upsert(
                task.copy(
                    status = nextStatus,
                    completedAtMs = if (nextStatus == TaskStatus.COMPLETED) now else null,
                    updatedAtMs = now
                )
            )
        }
    }

    fun deleteTask(id: String) {
        viewModelScope.launch { taskDao.deleteById(id) }
    }
}

@Composable
fun TasksScreen(
    viewModel: TasksViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var input by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("open") }

    var hasNotifPerm by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasNotifPerm = granted }

    val filtered = state.tasks.filter {
        when (filter) {
            "open" -> it.status != TaskStatus.COMPLETED
            "done" -> it.status == TaskStatus.COMPLETED
            else -> true
        }
    }

    com.addyassist.app.core.designsystem.GlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
        Text("Tasks & Reminders", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Supports English & Hinglish (e.g., “Kal subah review cybersecurity research”).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Add task or reminder...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    val t = input
                    input = ""
                    viewModel.addTask(t, hasNotifPerm)
                },
                enabled = input.isNotBlank()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add task", tint = MaterialTheme.colorScheme.primary)
            }
        }

        state.notice?.let { msg ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("open" to "Open", "all" to "All", "done" to "Done").forEach { (id, label) ->
                FilterChip(
                    selected = filter == id,
                    onClick = { filter = id },
                    label = { Text(label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        if (filtered.isEmpty()) {
            AddySectionCard {
                Text(
                    "No tasks here yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filtered, key = { it.id }) { task ->
                    val done = task.status == TaskStatus.COMPLETED
                    AddySectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Toggle done",
                                tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable { viewModel.toggleComplete(task) }
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (done) TextDecoration.LineThrough else null
                                    )
                                )
                                val meta = buildString {
                                    append(task.category)
                                    append(" · ")
                                    append(task.priority.displayName)
                                    task.dueAtMs?.let {
                                        append(" · ")
                                        append(SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(it)))
                                    }
                                }
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.deleteTask(task.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
