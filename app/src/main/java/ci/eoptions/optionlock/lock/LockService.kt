package ci.eoptions.optionlock.lock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import ci.eoptions.optionlock.MainActivity
import ci.eoptions.optionlock.R
import ci.eoptions.optionlock.container
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Moteur de verrouillage (RF-07, RG-01) : service de premier plan qui surveille
 * l'application au premier plan tant que l'écran est allumé et affiche l'écran
 * de déverrouillage lorsque l'application est verrouillée.
 */
class LockService : LifecycleService() {

    @Volatile private var lockedPackages: Set<String> = emptySet()
    @Volatile private var relockMode: RelockMode = RelockMode.IMMEDIATE

    private lateinit var detector: ForegroundDetector
    private lateinit var decider: LockDecider
    private var pollingJob: Job? = null
    private var lastLaunchPackage: String? = null
    private var lastLaunchAt = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    // RF-09 : l'extinction de l'écran re-verrouille toutes les applications.
                    container.sessions.clearAll()
                    decider.reset()
                    stopPolling()
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> startPolling()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        startInForeground()
        detector = ForegroundDetector(this)
        decider = LockDecider(packageName, container.sessions)

        lifecycleScope.launch { container.settings.lockedPackages.collect { lockedPackages = it } }
        lifecycleScope.launch { container.settings.relockMode.collect { relockMode = it } }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        if (checkNotNull(getSystemService(PowerManager::class.java)).isInteractive) startPolling()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(screenReceiver)
        stopPolling()
        super.onDestroy()
    }

    private fun startPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = lifecycleScope.launch(Dispatchers.Default) {
            while (isActive) {
                try {
                    detector.poll()?.let(::handle)
                } catch (e: SecurityException) {
                    // Accès aux données d'utilisation retiré (RF-21 le signalera à l'utilisateur).
                    Log.w(TAG, "Accès aux données d'utilisation indisponible", e)
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun handle(event: ForegroundEvent) {
        val shouldLock = decider.onForeground(event.packageName, lockedPackages, relockMode)
        if (!shouldLock) return

        val now = SystemClock.elapsedRealtime()
        if (event.packageName == lastLaunchPackage && now - lastLaunchAt < RELAUNCH_DEBOUNCE_MS) return
        lastLaunchPackage = event.packageName
        lastLaunchAt = now

        startActivity(
            LockActivity.intent(
                context = this,
                targetPackage = event.packageName,
                eventTime = event.eventTime,
                detectedAt = System.currentTimeMillis(),
            ),
        )
    }

    private fun startInForeground() {
        val manager = checkNotNull(getSystemService(NotificationManager::class.java))
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val TAG = "LockService"
        private const val CHANNEL_ID = "protection"
        private const val NOTIFICATION_ID = 1
        private const val POLL_INTERVAL_MS = 100L
        private const val RELAUNCH_DEBOUNCE_MS = 1_000L

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, LockService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LockService::class.java))
        }
    }
}
