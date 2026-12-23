package fr.antoninpamart.tntstore.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import fr.antoninpamart.tntstore.TntStoreApp
import fr.antoninpamart.tntstore.data.AppStatus
import java.util.concurrent.TimeUnit

/**
 * Cherche les mises à jour et enregistre les apps sur le compte, même app
 * fermée. WorkManager choisit le moment
 * exact pour ménager la batterie, et survit aux redémarrages du téléphone.
 */
class UpdateCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as TntStoreApp
        app.repository.refresh()
        val state = app.repository.state.value
        app.notifier.notify(state.entries.filter { it.status == AppStatus.UpdateAvailable })
        val synced = app.account.sync()
        return if ((state.failed || !synced) && runAttemptCount < 3) Result.retry() else Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                // Au premier lancement, l'écran montre déjà les mises à jour.
                .setInitialDelay(6, TimeUnit.HOURS)
                .build()
            // KEEP : si la tâche est déjà planifiée, ne pas repartir de zéro.
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("update-check", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
