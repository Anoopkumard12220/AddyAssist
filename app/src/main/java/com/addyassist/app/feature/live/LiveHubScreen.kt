package com.addyassist.app.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.addyassist.app.core.designsystem.AddySectionCard
import com.addyassist.app.core.designsystem.ProviderStatusPill
import com.addyassist.app.data.remote.AddyBackendClient
import com.addyassist.app.data.remote.LiveToolItem
import com.addyassist.app.data.remote.LiveToolOutput
import com.addyassist.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LiveHubUiState(
    val backendUrl: String = "",
    val tools: List<LiveToolItem> = emptyList(),
    val selectedTool: LiveToolItem? = null,
    val loading: Boolean = false,
    val output: LiveToolOutput? = null,
    val error: String? = null
)

@HiltViewModel
class LiveHubViewModel @Inject constructor(
    private val backendClient: AddyBackendClient,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveHubUiState())
    val uiState: StateFlow<LiveHubUiState> = _uiState.asStateFlow()

    fun loadCatalog() {
        viewModelScope.launch {
            val url = settingsRepository.userPreferences.first().backendBaseUrl
            _uiState.value = _uiState.value.copy(backendUrl = url, error = null)
            if (!url.startsWith("https://")) {
                _uiState.value = _uiState.value.copy(
                    error = "Live World Hub is currently offline. Please check your internet connection."
                )
                return@launch
            }
            _uiState.value = _uiState.value.copy(loading = true)
            backendClient.listPublicTools(url)
                .onSuccess { list ->
                    _uiState.value = _uiState.value.copy(
                        loading = false,
                        tools = list,
                        selectedTool = list.firstOrNull()
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(loading = false, error = err.message)
                }
        }
    }

    fun selectTool(tool: LiveToolItem) {
        _uiState.value = _uiState.value.copy(selectedTool = tool, output = null, error = null)
    }

    fun fetch(query: String) {
        val current = _uiState.value
        val tool = current.selectedTool ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            backendClient.runPublicTool(current.backendUrl, tool.id, query)
                .onSuccess { out ->
                    _uiState.value = _uiState.value.copy(loading = false, output = out)
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(loading = false, error = err.message)
                }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveHubScreen(
    onBack: () -> Unit,
    viewModel: LiveHubViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { viewModel.loadCatalog() }
    LaunchedEffect(state.selectedTool?.id) {
        query = state.selectedTool?.exampleQuery.orEmpty()
    }

    com.addyassist.app.core.designsystem.GlassBackdrop {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = { Text("Live World Hub") }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                ProviderStatusPill(label = "Real-Time Knowledge & Feeds")
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "Weather forecasts, exchange rates, tech headlines, Wikipedia, dictionary, crypto prices, countries, holidays, books & daily insights.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

            Spacer(modifier = Modifier.height(14.dp))
            if (state.tools.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.tools, key = { it.id }) { tool ->
                        FilterChip(
                            selected = state.selectedTool?.id == tool.id,
                            onClick = { viewModel.selectTool(tool) },
                            label = { Text(tool.name) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            state.selectedTool?.let { tool ->
                AddySectionCard {
                    Text(tool.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${tool.provider} · ${tool.description}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { viewModel.fetch(query) },
                            enabled = !state.loading
                        ) {
                            Text(if (state.loading) "..." else "Fetch")
                        }
                    }
                }
            }

            state.error?.let { err ->
                Spacer(modifier = Modifier.height(12.dp))
                AddySectionCard {
                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }

            state.output?.let { out ->
                Spacer(modifier = Modifier.height(12.dp))
                AddySectionCard {
                    Text(out.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Source: ${out.source}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(out.summary, style = MaterialTheme.typography.bodyMedium)
                }
            }
            }
        }
    }
}
