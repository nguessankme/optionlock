package ci.eoptions.optionlock.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import ci.eoptions.optionlock.R
import ci.eoptions.optionlock.core.security.AuthResult
import ci.eoptions.optionlock.core.security.Authenticator
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Saisie du secret maître avec gestion des erreurs et du blocage anti-force brute (RF-05). */
@Composable
fun UnlockPanel(
    authenticator: Authenticator,
    title: String,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onBackground,
    messageColor: Color = MaterialTheme.colorScheme.error,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var wrong by remember { mutableStateOf(false) }
    var lockoutUntil by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        val remaining = authenticator.remainingLockout()
        if (remaining > 0) lockoutUntil = System.currentTimeMillis() + remaining
    }
    LaunchedEffect(lockoutUntil) {
        while (true) {
            now = System.currentTimeMillis()
            if (now >= lockoutUntil) break
            delay(250)
        }
    }

    val remainingSeconds = ((lockoutUntil - now).coerceAtLeast(0L) + 999L) / 1000L
    val message = when {
        remainingSeconds > 0 -> stringResource(R.string.lockout_message, remainingSeconds.toInt())
        wrong -> stringResource(R.string.unlock_wrong)
        else -> null
    }

    PinPad(
        title = title,
        message = message,
        enabled = !busy && remainingSeconds == 0L,
        contentColor = contentColor,
        messageColor = messageColor,
        modifier = modifier,
        onSubmit = { pin ->
            busy = true
            scope.launch {
                when (val result = authenticator.attempt(pin)) {
                    AuthResult.Success -> {
                        wrong = false
                        onUnlocked()
                    }
                    is AuthResult.Failure -> {
                        wrong = true
                        if (result.lockedForMs > 0) lockoutUntil = System.currentTimeMillis() + result.lockedForMs
                    }
                    is AuthResult.LockedOut -> lockoutUntil = System.currentTimeMillis() + result.remainingMs
                }
                busy = false
            }
        },
    )
}
