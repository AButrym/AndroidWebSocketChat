package softserve.academy.androidwebsocketchat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import softserve.academy.androidwebsocketchat.ui.theme.AndroidWebSocketChatTheme
import softserve.academy.androidwebsocketchat.data.ChatRepository
import softserve.academy.androidwebsocketchat.ui.NavDisplay
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val repo: ChatRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AndroidWebSocketChatTheme {
                NavDisplay(repo = repo)
            }
        }
    }
}
