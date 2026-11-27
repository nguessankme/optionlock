package ci.eoptions.optionlock.lock

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import ci.eoptions.optionlock.R
import ci.eoptions.optionlock.container
import ci.eoptions.optionlock.core.security.Authenticator
import ci.eoptions.optionlock.diagnostics.LatencySample
import ci.eoptions.optionlock.ui.components.AppInfo
import ci.eoptions.optionlock.ui.components.UnlockPanel
import ci.eoptions.optionlock.ui.theme.OlBlue
import ci.eoptions.optionlock.ui.theme.OlRedLight
import ci.eoptions.optionlock.ui.theme.OptionLockTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Écran de déverrouillage affiché au-dessus d'une application verrouillée (RF-07).
 * Mesure aussi la latence d'interception pour la recette QA-04 (RNF-01).
 */
class LockActivity : ComponentActivity() {

    private var targetPackage by mutableStateOf("")
    private var eventTime = 0L
    private var detectedAt = 0L
    private var measured = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        readIntent(intent)
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = goHome()
            },
        )
        setContent {
            OptionLockTheme {
                LockScreen(
                    targetPackage = targetPackage,
                    authenticator = container.authenticator,
                    onUnlocked = ::onUnlocked,
                )
            }
        }
        measureFirstFrame()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
        measureFirstFrame()
    }

    private fun readIntent(intent: Intent) {
        targetPackage = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        eventTime = intent.getLongExtra(EXTRA_EVENT_TIME, 0L)
        detectedAt = intent.getLongExtra(EXTRA_DETECTED_AT, 0L)
        measured = false
    }

    /** Enregistre l'instant de la première image dessinée après l'ouverture. */
    private fun measureFirstFrame() {
        val decor = window.decorView
        val listener = object : ViewTreeObserver.OnDrawListener {
            override fun onDraw() {
                if (measured) return
                measured = true
                val shownAt = System.currentTimeMillis()
                val self = this
                decor.post { decor.viewTreeObserver.removeOnDrawListener(self) }
                recordLatency(shownAt)
            }
        }
        decor.viewTreeObserver.addOnDrawListener(listener)
    }

    private fun recordLatency(shownAt: Long) {
        if (eventTime <= 0L || targetPackage.isEmpty()) return
        val sample = LatencySample(
            recordedAt = shownAt,
            packageName = targetPackage,
            detectMs = detectedAt - eventTime,
            displayMs = shownAt - eventTime,
        )
        lifecycleScope.launch(Dispatchers.IO) { container.latency.record(sample) }
    }

    private fun onUnlocked() {
        container.sessions.markUnlocked(targetPackage)
        finish()
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finish()
    }

    companion object {
        private const val EXTRA_PACKAGE = "target_package"
        private const val EXTRA_EVENT_TIME = "event_time"
        private const val EXTRA_DETECTED_AT = "detected_at"

        fun intent(context: Context, targetPackage: String, eventTime: Long, detectedAt: Long): Intent =
            Intent(context, LockActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
                )
                .putExtra(EXTRA_PACKAGE, targetPackage)
                .putExtra(EXTRA_EVENT_TIME, eventTime)
                .putExtra(EXTRA_DETECTED_AT, detectedAt)
    }
}

@Composable
private fun LockScreen(targetPackage: String, authenticator: Authenticator, onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val iconSizePx = with(context.resources.displayMetrics) { (64 * density).toInt() }
    val label = remember(targetPackage) { AppInfo.label(context.packageManager, targetPackage) }
    val icon = remember(targetPackage) { AppInfo.icon(context.packageManager, targetPackage, iconSizePx) }

    Surface(color = OlBlue, contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),
        ) {
            if (icon != null) {
                Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(64.dp))
                Spacer(Modifier.height(12.dp))
            }
            Text(
                text = stringResource(R.string.lock_target_locked, label),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            UnlockPanel(
                authenticator = authenticator,
                title = stringResource(R.string.unlock_title),
                onUnlocked = onUnlocked,
                contentColor = Color.White,
                messageColor = OlRedLight,
            )
        }
    }
}
