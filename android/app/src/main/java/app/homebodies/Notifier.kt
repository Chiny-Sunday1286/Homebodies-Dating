package app.homebodies

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Local notifications for the offline build. The spec asks for configurable,
 * discreet notifications with no urgency theatre: one quiet channel, previews
 * say "a new match" — never the message text — and every category can be
 * switched off in Account.
 */
object Notifier {
    private const val CHANNEL = "hb_activity"
    private const val MATCH_ID = 1001

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        if (mgr.getNotificationChannel(CHANNEL) != null) return
        val ch = NotificationChannel(
            CHANNEL, context.getString(R.string.channel_name), NotificationManager.IMPORTANCE_DEFAULT,
        )
        ch.description = context.getString(R.string.notif_note)
        mgr.createNotificationChannel(ch)
    }

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun match(context: Context, name: String) {
        if (!Session.notifMatches() || !canPost(context)) return
        ensureChannel(context)
        val note = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_send)
            .setContentTitle(context.getString(R.string.notif_match_title))
            .setContentText(context.getString(R.string.notif_match_body, name))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(MATCH_ID, note) }
    }
}
