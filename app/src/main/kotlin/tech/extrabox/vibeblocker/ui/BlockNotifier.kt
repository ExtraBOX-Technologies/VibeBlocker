package tech.extrabox.vibeblocker.ui

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.screening.LogEntry
import tech.extrabox.vibeblocker.screening.Verdict

/**
 * A notification for each call that screening rejected or silenced, so no block goes unseen. It
 * makes no sound, since a blocked call shouldn't interrupt either, and the lock screen shows only
 * "Call rejected" or "Call silenced", without the number.
 */
internal class BlockNotifier(private val context: Context) {

    private val manager: NotificationManager
        get() = context.getSystemService(NotificationManager::class.java)

    /** False when Android or the user has turned these notifications off. */
    fun isShowing(): Boolean {
        createChannel()
        val channel = manager.getNotificationChannel(CHANNEL_ID)
        return manager.areNotificationsEnabled() &&
            channel?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Creates the channel, or renames it after an update; any changes the user made are kept. */
    fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        )
        channel.description = context.getString(R.string.notification_channel_description)
        manager.createNotificationChannel(channel)
    }

    fun notify(entry: LogEntry) {
        createChannel()
        val publicTitle = when (entry.verdict) {
            Verdict.REJECT -> R.string.notification_rejected_public
            else -> R.string.notification_silenced_public
        }
        val publicVersion = builder(entry)
            .setContentTitle(context.getString(publicTitle))
            .build()
        val notification = builder(entry)
            .setContentTitle(logHeadline(context, entry))
            .setContentText(logReason(context, entry).ifEmpty { null })
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .build()
        // The time in milliseconds keeps each call's notification apart from the others.
        manager.notify(entry.time.toEpochMilli().toInt(), notification)
    }

    private fun builder(entry: LogEntry): Notification.Builder {
        val openLog = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setWhen(entry.time.toEpochMilli())
            .setShowWhen(true)
            .setContentIntent(openLog)
            .setAutoCancel(true)
    }

    companion object {
        private const val CHANNEL_ID = "blocked_calls"
    }
}
