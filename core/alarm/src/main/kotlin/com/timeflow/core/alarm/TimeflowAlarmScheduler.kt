package com.timeflow.core.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.timeflow.core.alarm.receiver.AlarmReceiver
import com.timeflow.core.common.RecurrenceEngine
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.database.dao.AlarmDao
import com.timeflow.core.database.dao.ReminderDao
import com.timeflow.domain.model.Alarm
import com.timeflow.domain.model.AlarmPlatformHealth
import com.timeflow.domain.model.Reminder
import com.timeflow.domain.repository.AlarmPlatformStatus
import com.timeflow.domain.repository.AlarmScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

object AlarmIntentConstants {
    const val EXTRA_KIND = "extra_kind"
    const val KIND_ALARM = "ALARM"
    const val KIND_REMINDER = "REMINDER"
    const val EXTRA_ID = "extra_id"
    const val EXTRA_LABEL = "extra_label"
    const val EXTRA_NOTES = "extra_notes"
    const val EXTRA_SOUND_URI = "extra_sound_uri"
    const val EXTRA_VIBRATE = "extra_vibrate"
    const val EXTRA_GRADUAL = "extra_gradual"
    const val EXTRA_SNOOZE_MIN = "extra_snooze_min"
}

@Singleton
class TimeflowAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alarmDao: AlarmDao,
    private val reminderDao: ReminderDao,
) : AlarmScheduler {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun canScheduleExact(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    override fun scheduleAlarm(alarm: Alarm) {
        if (!alarm.isEnabled || alarm.deletedAt != null) {
            cancelAlarm(alarm.id)
            return
        }
        val zone = TimeUtils.safeZoneId(alarm.timezoneId)
        val repeatDays = TimeUtils.parseIsoDays(alarm.repeatDays)
        val triggerMs = if (alarm.triggerAtEpochMs > System.currentTimeMillis()) {
            alarm.triggerAtEpochMs
        } else {
            RecurrenceEngine.computeNextAlarmTrigger(
                hour = alarm.hourOfDay,
                minute = alarm.minute,
                repeatDays = repeatDays,
                zoneId = zone,
                afterEpochMs = System.currentTimeMillis(),
            )
        }
        scheduleInternal(alarm, triggerMs)
    }

    override fun scheduleSnooze(alarm: Alarm, triggerAtEpochMs: Long) {
        scheduleInternal(alarm, triggerAtEpochMs)
    }

    private fun scheduleInternal(alarm: Alarm, triggerMs: Long) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmIntentConstants.EXTRA_KIND, AlarmIntentConstants.KIND_ALARM)
            putExtra(AlarmIntentConstants.EXTRA_ID, alarm.id)
            putExtra(AlarmIntentConstants.EXTRA_LABEL, alarm.label)
            putExtra(AlarmIntentConstants.EXTRA_SOUND_URI, alarm.soundUri)
            putExtra(AlarmIntentConstants.EXTRA_VIBRATE, alarm.vibrate)
            putExtra(AlarmIntentConstants.EXTRA_GRADUAL, alarm.gradualVolume)
            putExtra(AlarmIntentConstants.EXTRA_SNOOZE_MIN, alarm.snoozeMinutes)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            TimeUtils.deterministicRequestCode("ALARM", alarm.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        if (canScheduleExact()) {
            val showIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
                PendingIntent.getActivity(
                    context,
                    TimeUtils.deterministicRequestCode("ALARM_INFO", alarm.id),
                    it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
            val clockInfo = AlarmManager.AlarmClockInfo(triggerMs, showIntent)
            alarmManager.setAlarmClock(clockInfo, pending)
        } else {
            // Permission-aware graceful fallback when SCHEDULE_EXACT_ALARM is denied
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pending)
        }
    }

    override fun cancelAlarm(alarmId: String) {
        val intent = Intent(context, AlarmReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            TimeUtils.deterministicRequestCode("ALARM", alarmId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        pending?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    override fun scheduleReminder(reminder: Reminder) {
        if (!reminder.isEnabled || reminder.isCompleted || reminder.deletedAt != null) {
            cancelReminder(reminder.id)
            return
        }
        if (reminder.triggerAt <= System.currentTimeMillis()) return

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmIntentConstants.EXTRA_KIND, AlarmIntentConstants.KIND_REMINDER)
            putExtra(AlarmIntentConstants.EXTRA_ID, reminder.id)
            putExtra(AlarmIntentConstants.EXTRA_LABEL, reminder.title)
            putExtra(AlarmIntentConstants.EXTRA_NOTES, reminder.notes)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            TimeUtils.deterministicRequestCode("REMINDER", reminder.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pending)
        }
    }

    override fun cancelReminder(reminderId: String) {
        val intent = Intent(context, AlarmReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            TimeUtils.deterministicRequestCode("REMINDER", reminderId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        pending?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    override fun rescheduleAllEnabled() {
        scope.launch {
            val now = System.currentTimeMillis()
            alarmDao.getEnabled().forEach { entity ->
                val zone = TimeUtils.safeZoneId(entity.timezoneId)
                val repeatDays = TimeUtils.parseIsoDays(entity.repeatDays)
                val nextMs = RecurrenceEngine.computeNextAlarmTrigger(
                    hour = entity.hourOfDay,
                    minute = entity.minute,
                    repeatDays = repeatDays,
                    zoneId = zone,
                    afterEpochMs = now,
                )
                val updated = entity.copy(triggerAtEpochMs = nextMs)
                alarmDao.upsert(updated)
                scheduleInternal(
                    Alarm(
                        id = updated.id,
                        label = updated.label,
                        scheduleId = updated.scheduleId,
                        hourOfDay = updated.hourOfDay,
                        minute = updated.minute,
                        triggerAtEpochMs = nextMs,
                        repeatDays = updated.repeatDays,
                        timezoneId = updated.timezoneId,
                        soundUri = updated.soundUri,
                        soundName = updated.soundName,
                        vibrate = updated.vibrate,
                        gradualVolume = updated.gradualVolume,
                        snoozeMinutes = updated.snoozeMinutes,
                        maxSnoozeCount = updated.maxSnoozeCount,
                        currentSnoozeCount = updated.currentSnoozeCount,
                        requireDismissConfirm = updated.requireDismissConfirm,
                        isEnabled = updated.isEnabled,
                    ),
                    nextMs,
                )
            }
            reminderDao.getActive().forEach { rem ->
                if (rem.triggerAt > now) {
                    scheduleReminder(
                        Reminder(
                            id = rem.id,
                            title = rem.title,
                            notes = rem.notes,
                            scheduleId = rem.scheduleId,
                            triggerAt = rem.triggerAt,
                            offsetMinutes = rem.offsetMinutes,
                            repeatRule = rem.repeatRule,
                            isCompleted = rem.isCompleted,
                            isEnabled = rem.isEnabled,
                        ),
                    )
                }
            }
        }
    }
}

@Singleton
class AndroidAlarmPlatformStatus @Inject constructor(
    @ApplicationContext private val context: Context,
) : AlarmPlatformStatus {

    override fun getHealth(): AlarmPlatformHealth {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val exactOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        val notifOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryOk = pm.isIgnoringBatteryOptimizations(context.packageName)
        return AlarmPlatformHealth(exactOk, notifOk, batteryOk)
    }

    override fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(intent) }
        }
    }

    override fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(intent) }
    }

    override fun openBatteryOptimizationSettings() {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(intent) }
    }
}
