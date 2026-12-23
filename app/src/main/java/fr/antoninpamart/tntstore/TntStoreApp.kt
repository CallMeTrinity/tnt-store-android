package fr.antoninpamart.tntstore

import android.app.Application
import android.os.Build
import fr.antoninpamart.tntstore.data.InstalledApps
import fr.antoninpamart.tntstore.data.StoreRepository
import fr.antoninpamart.tntstore.install.ApkDownloader
import fr.antoninpamart.tntstore.install.Installer
import fr.antoninpamart.tntstore.update.UpdateCheckWorker
import fr.antoninpamart.tntstore.update.UpdateNotifier
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import okhttp3.Cache
import okhttp3.OkHttpClient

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

    val repository by lazy {
        StoreRepository(
            client = client,
            installedApps = installedApps,
            catalogUrl = BuildConfig.CATALOG_URL,
            githubApi = BuildConfig.GITHUB_API,
            abis = Build.SUPPORTED_ABIS.toList(),
        )
    }
    val installer by lazy {
        Installer(this, downloader, installedApps, scope, onInstalled = repository::refreshInstalled)
    }
    val notifier by lazy { UpdateNotifier(this) }

    override fun onCreate() {
        super.onCreate()
        scope.launch(Dispatchers.IO) { downloader.clear() }
        UpdateCheckWorker.schedule(this)
    }
}
