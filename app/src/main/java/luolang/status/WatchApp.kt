package luolang.status

import android.app.Application
import luolang.status.data.SettingsStore
import luolang.status.monitor.Engine

class WatchApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        SettingsStore.init(this)
        Engine.bindShizukuListeners()
    }

    companion object {
        @Volatile
        lateinit var instance: WatchApp
            private set
    }
}
