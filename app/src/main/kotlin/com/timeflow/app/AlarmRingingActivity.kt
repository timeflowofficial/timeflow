package com.timeflow.app

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timeflow.core.design.theme.TimeflowPalette
import com.timeflow.core.design.theme.TimeflowTheme
import com.timeflow.core.notifications.NotificationConstants
import com.timeflow.domain.model.ThemeMode
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class AlarmRingingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            km.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            )
        }

        val alarmId = intent.getStringExtra(NotificationConstants.EXTRA_ALARM_ID) ?: ""
        val label = intent.getStringExtra(NotificationConstants.EXTRA_ALARM_LABEL) ?: "TIMEFLOW Alarm"
        val snoozeMins = intent.getIntExtra(NotificationConstants.EXTRA_SNOOZE_MINUTES, 10)

        setContent {
            TimeflowTheme(themeMode = ThemeMode.DARK) {
                var nowStr by remember { mutableStateOf(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))) }
                LaunchedEffect(Unit) {
                    while (true) {
                        nowStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                        delay(1000L)
                    }
                }
                val inf = rememberInfiniteTransition(label = "pulse")
                val scale by inf.animateFloat(
                    initialValue = 1f,
                    targetValue = 1.18f,
                    animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                    label = "pulseScale",
                )

                Column(
                    modifier = Modifier.fillMaxSize().background(Color.Black).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("TIMEFLOW", style = MaterialTheme.typography.labelLarge, color = TimeflowPalette.BlueDark)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier.size(120.dp).scale(scale).clip(CircleShape).background(TimeflowPalette.BlueDark.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Alarm, null, tint = TimeflowPalette.BlueDark, modifier = Modifier.size(56.dp))
                        }
                        Spacer(Modifier.height(28.dp))
                        Text(nowStr, fontSize = 64.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Spacer(Modifier.height(8.dp))
                        Text(label, style = MaterialTheme.typography.headlineSmall, color = Color(0xFFD1D1D6))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        OutlinedButton(
                            onClick = {
                                sendBroadcast(
                                    Intent(NotificationConstants.ACTION_ALARM_SNOOZE).apply {
                                        setPackage(packageName)
                                        putExtra(NotificationConstants.EXTRA_ALARM_ID, alarmId)
                                        putExtra(NotificationConstants.EXTRA_SNOOZE_MINUTES, snoozeMins)
                                    },
                                )
                                finish()
                            },
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = RoundedCornerShape(28.dp),
                        ) { Text("Snooze ${snoozeMins}m", color = Color.White) }
                        Button(
                            onClick = {
                                sendBroadcast(
                                    Intent(NotificationConstants.ACTION_ALARM_DISMISS).apply {
                                        setPackage(packageName)
                                        putExtra(NotificationConstants.EXTRA_ALARM_ID, alarmId)
                                    },
                                )
                                finish()
                            },
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TimeflowPalette.BlueDark),
                        ) { Text("Dismiss", color = Color.White, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }
}
