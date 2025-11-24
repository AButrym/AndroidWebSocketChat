package softserve.academy.backend

import io.ktor.server.application.*
import io.ktor.server.cio.EngineMain
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

fun main(args: Array<String>) = EngineMain.main(args)

@Suppress("unused")
fun Application.module() {
    install(CallLogging)
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; encodeDefaults = true })
    }
    install(WebSockets)

    routing {
        webSocket("/chat") {
            val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
            var username: String? = null
            var currentRoom: String? = null

            suspend fun sendEvent(event: ServerEvent) {
                val payload = json.encodeToString(ServerEvent.serializer(), event)
                outgoing.send(Frame.Text(payload))
            }

            try {
                // On connect, push current rooms info
                sendEvent(ServerEvent.RoomsUpdate(RoomManager.getRoomsInfo()))

                incoming.consumeEach { frame ->
                    when (frame) {
                        is Frame.Text -> {
                            val text = frame.readText()
                            val base = json.decodeFromString(ClientEvent.serializer(), text)
                            when (base) {
                                is ClientEvent.RequestLogin -> {
                                    val requested = base.username.trim()
                                    val ok = ConnectionManager.add(requested, this@webSocket)
                                    if (ok) {
                                        username = requested
                                        sendEvent(ServerEvent.LoginResponse(true, "Welcome $requested"))
                                        // broadcast rooms update to everyone could be added
                                        // push current rooms info
                                        sendEvent(ServerEvent.RoomsUpdate(RoomManager.getRoomsInfo()))
                                    } else {
                                        sendEvent(ServerEvent.LoginResponse(false, "Username already in use"))
                                    }
                                }
                                is ClientEvent.JoinRoom -> {
                                    val user = username
                                    if (user == null) {
                                        sendEvent(ServerEvent.Error("Not logged in"))
                                    } else {
                                        currentRoom?.let { RoomManager.leave(it, user) }
                                        currentRoom = base.roomName
                                        val history = RoomManager.join(currentRoom, user)
                                        sendEvent(ServerEvent.JoinSuccess(currentRoom, history))
                                        val users = RoomManager.users(currentRoom)
                                        // Notify this client users list
                                        sendEvent(ServerEvent.UsersUpdate(currentRoom, users))
                                        // Broadcast users update to room participants
                                        broadcastToRoom(currentRoom) {
                                            ServerEvent.UsersUpdate(base.roomName, RoomManager.users(base.roomName))
                                        }
                                        broadcastRoomsUpdate()
                                    }
                                }
                                is ClientEvent.SendMessage -> {
                                    val user = username
                                    val room = currentRoom
                                    if (user == null || room == null) {
                                        sendEvent(ServerEvent.Error("Not in a room"))
                                    } else {
                                        val msg = RoomManager.post(room, user, base.text)
                                        broadcastToRoom(room) { ServerEvent.NewMessage(msg) }
                                    }
                                }
                                is ClientEvent.LeaveRoom -> {
                                    val user = username
                                    if (user != null) {
                                        RoomManager.leave(base.roomName, user)
                                        if (currentRoom == base.roomName) currentRoom = null
                                        broadcastToRoom(base.roomName) {
                                            ServerEvent.UsersUpdate(base.roomName, RoomManager.users(base.roomName))
                                        }
                                    }
                                    broadcastRoomsUpdate()
                                }
                            }
                        }
                        else -> {}
                    }
                }
            } catch (t: Throwable) {
                // log if needed
            } finally {
                val user = username
                val room = currentRoom
                if (user != null) {
                    launch {
                        ConnectionManager.remove(user)
                        if (room != null) {
                            RoomManager.leave(room, user)
                            broadcastToRoom(room) {
                                ServerEvent.UsersUpdate(room, RoomManager.users(room))
                            }
                        }
                    }
                }
                broadcastRoomsUpdate()
            }
        }
    }
}

private suspend fun broadcastRoomsUpdate() {
    val roomsInfo = RoomManager.getRoomsInfo()
    val event = ServerEvent.RoomsUpdate(roomsInfo)
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    val payload = json.encodeToString(ServerEvent.serializer(), event)

    ConnectionManager.allUsers().forEach { username ->
        ConnectionManager.get(username)?.let { session ->
            session.send(Frame.Text(payload))
        }
    }
}

private suspend fun DefaultWebSocketServerSession.broadcastToRoom(
    roomName: String,
    eventProvider: suspend () -> ServerEvent
) {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    val event = eventProvider()
    val payload = json.encodeToString(ServerEvent.serializer(), event)
    // Broadcast only to users in the given room
    val users = RoomManager.users(roomName)
    users.forEach { user ->
        ConnectionManager.get(user)?.let { session ->
            try {
                session.send(Frame.Text(payload))
            } catch (_: Throwable) {
            }
        }
    }
}
