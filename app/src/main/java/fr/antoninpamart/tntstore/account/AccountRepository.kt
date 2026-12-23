package fr.antoninpamart.tntstore.account

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Le compte, facultatif : sans session, rien ne part du téléphone.
 *
 * @param deviceId propre à ce téléphone (voir `deviceId()`).
 * @param snapshot l'état actuel, ou `null` tant que le catalogue n'est pas chargé.
 */
class AccountRepository(
    private val api: AccountApi,
    private val store: SessionStore,
    val deviceId: String,
    private val snapshot: () -> DeviceSnapshot?,
) {
    private val _session = MutableStateFlow(store.read())
    val session: StateFlow<Session?> = _session.asStateFlow()

    private val syncLock = Mutex()
    private var lastSync: Pair<String, DeviceSnapshot>? = null

    suspend fun requestCode(email: String) = api.requestCode(email)

    suspend fun login(email: String, code: String) {
        val result = api.verify(email, code)
        save(Session(result.email, result.token))
    }

    /** Ferme la session ici, même hors ligne. La liste enregistrée reste sur le compte. */
    suspend fun logout() {
        val token = _session.value?.token
        save(null)
        if (token != null) {
            try {
                api.logout(token)
            } catch (_: ApiException) {
                // Le jeton n'existe plus sur ce téléphone et expirera sur le serveur.
            }
        }
    }

    suspend fun deleteAccount() {
        authorized { api.deleteAccount(it) }
        save(null)
    }

    suspend fun devices(): List<Device> = authorized { api.devices(it) }

    suspend fun removeDevice(id: String) = authorized { api.deleteDevice(it, id) }

    /**
     * Enregistre les apps de ce téléphone, si elles ont changé depuis le dernier
     * envoi. Seules les apps du catalogue en font partie.
     *
     * @return `false` si l'envoi a échoué et mérite un nouvel essai.
     */
    suspend fun sync(): Boolean = syncLock.withLock {
        val token = _session.value?.token ?: return@withLock true
        val current = snapshot() ?: return@withLock true
        if (lastSync == token to current) return@withLock true
        try {
            authorized { api.saveDevice(it, deviceId, current) }
            lastSync = token to current
            true
        } catch (e: ApiException) {
            // Session fermée : réessayer ne servirait à rien, il faut se reconnecter.
            e.code == 401
        }
    }

    private suspend fun <T> authorized(call: suspend (String) -> T): T {
        val session = _session.value
        val token = session?.token ?: throw ApiException(401)
        try {
            return call(token)
        } catch (e: ApiException) {
            // Sauf si l'utilisateur s'est déconnecté ou reconnecté entre-temps.
            if (e.code == 401 && _session.value == session) save(session.copy(token = null))
            throw e
        }
    }

    private fun save(session: Session?) {
        store.write(session)
        _session.value = session
    }
}
