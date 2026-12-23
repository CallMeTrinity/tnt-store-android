package fr.antoninpamart.tntstore.update

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import fr.antoninpamart.tntstore.MainActivity
import fr.antoninpamart.tntstore.R
import fr.antoninpamart.tntstore.data.StoreEntry

/** Annonce les mises à jour, une seule fois par version. */
class UpdateNotifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)
    private val preferences = context.getSharedPreferences("notifications", Context.MODE_PRIVATE)

    fun canNotify(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // vérifiée par canNotify()
    fun notify(updates: List<StoreEntry>) {
        if (updates.isEmpty()) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        if (!canNotify()) return

        val keys = updates.map { "${it.packageName}@${it.latest?.tag}" }.toSet()
        if (preferences.getStringSet(KEY_SEEN, emptySet()).orEmpty().containsAll(keys)) return

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_updates),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
        )
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val names = updates.joinToString { "${it.app.name} ${it.latest?.tag}" }
        manager.notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_download)
                .setContentTitle(
                    context.resources.getQuantityString(R.plurals.updates_available, updates.size, updates.size)
                )
                .setContentText(names)
                .setStyle(NotificationCompat.BigTextStyle().bigText(names))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
        preferences.edit { putStringSet(KEY_SEEN, keys) }
    }

    private companion object {
        const val CHANNEL_ID = "updates"
        const val NOTIFICATION_ID = 1
        const val KEY_SEEN = "seen"
    }
}
