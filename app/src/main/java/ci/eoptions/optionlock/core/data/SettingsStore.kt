package ci.eoptions.optionlock.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ci.eoptions.optionlock.core.security.BruteForceState
import ci.eoptions.optionlock.core.security.StoredSecret
import ci.eoptions.optionlock.lock.RelockMode
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Réglages et état persistant d'OptionLock.
 *
 * SPRINT 1 : DataStore non chiffré. Le chiffrement par Tink (clé protégée par
 * l'Android Keystore, RNF-03) est prévu au sprint 2.
 */
class SettingsStore(context: Context) {

    private val store = context.applicationContext.dataStore

    private object Keys {
        val LOCKED = stringSetPreferencesKey("locked_packages")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_ITERATIONS = intPreferencesKey("pin_iterations")
        val PROTECTION = booleanPreferencesKey("protection_enabled")
        val RELOCK = stringPreferencesKey("relock_mode")
        val FAILURES = intPreferencesKey("failed_attempts")
        val LOCKOUT_UNTIL = longPreferencesKey("lockout_until")
        val RECENTS_GUARD = booleanPreferencesKey("recents_guard")
    }

    private val data: Flow<Preferences> = store.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val lockedPackages: Flow<Set<String>> =
        data.map { it[Keys.LOCKED] ?: emptySet() }.distinctUntilChanged()

    val secret: Flow<StoredSecret?> = data.map { prefs ->
        val hash = prefs[Keys.PIN_HASH]
        val salt = prefs[Keys.PIN_SALT]
        val iterations = prefs[Keys.PIN_ITERATIONS]
        if (hash != null && salt != null && iterations != null) StoredSecret(hash, salt, iterations) else null
    }.distinctUntilChanged()

    val protectionEnabled: Flow<Boolean> =
        data.map { it[Keys.PROTECTION] ?: false }.distinctUntilChanged()

    val relockMode: Flow<RelockMode> = data.map { prefs ->
        prefs[Keys.RELOCK]?.let { name -> RelockMode.entries.firstOrNull { it.name == name } }
            ?: RelockMode.IMMEDIATE
    }.distinctUntilChanged()

    /** Option « Masquer l'écran des applications récentes » (désactivée par défaut). */
    val recentsGuard: Flow<Boolean> =
        data.map { it[Keys.RECENTS_GUARD] ?: false }.distinctUntilChanged()

    val bruteForceState: Flow<BruteForceState> = data.map { prefs ->
        BruteForceState(
            failures = prefs[Keys.FAILURES] ?: 0,
            lockoutUntil = prefs[Keys.LOCKOUT_UNTIL] ?: 0L,
        )
    }.distinctUntilChanged()

    suspend fun setLocked(packageName: String, locked: Boolean) {
        store.edit { prefs ->
            val current = prefs[Keys.LOCKED] ?: emptySet()
            prefs[Keys.LOCKED] = if (locked) current + packageName else current - packageName
        }
    }

    suspend fun saveSecret(secret: StoredSecret) {
        store.edit { prefs ->
            prefs[Keys.PIN_HASH] = secret.hash
            prefs[Keys.PIN_SALT] = secret.salt
            prefs[Keys.PIN_ITERATIONS] = secret.iterations
        }
    }

    suspend fun setProtectionEnabled(enabled: Boolean) {
        store.edit { it[Keys.PROTECTION] = enabled }
    }

    suspend fun setRelockMode(mode: RelockMode) {
        store.edit { it[Keys.RELOCK] = mode.name }
    }

    suspend fun setRecentsGuard(enabled: Boolean) {
        store.edit { it[Keys.RECENTS_GUARD] = enabled }
    }

    suspend fun saveBruteForceState(state: BruteForceState) {
        store.edit { prefs ->
            prefs[Keys.FAILURES] = state.failures
            prefs[Keys.LOCKOUT_UNTIL] = state.lockoutUntil
        }
    }
}
