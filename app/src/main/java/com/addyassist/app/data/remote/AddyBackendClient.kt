package com.addyassist.app.data.remote

import com.addyassist.app.core.security.SecretStorage
import com.addyassist.app.domain.model.AssistantSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

data class RemoteChatMessage(val role: String, val content: String)

data class BackendHealthResult(
    val ok: Boolean,
    val message: String,
    val authRequired: Boolean = false,
    val configuredProviders: Int = 0
)

data class ProviderTestResult(
    val ok: Boolean,
    val provider: String,
    val model: String,
    val latencyMs: Int,
    val message: String
)

data class LiveToolItem(
    val id: String,
    val name: String,
    val provider: String,
    val description: String,
    val exampleQuery: String
)

data class LiveToolOutput(
    val tool: String,
    val source: String,
    val title: String,
    val summary: String,
    val sourceUrl: String
)

data class ExtractedTaskResult(
    val title: String,
    val priority: String,
    val category: String,
    val dueIso: String?
)

sealed interface BackendStreamEvent {
    data class Meta(val provider: String, val model: String, val sources: List<String>) : BackendStreamEvent
    data class Delta(val text: String) : BackendStreamEvent
    data class Done(val provider: String, val model: String, val fullText: String) : BackendStreamEvent
    data class Failed(val message: String) : BackendStreamEvent
}

