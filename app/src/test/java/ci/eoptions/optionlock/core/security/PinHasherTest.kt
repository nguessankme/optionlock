package ci.eoptions.optionlock.core.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RF-01 : le code n'est jamais stocké en clair (recette QA-01). */
class PinHasherTest {

    private val hasher = PinHasher(iterations = 1_000)

    @Test
    fun `le bon code est accepte`() {
        val secret = hasher.create("1234".toCharArray())
        assertTrue(hasher.verify("1234".toCharArray(), secret))
    }

    @Test
    fun `un mauvais code est refuse`() {
        val secret = hasher.create("1234".toCharArray())
        assertFalse(hasher.verify("1235".toCharArray(), secret))
    }

    @Test
    fun `le code n apparait pas dans le secret stocke`() {
        val secret = hasher.create("123456".toCharArray())
        assertFalse(secret.hash.contains("123456"))
        assertFalse(secret.salt.contains("123456"))
    }

    @Test
    fun `deux creations du meme code utilisent des sels differents`() {
        val a = hasher.create("1234".toCharArray())
        val b = hasher.create("1234".toCharArray())
        assertNotEquals(a.salt, b.salt)
        assertNotEquals(a.hash, b.hash)
    }
}
