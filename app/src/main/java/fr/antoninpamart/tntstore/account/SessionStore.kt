package fr.antoninpamart.tntstore.account

import fr.antoninpamart.tntstore.data.json
import java.io.File
import java.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString

/** @property token `null` si la session a expiré : on garde l'email pour se reconnecter. */
@Serializable
data class Session(val email: String, val token: String?)

/**
 * Garde la session dans un fichier privé, que les autres apps ne peuvent pas
 * lire. Il doit être dans `noBackupFilesDir` : un jeton n'a rien à faire dans
 * une sauvegarde Google.
 */
class SessionStore(private val file: File) {

    fun read(): Session? = try {
        json.decodeFromString<Session>(file.readText())
    } catch (_: IOException) {
        null
    } catch (_: SerializationException) {
        null
    }

    fun write(session: Session?) {
        if (session == null) {
            file.delete()
            return
        }
        // Écrire à côté puis renommer : une coupure ne laisse pas un fichier à moitié écrit.
        val temporary = File(file.path + ".tmp")
        temporary.writeText(json.encodeToString(session))
        temporary.renameTo(file)
    }
}
