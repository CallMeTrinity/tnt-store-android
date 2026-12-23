package fr.antoninpamart.tntstore.account

import fr.antoninpamart.tntstore.data.json
import fr.antoninpamart.tntstore.install.InstallReport
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

@Serializable
data class SavedApp(val packageName: String, val versionName: String?, val versionCode: Long)

/** Ce que l'app envoie : l'état complet du téléphone, qui remplace le précédent. */
@Serializable
data class DeviceSnapshot(val name: String, val apps: List<SavedApp>)

@Serializable
data class Device(val id: String, val name: String, val updatedAt: String, val apps: List<SavedApp>)

@Serializable
data class LoginResult(val token: String, val email: String)

/** @property code le statut HTTP, ou `null` si le serveur n'a pas répondu correctement. */
class ApiException(val code: Int?, cause: Throwable? = null) : Exception("HTTP $code", cause)

/** Les routes de l'API (dossier `api/` du dépôt). Lève [ApiException] en cas d'échec. */
class AccountApi(private val client: OkHttpClient, private val baseUrl: String) {

    suspend fun requestCode(email: String) {
        call("POST", "/v1/auth/code", body = json.encodeToString(mapOf("email" to email)))
    }

    suspend fun verify(email: String, code: String): LoginResult =
        decode(call("POST", "/v1/auth/verify", body = json.encodeToString(mapOf("email" to email, "code" to code))))

    suspend fun logout(token: String) {
        call("POST", "/v1/auth/logout", token, body = "")
    }

    suspend fun deleteAccount(token: String) {
        call("DELETE", "/v1/me", token)
    }

    suspend fun devices(token: String): List<Device> = decode(call("GET", "/v1/devices", token))

    suspend fun saveDevice(token: String, id: String, snapshot: DeviceSnapshot) {
        call("PUT", "/v1/devices/$id", token, json.encodeToString(snapshot))
    }

    suspend fun deleteDevice(token: String, id: String) {
        call("DELETE", "/v1/devices/$id", token)
    }

    /** Sans jeton, même connecté : un signalement n'est lié à aucun compte. */
    suspend fun sendReport(report: InstallReport) {
        call("POST", "/v1/reports", body = json.encodeToString(report))
    }

    private suspend fun call(method: String, path: String, token: String? = null, body: String? = null): String =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(baseUrl + path)
                // Rien de personnel dans le cache HTTP du téléphone.
                .cacheControl(CacheControl.Builder().noStore().build())
                .header("Accept", "application/json")
                .apply { if (token != null) header("Authorization", "Bearer $token") }
                .method(method, body?.toRequestBody(JSON))
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw ApiException(response.code)
                    response.body.string()
                }
            } catch (e: IOException) {
                throw ApiException(null, e)
            }
        }

    private inline fun <reified T> decode(text: String): T = try {
        json.decodeFromString(text)
    } catch (e: SerializationException) {
        throw ApiException(null, e)
    }

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}
