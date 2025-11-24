### **Project Specification: Ktor/Compose WebSocket Chat Demo**

#### **1. Overview**

This document specifies a simple, real-time chat application to demonstrate WebSocket communication. The project will be a monorepo containing two main modules: a Kotlin/Ktor backend and a Kotlin/Compose Android frontend. The application will allow users to pick a username, see a list of chat rooms with participant counts, and join them to send and receive messages in real-time. The focus is on clarity and modern best practices, suitable for a student demonstration.

#### **2. Project Structure**

The project will be set up in Android Studio as a single Gradle project with two modules:
- **`:app`**: The Android application module (Frontend).
- **`:backend`**: A Ktor server module (Backend). This will be configured as a plain JVM module with a `main` function to start the server.

**Root `build.gradle.kts` and `settings.gradle.kts`** will be configured to include both modules. This setup allows running the Ktor server directly from Android Studio, followed by launching the Android app on one or more emulators.

#### **3. Backend (BE) Specification - `:backend` Module**

The backend will be a Ktor server application responsible for managing WebSocket connections, user sessions, and chat rooms.

**3.1. Core Technologies:**
- **Framework:** Ktor 2.3+
- **Features:** WebSockets, ContentNegotiation (with Kotlinx Serialization), CallLogging.
- **Dependency Injection:** Koin 3.5+ with KSP annotations (`@Module`, `@Single`).
- **Concurrency:** Kotlin Coroutines.
- **Serialization:** `kotlinx.serialization` for JSON.

**3.2. Server-Side Logic & State Management:**
- All state will be managed **in-memory** (no database).
- **`ConnectionManager` (Singleton):** A thread-safe class to manage active WebSocket connections and user sessions. It will map usernames to `WebSocketSession` objects.
- **`RoomManager` (Singleton):** A thread-safe class to manage the state of the two chat rooms ("yellow" and "blue").
    - It will hold a list of participants for each room.
    - It will store a deque or list of the most recent messages for each room, automatically pruning messages older than 10 minutes.
- **Username Validation:** On the initial connection, the server will check if a requested username is already in use.

**3.3. WebSocket Communication Protocol:**

The server will operate a single WebSocket endpoint at `/chat`. All communication will be through structured JSON objects serialized from Kotlin data classes.

- **Endpoint:** `ws://<server_ip>:8080/chat`

**3.4. Server-to-Client (Outgoing) Events:**

A sealed class `ServerEvent` will define all messages sent from the server.

```kotlin
@Serializable
sealed class ServerEvent {
    // Sent on initial connection to confirm/reject username
    @Serializable @SerialName("login_response")
    data class LoginResponse(val success: Boolean, val message: String) : ServerEvent()

    // Sent periodically or on change, providing room list and participant counts
    @Serializable @SerialName("rooms_update")
    data class RoomsUpdate(val rooms: List<RoomInfo>) : ServerEvent()

    // Sent upon successfully joining a room
    @Serializable @SerialName("join_success")
    data class JoinSuccess(val roomName: String, val history: List<Message>) : ServerEvent()

    // Broadcast to a room when a new message is sent
    @Serializable @SerialName("new_message")
    data class NewMessage(val message: Message) : ServerEvent()

    // Broadcast to a room when its user list changes
    @Serializable @SerialName("users_update")
    data class UsersUpdate(val roomName: String, val users: List<String>) : ServerEvent()
    
    // Sent when an error occurs
    @Serializable @SerialName("error")
    data class Error(val message: String) : ServerEvent()
}
```

**3.5. Client-to-Server (Incoming) Events:**

A sealed class `ClientEvent` will define all messages sent from the client.

```kotlin
@Serializable
sealed class ClientEvent {
    // First event sent by a client to claim a username
    @Serializable @SerialName("request_login")
    data class RequestLogin(val username: String) : ClientEvent()

    // Sent by a logged-in client to join a room
    @Serializable @SerialName("join_room")
    data class JoinRoom(val roomName: String) : ClientEvent()

    // Sent by a client in a room to post a message
    @Serializable @SerialName("send_message")
    data class SendMessage(val text: String) : ClientEvent()

    // Sent when a client wants to leave a room and go back to the lobby
    @Serializable @SerialName("leave_room")
    data class LeaveRoom(val roomName: String): ClientEvent()
}
```

**3.6. Shared Data Models:**

These models will be used in both client and server events. (They can be placed in a shared module, but for simplicity, we can duplicate them).

