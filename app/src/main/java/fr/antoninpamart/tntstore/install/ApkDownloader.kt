package fr.antoninpamart.tntstore.install

import fr.antoninpamart.tntstore.R
import fr.antoninpamart.tntstore.data.Apk
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request

/** Télécharge un APK et vérifie que le fichier reçu est bien celui publié. */
class ApkDownloader(private val client: OkHttpClient, private val directory: File) {

    /** Supprime les restes d'une installation interrompue. */
    fun clear() {
        directory.deleteRecursively()
    }

    suspend fun download(packageName: String, apk: Apk, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val expected = apk.sha256 ?: throw InstallException(R.string.error_no_digest, "no_digest")
            directory.mkdirs()
            val file = File(directory, "$packageName.apk")
            val digest = MessageDigest.getInstance("SHA-256")

            // no-store : inutile de garder l'APK dans le cache HTTP.
            val request = Request.Builder().url(apk.url)
                .cacheControl(CacheControl.Builder().noStore().build())
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                file.outputStream().use { output ->
                    val input = response.body.byteStream()
                    val buffer = ByteArray(64 * 1024)
                    var received = 0L
                    var shownPercent = -1
                    while (true) {
                        // Lève une exception si l'utilisateur a annulé.
                        ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        received += count
                        val percent = if (apk.size > 0) (received * 100 / apk.size).toInt() else 0
                        if (percent != shownPercent) {
                            shownPercent = percent
                            onProgress((percent / 100f).coerceAtMost(1f))
                        }
                    }
                }
            }

            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(expected, ignoreCase = true)) {
                file.delete()
                throw InstallException(R.string.error_digest, "digest")
            }
            file
        }
}
