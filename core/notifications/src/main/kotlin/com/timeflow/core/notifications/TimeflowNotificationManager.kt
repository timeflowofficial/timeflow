package com.timeflow.core.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.timeflow.core.common.TimeUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

object NotificationConstants {
    const val CHANNEL_ALARMS = "timeflow_alarms_high"
    const val CHANNEL_REMINDERS = "timeflow_reminders"
    const val CHANNEL_FOCUS = "timeflow_focus"
    const val CHANNEL_HABITS = "timeflow_habits"

    const val ACTION_ALARM_RINGING = "com.timeflow.action.ALARM_RINGING"
    const val ACTION_ALARM_SNOOZE = "com.timeflow.action.ALARM_SNOOZE"
    const val ACTION_ALARM_DISMISS = "com.timeflow.action.ALARM_DISMISS"
    const val ACTION_REMINDER_DONE = "com.timeflow.action.REMINDER_DONE"

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_ALARM_LABEL = "extra_alarm_label"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
}

@Singleton
class TimeflowNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val manager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun createChannels() {
        val alarmChannel = NotificationChannel(
            NotificationConstants.CHANNEL_ALARMS,
            "Alarms",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Exact alarms and wake-up alerts"
            enableVibration(true)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(
                null, // AlarmForegroundService plays audio with gradual volume control
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }

        val reminderChannel = NotificationChannel(
            NotificationConstants.CHANNEL_REMINDERS,
            "Reminders",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Schedule and task reminders"
            enableVibration(true)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build(),
            )
        }

        val focusChannel = NotificationChannel(
            NotificationConstants.CHANNEL_FOCUS,
            "Focus Timer",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Pomodoro focus and break alerts"
        }

        val habitsChannel = NotificationChannel(
            NotificationConstants.CHANNEL_HABITS,
            "Habits",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Daily habit nudges"
        }

        manager.createNotificationChannels(listOf(alarmChannel, reminderChannel, focusChannel, habitsChannel))
    }

    fun buildAlarmForegroundNotification(
        alarmId: String,
        label: String,
        snoozeMinutes: Int,
    ): Notification {
        createChannels()
        val fullScreenIntent = Intent(NotificationConstants.ACTION_ALARM_RINGING).apply {
            setPackage(context.packageName)
            putExtra(NotificationConstants.EXTRA_ALARM_ID, alarmId)
            putExtra(NotificationConstants.EXTRA_ALARM_LABEL, label)
            putExtra(NotificationConstants.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            TimeUtils.deterministicRequestCode("ALARM_FS", alarmId),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeIntent = Intent(NotificationConstants.ACTION_ALARM_SNOOZE).apply {
            setPackage(context.packageName)
            putExtra(NotificationConstants.EXTRA_ALARM_ID, alarmId)
            putExtra(NotificationConstants.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            TimeUtils.deterministicRequestCode("ALARM_SNOOZE", alarmId),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissIntent = Intent(NotificationConstants.ACTION_ALARM_DISMISS).apply {
            setPackage(context.packageName)
            putExtra(NotificationConstants.EXTRA_ALARM_ID, alarmId)
        }
        val dismissPending = PendingIntent.getBroadcast(
            context,
            TimeUtils.deterministicRequestCode("ALARM_DISMISS", alarmId),
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, NotificationConstants.CHANNEL_ALARMS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("TIMEFLOW Alarm")
            .setContentText(label.ifBlank { "Scheduled Alarm" })
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPending, true)
            .setContentIntent(fullScreenPending)
            .addAction(android.R.drawable.ic_popup_reminder, "Snooze ${snoozeMinutes}m", snoozePending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Dismiss", dismissPending)
            .build()
    }

    fun showReminderNotification(reminderId: String, title: String, notes: String?) {
        createChannels()
        val doneIntent = Intent(NotificationConstants.ACTION_REMINDER_DONE).apply {
            setPackage(context.packageName)
            putExtra(NotificationConstants.EXTRA_REMINDER_ID, reminderId)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            TimeUtils.deterministicRequestCode("REMINDER_DONE", reminderId),
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentPending = launch?.let {
            PendingIntent.getActivity(
                context,
                TimeUtils.deterministicRequestCode("REMINDER_OPEN", reminderId),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        val notification = NotificationCompat.Builder(context, NotificationConstants.CHANNEL_REMINDERS)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(notes ?: "TIMEFLOW reminder")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(android.R.drawable.checkbox_on_background, "Mark Done", donePending)
            .build()

        manager.notify(TimeUtils.deterministicRequestCode("REM_NOTIF", reminderId), notification)
    }

    fun showFocusCompleteNotification(label: String, isBreak: Boolean) {
        createChannels()
        val title = if (isBreak) "Break finished" else "Focus session complete"
        val body = if (isBreak) "Ready to jump back in?" else "$label completed. Time for a short break!"
        val notification = NotificationCompat.Builder(context, NotificationConstants.CHANNEL_FOCUS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        manager.notify(TimeUtils.deterministicRequestCode("FOCUS", label), notification)
    }

    fun cancel(notificationId: Int) {
        manager.cancel(notificationId)
    }
}
