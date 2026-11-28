package ci.eoptions.optionlock.recents

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ci.eoptions.optionlock.R
import ci.eoptions.optionlock.core.security.Authenticator
import ci.eoptions.optionlock.ui.components.UnlockPanel
import ci.eoptions.optionlock.ui.theme.OlBlue
import ci.eoptions.optionlock.ui.theme.OlRedLight
import ci.eoptions.optionlock.ui.theme.OptionLockTheme

/**
 * Écran opaque posé par-dessus l'écran des applications récentes : il masque tous les aperçus
 * et demande le code PIN. Fenêtre d'accessibilité, ajoutée par [RecentsGuardService].
 */
internal class RecentsLockOverlay(
    private val service: AccessibilityService,
    private val authenticator: Authenticator,
    private val onUnlocked: () -> Unit,
    private val onDismiss: () -> Unit,
) {
    private val windowManager = checkNotNull(service.getSystemService(WindowManager::class.java))
    private val owner = OverlayLifecycleOwner()
    private var root: View? = null

    val isShown: Boolean get() = root != null

    fun show() {
        if (root != null) return

        val compose = ComposeView(service).apply {
            setContent {
                OptionLockTheme {
                    RecentsLockScreen(authenticator = authenticator, onUnlocked = onUnlocked)
                }
            }
        }
        val container = object : FrameLayout(service) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) onDismiss()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        container.addView(
            compose,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        owner.attachTo(container)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.OPAQUE,
        ).apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        windowManager.addView(container, params)
        root = container
    }

    fun hide() {
        val view = root ?: return
        root = null
        owner.destroy()
        runCatching { windowManager.removeView(view) }
    }
}

@Composable
private fun RecentsLockScreen(authenticator: Authenticator, onUnlocked: () -> Unit) {
    Surface(color = OlBlue, contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),
        ) {
            Text(
                text = stringResource(R.string.recents_locked_title),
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
