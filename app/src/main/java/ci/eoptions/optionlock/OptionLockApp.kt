package ci.eoptions.optionlock

import android.app.Application
import android.content.Context
import ci.eoptions.optionlock.core.data.SettingsStore
import ci.eoptions.optionlock.core.security.Authenticator
import ci.eoptions.optionlock.core.security.PinHasher
import ci.eoptions.optionlock.diagnostics.LatencyRecorder
import ci.eoptions.optionlock.lock.LockSessions
import java.io.File

class OptionLockApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/**
 * Assemblage des dépendances (sprint 1). Sera remplacé par Hilt lors du découpage
 * en modules Gradle prévu au dossier d'architecture §3.2.
 */
class AppContainer(context: Context) {
    val settings = SettingsStore(context)
    val authenticator = Authenticator(settings, PinHasher())
    val sessions = LockSessions()
    val latency = LatencyRecorder(File(context.filesDir, "latency.csv"))
}

val Context.container: AppContainer
    get() = (applicationContext as OptionLockApp).container
