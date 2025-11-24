package softserve.academy.androidwebsocketchat.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import softserve.academy.androidwebsocketchat.data.ChatRepository
import softserve.academy.androidwebsocketchat.data.ServerEvent

@Composable
fun LoginScreen(
    repo: ChatRepository,
    onLogin: (String) -> Unit,
    onLoginSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    var username by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        // Connect to default local emulator URL
        repo.connect("ws://10.0.2.2:8080/chat")
    }

    LaunchedEffect(Unit) {
        scope.launch {
            repo.rawEvents.collect { event ->
                when (event) {
                    is ServerEvent.LoginResponse -> {
                        if (event.success) {
                            error = null
                            onLoginSuccess()
                        } else {
                            error = event.message
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Pick a username to join")
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            singleLine = true,
            label = { Text("Username") }
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = { onLogin(username.trim()) }, enabled = username.isNotBlank()) {
            Text("Connect")
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text("Error: ${'$'}error")
        }
    }
}
