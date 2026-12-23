package fr.antoninpamart.tntstore.data

import android.content.pm.PackageManager

data class InstalledApp(val versionName: String?, val versionCode: Long)

/**
 * Interroge Android sur les apps présentes. Depuis Android 11, une app ne voit
 * pas les autres par défaut : c'est la permission QUERY_ALL_PACKAGES du
 * manifeste qui l'autorise.
 */
class InstalledApps(private val packageManager: PackageManager) {

    fun find(packageName: String): InstalledApp? = try {
        val info = packageManager.getPackageInfo(packageName, 0)
        InstalledApp(info.versionName, info.longVersionCode)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }
}
