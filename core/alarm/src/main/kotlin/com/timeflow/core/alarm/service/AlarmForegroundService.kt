package com.timeflow.core.alarm.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.timeflow.core.alarm.AlarmIntentConstants
import com.timeflow.core.notifications.TimeflowNotificationManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AlarmForegroundService : Service() {

    @Inject lateinit var notificationManager: TimeflowNotificationManager

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var rampJob: Job? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val alarmId = intent?.getStringExtra(AlarmIntentConstants.EXTRA_ID) ?: "unknown"
        val label = intent?.getStringExtra(AlarmIntentConstants.EXTRA_LABEL) ?: "TIMEFLOW Alarm"
        val soundUri = intent?.getStringExtra(AlarmIntentConstants.EXTRA_SOUND_URI)
        val vibrate = intent?.getBooleanExtra(AlarmIntentConstants.EXTRA_VIBRATE, true) ?: true
        val gradual = intent?.getBooleanExtra(AlarmIntentConstants.EXTRA_GRADUAL, true) ?: true
        val snoozeMin = intent?.getIntExtra(AlarmIntentConstants.EXTRA_SNOOZE_MIN, 10) ?: 10

        val notification = notificationManager.buildAlarmForegroundNotification(alarmId, label, snoozeMin)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        startAudio(soundUri, gradual)
        if (vibrate) startVibration()

        // Auto-timeout after 10 minutes to prevent battery drain if unattended
        serviceScope.launch {
            delay(10 * 60 * 1000L)
            stopSelfCleanly()
        }
        return START_STICKY
    }

    private fun startAudio(soundUriStr: String?, gradual: Boolean) {
        stopAudio()
        val uri = runCatching {
            if (!soundUriStr.isNullOrBlank()) Uri.parse(soundUriStr)
            else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        }.getOrElse { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) }

        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            setDataSource(this@AlarmForegroundService, uri)
            isLooping = true
            prepare()
            val startVol = if (gradual) 0.15f else 1.0f
            setVolume(startVol, startVol)
            start()
        }
        mediaPlayer = player

        if (gradual) {
            rampJob = serviceScope.launch {
                var vol = 0.15f
                while (vol < 1.0f) {
                    delay(2000L)
                    vol = (vol + 0.1f).coerceAtMost(1.0f)
                    runCatching { mediaPlayer?.setVolume(vol, vol) }
                }
            }
        }
    }

    private fun startVibration() {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator = vib
        val pattern = longArrayOf(0, 600, 400, 600, 400)
        vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
    }

    private fun stopAudio() {
        rampJob?.cancel()
        rampJob = null
        mediaPlayer?.run {
            runCatching {
                if (isPlaying) stop()
                release()
            }
        }
        mediaPlayer = null
    }

    private fun stopSelfCleanly() {
        stopAudio()
        vibrator?.cancel()
        vibrator = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopAudio()
        vibrator?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.timeflow.core.alarm.ACTION_STOP"
        const val NOTIFICATION_ID = 9001

        fun stop(context: Context) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply { action = ACTION_STOP }
            runCatching { context.startService(intent) }
        }
    }
}
