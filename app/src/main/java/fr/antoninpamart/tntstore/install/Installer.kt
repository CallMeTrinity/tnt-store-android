package fr.antoninpamart.tntstore.install

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.SessionParams
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.content.IntentCompat
import fr.antoninpamart.tntstore.BuildConfig
import fr.antoninpamart.tntstore.R
import fr.antoninpamart.tntstore.data.InstalledApps
import fr.antoninpamart.tntstore.data.Release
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

/**
 * Un échec qu'on sait expliquer à l'utilisateur.
 *
 * @property code le nom de l'échec dans un signalement, ou `null` si le
 *   développeur n'y peut rien.
 */
class InstallException(@param:StringRes val userMessage: Int, val code: String?, val detail: String? = null) :
    Exception(detail)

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
    private val sendReport: suspend (InstallReport) -> Boolean,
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

    fun install(packageName: String, release: Release): Job {
        jobs[packageName]?.takeUnless { it.isCompleted }?.let { return it }
        return scope.launch { run(packageName, release) }.also { jobs[packageName] = it }
    }

    fun cancel(packageName: String) {
        jobs[packageName]?.cancel()
        setStatus(packageName, null)
    }

    /** Envoie le signalement préparé après un échec. Seul un geste de l'utilisateur l'appelle. */
    fun report(packageName: String) {
        val failure = _statuses.value[packageName] as? InstallStatus.Failed ?: return
        val report = failure.report ?: return
        if (failure.reportStatus == ReportStatus.Sending || failure.reportStatus == ReportStatus.Sent) return
        val sending = failure.copy(reportStatus = ReportStatus.Sending)
        setStatus(packageName, sending)
        scope.launch {
            val result = if (sendReport(report)) ReportStatus.Sent else ReportStatus.Failed
            // Entre-temps, l'utilisateur a pu relancer l'installation.
            _statuses.update {
                if (it[packageName] == sending) it + (packageName to sending.copy(reportStatus = result)) else it
            }
        }
    }

    private suspend fun run(packageName: String, release: Release) {
        var file: File? = null
        try {
            setStatus(packageName, InstallStatus.Queued)
            file = downloadSlots.withPermit {
                downloader.download(packageName, release.apk) {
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
            setStatus(packageName, InstallStatus.Failed(e.userMessage, e.toReport(packageName, release)))
        } catch (_: IOException) {
            setStatus(packageName, InstallStatus.Failed(R.string.error_download))
        } finally {
            file?.delete()
        }
    }

    private fun InstallException.toReport(packageName: String, release: Release): InstallReport? = code?.let {
        InstallReport(
            packageName = packageName,
            appVersion = release.tag.take(100),
            error = it,
            detail = detail?.take(500),
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".take(100),
            androidApi = Build.VERSION.SDK_INT,
            storeVersion = BuildConfig.VERSION_NAME,
        )
    }

    /** L'APK reçu est-il bien celui de l'app annoncée par le catalogue ? */
    private suspend fun check(packageName: String, file: File) = withContext(Dispatchers.IO) {
        val archive = context.packageManager.getPackageArchiveInfo(file.path, 0)
            ?: throw InstallException(R.string.error_invalid_apk, "invalid_apk")
        if (archive.packageName != packageName) throw InstallException(R.string.error_wrong_package, "wrong_package", archive.packageName)
        val installed = installedApps.find(packageName)
        if (installed != null && archive.longVersionCode < installed.versionCode) {
            throw InstallException(
                R.string.error_downgrade,
                "downgrade",
                "versionCode ${archive.longVersionCode} < ${installed.versionCode}",
            )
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
                        ?: throw InstallException(R.string.error_install, "install")
                    setStatus(packageName, InstallStatus.AwaitingConfirmation(intent))
                    _confirmations.trySend(intent)
                    continue
                }
                finished = true
                val detail = event.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                when (status) {
                    PackageInstaller.STATUS_SUCCESS -> return
                    // L'utilisateur a refusé : ce n'est pas une erreur.
                    PackageInstaller.STATUS_FAILURE_ABORTED -> throw CancellationException()
                    PackageInstaller.STATUS_FAILURE_CONFLICT ->
                        throw InstallException(R.string.error_conflict, "conflict", detail)
                    PackageInstaller.STATUS_FAILURE_STORAGE ->
                        throw InstallException(R.string.error_storage, code = null)
                    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                        throw InstallException(R.string.error_incompatible, "incompatible", detail)
                    PackageInstaller.STATUS_FAILURE_BLOCKED ->
                        throw InstallException(R.string.error_blocked, "blocked", detail)
                    else -> throw InstallException(R.string.error_install, "install", detail)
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
