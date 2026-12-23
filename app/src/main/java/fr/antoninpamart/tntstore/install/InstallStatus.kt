package fr.antoninpamart.tntstore.install

import android.content.Intent
import androidx.annotation.StringRes

/** Où en est l'installation d'une app. Absente de la liste = rien en cours. */
sealed interface InstallStatus {
    /** Attend son tour : une seule installation à la fois. */
    data object Queued : InstallStatus

    /** @property progress entre 0 et 1. */
    data class Downloading(val progress: Float) : InstallStatus

    data object Installing : InstallStatus

    /** Android demande l'accord de l'utilisateur ; [intent] ouvre sa fenêtre. */
    data class AwaitingConfirmation(val intent: Intent) : InstallStatus

    /** @property report `null` si l'échec vient du téléphone ou du réseau : rien à signaler. */
    data class Failed(
        @param:StringRes val message: Int,
        val report: InstallReport? = null,
        val reportStatus: ReportStatus = ReportStatus.Ready,
    ) : InstallStatus
}