```kotlin
@Serializable
data class RoomInfo(val name: String, val participantCount: Int)

@Serializable
data class Message(val text: String, val username: String, val timestamp: String) // timestamp format: "HH:mm:ss"
```

#### **4. Frontend (FE) Specification - `:app` Module**

The frontend will be a native Android application built with the latest Jetpack libraries.

**4.1. Core Technologies:**
- **UI:** Jetpack Compose (Material 3).
- **Architecture:** MVVM (Model-View-ViewModel).
- **State Management:** `ViewModel` with Kotlin `StateFlow`.
- **Concurrency:** Kotlin Coroutines & Flow.
- **Networking:** Ktor Client with WebSockets plugin.
- **Dependency Injection:** Koin 3.5+ with KSP annotations (`@KoinAndroidApp`, `@Module`, `@viewModel`).
- **Navigation:** A modern, type-safe Compose navigation library (e.g., "navigation-compose-v3" or a similar pattern-based implementation). The architecture will be structured as follows:
    - **Destinations:** All navigation destinations will be defined as `object` or `data class` implementations of a `sealed interface NavKey`. This approach ensures compile-time safety for routes and arguments.
    - **Navigation Host:** The primary navigation container will be a `NavDisplay` composable, which is responsible for rendering the destination provided by the navigation controller.
    - **Scoped Dependencies:** ViewModel and other dependencies will be provided to each screen's composable tree via an `entryProvider`. This allows for a clean, declarative, and lifecycle-aware way to scope dependencies to a specific navigation back stack entry.

**4.2. Architecture:**
- **`ChatSocketService`:** A central service (managed by Koin as a singleton) responsible for establishing and maintaining the WebSocket connection. It will expose `StateFlow`s for connection status and incoming `ServerEvent`s.
- **`ChatRepository`:** A repository that communicates with the `ChatSocketService`, parses events, and provides clean data streams (e.g., `Flow<List<RoomInfo>>`, `Flow<List<Message>>`) to the ViewModels.
- **`ViewModel`s:** One for each screen, responsible for holding UI state and handling user actions.

**4.3. Screen Breakdown:**

**Screen 1: Login Screen**
- **UI Components:**
    - `TextField` for entering a username.
    - `Button` to connect.
    - `Text` to display connection status or error messages (e.g., "Username taken").
- **State (`LoginViewModel`):**
    - `username: String`
    - `isLoading: Boolean`
    - `errorMessage: String?`
- **Actions:**
    - User types in the `TextField`.
    - User taps the "Connect" button, which calls a `login()` function in the ViewModel. The ViewModel then uses the repository/service to send a `ClientEvent.RequestLogin`.
    - On receiving `ServerEvent.LoginResponse`, navigate to the Lobby screen if successful, or show an error if not.

**Screen 2: Room Selection (Lobby) Screen**
- **UI Components:**
    - A `LazyColumn` displaying available rooms.
    - Each item in the list shows:
        - Room name ("yellow", "blue").
        - Participant count ("X participants").
    - A `Button` or clickable row to join a room.
- **State (`LobbyViewModel`):**
    - `rooms: List<RoomInfo>`
    - `isLoading: Boolean`
- **Actions:**
    - ViewModel collects the room list from the repository. The server should push `RoomsUpdate` events periodically.
    - User taps on a room, which triggers a `joinRoom(roomName)` call in the ViewModel, sending a `ClientEvent.JoinRoom`.
    - On receiving `ServerEvent.JoinSuccess`, navigate to the Chat screen.

**Screen 3: Chat Screen**
- **UI Components:**
    - **Top Bar:** Displaying the current room name.
    - **Message Pane:** A `LazyColumn` showing the list of messages. Each message is formatted as `[HH:mm:ss] <username>: message text`. The list should automatically scroll to the bottom on new messages.
    - **Users Pane:** A side panel or bottom sheet showing a list of current users in the room.
    - **Input Pane (Bottom):**
        - `TextField` for typing a new message.
        - `IconButton` to send the message.
    - **Leave Button:** A back arrow in the Top Bar that allows the user to leave the room and return to the Lobby Screen.
- **State (`ChatViewModel`):**
    - `messages: List<Message>` (includes initial history).
    - `usersInRoom: List<String>`
    - `currentMessageText: String`
- **Actions:**
    - ViewModel collects `NewMessage` and `UsersUpdate` events for the current room from the repository.
    - User types a message.
    - User taps "Send", sending a `ClientEvent.SendMessage`. The input field is cleared.
    - User taps the "Leave" button, sending a `ClientEvent.LeaveRoom` and navigating back to the Lobby.