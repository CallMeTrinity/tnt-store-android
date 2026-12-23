package fr.antoninpamart.tntstore.account

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import java.util.UUID

/**
 * Identifie ce téléphone sur le compte. Surtout ne pas l'enregistrer dans les
 * données de l'app : une copie vers un nouveau téléphone les ferait passer pour
 * le même, et le nouveau effacerait la liste de l'ancien avant la restauration.
 *
 * ANDROID_ID change d'un téléphone à l'autre et d'un éditeur d'apps à l'autre,
 * mais survit à une réinstallation. On n'en envoie qu'une empreinte.
 */
@SuppressLint("HardwareIds")
fun Context.deviceId(): String {
    val androidId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
    return UUID.nameUUIDFromBytes("$packageName:$androidId".toByteArray()).toString()
}

/** Le nom choisi dans les réglages, sinon le modèle. */
fun Context.deviceName(): String =
    Settings.Global.getString(contentResolver, Settings.Global.DEVICE_NAME)?.trim()?.take(100)?.ifEmpty { null }
        ?: "${Build.MANUFACTURER} ${Build.MODEL}".take(100)
