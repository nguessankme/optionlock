package ci.eoptions.optionlock.lock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ci.eoptions.optionlock.container
import ci.eoptions.optionlock.core.system.Permissions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Redémarre la protection après le démarrage de l'appareil ou une mise à jour d'OptionLock (RG-01).
 * Le démarrage en mode verrouillé direct (LOCKED_BOOT_COMPLETED) est prévu au sprint 2,
 * avec le stockage chiffré compatible Direct Boot.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val enabled = context.container.settings.protectionEnabled.first()
                if (enabled && Permissions.status(context).canProtect) {
                    LockService.start(context)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
