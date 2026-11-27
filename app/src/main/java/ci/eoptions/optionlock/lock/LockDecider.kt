package ci.eoptions.optionlock.lock

/**
 * Décide, à chaque changement d'application au premier plan, s'il faut afficher
 * l'écran de déverrouillage (RF-07). Logique pure, sans dépendance Android, testée sur JVM.
 *
 * Le paquet d'OptionLock lui-même (écran de déverrouillage, application principale)
 * est neutre : y passer ne met fin à aucune session.
 */
class LockDecider(
    private val ownPackage: String,
    private val sessions: LockSessions,
) {
    private var current: String? = null

    /** @return true si l'écran de déverrouillage doit être affiché pour [packageName]. */
    @Synchronized
    fun onForeground(packageName: String, locked: Set<String>, mode: RelockMode): Boolean {
        if (packageName == current) return false
        val previous = current
        current = packageName
        if (packageName == ownPackage) return false

        if (previous != null && previous != ownPackage) {
            sessions.onLeft(previous)
        }
        if (packageName !in locked) return false
        if (sessions.isUnlocked(packageName, mode)) {
            sessions.onReturned(packageName)
            return false
        }
        return true
    }

    /** À appeler à l'extinction de l'écran : la prochaine application vue sera réévaluée. */
    @Synchronized
    fun reset() {
        current = null
    }
}
