package ci.eoptions.optionlock.lock

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context

/** Application passée au premier plan, avec l'horodatage système de l'événement. */
data class ForegroundEvent(val packageName: String, val eventTime: Long)

/**
 * Lit les événements ACTIVITY_RESUMED de UsageStatsManager (RF-07).
 * Chaque appel renvoie le dernier passage au premier plan depuis l'appel précédent, ou null.
 */
class ForegroundDetector(context: Context) {

    private val usageStats = checkNotNull(context.getSystemService(UsageStatsManager::class.java))
    private var lastQuery = System.currentTimeMillis() - INITIAL_LOOKBACK_MS
    private val event = UsageEvents.Event()

    fun poll(): ForegroundEvent? {
        val now = System.currentTimeMillis()
        // Léger chevauchement pour ne perdre aucun événement ; les doublons sont filtrés par LockDecider.
        val events = usageStats.queryEvents(lastQuery - OVERLAP_MS, now) ?: return null
        lastQuery = now
        var latest: ForegroundEvent? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                val candidate = latest
                if (candidate == null || event.timeStamp >= candidate.eventTime) {
                    latest = ForegroundEvent(event.packageName, event.timeStamp)
                }
            }
        }
        return latest
    }

    companion object {
        private const val INITIAL_LOOKBACK_MS = 5_000L
        private const val OVERLAP_MS = 50L
    }
}
