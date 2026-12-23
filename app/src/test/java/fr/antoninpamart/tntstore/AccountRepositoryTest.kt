package fr.antoninpamart.tntstore

import fr.antoninpamart.tntstore.account.AccountApi
import fr.antoninpamart.tntstore.account.AccountRepository
import fr.antoninpamart.tntstore.account.ApiException
import fr.antoninpamart.tntstore.account.DeviceSnapshot
import fr.antoninpamart.tntstore.account.SavedApp
import fr.antoninpamart.tntstore.account.Session
import fr.antoninpamart.tntstore.account.SessionStore
import fr.antoninpamart.tntstore.install.InstallReport
import java.io.File
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AccountRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private val store by lazy { SessionStore(File(folder.root, "session.json")) }
    private var snapshot: DeviceSnapshot? = snapshot("1.0")

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    @Test
    fun `sans compte, rien n'est envoye`() = runBlocking {
        assertTrue(repository().sync())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `sans catalogue, rien n'est envoye`() = runBlocking {
        store.write(SESSION)
        snapshot = null
        assertTrue(repository().sync())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `la connexion survit a un redemarrage`() = runBlocking {
        respond(200, """{"token":"jeton","email":"moi@example.com"}""")
        repository().login("Moi@example.com", "123456")
        assertEquals(SESSION, repository().session.value)
    }

    @Test
    fun `n'envoie que les changements`() = runBlocking {
        store.write(SESSION)
        val repository = repository()
        repeat(2) { respond(200, "{}") }

        assertTrue(repository.sync())
        assertTrue(repository.sync())
        assertEquals(1, server.requestCount)

        snapshot = snapshot("1.1")
        assertTrue(repository.sync())
        assertEquals(2, server.requestCount)

        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/v1/devices/telephone", request.url.encodedPath)
        assertEquals("Bearer jeton", request.headers["Authorization"])
        assertEquals(
            """{"name":"S23","apps":[{"packageName":"a.b","versionName":"1.0","versionCode":1}]}""",
            request.body?.utf8(),
        )
    }

    @Test
    fun `un envoi rate est retente`() = runBlocking {
        store.write(SESSION)
        val repository = repository()
        respond(500)
        respond(200, "{}")
        assertFalse(repository.sync())
        assertTrue(repository.sync())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `une session refusee garde l'email et cesse d'envoyer`() = runBlocking {
        store.write(SESSION)
        val repository = repository()
        respond(401)
        assertTrue(repository.sync())
        assertEquals(Session("moi@example.com", token = null), repository.session.value)
        assertTrue(repository.sync())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `un code faux ne ferme pas la session`() {
        store.write(SESSION)
        val repository = repository()
        respond(401)
        val error = assertThrows(ApiException::class.java) {
            runBlocking { repository.login("moi@example.com", "000000") }
        }
        assertEquals(401, error.code)
        assertEquals(SESSION, repository.session.value)
    }

    @Test
    fun `la deconnexion marche meme si le serveur echoue`() = runBlocking {
        store.write(SESSION)
        val repository = repository()
        respond(500)
        repository.logout()
        assertNull(repository.session.value)
        assertNull(store.read())
    }

    @Test
    fun `un compte non supprime reste connecte`() {
        store.write(SESSION)
        val repository = repository()
        respond(500)
        assertThrows(ApiException::class.java) { runBlocking { repository.deleteAccount() } }
        assertEquals(SESSION, repository.session.value)
    }

    @Test
    fun `un signalement ne contient pas le jeton`() = runBlocking {
        respond(204)
        api().sendReport(InstallReport("a.b", "v1.0", "conflict", null, "Pixel", 37, "1.2.0"))
        val request = server.takeRequest()
        assertEquals("/v1/reports", request.url.encodedPath)
        assertNull(request.headers["Authorization"])
        assertEquals(
            """{"packageName":"a.b","appVersion":"v1.0","error":"conflict","detail":null,""" +
                """"deviceModel":"Pixel","androidApi":37,"storeVersion":"1.2.0"}""",
            request.body?.utf8(),
        )
    }

    private fun api() = AccountApi(OkHttpClient(), server.url("/").toString().removeSuffix("/"))

    private fun repository() = AccountRepository(
        api = api(),
        store = store,
        deviceId = "telephone",
        snapshot = { snapshot },
    )

    private fun respond(code: Int, body: String = "") =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    private fun snapshot(version: String) = DeviceSnapshot("S23", listOf(SavedApp("a.b", version, 1)))

    private companion object {
        val SESSION = Session("moi@example.com", "jeton")
    }
}
