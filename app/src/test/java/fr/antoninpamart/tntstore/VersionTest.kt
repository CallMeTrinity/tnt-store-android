package fr.antoninpamart.tntstore

import fr.antoninpamart.tntstore.data.Version
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    private fun version(text: String) = Version.parse(text)!!

    @Test
    fun `compare les nombres et non le texte`() {
        assertTrue(version("1.10.0") > version("1.9.0"))
        assertTrue(version("2.0.0") > version("1.99.99"))
    }

    @Test
    fun `le v du tag ne compte pas`() = assertEquals(0, version("v1.9.0").compareTo(version("1.9.0")))

    @Test
    fun `un nombre absent vaut zero`() = assertEquals(0, version("1.2").compareTo(version("1.2.0")))

    @Test
    fun `une version finale depasse sa beta`() {
        assertTrue(version("1.2.0") > version("1.2.0-beta"))
        assertTrue(version("1.2.1-beta") > version("1.2.0"))
    }

    @Test
    fun `classe les betas dans l'ordre`() {
        val ordered = listOf(
            "1.2.0-alpha", "1.2.0-beta", "1.2.0-beta.1", "1.2.0-beta.9", "1.2.0-beta.10", "1.2.0-rc.1", "1.2.0",
        )
        assertEquals(ordered, ordered.shuffled().sortedBy(::version))
        assertTrue(version("1.2.0-beta10") > version("1.2.0-beta9"))
    }

    @Test
    fun `refuse ce qui n'est pas une version`() {
        assertNull(Version.parse("dev-12"))
        assertNull(Version.parse(""))
        assertNull(Version.parse(null))
        assertNull(Version.parse("1.2.99999999999"))
    }
}
