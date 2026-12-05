package dev.ruka.keyline.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dev.ruka.keyline.MainActivity
import dev.ruka.keyline.R
import dev.ruka.keyline.domain.update.UpdateManifest

internal object UpdateNotifier {
    private const val CHANNEL = "keyline_updates"
    private const val NOTIFICATION = 0x4B32

    fun show(context: Context, manifest: UpdateManifest) {
        try {
            showUnchecked(context, manifest)
        } catch (_: Throwable) {
            // A bad notification must not kill the home process.
        }
    }

    fun cancel(context: Context) {
        try {
            context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION)
        } catch (_: Throwable) {
        }
    }

    private fun showUnchecked(context: Context, manifest: UpdateManifest) {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val granted = context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT)
        manager.createNotificationChannel(channel)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_keyline)
            .setContentTitle(context.getString(R.string.update_notification_title, manifest.versionName))
            .setContentText(manifest.releaseNotes.ifBlank { context.getString(R.string.update_notification_body) })
            .setStyle(NotificationCompat.BigTextStyle().bigText(manifest.releaseNotes))
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.update_action), action(context, UpdateActionReceiver.ACTION_UPDATE, 1))
            .addAction(0, context.getString(R.string.update_later), action(context, UpdateActionReceiver.ACTION_LATER, 2))
            .apply {
                if (!manifest.mandatory) {
                    addAction(0, context.getString(R.string.update_skip), action(context, UpdateActionReceiver.ACTION_SKIP, 3))
                }
            }
            .build()
        manager.notify(NOTIFICATION, notification)
    }

    private fun action(context: Context, name: String, request: Int): PendingIntent {
        val intent = Intent(context, UpdateActionReceiver::class.java).setAction(name).setPackage(context.packageName)
        return PendingIntent.getBroadcast(
            context,
            request,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
