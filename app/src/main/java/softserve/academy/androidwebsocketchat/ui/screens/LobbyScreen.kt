package softserve.academy.androidwebsocketchat.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import softserve.academy.androidwebsocketchat.data.ChatRepository
import softserve.academy.androidwebsocketchat.data.RoomInfo
import softserve.academy.androidwebsocketchat.data.ServerEvent

@Composable
fun LobbyScreen(
    repo: ChatRepository,
    onJoin: (String) -> Unit,
    onJoined: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val rooms by repo.rooms.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        scope.launch {
            repo.rawEvents.collect { e ->
                if (e is ServerEvent.JoinSuccess) {
                    onJoined(e.roomName)
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (rooms.isEmpty()) {
            Text("No rooms yet. Waiting for server...", modifier = Modifier.padding(16.dp))
            CircularProgressIndicator(modifier = Modifier.padding(16.dp))
        } else {
            RoomsList(rooms = rooms, onClick = onJoin)
        }
    }
}

@Composable
private fun RoomsList(rooms: List<RoomInfo>, onClick: (String) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(rooms) { room ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clickable { onClick(room.name) },
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = room.name, style = MaterialTheme.typography.titleMedium)
                    Text(text = "${room.participantCount} participants", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
