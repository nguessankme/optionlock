package ci.eoptions.optionlock.recents

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Détection de l'écran des applications récentes selon les constructeurs. */
class RecentsDetectorTest {

    private val homes = setOf(PIXEL_LAUNCHER, SAMSUNG_LAUNCHER)

    private fun detect(pkg: String?, cls: String?, vararg texts: String) =
        RecentsDetector.isRecents(pkg, cls, texts.toList(), homes)

    @Test
    fun `activite dediee aux recentes`() {
        assertTrue(detect(SAMSUNG_LAUNCHER, "com.android.quickstep.RecentsActivity"))
        assertTrue(detect("com.android.systemui", "com.android.systemui.recents.RecentsActivity"))
    }

    @Test
    fun `etat du lanceur reconnu au titre de la fenetre`() {
        assertTrue(detect(PIXEL_LAUNCHER, "com.google.android.apps.nexuslauncher.NexusLauncherActivity", "Recent apps"))
        assertTrue(detect(PIXEL_LAUNCHER, "com.google.android.apps.nexuslauncher.NexusLauncherActivity", "Applications récentes"))
        assertTrue(detect(PIXEL_LAUNCHER, null, "Aperçu"))
    }

    @Test
    fun `ecran d accueil non confondu avec les recentes`() {
        assertFalse(detect(PIXEL_LAUNCHER, "com.google.android.apps.nexuslauncher.NexusLauncherActivity", "Home screen"))
        assertFalse(detect(PIXEL_LAUNCHER, "com.google.android.apps.nexuslauncher.NexusLauncherActivity"))
    }

    @Test
    fun `une application ordinaire n est jamais prise pour les recentes`() {
        assertFalse(detect("com.whatsapp", "com.whatsapp.HomeActivity", "Recent chats"))
    }

    @Test
    fun `evenement sans paquet ni classe`() {
        assertFalse(detect(null, null, "Recent apps"))
    }

    private companion object {
        const val PIXEL_LAUNCHER = "com.google.android.apps.nexuslauncher"
        const val SAMSUNG_LAUNCHER = "com.sec.android.app.launcher"
    }
}
