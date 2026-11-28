package ci.eoptions.optionlock.recents

/**
 * Reconnaît l'écran des applications récentes à partir d'un événement de fenêtre
 * reçu par le service d'accessibilité. Logique pure, testée sur JVM.
 *
 * Selon le constructeur, l'écran des récentes est :
 * - une activité dédiée (classe contenant « Recents », par exemple com.android.quickstep.RecentsActivity) ;
 * - un état du lanceur d'applications (Pixel) ou de SystemUI, reconnaissable au titre de la fenêtre.
 */
object RecentsDetector {

    private const val SYSTEM_UI = "com.android.systemui"

    private val classHints = listOf("recentsactivity", "recents", "overview")

    private val titleHints = listOf(
        "recent", // Recent apps, Recents
        "récent", // Applications récentes
        "overview",
        "aperçu",
        "vue d'ensemble",
        "vue d’ensemble",
    )

    /**
     * @param packageName paquet à l'origine de l'événement.
     * @param className classe de la fenêtre ou de l'activité.
     * @param texts textes associés : texte de l'événement, description, titre de la fenêtre active.
     * @param homePackages paquets des lanceurs d'applications installés.
     */
    fun isRecents(
        packageName: String?,
        className: String?,
        texts: List<CharSequence>,
        homePackages: Set<String>,
    ): Boolean {
        val cls = className?.lowercase().orEmpty()
        if (classHints.any { cls.contains(it) }) return true

        val pkg = packageName ?: return false
        if (pkg != SYSTEM_UI && pkg !in homePackages) return false
        return texts.any { text ->
            val value = text.toString().lowercase()
            titleHints.any { value.contains(it) }
        }
    }
}