@Singleton
class AddyBackendClient @Inject constructor(
    private val secretStorage: SecretStorage
) {
    private fun validateHttpsUrl(baseUrl: String, path: String): URL {
        val clean = baseUrl.trim().trimEnd('/')
        require(clean.startsWith("https://")) {
            "Backend URL must start with https:// (configured in Settings)."
        }
        return URL("$clean$path")
    }

    private fun openConnection(baseUrl: String, path: String, method: String): HttpURLConnection {
        val url = validateHttpsUrl(baseUrl, path)
        return (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/json")
            secretStorage.getAccessToken()?.takeIf { it.isNotBlank() }?.let { token ->
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (method == "POST") {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
    }

    private fun readError(conn: HttpURLConnection): String {
        val raw = runCatching {
            conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
        }.getOrDefault("")
        return runCatching {
            val json = JSONObject(raw)
            json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
                ?: "Server returned HTTP ${conn.responseCode}"
        }.getOrDefault("Server returned HTTP ${conn.responseCode}")
    }

    suspend fun checkHealth(baseUrl: String): BackendHealthResult = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) {
            return@withContext BackendHealthResult(false, "Backend URL is not configured.")
        }
        runCatching {
            val conn = openConnection(baseUrl, "/api/health", "GET")
            try {
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    BackendHealthResult(
                        ok = json.optBoolean("ok", true),
                        message = "Connected (${json.optString("service")} v${json.optString("version")})",
                        authRequired = json.optBoolean("authRequired", false),
                        configuredProviders = json.optInt("configuredProviders", 0)
                    )
                } else {
                    BackendHealthResult(false, readError(conn))
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            BackendHealthResult(false, err.message ?: "Unable to reach backend.")
        }
    }

    suspend fun testProvider(baseUrl: String, providerId: String): ProviderTestResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = openConnection(baseUrl, "/api/providers/test", "POST")
                try {
                    val body = JSONObject().put("provider", providerId).toString()
                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
                    val raw = (if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream)
                        ?.bufferedReader()?.use { it.readText() } ?: "{}"
                    val json = JSONObject(raw)
                    ProviderTestResult(
                        ok = json.optBoolean("ok", false),
                        provider = json.optString("provider", providerId),
                        model = json.optString("model", ""),
                        latencyMs = json.optInt("latencyMs", 0),
                        message = json.optString("message", json.optJSONObject("error")?.optString("message") ?: "HTTP ${conn.responseCode}")
                    )
                } finally {
                    conn.disconnect()
                }
            }.getOrElse { err ->
                ProviderTestResult(false, providerId, "", 0, err.message ?: "Connection failed.")
            }
        }

    fun streamChat(
        baseUrl: String,
        settings: AssistantSettings,
        messages: List<RemoteChatMessage>,
        memories: List<Pair<String, String>>,
        tasks: List<String>
    ): Flow<BackendStreamEvent> = flow {
        val conn = runCatching { openConnection(baseUrl, "/api/chat", "POST") }
            .getOrElse { err ->
                emit(BackendStreamEvent.Failed(err.message ?: "Invalid backend URL."))
                return@flow
            }
        try {
            conn.setRequestProperty("Accept", "text/event-stream")
            val payload = JSONObject().apply {
                put("provider", settings.activeProviderId)
                put("stream", true)
                put("assistantName", settings.assistantName)
                put("personality", settings.personalityPreset.name)
                put("language", settings.languagePreference.name)
                put("clientTimezone", TimeZone.getDefault().id)
                put("enablePublicTools", true)
                put("messages", JSONArray().apply {
                    messages.takeLast(24).forEach { m ->
                        put(JSONObject().put("role", m.role).put("content", m.content))
                    }
                })
                put("memories", JSONArray().apply {
                    memories.take(12).forEach { (cat, content) ->
                        put(JSONObject().put("category", cat).put("content", content))
                    }
                })
                put("tasks", JSONArray().apply {
                    tasks.take(12).forEach { title ->
                        put(JSONObject().put("title", title).put("status", "PENDING"))
                    }
                })
            }.toString()

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }

            if (conn.responseCode !in 200..299) {
                emit(BackendStreamEvent.Failed(readError(conn)))
                return@flow
            }

            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                var eventType = "message"
                var line: String?
                while (currentCoroutineContext().isActive) {
                    line = reader.readLine() ?: break
                    when {
                        line.startsWith("event:") -> eventType = line.removePrefix("event:").trim()
                        line.startsWith("data:") -> {
                            val dataStr = line.removePrefix("data:").trim()
                            if (dataStr.isNotEmpty()) {
                                val json = runCatching { JSONObject(dataStr) }.getOrNull() ?: continue
                                when (eventType) {
                                    "meta" -> {
                                        val srcArr = json.optJSONArray("liveSources")
                                        val sources = buildList {
                                            if (srcArr != null) {
                                                for (i in 0 until srcArr.length()) {
                                                    add(srcArr.getJSONObject(i).optString("source"))
                                                }
                                            }
                                        }.filter { it.isNotBlank() }
                                        emit(
                                            BackendStreamEvent.Meta(
                                                provider = json.optString("provider"),
                                                model = json.optString("model"),
                                                sources = sources
                                            )
                                        )
                                    }
                                    "delta" -> emit(BackendStreamEvent.Delta(json.optString("text")))
                                    "done" -> emit(
                                        BackendStreamEvent.Done(
                                            provider = json.optString("provider"),
                                            model = json.optString("model"),
                                            fullText = json.optString("text")
                                        )
                                    )
                                    "error" -> emit(BackendStreamEvent.Failed(json.optString("message", "Stream error.")))
                                }
                            }
                        }
                    }
                }
            }
        } catch (err: Exception) {
            emit(BackendStreamEvent.Failed(err.message ?: "Network error contacting backend."))
        } finally {
            conn.disconnect()
        }
    }.flowOn(Dispatchers.IO)

    suspend fun voiceTurn(
        baseUrl: String,
        settings: AssistantSettings,
        messages: List<RemoteChatMessage>
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = openConnection(baseUrl, "/api/voice", "POST")
            try {
                val payload = JSONObject().apply {
                    put("provider", settings.activeProviderId)
                    put("assistantName", settings.assistantName)
                    put("personality", settings.personalityPreset.name)
                    put("language", settings.languagePreference.name)
                    put("clientTimezone", TimeZone.getDefault().id)
                    put("messages", JSONArray().apply {
                        messages.takeLast(10).forEach { m ->
                            put(JSONObject().put("role", m.role).put("content", m.content))
                        }
                    })
                }.toString()
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException(readError(conn))
                }
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val reply = json.optString("reply")
                val spoken = json.optString("spokenText", reply)
                reply to spoken
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun extractTaskRemote(
        baseUrl: String,
        text: String,
        providerId: String
    ): Result<ExtractedTaskResult> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = openConnection(baseUrl, "/api/tasks", "POST")
            try {
                val payload = JSONObject()
                    .put("text", text)
                    .put("provider", providerId)
                    .put("useAi", providerId != AssistantSettings.LOCAL_DEMO_PROVIDER_ID)
                    .toString()
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
                if (conn.responseCode !in 200..299) throw IllegalStateException(readError(conn))
                val task = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                    .getJSONObject("task")
                ExtractedTaskResult(
                    title = task.optString("title", text),
                    priority = task.optString("priority", "NORMAL"),
                    category = task.optString("category", "GENERAL"),
                    dueIso = task.optString("dueIso").takeIf { it.isNotBlank() && it != "null" }
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun listPublicTools(baseUrl: String): Result<List<LiveToolItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = openConnection(baseUrl, "/api/tools", "GET")
                try {
                    if (conn.responseCode !in 200..299) throw IllegalStateException(readError(conn))
                    val arr = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                        .getJSONArray("tools")
                    buildList {
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            add(
                                LiveToolItem(
                                    id = o.optString("id"),
                                    name = o.optString("name"),
                                    provider = o.optString("provider"),
                                    description = o.optString("description"),
                                    exampleQuery = o.optString("exampleQuery")
                                )
                            )
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }

    suspend fun runPublicTool(baseUrl: String, tool: String, query: String): Result<LiveToolOutput> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = openConnection(baseUrl, "/api/tools", "POST")
                try {
                    val body = JSONObject().put("tool", tool).put("query", query).toString()
                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
                    if (conn.responseCode !in 200..299) throw IllegalStateException(readError(conn))
                    val r = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                        .getJSONObject("result")
                    LiveToolOutput(
                        tool = r.optString("tool"),
                        source = r.optString("source"),
                        title = r.optString("title"),
                        summary = r.optString("summary"),
                        sourceUrl = r.optString("sourceUrl")
                    )
                } finally {
                    conn.disconnect()
                }
            }
        }
}
