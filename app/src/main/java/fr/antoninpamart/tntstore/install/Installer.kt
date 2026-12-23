package fr.antoninpamart.tntstore.install

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.SessionParams
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.core.content.IntentCompat
import fr.antoninpamart.tntstore.R
import fr.antoninpamart.tntstore.data.Apk
import fr.antoninpamart.tntstore.data.InstalledApps
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Un échec qu'on sait expliquer à l'utilisateur. */
class InstallException(@param:StringRes val userMessage: Int) : Exception()

/**
 * Installe et met à jour les apps avec le `PackageInstaller` d'Android :
 *
 *  1. on ouvre une session et on y copie l'APK ;
 *  2. `commit()` rend la main aussitôt, Android travaille dans son coin ;
 *  3. il envoie le résultat à [InstallReceiver], qui le transmet à [onResult].
 *
 * Entre les deux, Android peut demander l'accord de l'utilisateur. C'est
 * toujours le cas pour une première installation. Une mise à jour s'en passe
 * si TNT Store a lui-même installé la version en place.
 *
 * @param scope vit aussi longtemps que l'app : changer d'écran n'interrompt rien.
 *   Doit tourner sur le thread principal.
 */
class Installer(
    private val context: Context,
    private val downloader: ApkDownloader,
    private val installedApps: InstalledApps,
    private val scope: CoroutineScope,
    private val onInstalled: () -> Unit,
) {
    private val packageInstaller = context.packageManager.packageInstaller

    private val _statuses = MutableStateFlow<Map<String, InstallStatus>>(emptyMap())
    val statuses: StateFlow<Map<String, InstallStatus>> = _statuses.asStateFlow()

    private val _confirmations = Channel<Intent>(Channel.UNLIMITED)

    /** Fenêtres de confirmation à ouvrir, chacune une seule fois. */
    val confirmations: Flow<Intent> = _confirmations.receiveAsFlow()

    private val jobs = mutableMapOf<String, Job>()
    private val results = ConcurrentHashMap<Int, Channel<Intent>>()
    private val downloadSlots = Semaphore(2)
    private val sessionLock = Mutex()

    fun install(packageName: String, apk: Apk): Job {
        jobs[packageName]?.takeUnless { it.isCompleted }?.let { return it }
        return scope.launch { run(packageName, apk) }.also { jobs[packageName] = it }
    }

    fun cancel(packageName: String) {
        jobs[packageName]?.cancel()
        setStatus(packageName, null)
    }

    private suspend fun run(packageName: String, apk: Apk) {
        var file: File? = null
        try {
            setStatus(packageName, InstallStatus.Queued)
            file = downloadSlots.withPermit {
                downloader.download(packageName, apk) {
                    setStatus(packageName, InstallStatus.Downloading(it))
                }
            }
            check(packageName, file)
            setStatus(packageName, InstallStatus.Queued)
            // Une session à la fois, sinon les fenêtres d'Android s'empilent.
            sessionLock.withLock {
                setStatus(packageName, InstallStatus.Installing)
                runSession(packageName, file)
            }
            onInstalled()
            setStatus(packageName, null)
        } catch (e: CancellationException) {
            setStatus(packageName, null)
            throw e
        } catch (e: InstallException) {
            setStatus(packageName, InstallStatus.Failed(e.userMessage))
        } catch (_: IOException) {
            setStatus(packageName, InstallStatus.Failed(R.string.error_download))
        } finally {
            file?.delete()
        }
    }

    /** L'APK reçu est-il bien celui de l'app annoncée par le catalogue ? */
    private suspend fun check(packageName: String, file: File) = withContext(Dispatchers.IO) {
        val archive = context.packageManager.getPackageArchiveInfo(file.path, 0)
            ?: throw InstallException(R.string.error_invalid_apk)
        if (archive.packageName != packageName) throw InstallException(R.string.error_wrong_package)
        val installed = installedApps.find(packageName)
        if (installed != null && archive.longVersionCode < installed.versionCode) {
            throw InstallException(R.string.error_downgrade)
        }
    }

    private suspend fun runSession(packageName: String, file: File) {
        val params = SessionParams(SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(packageName)
            setSize(file.length())
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            // Une demande, pas une garantie : Android décide.
            setRequireUserAction(SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = withContext(Dispatchers.IO) { packageInstaller.createSession(params) }
        val events = Channel<Intent>(Channel.UNLIMITED)
        results[sessionId] = events
        var finished = false
        try {
            withContext(Dispatchers.IO) {
                packageInstaller.openSession(sessionId).use { session ->
                    session.openWrite("base.apk", 0, file.length()).use { output ->
                        file.inputStream().use { it.copyTo(output) }
                        session.fsync(output)
                    }
                    session.commit(resultIntent(sessionId).intentSender)
                }
            }
            for (event in events) {
                val status = event.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    val intent = IntentCompat.getParcelableExtra(event, Intent.EXTRA_INTENT, Intent::class.java)
                        ?: throw InstallException(R.string.error_install)
                    setStatus(packageName, InstallStatus.AwaitingConfirmation(intent))
                    _confirmations.trySend(intent)
                    continue
                }
                finished = true
                when (status) {
                    PackageInstaller.STATUS_SUCCESS -> return
                    // L'utilisateur a refusé : ce n'est pas une erreur.
                    PackageInstaller.STATUS_FAILURE_ABORTED -> throw CancellationException()
                    PackageInstaller.STATUS_FAILURE_CONFLICT -> throw InstallException(R.string.error_conflict)
                    PackageInstaller.STATUS_FAILURE_STORAGE -> throw InstallException(R.string.error_storage)
                    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> throw InstallException(R.string.error_incompatible)
                    PackageInstaller.STATUS_FAILURE_BLOCKED -> throw InstallException(R.string.error_blocked)
                    else -> throw InstallException(R.string.error_install)
                }
            }
        } finally {
            results.remove(sessionId)
            // Échoue si Android a déjà fermé la session, sans conséquence.
            if (!finished) runCatching { packageInstaller.abandonSession(sessionId) }
        }
    }

    /**
     * Un `PendingIntent` est une enveloppe que l'on confie au système : il
     * pourra l'envoyer plus tard en notre nom. MUTABLE est nécessaire ici, car
     * Android y ajoute le résultat.
     */
    private fun resultIntent(sessionId: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        sessionId,
        Intent(context, InstallReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )

    internal fun onResult(intent: Intent) {
        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        results[sessionId]?.trySend(intent)
    }

    private fun setStatus(packageName: String, status: InstallStatus?) = _statuses.update {
        if (status == null) it - packageName else it + (packageName to status)
    }
}
