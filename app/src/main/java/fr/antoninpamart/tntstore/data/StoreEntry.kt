package fr.antoninpamart.tntstore.data

enum class AppStatus { UpdateAvailable, UpToDate, NotInstalled, Unavailable }

/** Une app du catalogue, ses versions publiées et ce qui est installé. */
data class StoreEntry(
    val app: CatalogApp,
    val packageName: String,
    val releases: List<Release>,
    val installed: InstalledApp?,
) {
    val latest: Release? = releases.latest()

    val status: AppStatus = run {
        val available = latest?.version
        val current = Version.parse(installed?.versionName)
        when {
            // Une version installée illisible (« dev-12 ») n'est jamais jugée
            // périmée : on ne propose pas d'écraser un build de test.
            available != null && current != null && available > current -> AppStatus.UpdateAvailable
            installed != null -> AppStatus.UpToDate
            latest != null -> AppStatus.NotInstalled
            else -> AppStatus.Unavailable
        }
    }
}
