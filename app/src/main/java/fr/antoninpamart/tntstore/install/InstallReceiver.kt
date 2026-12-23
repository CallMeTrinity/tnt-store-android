package fr.antoninpamart.tntstore.install

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import fr.antoninpamart.tntstore.TntStoreApp

/** Reçoit d'Android le résultat des installations. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        (context.applicationContext as TntStoreApp).installer.onResult(intent)
    }
}
