package ci.eoptions.optionlock.core.security

import kotlin.math.max
import kotlin.math.min

/** État persistant des échecs d'authentification (RF-05). */
data class BruteForceState(
    val failures: Int = 0,
    /** Fin du blocage, en millisecondes depuis l'epoch (0 = aucun blocage). */
    val lockoutUntil: Long = 0L,
)

/**
 * Politique anti-force brute (RF-05) :
 * après 5 échecs consécutifs, blocage de 30 s ; chaque nouvelle série de 5 échecs double le délai,
 * avec un plafond de 15 min. Le compteur revient à zéro après une authentification réussie.
 */
object BruteForcePolicy {
    const val THRESHOLD = 5
    const val BASE_LOCKOUT_MS = 30_000L
    const val MAX_LOCKOUT_MS = 15 * 60_000L

    fun remainingLockout(state: BruteForceState, now: Long): Long =
        max(0L, state.lockoutUntil - now)

    fun onFailure(state: BruteForceState, now: Long): BruteForceState {
        val failures = state.failures + 1
        val lockoutUntil = if (failures % THRESHOLD == 0) {
            now + lockoutDuration(series = failures / THRESHOLD)
        } else {
            state.lockoutUntil
        }
        return BruteForceState(failures, lockoutUntil)
    }

    fun onSuccess(): BruteForceState = BruteForceState()

    /** Durée du blocage pour la n-ième série de 5 échecs (n ≥ 1). */
    fun lockoutDuration(series: Int): Long {
        var duration = BASE_LOCKOUT_MS
        repeat(series - 1) {
            duration = min(duration * 2, MAX_LOCKOUT_MS)
        }
        return min(duration, MAX_LOCKOUT_MS)
    }
}
