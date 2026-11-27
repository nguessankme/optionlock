package ci.eoptions.optionlock.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Vérificateur du secret maître tel qu'il est stocké (jamais le secret en clair). */
data class StoredSecret(
    val hash: String,
    val salt: String,
    val iterations: Int,
)

/**
 * Dérivation du code PIN.
 *
 * SPRINT 1 : PBKDF2-HMAC-SHA256 (disponible nativement), en attendant l'intégration
 * d'Argon2id (libsodium) prévue au sprint 2 conformément à RNF-03 et au dossier
 * d'architecture §4.1. Le format StoredSecret sera alors étendu avec l'algorithme utilisé.
 */
class PinHasher(private val iterations: Int = DEFAULT_ITERATIONS) {

    fun create(pin: CharArray): StoredSecret {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt, iterations)
        return StoredSecret(encode(hash), encode(salt), iterations)
    }

    fun verify(pin: CharArray, secret: StoredSecret): Boolean {
        val expected = Base64.getDecoder().decode(secret.hash)
        val salt = Base64.getDecoder().decode(secret.salt)
        val actual = derive(pin, salt, secret.iterations)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun derive(pin: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin, salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    companion object {
        const val DEFAULT_ITERATIONS = 310_000
        private const val SALT_BYTES = 16
        private const val KEY_BITS = 256
    }
}
