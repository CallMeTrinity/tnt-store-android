package fr.antoninpamart.tntstore

import android.app.Application
import android.os.Build
import fr.antoninpamart.tntstore.account.AccountApi
import fr.antoninpamart.tntstore.account.AccountRepository
import fr.antoninpamart.tntstore.account.ApiException
import fr.antoninpamart.tntstore.account.DeviceSnapshot
import fr.antoninpamart.tntstore.account.SavedApp
import fr.antoninpamart.tntstore.account.SessionStore
import fr.antoninpamart.tntstore.account.deviceId
import fr.antoninpamart.tntstore.account.deviceName
import fr.antoninpamart.tntstore.data.BetaChannel
import fr.antoninpamart.tntstore.data.InstalledApps
import fr.antoninpamart.tntstore.data.StoreRepository
import fr.antoninpamart.tntstore.install.ApkDownloader
import fr.antoninpamart.tntstore.install.Installer
import fr.antoninpamart.tntstore.update.UpdateCheckWorker
import fr.antoninpamart.tntstore.update.UpdateNotifier
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import okhttp3.Cache
import okhttp3.OkHttpClient
import kotlin.getValue

/**
 * Créée une fois par processus, avant tout écran. Elle fabrique les objets
 * partagés, le rôle que tient le conteneur de services dans Symfony.
 */
class TntStoreApp : Application() {

    private val scope: CoroutineScope = MainScope()

    private val client by lazy {
        OkHttpClient.Builder()
            .cache(Cache(File(cacheDir, "http"), maxSize = 10L * 1024 * 1024))
            .build()
    }
    private val installedApps by lazy { InstalledApps(packageManager) }
    private val downloader by lazy { ApkDownloader(client, File(cacheDir, "apk")) }

    private val api by lazy { AccountApi(client, BuildConfig.API_URL) }

    val repository by lazy {
        StoreRepository(
            client = client,
            installedApps = installedApps,
            betaChannel = BetaChannel(this),
            catalogUrl = BuildConfig.CATALOG_URL,
            githubApi = BuildConfig.GITHUB_API,
            abis = Build.SUPPORTED_ABIS.toList(),
        )
    }
    val installer by lazy {
        Installer(this, downloader, installedApps, scope, onInstalled = repository::refreshInstalled) { report ->
            try {
                api.sendReport(report)
                true
            } catch (_: ApiException) {
                false
            }
        }
    }
    val notifier by lazy { UpdateNotifier(this) }
    val account by lazy {
        AccountRepository(
            api = api,
            store = SessionStore(File(noBackupFilesDir, "session.json")),
            deviceId = deviceId(),
            snapshot = ::snapshot,
        )
    }

    override fun onCreate() {
        super.onCreate()
        scope.launch(Dispatchers.IO) { downloader.clear() }
        UpdateCheckWorker.schedule(this)
        scope.launch { syncOnChange() }
    }

    /** Une app installée, mise à jour ou retirée, ou une connexion : le compte suit. */
    @OptIn(FlowPreview::class)
    private suspend fun syncOnChange() {
        combine(account.session, repository.state) { session, _ -> session?.token to snapshot() }
            .distinctUntilChanged()
            .debounce(2_000)
            .collect { account.sync() }
    }

    /** Sans catalogue, on ne sait pas quelles apps regarder : mieux vaut ne rien envoyer. */
    private fun snapshot(): DeviceSnapshot? {
        val entries = repository.state.value.entries.ifEmpty { return null }
        return DeviceSnapshot(
            name = deviceName(),
            apps = entries.mapNotNull { entry ->
                entry.installed?.let { SavedApp(entry.packageName, it.versionName?.take(100), it.versionCode) }
            },
        )
    }
}
