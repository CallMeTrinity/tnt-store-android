package fr.antoninpamart.tntstore.data

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request

data class StoreState(
    val entries: List<StoreEntry> = emptyList(),
    val loading: Boolean = false,
    /** Le dernier rafraîchissement a échoué, en tout ou partie. */
    val failed: Boolean = false,
)

/**
 * La seule source de données de l'app : elle croise le catalogue, les releases
 * GitHub et les apps installées. Les écrans observent [state].
 *
 * Le cache HTTP d'OkHttp sert de sauvegarde locale : l'app s'affiche tout de
 * suite avec les dernières données connues, même sans réseau.
 */
class StoreRepository(
    private val client: OkHttpClient,
    private val installedApps: InstalledApps,
    private val betaChannel: BetaChannel,
    private val catalogUrl: String,
    private val githubApi: String,
    private val abis: List<String>,
) {
    private val _state = MutableStateFlow(StoreState())
    val state: StateFlow<StoreState> = _state.asStateFlow()

    private val refreshLock = Mutex()
    private var refreshedAt = 0L

    /** @param maxAgeMillis ne fait rien si les données sont plus récentes que ça. */
    suspend fun refresh(maxAgeMillis: Long = 0) = refreshLock.withLock {
        val age = System.currentTimeMillis() - refreshedAt
        if (refreshedAt != 0L && age in 0 until maxAgeMillis) return@withLock

        _state.update { it.copy(loading = true) }
        try {
            if (_state.value.entries.isEmpty()) load(CacheControl.FORCE_CACHE)
            // maxAge(0) : demande toujours au serveur si le cache est à jour.
            val complete = load(CacheControl.Builder().maxAge(0, TimeUnit.SECONDS).build())
            if (complete) refreshedAt = System.currentTimeMillis()
            _state.update { it.copy(failed = !complete) }
        } finally {
            _state.update { it.copy(loading = false) }
        }
    }

    /** Relit les versions installées, sans réseau. */
    fun refreshInstalled() = _state.update { state ->
        state.copy(entries = state.entries.map { it.copy(installed = installedApps.find(it.packageName)) })
    }

    /** Sans réseau : les préversions sont déjà dans les releases chargées. */
    fun setBeta(packageName: String, enabled: Boolean) {
        betaChannel.setEnabled(packageName, enabled)
        _state.update { state ->
            state.copy(entries = state.entries.map { if (it.packageName == packageName) it.copy(beta = enabled) else it })
        }
    }

    /** @return `false` si au moins une requête a échoué. */
    private suspend fun load(cache: CacheControl): Boolean = coroutineScope {
        val catalog = fetch(catalogUrl, cache, ::parseCatalog) ?: return@coroutineScope false
        val known = _state.value.entries.associateBy { it.packageName }

        // Une requête par app, toutes en parallèle.
        val releases = catalog.map { app ->
            async {
                fetch("$githubApi/repos/${app.owner}/${app.repo}/releases?per_page=20", cache) {
                    parseReleases(it, abis)
                }
            }
        }.awaitAll()

        val entries = catalog.zip(releases) { app, fetched ->
            val packageName = app.packageName!! // garanti par parseCatalog
            StoreEntry(
                app = app,
                packageName = packageName,
                releases = fetched ?: known[packageName]?.releases.orEmpty(),
                installed = installedApps.find(packageName),
                beta = betaChannel.isEnabled(packageName),
            )
        }
        _state.update { it.copy(entries = entries) }
        releases.none { it == null }
    }

    /** `null` en cas d'échec réseau, de réponse en erreur ou de JSON invalide. */
    private suspend fun <T> fetch(url: String, cache: CacheControl, parse: (String) -> T): T? =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(url).cacheControl(cache).build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) parse(response.body.string()) else null
                }
            } catch (_: IOException) {
                null
            } catch (_: SerializationException) {
                null
            }
        }
}
