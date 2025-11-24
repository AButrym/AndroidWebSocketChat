package softserve.academy.androidwebsocketchat.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.header
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsText
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import io.ktor.websocket.close
import io.ktor.websocket.CloseReason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ChatSocketService {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; classDiscriminator = "type" }

    private val client = HttpClient(OkHttp) {
        install(WebSockets)
        install(ContentNegotiation) { json(json) }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected

    private val _events = MutableSharedFlow<ServerEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<ServerEvent> = _events

    private var session: DefaultClientWebSocketSession? = null
    private var serverUrl: String = "ws://10.0.2.2:8080/chat"

    suspend fun connect(serverUrl: String = this.serverUrl) {
        this.serverUrl = serverUrl
        disconnect()
        val s = client.webSocketSession {
            url(serverUrl)
            header(HttpHeaders.Connection, "Upgrade")
        }
        session = s
        _isConnected.value = true
        scope.launch {
            try {
                for (frame in s.incoming) {
                    if (frame is Frame.Text) {
                        val text = frame.readText()
                        runCatching {
                            json.decodeFromString(ServerEvent.serializer(), text)
                        }.onSuccess { _events.tryEmit(it) }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                _isConnected.value = false
            }
        }
    }

    private suspend fun send(event: ClientEvent) {
        val s = session ?: return
        val payload = json.encodeToString(ClientEvent.serializer(), event)
        s.send(Frame.Text(payload))
    }

    suspend fun login(username: String) {
        send(ClientEvent.RequestLogin(username))
    }

    suspend fun joinRoom(roomName: String) {
        send(ClientEvent.JoinRoom(roomName))
    }

    suspend fun leaveRoom(roomName: String) {
        send(ClientEvent.LeaveRoom(roomName))
    }

    suspend fun sendMessage(text: String) {
        send(ClientEvent.SendMessage(text))
    }

    suspend fun disconnect() {
        val s = session ?: return
        try { s.close() } catch (_: Throwable) {}
        session = null
        _isConnected.value = false
        // cancel previous receiver if any
        val job = scope.coroutineContext.job
        if (job.isActive) {
            // keep scope for reuse; just cancel children
            job.children.forEach { child -> child.cancel() }
        }
    }
}
