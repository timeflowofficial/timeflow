package com.timeflow.feature.dashboard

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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.timeflow.core.common.GreetingPeriod
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.design.components.EmptyStateCard
import com.timeflow.core.design.components.SectionHeader
import com.timeflow.core.design.components.StatTile
import com.timeflow.core.design.components.TimeflowCard
import com.timeflow.core.design.i18n.tr
import com.timeflow.core.design.theme.LocalAppLanguage
import com.timeflow.core.design.theme.LocalUse24Hour
import com.timeflow.core.design.theme.TimeflowPalette
import com.timeflow.core.design.theme.parseHexColor
import com.timeflow.domain.model.Alarm
import com.timeflow.domain.model.AppLanguage
import com.timeflow.domain.model.Schedule
import com.timeflow.domain.model.SmartDailySummary
import com.timeflow.domain.model.SpecialEvent
import com.timeflow.domain.planner.SmartPlannerEngine
import com.timeflow.domain.repository.AlarmRepository
import com.timeflow.domain.repository.EventRepository
import com.timeflow.domain.repository.FocusRepository
import com.timeflow.domain.repository.ReminderRepository
import com.timeflow.domain.repository.ScheduleRepository
import com.timeflow.domain.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class DashboardUiState(
    val todaySchedules: List<Schedule> = emptyList(),
    val summary: SmartDailySummary? = null,
    val nextAlarm: Alarm? = null,
    val focusMinutesToday: Int = 0,
    val upcomingEvent: SpecialEvent? = null,
    val daysToNextEvent: Long? = null,
    val greetingPeriod: GreetingPeriod = TimeUtils.greetingKey(LocalTime.now().hour),
    val todayLabel: String = TimeUtils.formatFullDateLabel(LocalDate.now()),
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    scheduleRepository: ScheduleRepository,
    taskRepository: TaskRepository,
    reminderRepository: ReminderRepository,
    alarmRepository: AlarmRepository,
    focusRepository: FocusRepository,
    eventRepository: EventRepository,
) : ViewModel() {

    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)

    val uiState: StateFlow<DashboardUiState> = combine(
        scheduleRepository.observeSchedulesForDate(today),
        taskRepository.observeTasks(),
        reminderRepository.observeReminders(),
        alarmRepository.observeAlarms(),
        focusRepository.observeSessions(),
        eventRepository.observeEvents(),
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val daySchedules = arr[0] as List<Schedule>
        @Suppress("UNCHECKED_CAST")
        val tasks = arr[1] as List<com.timeflow.domain.model.TaskItem>
        @Suppress("UNCHECKED_CAST")
        val reminders = arr[2] as List<com.timeflow.domain.model.Reminder>
        @Suppress("UNCHECKED_CAST")
        val alarms = arr[3] as List<Alarm>
        @Suppress("UNCHECKED_CAST")
        val focusSessions = arr[4] as List<com.timeflow.domain.model.FocusSession>
        @Suppress("UNCHECKED_CAST")
        val events = arr[5] as List<SpecialEvent>

        val now = System.currentTimeMillis()
        val startOfDay = TimeUtils.startOfDayEpochMs(today, zone)
        val focusMins = focusSessions
            .filter { it.startedAt >= startOfDay }
            .sumOf { it.actualSeconds / 60 }
        val nextAlarm = alarms.filter { it.isEnabled }.minByOrNull { it.triggerAtEpochMs }
        val nextEvent = events.filter { it.targetEpochMs >= startOfDay }.minByOrNull { it.targetEpochMs }
        val daysLeft = nextEvent?.let {
            ChronoUnit.DAYS.between(today, TimeUtils.toLocalDate(it.targetEpochMs, zone)).coerceAtLeast(0L)
        }
        val summary = SmartPlannerEngine.buildDailySummary(daySchedules, tasks, reminders, now, zone)
        DashboardUiState(
            todaySchedules = daySchedules,
            summary = summary,
            nextAlarm = nextAlarm,
            focusMinutesToday = focusMins,
            upcomingEvent = nextEvent,
            daysToNextEvent = daysLeft,
            greetingPeriod = TimeUtils.greetingKey(LocalTime.now(zone).hour),
            todayLabel = TimeUtils.formatFullDateLabel(today),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())
}

