package ci.eoptions.optionlock.core.security

import ci.eoptions.optionlock.core.data.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface AuthResult {
    data object Success : AuthResult

    /** Code erroné ; [lockedForMs] > 0 si cet échec déclenche un blocage. */
    data class Failure(val lockedForMs: Long) : AuthResult

    /** Saisie refusée car un blocage est en cours. */
    data class LockedOut(val remainingMs: Long) : AuthResult
}

/** Vérifie le secret maître en appliquant la politique anti-force brute (RF-05). */
class Authenticator(
    private val settings: SettingsStore,
    private val hasher: PinHasher,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()

    suspend fun remainingLockout(): Long =
        BruteForcePolicy.remainingLockout(settings.bruteForceState.first(), clock())

    suspend fun attempt(pin: String): AuthResult = mutex.withLock {
        val state = settings.bruteForceState.first()
        val remaining = BruteForcePolicy.remainingLockout(state, clock())
        if (remaining > 0) return AuthResult.LockedOut(remaining)

        val secret = settings.secret.first() ?: return AuthResult.Failure(0)
        val valid = withContext(Dispatchers.Default) { hasher.verify(pin.toCharArray(), secret) }
        if (valid) {
            settings.saveBruteForceState(BruteForcePolicy.onSuccess())
            AuthResult.Success
        } else {
            val now = clock()
            val next = BruteForcePolicy.onFailure(state, now)
            settings.saveBruteForceState(next)
            AuthResult.Failure(BruteForcePolicy.remainingLockout(next, now))
        }
    }

    suspend fun createSecret(pin: String) {
        val secret = withContext(Dispatchers.Default) { hasher.create(pin.toCharArray()) }
        settings.saveSecret(secret)
        settings.saveBruteForceState(BruteForcePolicy.onSuccess())
    }
}
