@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package softserve.academy.androidwebsocketchat.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import softserve.academy.androidwebsocketchat.data.ChatRepository
import softserve.academy.androidwebsocketchat.ui.screens.ChatScreen
import softserve.academy.androidwebsocketchat.ui.screens.LobbyScreen
import softserve.academy.androidwebsocketchat.ui.screens.LoginScreen

sealed interface NavKey {
    data object Login : NavKey
    data object Lobby : NavKey
    data class Chat(val roomName: String) : NavKey
}

private fun NavKey.route(): String = when (this) {
    NavKey.Login -> "login"
    NavKey.Lobby -> "lobby"
    is NavKey.Chat -> "chat/${this.roomName}"
}

@Composable
fun NavDisplay(repo: ChatRepository, start: NavKey = NavKey.Login) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()

    NavHost(navController = nav, startDestination = start.route()) {
        composable(NavKey.Login.route()) {
            LoginScreen(
                onLogin = { username -> scope.launch { repo.login(username) } },
                onLoginSuccess = { nav.navigate(NavKey.Lobby.route()) { popUpTo(NavKey.Login.route()) { inclusive = true } } },
                repo = repo
            )
        }
        composable(NavKey.Lobby.route()) {
            LobbyScreen(
                repo = repo,
                onJoin = { room -> scope.launch { repo.joinRoom(room) } },
                onJoined = { room -> nav.navigate(NavKey.Chat(room).route()) }
            )
        }
        composable("chat/{room}") { backStackEntry ->
            val room = backStackEntry.arguments?.getString("room") ?: ""
            ChatScreen(
                repo = repo,
                roomName = room,
                onLeave = {
                    scope.launch { repo.leaveRoom(room) }
                    nav.popBackStack()
                }
            )
        }
    }
}
