package softserve.academy.androidwebsocketchat.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RoomInfo(val name: String, val participantCount: Int)

@Serializable
data class Message(val text: String, val username: String, val timestamp: String)

@Serializable
sealed class ServerEvent {
    @Serializable
    @SerialName("login_response")
    data class LoginResponse(val success: Boolean, val message: String) : ServerEvent()

    @Serializable
    @SerialName("rooms_update")
    data class RoomsUpdate(val rooms: List<RoomInfo>) : ServerEvent()

    @Serializable
    @SerialName("join_success")
    data class JoinSuccess(val roomName: String, val history: List<Message>) : ServerEvent()

    @Serializable
    @SerialName("new_message")
    data class NewMessage(val message: Message) : ServerEvent()

    @Serializable
    @SerialName("users_update")
    data class UsersUpdate(val roomName: String, val users: List<String>) : ServerEvent()

    @Serializable
    @SerialName("error")
    data class Error(val message: String) : ServerEvent()
}

@Serializable
sealed class ClientEvent {
    @Serializable
    @SerialName("request_login")
    data class RequestLogin(val username: String) : ClientEvent()

    @Serializable
    @SerialName("join_room")
    data class JoinRoom(val roomName: String) : ClientEvent()

    @Serializable
    @SerialName("send_message")
    data class SendMessage(val text: String) : ClientEvent()

    @Serializable
    @SerialName("leave_room")
    data class LeaveRoom(val roomName: String) : ClientEvent()
}
