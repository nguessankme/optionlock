package ci.eoptions.optionlock.core.security

import org.junit.Assert.assertEquals
import org.junit.Test

/** RF-05, recette QA-09. */
class BruteForcePolicyTest {

    private fun fail(times: Int, start: BruteForceState = BruteForceState(), now: Long = 1_000L): BruteForceState {
        var state = start
        repeat(times) { state = BruteForcePolicy.onFailure(state, now) }
        return state
    }

    @Test
    fun `quatre echecs ne bloquent pas`() {
        val state = fail(4)
        assertEquals(0L, BruteForcePolicy.remainingLockout(state, 1_000L))
    }

    @Test
    fun `cinquieme echec bloque 30 secondes`() {
        val state = fail(5)
        assertEquals(30_000L, BruteForcePolicy.remainingLockout(state, 1_000L))
    }

    @Test
    fun `chaque nouvelle serie double le delai`() {
        assertEquals(60_000L, BruteForcePolicy.remainingLockout(fail(10), 1_000L))
        assertEquals(120_000L, BruteForcePolicy.remainingLockout(fail(15), 1_000L))
    }

    @Test
    fun `le delai est plafonne a 15 minutes`() {
        assertEquals(BruteForcePolicy.MAX_LOCKOUT_MS, BruteForcePolicy.lockoutDuration(series = 10))
        assertEquals(BruteForcePolicy.MAX_LOCKOUT_MS, BruteForcePolicy.remainingLockout(fail(100), 1_000L))
    }

    @Test
    fun `le blocage expire avec le temps`() {
        val state = fail(5, now = 1_000L)
        assertEquals(0L, BruteForcePolicy.remainingLockout(state, 31_000L))
    }

    @Test
    fun `un succes remet le compteur a zero`() {
        assertEquals(BruteForceState(), BruteForcePolicy.onSuccess())
    }
}
