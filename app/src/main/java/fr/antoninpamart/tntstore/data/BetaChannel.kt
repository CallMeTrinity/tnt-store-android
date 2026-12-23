package fr.antoninpamart.tntstore.data

import android.content.Context
import androidx.core.content.edit

/** Les apps dont l'utilisateur veut aussi les préversions. */
class BetaChannel(context: Context) {

    private val preferences = context.getSharedPreferences("beta", Context.MODE_PRIVATE)

    fun isEnabled(packageName: String): Boolean = preferences.getBoolean(packageName, false)

    fun setEnabled(packageName: String, enabled: Boolean) = preferences.edit {
        if (enabled) putBoolean(packageName, true) else remove(packageName)
    }
}
