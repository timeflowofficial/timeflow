package com.timeflow.core.alarm.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.timeflow.core.alarm.AlarmIntentConstants
import com.timeflow.core.alarm.service.AlarmForegroundService
import com.timeflow.core.common.RecurrenceEngine
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.database.dao.AlarmDao
import com.timeflow.core.database.dao.ReminderDao
import com.timeflow.core.notifications.NotificationConstants
import com.timeflow.core.notifications.TimeflowNotificationManager
import com.timeflow.domain.repository.AlarmScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var notificationManager: TimeflowNotificationManager

    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(AlarmIntentConstants.EXTRA_KIND) ?: return
        val id = intent.getStringExtra(AlarmIntentConstants.EXTRA_ID) ?: return
        val label = intent.getStringExtra(AlarmIntentConstants.EXTRA_LABEL) ?: "TIMEFLOW"

        if (kind == AlarmIntentConstants.KIND_ALARM) {
            val serviceIntent = Intent(context, AlarmForegroundService::class.java).apply {
                putExtras(intent)
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        } else {
            val notes = intent.getStringExtra(AlarmIntentConstants.EXTRA_NOTES)
            notificationManager.showReminderNotification(id, label, notes)
        }
    }
}

@AndroidEntryPoint
class AlarmActionReceiver : BroadcastReceiver() {

    @Inject lateinit var alarmDao: AlarmDao
    @Inject lateinit var reminderDao: ReminderDao
    @Inject lateinit var alarmScheduler: AlarmScheduler
    @Inject lateinit var notificationManager: TimeflowNotificationManager

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    NotificationConstants.ACTION_ALARM_SNOOZE -> {
                        val alarmId = intent.getStringExtra(NotificationConstants.EXTRA_ALARM_ID) ?: return@launch
                        val mins = intent.getIntExtra(NotificationConstants.EXTRA_SNOOZE_MINUTES, 10)
                        AlarmForegroundService.stop(context)
                        val entity = alarmDao.getById(alarmId) ?: return@launch
                        val snoozeAt = System.currentTimeMillis() + mins * 60_000L
                        val updated = entity.copy(
                            triggerAtEpochMs = snoozeAt,
                            currentSnoozeCount = entity.currentSnoozeCount + 1,
                            updatedAt = System.currentTimeMillis(),
                            version = entity.version + 1,
                            syncStatus = "PENDING",
                        )
                        alarmDao.upsert(updated)
                        alarmScheduler.scheduleSnooze(
                            com.timeflow.domain.model.Alarm(
                                id = updated.id, label = updated.label, scheduleId = updated.scheduleId,
                                hourOfDay = updated.hourOfDay, minute = updated.minute,
                                triggerAtEpochMs = snoozeAt, repeatDays = updated.repeatDays,
                                timezoneId = updated.timezoneId, soundUri = updated.soundUri,
                                soundName = updated.soundName, vibrate = updated.vibrate,
                                gradualVolume = updated.gradualVolume, snoozeMinutes = updated.snoozeMinutes,
                                isEnabled = true,
                            ),
                            snoozeAt,
                        )
                    }

                    NotificationConstants.ACTION_ALARM_DISMISS -> {
                        val alarmId = intent.getStringExtra(NotificationConstants.EXTRA_ALARM_ID) ?: return@launch
                        AlarmForegroundService.stop(context)
                        val entity = alarmDao.getById(alarmId) ?: return@launch
                        val repeatDays = TimeUtils.parseIsoDays(entity.repeatDays)
                        val now = System.currentTimeMillis()
                        if (repeatDays.isEmpty()) {
                            alarmDao.upsert(
                                entity.copy(
                                    isEnabled = false, currentSnoozeCount = 0,
                                    updatedAt = now, version = entity.version + 1, syncStatus = "PENDING",
                                ),
                            )
                            alarmScheduler.cancelAlarm(alarmId)
                        } else {
                            val nextMs = RecurrenceEngine.computeNextAlarmTrigger(
                                entity.hourOfDay, entity.minute, repeatDays,
                                TimeUtils.safeZoneId(entity.timezoneId), now,
                            )
                            alarmDao.upsert(
                                entity.copy(
                                    triggerAtEpochMs = nextMs, currentSnoozeCount = 0,
                                    updatedAt = now, version = entity.version + 1, syncStatus = "PENDING",
                                ),
                            )
                            alarmScheduler.scheduleSnooze(
                                com.timeflow.domain.model.Alarm(
                                    id = entity.id, label = entity.label, scheduleId = entity.scheduleId,
                                    hourOfDay = entity.hourOfDay, minute = entity.minute,
                                    triggerAtEpochMs = nextMs, repeatDays = entity.repeatDays,
                                    timezoneId = entity.timezoneId, soundUri = entity.soundUri,
                                    soundName = entity.soundName, vibrate = entity.vibrate,
                                    gradualVolume = entity.gradualVolume, snoozeMinutes = entity.snoozeMinutes,
                                    isEnabled = true,
                                ),
                                nextMs,
                            )
                        }
                    }

                    NotificationConstants.ACTION_REMINDER_DONE -> {
                        val remId = intent.getStringExtra(NotificationConstants.EXTRA_REMINDER_ID) ?: return@launch
                        val entity = reminderDao.getById(remId) ?: return@launch
                        reminderDao.upsert(
                            entity.copy(
                                isCompleted = true, updatedAt = System.currentTimeMillis(),
                                version = entity.version + 1, syncStatus = "PENDING",
                            ),
                        )
                        notificationManager.cancel(TimeUtils.deterministicRequestCode("REM_NOTIF", remId))
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

@AndroidEntryPoint
class BootAndTimeReceiver : BroadcastReceiver() {

    @Inject lateinit var alarmScheduler: AlarmScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED
        ) {
            alarmScheduler.rescheduleAllEnabled()
        }
    }
}
