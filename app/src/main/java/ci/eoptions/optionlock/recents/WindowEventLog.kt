package ci.eoptions.optionlock.recents

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Fenêtre vue par le service d'accessibilité (diagnostic de la détection des récentes). */
data class WindowEventEntry(
    val time: Long,
    val packageName: String,
    val className: String,
    val texts: String,
    val recents: Boolean,
)

/**
 * Journal en mémoire des dernières fenêtres vues. Il ne contient que des noms de paquets,
 * de classes et des titres de fenêtres, jamais le contenu des applications. Il est perdu
 * à l'arrêt du processus et n'est partagé que si l'utilisateur le décide (écran Diagnostic).
 */
object WindowEventLog {
    const val MAX_ENTRIES = 30

    private val _entries = MutableStateFlow<List<WindowEventEntry>>(emptyList())
    val entries: StateFlow<List<WindowEventEntry>> = _entries

    fun add(entry: WindowEventEntry) {
        _entries.update { (it + entry).takeLast(MAX_ENTRIES) }
    }

    fun clear() {
        _entries.value = emptyList()
    }

    fun toText(entries: List<WindowEventEntry>): String =
        entries.joinToString("\n") { e ->
            val tag = if (e.recents) "[RECENTS] " else ""
            "${e.time};$tag${e.packageName};${e.className};${e.texts}"
        }
}
