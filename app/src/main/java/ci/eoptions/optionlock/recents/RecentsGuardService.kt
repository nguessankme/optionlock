package ci.eoptions.optionlock.recents

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import ci.eoptions.optionlock.container
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Masquage de l'écran des applications récentes (option « Masquer l'écran des applications récentes »).
 *
 * Android ne permet pas à une application tierce de masquer l'aperçu d'une autre application.
 * Ce service détecte donc l'ouverture de l'écran des récentes et le recouvre entièrement par la saisie
 * du code PIN, dès que cet écran peut contenir une application verrouillée.
 *
 * Il ne lit que le paquet, la classe et le titre des fenêtres, jamais leur contenu.
 */
class RecentsGuardService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var enabled = false
    private var locked: Set<String> = emptySet()
    private var homePackages: Set<String> = emptySet()

    /** Applications verrouillées passées au premier plan depuis le démarrage du service. */
    private val seenLocked = mutableSetOf<String>()

    /**
     * Vrai si le service a démarré longtemps après l'appareil : on ignore alors ce qui a été
     * ouvert avant, et l'on suppose par prudence qu'une application verrouillée peut figurer
     * dans les récentes (fermeture par défaut, RG-02).
     */
    private var historyUnknown = true

    private var overlay: RecentsLockOverlay? = null
    private var unlockedThisVisit = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                unlockedThisVisit = false
                hideOverlay()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        historyUnknown = SystemClock.elapsedRealtime() > BOOT_GRACE_MS
        homePackages = resolveHomePackages()

        scope.launch {
            container.settings.recentsGuard.collect { on ->
                enabled = on
                if (!on) hideOverlay()
            }
        }
        scope.launch { container.settings.lockedPackages.collect { locked = it } }

        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && type != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return

        val pkg = event.packageName?.toString()
        if (pkg == packageName) return // nos propres fenêtres (écran de déverrouillage, masque)

        val cls = event.className?.toString()
        val texts = buildList<CharSequence> {
            addAll(event.text.filterNotNull())
            event.contentDescription?.let(::add)
            activeWindowTitle()?.let(::add)
        }
        val recents = RecentsDetector.isRecents(pkg, cls, texts, homePackages)

        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            WindowEventLog.add(
                WindowEventEntry(
                    time = System.currentTimeMillis(),
                    packageName = pkg.orEmpty(),
                    className = cls.orEmpty(),
                    texts = texts.joinToString(" | "),
                    recents = recents,
                ),
            )
            if (pkg != null && pkg in locked) seenLocked += pkg
        }

        when {
            recents -> if (shouldGuard()) showOverlay()
            type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                // L'utilisateur a quitté l'écran des récentes.
                unlockedThisVisit = false
                hideOverlay()
            }
        }
    }

    override fun onInterrupt() {
        hideOverlay()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        hideOverlay()
        scope.cancel()
        super.onDestroy()
    }

    private fun shouldGuard(): Boolean =
        enabled &&
            !unlockedThisVisit &&
            overlay == null &&
            locked.isNotEmpty() &&
            (historyUnknown || seenLocked.any { it in locked })

    private fun showOverlay() {
        val newOverlay = RecentsLockOverlay(
            service = this,
            authenticator = container.authenticator,
            onUnlocked = {
                unlockedThisVisit = true
                hideOverlay()
            },
            onDismiss = {
                hideOverlay()
                performGlobalAction(GLOBAL_ACTION_HOME)
            },
        )
        overlay = newOverlay
        runCatching { newOverlay.show() }.onFailure { overlay = null }
    }

    private fun hideOverlay() {
        overlay?.hide()
        overlay = null
    }

    private fun activeWindowTitle(): CharSequence? =
        runCatching { windows.firstOrNull { it.isActive }?.title }.getOrNull()

    @Suppress("DEPRECATION")
    private fun resolveHomePackages(): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.queryIntentActivities(home, 0)
            .map { it.activityInfo.packageName }
            .toSet()
    }

    private companion object {
        const val BOOT_GRACE_MS = 2 * 60_000L
    }
}
