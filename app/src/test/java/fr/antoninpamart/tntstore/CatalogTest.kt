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
import org.junit.Assert.assertNull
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
