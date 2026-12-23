package fr.antoninpamart.tntstore.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Une entrée de `apps.json`, le catalogue publié par le site. */
@Serializable
data class CatalogApp(
    /** Le compte ou l'organisation GitHub qui publie l'app. */
    val owner: String,
    val repo: String,
    val name: String = repo,
    val description: String = "",
    /** L'`applicationId` Android : c'est lui qui relie le catalogue au téléphone. */
    val packageName: String? = null,
)

/** Le JSON distant peut gagner des champs sans casser les apps déjà installées. */
internal val json = Json { ignoreUnknownKeys = true }

/**
 * Les apps du catalogue, rangées par propriétaire.
 * Sans `packageName`, impossible de savoir si l'app est installée : on l'ignore.
 */
fun parseCatalog(text: String): List<CatalogApp> =
    json.decodeFromString<List<CatalogApp>>(text)
        .filter { !it.packageName.isNullOrBlank() }
        .distinctBy { it.packageName }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.owner })
