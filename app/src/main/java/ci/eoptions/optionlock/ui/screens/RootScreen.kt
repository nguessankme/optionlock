package ci.eoptions.optionlock.ui.screens

import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ci.eoptions.optionlock.AppContainer
import ci.eoptions.optionlock.R
import ci.eoptions.optionlock.container
import ci.eoptions.optionlock.core.security.Authenticator
import ci.eoptions.optionlock.ui.components.PinPad
import ci.eoptions.optionlock.ui.components.UnlockPanel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private enum class SecretState { LOADING, ABSENT, PRESENT }

/** Délai au-delà duquel l'application OptionLock elle-même redemande le code. */
private const val APP_RELOCK_MS = 30_000L

@Composable
fun OptionLockRoot() {
    val context = LocalContext.current
    val container = remember { context.container }
    val secretState by remember {
        container.settings.secret.map { if (it == null) SecretState.ABSENT else SecretState.PRESENT }
    }.collectAsStateWithLifecycle(initialValue = SecretState.LOADING)

    var unlocked by remember { mutableStateOf(false) }
    var stoppedAt by remember { mutableLongStateOf(0L) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { stoppedAt = SystemClock.elapsedRealtime() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (stoppedAt > 0L && SystemClock.elapsedRealtime() - stoppedAt > APP_RELOCK_MS) unlocked = false
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (secretState) {
            SecretState.LOADING -> Unit
            SecretState.ABSENT -> SetupPinScreen(container.authenticator, onDone = { unlocked = true })
            SecretState.PRESENT -> if (unlocked) {
                HomeScreen(container)
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding(),
                ) {
                    UnlockPanel(
                        authenticator = container.authenticator,
                        title = stringResource(R.string.unlock_title),
                        onUnlocked = { unlocked = true },
                    )
                }
            }
        }
    }
}

/** Création du code PIN au premier lancement (RF-01), avec double saisie. */
@Composable
private fun SetupPinScreen(authenticator: Authenticator, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var first by remember { mutableStateOf<String?>(null) }
    var mismatch by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
    ) {
        PinPad(
            title = stringResource(if (first == null) R.string.setup_title else R.string.setup_confirm_title),
            subtitle = stringResource(R.string.setup_subtitle),
            message = if (mismatch) stringResource(R.string.setup_mismatch) else null,
            enabled = !busy,
            onSubmit = { pin ->
                val expected = first
                when {
                    expected == null -> {
                        first = pin
                        mismatch = false
                    }
                    pin == expected -> {
                        busy = true
                        scope.launch {
                            authenticator.createSecret(pin)
                            onDone()
                        }
                    }
                    else -> {
                        first = null
                        mismatch = true
                    }
                }
            },
        )
    }
}

private enum class HomeTab(@param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    APPS(R.string.nav_apps, R.drawable.ic_nav_apps),
    PROTECTION(R.string.nav_protection, R.drawable.ic_nav_shield),
    DIAGNOSTICS(R.string.nav_diagnostics, R.drawable.ic_nav_speed),
}

@Composable
private fun HomeScreen(container: AppContainer) {
    var tab by rememberSaveable { mutableStateOf(HomeTab.APPS) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                HomeTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Icon(painterResource(item.icon), contentDescription = null) },
                        label = { Text(stringResource(item.label)) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                HomeTab.APPS -> AppsScreen(container)
                HomeTab.PROTECTION -> ProtectionScreen(container)
                HomeTab.DIAGNOSTICS -> DiagnosticsScreen(container)
            }
        }
    }
}
