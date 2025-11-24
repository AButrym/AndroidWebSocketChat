package softserve.academy.androidwebsocketchat

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.dsl.module
import softserve.academy.androidwebsocketchat.data.ChatRepository
import softserve.academy.androidwebsocketchat.data.ChatSocketService

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val appModule = module {
            single { ChatSocketService() }
            single { ChatRepository(get()) }
        }
        startKoin {
            androidLogger()
            androidContext(this@App)
            modules(appModule)
        }
    }
}
