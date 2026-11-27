package ci.eoptions.optionlock.lock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RF-07, RF-09, RG-02 ; recettes QA-04 et QA-11. */
class LockDeciderTest {

    private var now = 0L
    private val sessions = LockSessions { now }
    private val decider = LockDecider(OWN, sessions)
    private val locked = setOf(WHATSAPP, GALLERY)

    private fun open(pkg: String, mode: RelockMode = RelockMode.IMMEDIATE) =
        decider.onForeground(pkg, locked, mode)

    @Test
    fun `une app verrouillee declenche l ecran de deverrouillage`() {
        assertTrue(open(WHATSAPP))
    }

    @Test
    fun `une app non verrouillee ne declenche rien`() {
        assertFalse(open(LAUNCHER))
    }

    @Test
    fun `l app reste ouverte apres deverrouillage`() {
        assertTrue(open(WHATSAPP))
        assertFalse(open(OWN)) // écran de déverrouillage
        sessions.markUnlocked(WHATSAPP)
        assertFalse(open(WHATSAPP))
    }

    @Test
    fun `mode immediat - quitter l app la re-verrouille`() {
        open(WHATSAPP); open(OWN); sessions.markUnlocked(WHATSAPP); open(WHATSAPP)
        open(LAUNCHER)
        assertTrue(open(WHATSAPP))
    }

    @Test
    fun `mode 5 minutes - retour avant le delai sans code`() {
        val mode = RelockMode.AFTER_5_MIN
        open(WHATSAPP, mode); open(OWN, mode); sessions.markUnlocked(WHATSAPP); open(WHATSAPP, mode)
        open(LAUNCHER, mode)
        now += 60_000L
        assertFalse(open(WHATSAPP, mode))
    }

    @Test
    fun `mode 5 minutes - retour apres le delai exige le code`() {
        val mode = RelockMode.AFTER_5_MIN
        open(WHATSAPP, mode); open(OWN, mode); sessions.markUnlocked(WHATSAPP); open(WHATSAPP, mode)
        open(LAUNCHER, mode)
        now += 5 * 60_000L + 10_000L
        assertTrue(open(WHATSAPP, mode))
    }

    @Test
    fun `extinction de l ecran - toutes les apps sont re-verrouillees`() {
        val mode = RelockMode.SCREEN_OFF
        open(WHATSAPP, mode); open(OWN, mode); sessions.markUnlocked(WHATSAPP); open(WHATSAPP, mode)
        sessions.clearAll()
        decider.reset()
        assertTrue(open(WHATSAPP, mode))
    }

    @Test
    fun `un meme evenement repete ne relance pas l ecran`() {
        assertTrue(open(WHATSAPP))
        assertFalse(open(WHATSAPP))
    }

    @Test
    fun `deverrouiller une app ne deverrouille pas les autres`() {
        open(WHATSAPP); open(OWN); sessions.markUnlocked(WHATSAPP); open(WHATSAPP)
        assertTrue(open(GALLERY))
    }

    private companion object {
        const val OWN = "ci.eoptions.optionlock"
        const val WHATSAPP = "com.whatsapp"
        const val GALLERY = "com.google.android.apps.photos"
        const val LAUNCHER = "com.android.launcher3"
    }
}
