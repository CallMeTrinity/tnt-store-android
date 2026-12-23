package fr.antoninpamart.tntstore.data

import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Une version publiée, telle que l'app l'utilise. */
data class Release(
    val tag: String,
    val notes: String,
    val prerelease: Boolean,
    val date: Instant?,
    val apk: Apk,
) {
    val version: Version? = Version.parse(tag)
}

data class Apk(
    val url: String,
    val size: Long,
    /** Empreinte fournie par GitHub, en hexadécimal. */
    val sha256: String?,
)

// Ce que renvoie l'API GitHub. Ces classes ne sortent pas de ce fichier.

@Serializable
private data class GitHubRelease(
    @SerialName("tag_name") val tag: String,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
private data class GitHubAsset(
    val name: String,
    val size: Long,
    val digest: String? = null,
    @SerialName("browser_download_url") val url: String,
)

private val knownAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

/** @param abis architectures du téléphone, de la préférée à la moins bonne. */
fun parseReleases(text: String, abis: List<String>): List<Release> =
    json.decodeFromString<List<GitHubRelease>>(text)
        .filterNot { it.draft }
        .mapNotNull { release ->
            val asset = release.assets.pickApk(abis) ?: return@mapNotNull null
            Release(
                tag = release.tag,
                notes = release.body.orEmpty(),
                prerelease = release.prerelease,
                date = release.publishedAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
                apk = Apk(
                    url = asset.url,
                    size = asset.size,
                    sha256 = asset.digest?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
                ),
            )
        }

/**
 * Si la release contient un APK par architecture, prend celui du téléphone.
 * Sinon, prend celui dont le nom ne cite aucune architecture.
 */
private fun List<GitHubAsset>.pickApk(abis: List<String>): GitHubAsset? {
    val apks = filter { it.name.endsWith(".apk", ignoreCase = true) }
    return abis.firstNotNullOfOrNull { abi -> apks.find { it.name.contains(abi) } }
        ?: apks.find { apk -> knownAbis.none { apk.name.contains(it) } }
}

/**
 * La version à proposer : la plus haute stable, ou à défaut une préversion.
 *
 * @param beta met les préversions à égalité. Une stable plus haute l'emporte
 *   toujours : on ne reste pas bloqué sur une vieille bêta.
 */
fun List<Release>.latest(beta: Boolean = false): Release? {
    val candidates = if (beta) this else filterNot { it.prerelease }.ifEmpty { this }
    return candidates.filter { it.version != null }.maxByOrNull { it.version!! }
        ?: candidates.firstOrNull()
}
