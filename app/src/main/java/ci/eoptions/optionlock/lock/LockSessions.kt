package ci.eoptions.optionlock.lock

/**
 * Sessions de déverrouillage en mémoire, par application.
 *
 * Une session est ouverte après une authentification réussie. Elle est perdue
 * à l'extinction de l'écran, au redémarrage du processus ou selon le mode de
 * re-verrouillage (RF-09). En cas de doute, l'application est verrouillée (RG-02).
 */
class LockSessions(private val clock: () -> Long = System::currentTimeMillis) {

    private val unlockedAt = HashMap<String, Long>()
    private val leftAt = HashMap<String, Long>()

    @Synchronized
    fun markUnlocked(packageName: String) {
        unlockedAt[packageName] = clock()
        leftAt.remove(packageName)
    }

    /** L'utilisateur a quitté l'application (une autre est passée au premier plan). */
    @Synchronized
    fun onLeft(packageName: String) {
        if (packageName in unlockedAt && packageName !in leftAt) {
            leftAt[packageName] = clock()
        }
    }

    /** L'utilisateur est revenu dans l'application alors que sa session était encore valide. */
    @Synchronized
    fun onReturned(packageName: String) {
        leftAt.remove(packageName)
    }

    @Synchronized
    fun clearAll() {
        unlockedAt.clear()
        leftAt.clear()
    }

    @Synchronized
    fun isUnlocked(packageName: String, mode: RelockMode): Boolean {
        if (packageName !in unlockedAt) return false
        val left = leftAt[packageName] ?: return true
        val grace = mode.graceMillis
        val valid = grace == null || clock() - left < grace
        if (!valid) {
            unlockedAt.remove(packageName)
            leftAt.remove(packageName)
        }
        return valid
    }
}
