package fr.antoninpamart.tntstore.install

import kotlinx.serialization.Serializable

/** Tout ce que contient un signalement. L'écran l'affiche avant l'envoi. */
@Serializable
data class InstallReport(
    val packageName: String,
    val appVersion: String,
    /** Le type d'échec, stable d'une version à l'autre (« conflict »). */
    val error: String,
    /** Le message d'Android, quand il y en a un. */
    val detail: String?,
    val deviceModel: String,
    val androidApi: Int,
    val storeVersion: String,
)

enum class ReportStatus { Ready, Sending, Sent, Failed }
