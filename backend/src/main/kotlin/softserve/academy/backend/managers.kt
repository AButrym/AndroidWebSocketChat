package softserve.academy.backend

import io.ktor.websocket.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap

object ConnectionManager {
    private val connections = ConcurrentHashMap<String, WebSocketSession>()

    suspend fun add(username: String, session: WebSocketSession): Boolean {
        return connections.putIfAbsent(username, session) == null
    }

    fun get(username: String): WebSocketSession? = connections[username]

    fun allUsers(): Set<String> = connections.keys

    suspend fun remove(username: String) {
        connections.remove(username)
    }
}

object RoomManager {
    private val mutex = Mutex()

    private val rooms = mutableMapOf(
        "yellow" to RoomState(),
        "blue" to RoomState()
    )

    data class RoomState(
        val participants: MutableSet<String> = mutableSetOf(),
        val messages: ArrayDeque<Pair<Long, Message>> = ArrayDeque()
    )

    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
        .withZone(ZoneId.systemDefault())

    private fun nowTs(): String = timeFormatter.format(Instant.now())

    suspend fun getRoomsInfo(): List<RoomInfo> = mutex.withLock {
        rooms.map { (name, state) -> RoomInfo(name, state.participants.size) }
    }

    suspend fun join(roomName: String, username: String): List<Message> = mutex.withLock {
        val room = rooms[roomName] ?: error("Unknown room: $roomName")
        room.participants.add(username)
        pruneOld(room)
        return room.messages.map { it.second }
    }

    suspend fun leave(roomName: String, username: String) = mutex.withLock {
        rooms[roomName]?.participants?.remove(username)
    }

    suspend fun post(roomName: String, username: String, text: String): Message = mutex.withLock {
        val room = rooms[roomName] ?: error("Unknown room: $roomName")
        val msg = Message(text = text, username = username, timestamp = nowTs())
        val now = System.currentTimeMillis()
        room.messages.addLast(now to msg)
        pruneOld(room)
        msg
    }

    suspend fun users(roomName: String): List<String> = mutex.withLock {
        rooms[roomName]?.participants?.toList() ?: emptyList()
    }

    private fun pruneOld(room: RoomState) {
        // Keep only messages in the last 10 minutes
        val cutoff = System.currentTimeMillis() - 10 * 60 * 1000
        while (room.messages.isNotEmpty() && room.messages.first().first < cutoff) {
            room.messages.removeFirst()
        }
        // Also apply a soft cap to prevent unbounded growth
        while (room.messages.size > 500) {
            room.messages.removeFirst()
        }
    }
}
