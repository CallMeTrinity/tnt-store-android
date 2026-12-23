package fr.antoninpamart.tntstore

import fr.antoninpamart.tntstore.data.AppStatus
import fr.antoninpamart.tntstore.data.CatalogApp
import fr.antoninpamart.tntstore.data.InstalledApp
import fr.antoninpamart.tntstore.data.Release
import fr.antoninpamart.tntstore.data.StoreEntry
import fr.antoninpamart.tntstore.data.latest
import fr.antoninpamart.tntstore.data.parseCatalog
import fr.antoninpamart.tntstore.data.parseReleases
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {
    private val abis = listOf("arm64-v8a", "armeabi-v7a")

    private fun asset(name: String) =
        """{"name":"$name","size":10,"digest":"sha256:abc","browser_download_url":"https://x/$name"}"""

    private fun release(tag: String, vararg assets: String, extra: String = "") =
        """{"tag_name":"$tag","body":null,"published_at":"2026-12-23T14:45:24Z"$extra,"assets":[${assets.joinToString()}]}"""

    private fun releases(vararg json: String): List<Release> = parseReleases("[${json.joinToString()}]", abis)

    @Test
    fun `ignore les entrees sans packageName et les champs inconnus`() {
        val apps = parseCatalog(
            """[{"owner":"a","repo":"b"},{"owner":"a","repo":"c","packageName":"x.y","icon":"/i.png"}]"""
        )
        assertEquals(listOf("x.y"), apps.map { it.packageName })
        assertEquals("c", apps.single().name)
    }

    @Test
    fun `range les apps par proprietaire sans tenir compte des majuscules`() {
        val apps = parseCatalog(
            """[{"owner":"Zoe","repo":"z","packageName":"z"},{"owner":"bob","repo":"b2","packageName":"b2"},
                {"owner":"Alice","repo":"a","packageName":"a"},{"owner":"bob","repo":"b1","packageName":"b1"}]"""
        )
        // À l'intérieur d'un propriétaire, l'ordre du catalogue est gardé.
        assertEquals(listOf("a", "b2", "b1", "z"), apps.map { it.packageName })
    }

    @Test
    fun `ignore les brouillons et les releases sans APK`() {
        val result = releases(
            release("v3.0.0", asset("app.apk"), extra = ""","draft":true"""),
            release("v2.0.0", asset("mapping.txt.gz")),
            release("v1.0.0", asset("mapping.txt.gz"), asset("app.apk")),
        )
        assertEquals(listOf("v1.0.0"), result.map { it.tag })
        assertEquals("abc", result.single().apk.sha256)
    }

    @Test
    fun `choisit l'APK de l'architecture du telephone`() {
        val split = releases(release("v1.0.0", asset("app-x86_64.apk"), asset("app-arm64-v8a.apk")))
        assertEquals("https://x/app-arm64-v8a.apk", split.single().apk.url)
        assertEquals(emptyList<Release>(), releases(release("v1.0.0", asset("app-x86_64.apk"))))
    }

    @Test
    fun `propose la plus haute version stable`() {
        val beta = release("v2.0.0", asset("a.apk"), extra = ""","prerelease":true""")
        assertEquals(
            "v1.10.0",
            releases(beta, release("v1.9.0", asset("a.apk")), release("v1.10.0", asset("a.apk"))).latest()?.tag,
        )
        assertEquals("v2.0.0", releases(beta).latest()?.tag)
        assertNull(emptyList<Release>().latest())
    }

    @Test
    fun `le canal beta ajoute les preversions`() {
        fun beta(tag: String) = release(tag, asset("a.apk"), extra = ""","prerelease":true""")
        val stable = release("v1.2.0", asset("a.apk"))
        assertEquals("v1.3.0-beta.2", releases(beta("v1.3.0-beta.1"), stable, beta("v1.3.0-beta.2")).latest(beta = true)?.tag)
        // La stable sortie après la bêta la remplace.
        assertEquals("v1.2.0", releases(beta("v1.2.0-beta.9"), stable).latest(beta = true)?.tag)
    }

    @Test
    fun `quitter le canal beta garde la version installee`() {
        val published = releases(
            release("v1.3.0-beta.1", asset("a.apk"), extra = ""","prerelease":true"""),
            release("v1.2.0", asset("a.apk")),
        )
        fun entry(installed: String, beta: Boolean) =
            StoreEntry(CatalogApp("a", "b"), "x.y", published, InstalledApp(installed, 1), beta)

        assertEquals(AppStatus.UpToDate, entry("1.2.0", beta = false).status)
        assertEquals(AppStatus.UpdateAvailable, entry("1.2.0", beta = true).status)
        assertEquals(AppStatus.UpToDate, entry("1.3.0-beta.1", beta = false).status)
        assertTrue(entry("1.3.0-beta.1", beta = false).runsPrerelease)
        assertFalse(entry("1.2.0", beta = false).runsPrerelease)
    }

    @Test
    fun `deduit l'etat de l'app`() {
        val published = releases(release("v1.9.0", asset("a.apk")))
        fun status(installed: String?, releases: List<Release> = published) = StoreEntry(
            app = CatalogApp("a", "b"),
            packageName = "x.y",
            releases = releases,
            installed = installed?.let { InstalledApp(it, 1) },
        ).status

        assertEquals(AppStatus.UpdateAvailable, status("1.8.0"))
        assertEquals(AppStatus.UpToDate, status("1.9.0"))
        assertEquals(AppStatus.UpToDate, status("2.0.0"))
        assertEquals(AppStatus.UpToDate, status("dev-12"))
        assertEquals(AppStatus.NotInstalled, status(null))
        assertEquals(AppStatus.Unavailable, status(null, emptyList()))
    }
}
