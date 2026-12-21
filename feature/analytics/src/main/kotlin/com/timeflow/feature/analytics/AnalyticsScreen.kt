package com.timeflow.feature.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.design.components.StatTile
import com.timeflow.core.design.components.TimeflowCard
import com.timeflow.core.design.i18n.tr
import com.timeflow.core.design.theme.TimeflowPalette
import com.timeflow.core.design.theme.parseHexColor
import com.timeflow.domain.model.AnalyticsSnapshot
import com.timeflow.domain.model.CategoryDistribution
import com.timeflow.domain.model.DailyFocusStat
import com.timeflow.domain.model.FocusSessionType
import com.timeflow.domain.repository.CategoryRepository
import com.timeflow.domain.repository.FocusRepository
import com.timeflow.domain.repository.HabitRepository
import com.timeflow.domain.repository.ScheduleRepository
import com.timeflow.domain.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    taskRepository: TaskRepository,
    focusRepository: FocusRepository,
    habitRepository: HabitRepository,
    scheduleRepository: ScheduleRepository,
    categoryRepository: CategoryRepository,
) : ViewModel() {

    val snapshot: StateFlow<AnalyticsSnapshot> = combine(
        taskRepository.observeTasks(),
        focusRepository.observeSessions(),
        habitRepository.observeHabits(),
        habitRepository.observeHabitLogs(),
        scheduleRepository.observeSchedules(),
        categoryRepository.observeCategories(),
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val tasks = arr[0] as List<com.timeflow.domain.model.TaskItem>
        @Suppress("UNCHECKED_CAST")
        val focus = arr[1] as List<com.timeflow.domain.model.FocusSession>
        @Suppress("UNCHECKED_CAST")
        val habits = arr[2] as List<com.timeflow.domain.model.Habit>
        @Suppress("UNCHECKED_CAST")
        val logs = arr[3] as List<com.timeflow.domain.model.HabitLog>
        @Suppress("UNCHECKED_CAST")
        val schedules = arr[4] as List<com.timeflow.domain.model.Schedule>
        @Suppress("UNCHECKED_CAST")
        val categories = arr[5] as List<com.timeflow.domain.model.Category>

        val done = tasks.count { it.isCompleted }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        val focusByDay = (6L downTo 0L).map { offset ->
            val d = today.minusDays(offset)
            val s = TimeUtils.startOfDayEpochMs(d, zone)
            val e = TimeUtils.endOfDayEpochMs(d, zone)
            val mins = focus.filter { it.sessionType == FocusSessionType.FOCUS && it.startedAt in s..e }.sumOf { it.actualSeconds / 60 }
            DailyFocusStat(d.dayOfWeek.name.take(3), mins)
        }

        val last7Iso = (0L..6L).map { TimeUtils.formatIsoDate(today.minusDays(it)) }.toSet()
        val habitRate = if (habits.isEmpty()) 0f else {
            val expected = habits.sumOf { it.weeklyTarget }.coerceAtLeast(1)
            val actual = logs.count { it.completed && it.logDate in last7Iso }
            (actual.toFloat() / expected.toFloat()).coerceIn(0f, 1f)
        }

        val catMap = categories.associateBy { it.id }
        val dist = schedules.groupBy { it.categoryId }
            .map { (catId, list) ->
                val cat = catMap[catId]
                val totalMin = list.sumOf { ((it.endTime - it.startTime) / 60_000L).coerceAtLeast(0L) }
                CategoryDistribution(cat?.name ?: "General", cat?.colorHex ?: "#007AFF", totalMin)
            }
            .sortedByDescending { it.minutes }

        AnalyticsSnapshot(
            totalTasks = tasks.size,
            completedTasks = done,
            taskCompletionRate = if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size.toFloat(),
            totalFocusMinutes = focusByDay.sumOf { it.focusMinutes },
            habitConsistencyRate = habitRate,
            dailyFocusStats = focusByDay,
            categoryDistribution = dist,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AnalyticsSnapshot(0, 0, 0f, 0, 0f, emptyList(), emptyList()),
    )
}

@Composable
fun AnalyticsScreen(
    onBack: () -> Unit,
    viewModel: AnalyticsViewModel = hiltViewModel(),
) {
    val s by viewModel.snapshot.collectAsStateWithLifecycle()
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Text(tr("Analytics", "විශ්ලේෂණ"), style = MaterialTheme.typography.headlineMedium)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(tr("Task Rate", "කාර්ය ප්‍රගතිය"), "${(s.taskCompletionRate * 100).toInt()}%", primary, Modifier.weight(1f))
                    StatTile(tr("Focus (7d)", "අවධානය (7d)"), "${s.totalFocusMinutes}m", TimeflowPalette.GreenLight, Modifier.weight(1f))
                    StatTile(tr("Habits", "පුරුදු"), "${(s.habitConsistencyRate * 100).toInt()}%", TimeflowPalette.OrangeLight, Modifier.weight(1f))
                }
            }
            item {
                TimeflowCard {
                    Text(tr("Weekly Focus Minutes", "සතියේ අවධාන කාලය"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(14.dp))
                    val maxVal = (s.dailyFocusStats.maxOfOrNull { it.focusMinutes } ?: 0).coerceAtLeast(30)
                    Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                        val barCount = s.dailyFocusStats.size.coerceAtLeast(1)
                        val step = size.width / barCount
                        val barW = step * 0.55f
                        s.dailyFocusStats.forEachIndexed { idx, stat ->
                            val x = idx * step + (step - barW) / 2f
                            drawRoundRect(track, Offset(x, 0f), Size(barW, size.height), CornerRadius(12f, 12f))
                            val h = (stat.focusMinutes.toFloat() / maxVal.toFloat()) * size.height
                            if (h > 2f) {
                                drawRoundRect(primary, Offset(x, size.height - h), Size(barW, h), CornerRadius(12f, 12f))
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        s.dailyFocusStats.forEach {
                            Text(it.dateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item {
                TimeflowCard {
                    Text(tr("Scheduled Time Distribution", "කාල ව්‍යාප්තිය"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    val totalMins = s.categoryDistribution.sumOf { it.minutes }.coerceAtLeast(1L)
                    if (s.categoryDistribution.isEmpty()) {
                        Text(tr("Add schedules to see category breakdown.", "කාණ්ඩ විස්තර බැලීමට කාලසටහන් එක් කරන්න."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            s.categoryDistribution.forEach { cat ->
                                val color = parseHexColor(cat.colorHex)
                                val frac = cat.minutes.toFloat() / totalMins.toFloat()
                                Column {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                                            Spacer(Modifier.width(8.dp))
                                            Text(cat.categoryName, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Text("${cat.minutes}m (${(frac * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { frac },
                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                        color = color,
                                        trackColor = track,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
