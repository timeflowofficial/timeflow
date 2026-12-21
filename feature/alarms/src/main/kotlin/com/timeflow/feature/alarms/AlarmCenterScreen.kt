package com.timeflow.feature.alarms

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.timeflow.core.common.IdGenerator
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.design.components.EmptyStateCard
import com.timeflow.core.design.components.TimeflowCard
import com.timeflow.core.design.i18n.tr
import com.timeflow.core.design.theme.LocalUse24Hour
import com.timeflow.core.design.theme.TimeflowPalette
import com.timeflow.domain.model.Alarm
import com.timeflow.domain.model.AlarmPlatformHealth
import com.timeflow.domain.model.AlarmType
import com.timeflow.domain.planner.SmartPlannerEngine
import com.timeflow.domain.repository.AlarmPlatformStatus
import com.timeflow.domain.repository.AlarmRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.ZoneId
import javax.inject.Inject

data class AlarmsUiState(
    val alarms: List<Alarm> = emptyList(),
    val overlapsCount: Int = 0,
    val health: AlarmPlatformHealth = AlarmPlatformHealth(true, true, true),
)

@HiltViewModel
class AlarmsViewModel @Inject constructor(
    private val alarmRepository: AlarmRepository,
    private val platformStatus: AlarmPlatformStatus,
) : ViewModel() {

    val uiState: StateFlow<AlarmsUiState> = alarmRepository.observeAlarms()
        .map { list ->
            AlarmsUiState(
                alarms = list,
                overlapsCount = SmartPlannerEngine.detectOverlappingAlarms(list).size,
                health = platformStatus.getHealth(),
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlarmsUiState(health = platformStatus.getHealth()))

    fun toggle(id: String, enabled: Boolean) = viewModelScope.launch { alarmRepository.setEnabled(id, enabled) }
    fun save(alarm: Alarm) = viewModelScope.launch { alarmRepository.upsert(alarm) }
    fun delete(id: String) = viewModelScope.launch { alarmRepository.delete(id) }
    fun openExactAlarmSettings() = platformStatus.openExactAlarmSettings()
    fun openNotificationSettings() = platformStatus.openNotificationSettings()
    fun openBatterySettings() = platformStatus.openBatteryOptimizationSettings()
}

@Composable
fun AlarmCenterScreen(viewModel: AlarmsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val use24h = LocalUse24Hour.current
    var editing by remember { mutableStateOf<Alarm?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
            ) {
                Icon(Icons.Rounded.Add, "New alarm")
            }
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(tr("Alarms", "එලාම්"), style = MaterialTheme.typography.displaySmall)
                Text(
                    tr("Reliable exact-time engine with reboot recovery", "නිවැරදි වේලාවට වැඩ කරන එලාම් පද්ධතිය"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Permission Health Banner
            if (!state.health.canScheduleExactAlarms || !state.health.notificationsEnabled || !state.health.ignoringBatteryOptimizations) {
                item {
                    Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFFFFF4E5), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Warning, null, tint = TimeflowPalette.OrangeLight)
                                Spacer(Modifier.width(8.dp))
                                Text(tr("Alarm Reliability Setup", "එලාම් විශ්වසනීයත්වය"), style = MaterialTheme.typography.titleSmall, color = Color(0xFF7A4B00))
                            }
                            if (!state.health.canScheduleExactAlarms) {
                                OutlinedButton(onClick = viewModel::openExactAlarmSettings) {
                                    Text(tr("Grant Exact Alarm Permission", "Exact Alarm අවසරය දෙන්න"))
                                }
                            }
                            if (!state.health.notificationsEnabled) {
                                OutlinedButton(onClick = viewModel::openNotificationSettings) {
                                    Text(tr("Enable Notifications", "දැනුම්දීම් සක්‍රීය කරන්න"))
                                }
                            }
                            if (!state.health.ignoringBatteryOptimizations) {
                                OutlinedButton(onClick = viewModel::openBatterySettings) {
                                    Text(tr("Disable Battery Optimization", "Battery optimization ඉවත් කරන්න"))
                                }
                            }
                        }
                    }
                }
            }

            if (state.overlapsCount > 0) {
                item {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            tr("${state.overlapsCount} alarm pair(s) ring within 5 minutes of each other", "එලාම් ${state.overlapsCount} ක් මිනිත්තු 5 ක් ඇතුළත නාද වේ"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            if (state.alarms.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Alarm,
                        title = tr("No alarms set", "එලාම් නොමැත"),
                        subtitle = tr("Create a wake-up, class or revision alarm.", "අවදිවීමේ හෝ පන්ති එලාම් එකක් සාදන්න."),
                    )
                }
            } else {
                items(state.alarms, key = { it.id }) { alarm ->
                    val repeatLabel = if (alarm.repeatDays.isBlank()) tr("Once", "එක් වරක්")
                    else TimeUtils.parseIsoDays(alarm.repeatDays).sortedBy { it.value }.joinToString(" ") { it.name.take(2) }
                    TimeflowCard(onClick = { editing = alarm; showDialog = true }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    TimeUtils.formatHourMinute(alarm.hourOfDay, alarm.minute, use24h),
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (alarm.isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(alarm.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "$repeatLabel · ${alarm.soundName} · Snooze ${alarm.snoozeMinutes}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = alarm.isEnabled, onCheckedChange = { viewModel.toggle(alarm.id, it) })
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showDialog) {
        AlarmEditorDialog(
            existing = editing,
            onDismiss = { showDialog = false },
            onSave = { viewModel.save(it); showDialog = false },
            onDelete = { editing?.let { viewModel.delete(it.id) }; showDialog = false },
        )
    }
}

@Composable
private fun AlarmEditorDialog(
    existing: Alarm?,
    onDismiss: () -> Unit,
    onSave: (Alarm) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var label by remember { mutableStateOf(existing?.label ?: "Study Alarm") }
    var hour by remember { mutableIntStateOf(existing?.hourOfDay ?: 7) }
    var minute by remember { mutableIntStateOf(existing?.minute ?: 0) }
    var snooze by remember { mutableIntStateOf(existing?.snoozeMinutes ?: 10) }
    var vibrate by remember { mutableStateOf(existing?.vibrate ?: true) }
    var gradual by remember { mutableStateOf(existing?.gradualVolume ?: true) }
    var soundUri by remember { mutableStateOf(existing?.soundUri) }
    var soundName by remember { mutableStateOf(existing?.soundName ?: "Default") }
    var repeatDays by remember { mutableStateOf(TimeUtils.parseIsoDays(existing?.repeatDays.orEmpty())) }

    val ringtoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            soundUri = uri?.toString()
            soundName = uri?.let { RingtoneManager.getRingtone(context, it)?.getTitle(context) } ?: "Default"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) tr("New Alarm", "නව එලාම්") else tr("Edit Alarm", "එලාම් සංස්කරණය")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        TextButton(onClick = { hour = (hour + 1) % 24 }) { Text("▲") }
                        Text("%02d".format(hour), style = MaterialTheme.typography.headlineMedium)
                        TextButton(onClick = { hour = (hour + 23) % 24 }) { Text("▼") }
                    }
                    Text(":", style = MaterialTheme.typography.headlineMedium)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        TextButton(onClick = { minute = (minute + 5) % 60 }) { Text("▲") }
                        Text("%02d".format(minute), style = MaterialTheme.typography.headlineMedium)
                        TextButton(onClick = { minute = (minute + 55) % 60 }) { Text("▼") }
                    }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(tr("Label", "නම")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DayOfWeek.entries.forEach { d ->
                        val active = d in repeatDays
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { repeatDays = if (active) repeatDays - d else repeatDays + d }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(d.name.take(1), style = MaterialTheme.typography.labelSmall, color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Choose Alarm Sound")
                            soundUri?.let { putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it)) }
                        }
                        ringtoneLauncher.launch(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.MusicNote, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(soundName)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Vibrate", "කම්පනය"))
                    Switch(checked = vibrate, onCheckedChange = { vibrate = it })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Gradual Volume", "ක්‍රමයෙන් ශබ්දය වැඩි වීම"))
                    Switch(checked = gradual, onCheckedChange = { gradual = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15).forEach { m ->
                        FilterChip(selected = snooze == m, onClick = { snooze = m }, label = { Text("${m}m") })
                    }
                }
            }
        },
        dismissButton = {
            Row {
                if (existing != null) {
                    IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, "Delete", tint = TimeflowPalette.RedLight) }
                }
                TextButton(onClick = onDismiss) { Text(tr("Cancel", "අවලංගු")) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val type = if (repeatDays.size == 7) AlarmType.DAILY else if (repeatDays.isNotEmpty()) AlarmType.WEEKLY else AlarmType.ONE_TIME
                onSave(
                    Alarm(
                        id = existing?.id ?: IdGenerator.newId(),
                        label = label.trim().ifBlank { "Alarm" },
                        scheduleId = existing?.scheduleId,
                        alarmType = type,
                        hourOfDay = hour,
                        minute = minute,
                        triggerAtEpochMs = existing?.triggerAtEpochMs ?: 0L,
                        repeatDays = TimeUtils.encodeIsoDays(repeatDays),
                        timezoneId = ZoneId.systemDefault().id,
                        soundUri = soundUri,
                        soundName = soundName,
                        vibrate = vibrate,
                        gradualVolume = gradual,
                        snoozeMinutes = snooze,
                        isEnabled = true,
                    ),
                )
            }) { Text(tr("Save", "සුරකින්න")) }
        },
    )
}
