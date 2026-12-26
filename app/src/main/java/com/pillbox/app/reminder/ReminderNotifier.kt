package com.pillbox.app.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pillbox.app.MainActivity
import com.pillbox.app.R
import com.pillbox.app.data.local.ReminderConfigurationEntity
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.util.AppClock
import com.pillbox.app.util.formatTime
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: AppClock
) {
    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (manager.getNotificationChannel(ReminderContract.CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            ReminderContract.CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }
        manager.createNotificationChannel(channel)
    }

    fun showReminder(dose: ScheduledDoseEntity, config: ReminderConfigurationEntity, profileName: String? = null) {
        createChannel()
        val title = listOf(dose.medicationName, dose.strengthLabel).filter { it.isNotBlank() }.joinToString(" ")
        val details = listOf(
            dose.doseLabel,
            formatTime(dose.scheduledMinute),
            dose.instruction
        ).filter { it.isNotBlank() }.joinToString(" · ")

        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.pillbox.app.action.OPEN_REMINDER"
            putExtra(ReminderContract.EXTRA_OPEN_REMINDER_KEY, dose.occurrenceKey)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            dose.occurrenceKey.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun actionIntent(action: String, requestOffset: Int): PendingIntent {
            val intent = Intent(context, ReminderActionReceiver::class.java).apply {
                this.action = action
                putExtra(ReminderContract.EXTRA_OCCURRENCE_KEY, dose.occurrenceKey)
            }
            return PendingIntent.getBroadcast(
                context,
                dose.occurrenceKey.hashCode() * 31 + requestOffset,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val profileLine = profileName?.takeIf { it.isNotBlank() }?.let { "For $it\n" }.orEmpty()
        val notification = NotificationCompat.Builder(context, ReminderContract.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF0D7A5F.toInt())
            .setContentTitle(title)
            .setContentText(details)
            .setSubText(profileName?.takeIf { it.isNotBlank() }?.let { "For $it" })
            .setStyle(NotificationCompat.BigTextStyle().bigText("${profileLine}$details\nScheduled for ${formatTime(dose.scheduledMinute)}"))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setSilent(!config.soundEnabled)
            .setContentIntent(contentPendingIntent)
            .addAction(R.drawable.ic_notif_check, "Taken", actionIntent(ReminderContract.ACTION_TAKEN, 1))
            .addAction(
                R.drawable.ic_notif_snooze,
                "Snooze ${config.defaultSnoozeMinutes} min",
                actionIntent(ReminderContract.ACTION_SNOOZE, 2)
            )
            .addAction(R.drawable.ic_notif_skip, "Skip", actionIntent(ReminderContract.ACTION_SKIP, 3))
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId(dose.occurrenceKey), notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS was not granted; reminders are surfaced inside Reminder Health.
        }
    }

    fun cancel(occurrenceKey: String) {
        NotificationManagerCompat.from(context).cancel(notificationId(occurrenceKey))
    }

    private fun notificationId(key: String): Int = (key.hashCode() and 0x7FFFFFFF) % 1_000_000_007
}