@Composable
fun DashboardScreen(
    onOpenSearch: () -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenScheduleEditor: (String?) -> Unit,
    onOpenTasks: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenCountdowns: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lang = LocalAppLanguage.current
    val use24h = LocalUse24Hour.current

    val greeting = when (state.greetingPeriod) {
        GreetingPeriod.MORNING -> tr("Good morning", "සුබ උදෑසනක්")
        GreetingPeriod.AFTERNOON -> tr("Good afternoon", "සුබ දහවලක්")
        GreetingPeriod.EVENING -> tr("Good evening", "සුබ සැන්දෑවක්")
        GreetingPeriod.NIGHT -> tr("Good night", "සුබ රාත්‍රියක්")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TIMEFLOW",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = state.todayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    }
                    FilledIconButton(
                        onClick = { onOpenScheduleEditor(null) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add")
                    }
                }
            }
        }

        // Smart Daily Summary card
        state.summary?.let { summary ->
            item {
                TimeflowCard {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                tr("Daily Summary", "දෛනික සාරාංශය"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                if (lang == AppLanguage.SI) summary.messageSi else summary.messageEn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // 2x2 Key Metrics
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        label = tr("Schedules", "කාලසටහන්"),
                        value = "%02d".format(state.summary?.scheduledCount ?: 0),
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenTimetable,
                    )
                    StatTile(
                        label = tr("Today's Tasks", "අද කාර්යයන්"),
                        value = "%02d".format(state.summary?.pendingTaskCount ?: 0),
                        accent = TimeflowPalette.OrangeLight,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenTasks,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        label = tr("Upcoming", "ඉදිරියට"),
                        value = "%02d".format(state.summary?.upcomingReminderCount ?: 0),
                        accent = TimeflowPalette.Purple,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenAlarms,
                    )
                    StatTile(
                        label = tr("Focus Mins", "අවධාන මිනිත්තු"),
                        value = "${state.focusMinutesToday}m",
                        accent = TimeflowPalette.GreenLight,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenFocus,
                    )
                }
            }
        }

        // Next Alarm + Countdown Quick Strip
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeflowCard(modifier = Modifier.weight(1f), onClick = onOpenAlarms) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Next Alarm", "ඊළඟ එලාම්"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = state.nextAlarm?.let { TimeUtils.formatHourMinute(it.hourOfDay, it.minute, use24h) }
                            ?: tr("Off", "ක්‍රියාවිරහිතයි"),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    state.nextAlarm?.let {
                        Text(it.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                TimeflowCard(modifier = Modifier.weight(1f), onClick = onOpenCountdowns) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Event,
                            contentDescription = null,
                            tint = TimeflowPalette.OrangeLight,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Countdown", "ගණන් කිරීම"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = state.daysToNextEvent?.let { "${it}d" } ?: "—",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        state.upcomingEvent?.title ?: tr("No events", "සිදුවීම් නැත"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = tr("Today's Timeline", "අද කාලසටහන"),
                actionLabel = tr("View All", "සියල්ල"),
                onAction = onOpenTimetable,
            )
        }

        if (state.todaySchedules.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = tr("Nothing scheduled yet", "තවම කාලසටහන් නැත"),
                    subtitle = tr("Add a class, study session or routine block.", "පන්තියක් හෝ පාඩම් වේලාවක් එක් කරන්න."),
                    actionLabel = tr("Add Activity", "එක් කරන්න"),
                    onAction = { onOpenScheduleEditor(null) },
                )
            }
        } else {
            items(state.todaySchedules, key = { it.id }) { schedule ->
                val accent = parseHexColor(schedule.colorHex)
                TimeflowCard(onClick = { onOpenScheduleEditor(schedule.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(46.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(accent),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                schedule.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                TimeUtils.formatTimeRange(schedule.startTime, schedule.endTime, use24h),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            schedule.location?.takeIf { it.isNotBlank() }?.let { loc ->
                                Text(loc, style = MaterialTheme.typography.labelSmall, color = accent)
                            }
                        }
                        if (schedule.alarmEnabled) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = "Alarm on",
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenFocus),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr("Start Focus Session", "අවධාන සැසියක් අරඹන්න"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(tr("25 min Pomodoro · stay distraction free", "මිනිත්තු 25 Pomodoro"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
