package softserve.academy.androidwebsocketchat.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ChatRepository(
    private val socket: ChatSocketService
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val isConnected: StateFlow<Boolean> = socket.isConnected
    val rawEvents = socket.events

    private val _rooms = MutableStateFlow<List<RoomInfo>>(emptyList())
    val rooms: StateFlow<List<RoomInfo>> = _rooms.asStateFlow()

    private val _currentRoom = MutableStateFlow<String?>(null)
    val currentRoom: StateFlow<String?> = _currentRoom.asStateFlow()

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    private val _users = MutableStateFlow<List<String>>(emptyList())
    val users: StateFlow<List<String>> = _users.asStateFlow()

    init {
        scope.launch {
            socket.events.collect { event ->
                when (event) {
                    is ServerEvent.RoomsUpdate -> _rooms.value = event.rooms
                    is ServerEvent.JoinSuccess -> {
                        _currentRoom.value = event.roomName
                        _messages.value = event.history
                    }
                    is ServerEvent.NewMessage -> {
                        _messages.value = _messages.value + event.message
                    }
                    is ServerEvent.UsersUpdate -> {
                        if (_currentRoom.value == event.roomName) {
                            _users.value = event.users
                        }
                    }
                    is ServerEvent.LoginResponse -> { /* handled in VM/UI */ }
                    is ServerEvent.Error -> { /* could expose error flow */ }
                }
            }
        }
    }

    suspend fun connect(url: String) = socket.connect(url)
    suspend fun login(username: String) = socket.login(username)
    suspend fun joinRoom(room: String) = socket.joinRoom(room)
    suspend fun leaveRoom(room: String) = socket.leaveRoom(room)
    suspend fun sendMessage(text: String) = socket.sendMessage(text)
}