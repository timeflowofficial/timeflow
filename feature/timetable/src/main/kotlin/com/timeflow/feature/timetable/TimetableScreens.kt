package com.timeflow.feature.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.timeflow.core.common.IdGenerator
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.design.components.ColorDotPicker
import com.timeflow.core.design.components.EmptyStateCard
import com.timeflow.core.design.components.PrimaryPillButton
import com.timeflow.core.design.components.SegmentedControl
import com.timeflow.core.design.components.TimeflowCard
import com.timeflow.core.design.i18n.tr
import com.timeflow.core.design.theme.LocalUse24Hour
import com.timeflow.core.design.theme.TimeflowPalette
import com.timeflow.core.design.theme.parseHexColor
import com.timeflow.domain.model.Schedule
import com.timeflow.domain.model.ScheduleConflict
import com.timeflow.domain.model.TimeSlot
import com.timeflow.domain.planner.SmartPlannerEngine
import com.timeflow.domain.repository.ScheduleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

data class TimetableUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val viewIndex: Int = 0, // 0=Daily, 1=Weekly, 2=Monthly
    val allSchedules: List<Schedule> = emptyList(),
    val daySchedules: List<Schedule> = emptyList(),
    val conflicts: List<ScheduleConflict> = emptyList(),
    val freeSlots: List<TimeSlot> = emptyList(),
)

@HiltViewModel
class TimetableViewModel @Inject constructor(
    private val scheduleRepository: ScheduleRepository,
) : ViewModel() {

    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val viewIndex = MutableStateFlow(0)
    private val zone = ZoneId.systemDefault()

    val uiState: StateFlow<TimetableUiState> = combine(
        selectedDate,
        viewIndex,
        scheduleRepository.observeSchedules(),
    ) { date, view, all ->
        val day = SmartPlannerEngine.schedulesForDate(all, date, zone)
        TimetableUiState(
            selectedDate = date,
            viewIndex = view,
            allSchedules = all,
            daySchedules = day,
            conflicts = SmartPlannerEngine.detectScheduleConflicts(day),
            freeSlots = SmartPlannerEngine.findFreeTimeSlots(day, date, 6, 22, 45, zone),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimetableUiState())

    fun selectDate(date: LocalDate) { selectedDate.value = date }
    fun selectView(idx: Int) { viewIndex.value = idx }
    fun deleteSchedule(id: String) = viewModelScope.launch { scheduleRepository.delete(id) }
    suspend fun getSchedule(id: String): Schedule? = scheduleRepository.getById(id)
    fun saveSchedule(schedule: Schedule) = viewModelScope.launch { scheduleRepository.upsert(schedule) }
}

@Composable
fun TimetableScreen(
    onOpenEditor: (scheduleId: String?, dateIso: String) -> Unit,
    viewModel: TimetableViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val use24h = LocalUse24Hour.current
    val zone = ZoneId.systemDefault()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onOpenEditor(null, TimeUtils.formatIsoDate(state.selectedDate)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add schedule")
            }
        },
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    tr("Timetable", "කාලසටහන"),
                    style = MaterialTheme.typography.displaySmall,
                )
                TextButton(onClick = { viewModel.selectDate(LocalDate.now()) }) {
                    Text(tr("Today", "අද"))
                }
            }

            SegmentedControl(
                options = listOf(tr("Day", "දිනපතා"), tr("Week", "සතිපතා"), tr("Month", "මාසික")),
                selectedIndex = state.viewIndex,
                onSelect = viewModel::selectView,
            )

            // Date navigator strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = {
                    val delta = if (state.viewIndex == 2) state.selectedDate.minusMonths(1)
                    else if (state.viewIndex == 1) state.selectedDate.minusWeeks(1)
                    else state.selectedDate.minusDays(1)
                    viewModel.selectDate(delta)
                }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Prev")
                }
                Text(
                    text = if (state.viewIndex == 2) {
                        YearMonth.from(state.selectedDate).month.getDisplayName(TextStyle.FULL, Locale.US) + " ${state.selectedDate.year}"
                    } else TimeUtils.formatFullDateLabel(state.selectedDate),
                    style = MaterialTheme.typography.titleMedium,
                )
                IconButton(onClick = {
                    val delta = if (state.viewIndex == 2) state.selectedDate.plusMonths(1)
                    else if (state.viewIndex == 1) state.selectedDate.plusWeeks(1)
                    else state.selectedDate.plusDays(1)
                    viewModel.selectDate(delta)
                }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next")
                }
            }

            // Weekly strip or Monthly grid
            if (state.viewIndex == 1) {
                val weekStart = state.selectedDate.with(DayOfWeek.MONDAY)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    (0L..6L).forEach { i ->
                        val d = weekStart.plusDays(i)
                        val selected = d == state.selectedDate
                        val hasEvents = SmartPlannerEngine.schedulesForDate(state.allSchedules, d, zone).isNotEmpty()
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                .clickable { viewModel.selectDate(d) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US).take(2),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${d.dayOfMonth}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            !hasEvents -> Color.Transparent
                                            selected -> Color.White
                                            else -> MaterialTheme.colorScheme.primary
                                        },
                                    ),
                            )
                        }
                    }
                }
            } else if (state.viewIndex == 2) {
                val ym = YearMonth.from(state.selectedDate)
                val firstDayOffset = ym.atDay(1).dayOfWeek.value - 1
                val cells = List(firstDayOffset) { null } + (1..ym.lengthOfMonth()).map { ym.atDay(it) }
                TimeflowCard(contentPadding = PaddingValues(10.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { lbl ->
                            Text(
                                lbl,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(7),
                        modifier = Modifier.height(230.dp),
                        userScrollEnabled = false,
                    ) {
                        items(cells) { day ->
                            if (day == null) {
                                Box(Modifier.size(34.dp))
                            } else {
                                val selected = day == state.selectedDate
                                val hasAny = SmartPlannerEngine.schedulesForDate(state.allSchedules, day, zone).isNotEmpty()
                                Box(
                                    modifier = Modifier
                                        .padding(2.dp)
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                        .then(
                                            if (day == LocalDate.now() && !selected)
                                                Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                            else Modifier,
                                        )
                                        .clickable { viewModel.selectDate(day) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "${day.dayOfMonth}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (hasAny) {
                                            Box(
                                                Modifier
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(if (selected) Color.White else MaterialTheme.colorScheme.primary),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Conflict Banner
            if (state.conflicts.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFFF4E5),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = TimeflowPalette.OrangeLight)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            tr(
                                "${state.conflicts.size} schedule overlap(s) detected today",
                                "අද කාල ගැටුම් ${state.conflicts.size} ක් හඳුනාගන්නා ලදී",
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF7A4B00),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // Schedule List + Free Slots
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.daySchedules.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.CalendarMonth,
                            title = tr("Free day ahead", "නිදහස් දවසක්"),
                            subtitle = tr("Tap + to schedule an activity.", "ක්‍රියාකාරකමක් එක් කිරීමට + ඔබන්න."),
                        )
                    }
                } else {
                    items(state.daySchedules, key = { it.id }) { s ->
                        val accent = parseHexColor(s.colorHex)
                        TimeflowCard(onClick = { onOpenEditor(s.id, TimeUtils.formatIsoDate(state.selectedDate)) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .width(5.dp)
                                        .height(50.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(accent),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(s.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        TimeUtils.formatTimeRange(s.startTime, s.endTime, use24h),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (s.repeatRule != "NONE") {
                                            Text(s.repeatRule.substringBefore(":"), style = MaterialTheme.typography.labelSmall, color = accent)
                                        }
                                        s.location?.takeIf { it.isNotBlank() }?.let {
                                            Text("• $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                if (s.alarmEnabled) {
                                    Icon(Icons.Rounded.NotificationsActive, null, tint = accent, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                if (state.freeSlots.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr("Suggested Free Slots", "හිස් වේලාවන්"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.freeSlots.take(4).forEach { slot ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                ) {
                                    Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Schedule, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "${TimeUtils.formatTime(slot.startMs, use24h)} (${slot.durationMinutes}m)",
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }
}

@Composable
fun ScheduleEditorScreen(
    scheduleId: String?,
    dateIso: String?,
    onBack: () -> Unit,
    viewModel: TimetableViewModel = hiltViewModel(),
) {
    val zone = ZoneId.systemDefault()
    val initialDate = dateIso?.let { TimeUtils.parseIsoDate(it) } ?: LocalDate.now(zone)

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(initialDate) }
    var startHour by remember { mutableIntStateOf(9) }
    var startMin by remember { mutableIntStateOf(0) }
    var durationMin by remember { mutableIntStateOf(60) }
    var colorHex by remember { mutableStateOf("#007AFF") }
    var repeatRule by remember { mutableStateOf("NONE") }
    var alarmEnabled by remember { mutableStateOf(false) }
    var reminderMinutes by remember { mutableIntStateOf(15) }
    var reminderOn by remember { mutableStateOf(true) }

    LaunchedEffect(scheduleId) {
        if (!scheduleId.isNullOrBlank()) {
            viewModel.getSchedule(scheduleId)?.let { s ->
                title = s.title
                description = s.description.orEmpty()
                location = s.location.orEmpty()
                date = TimeUtils.toLocalDate(s.startTime, zone)
                val st = TimeUtils.toLocalTime(s.startTime, zone)
                startHour = st.hour
                startMin = st.minute
                durationMin = ((s.endTime - s.startTime) / 60_000L).toInt().coerceAtLeast(15)
                colorHex = s.colorHex
                repeatRule = s.repeatRule
                alarmEnabled = s.alarmEnabled
                reminderOn = s.reminderMinutesBefore != null && s.reminderMinutesBefore!! > 0
                reminderMinutes = s.reminderMinutesBefore ?: 15
            }
        }
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val startMs = TimeUtils.combineEpochMs(date, startHour, startMin, zone)
    val endMs = startMs + durationMin * 60_000L
    val candidate = Schedule(
        id = scheduleId ?: "preview",
        title = title.ifBlank { "New" },
        startTime = startMs,
        endTime = endMs,
        timezoneId = zone.id,
    )
    val dayExisting = SmartPlannerEngine.schedulesForDate(state.allSchedules, date, zone).filter { it.id != scheduleId }
    val previewConflicts = SmartPlannerEngine.detectScheduleConflicts(dayExisting + candidate)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Text(
                        if (scheduleId == null) tr("New Schedule", "නව කාලසටහනක්") else tr("Edit Schedule", "සංස්කරණය"),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                if (scheduleId != null) {
                    IconButton(onClick = { viewModel.deleteSchedule(scheduleId); onBack() }) {
                        Icon(Icons.Rounded.Delete, "Delete", tint = TimeflowPalette.RedLight)
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(tr("Title", "මාතෘකාව")) },
                placeholder = { Text("e.g. Biology Study") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(tr("Notes / Description", "විස්තරය")) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                minLines = 2,
            )

            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text(tr("Location (optional)", "ස්ථානය")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            TimeflowCard {
                Text(tr("Time & Duration", "වේලාව සහ කාලය"), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { date = date.minusDays(1) }) { Text("-1d") }
                    Text(TimeUtils.formatDayLabel(date), style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { date = date.plusDays(1) }) { Text("+1d") }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Start Time", "ආරම්භය"), style = MaterialTheme.typography.bodyLarge)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { startHour = (startHour + 23) % 24 }) { Text("-") }
                        Text("%02d:%02d".format(startHour, startMin), style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { startHour = (startHour + 1) % 24 }) { Text("+") }
                        OutlinedButton(onClick = { startMin = (startMin + 15) % 60 }) { Text(":+15") }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("${tr("Duration", "කාලසීමාව")}: $durationMin min", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(30, 45, 60, 90, 120, 180).forEach { mins ->
                        FilterChip(
                            selected = durationMin == mins,
                            onClick = { durationMin = mins },
                            label = { Text("${mins}m") },
                        )
                    }
                }
            }

            if (previewConflicts.isNotEmpty()) {
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFFFFF4E5), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, null, tint = TimeflowPalette.OrangeLight)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Overlaps with ${previewConflicts.first().first.title} (${previewConflicts.first().overlapMinutes} min)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF7A4B00),
                        )
                    }
                }
            }

            TimeflowCard {
                Text(tr("Repeat Rule", "පුනරාවර්තනය"), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("NONE" to "Once", "DAILY" to "Daily", "WEEKDAYS" to "Weekdays", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (tok, label) ->
                        FilterChip(
                            selected = repeatRule.startsWith(tok),
                            onClick = { repeatRule = tok },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(tr("Color Tag", "වර්ණය"), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                ColorDotPicker(selectedHex = colorHex, onSelect = { colorHex = it })
            }

            TimeflowCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(tr("Attach Smart Alarm", "එලාම් එකක් සම්බන්ධ කරන්න"), style = MaterialTheme.typography.bodyLarge)
                        Text(tr("Rings reliably at start time", "නියමිත වෙලාවට නාද වේ"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = alarmEnabled, onCheckedChange = { alarmEnabled = it })
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(tr("Before-event Reminder", "කලින් සිහිකැඳවීම"), style = MaterialTheme.typography.bodyLarge)
                        Text("$reminderMinutes min before start", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = reminderOn, onCheckedChange = { reminderOn = it })
                }
            }

            PrimaryPillButton(
                text = tr("Save Schedule", "සුරකින්න"),
                modifier = Modifier.fillMaxWidth(),
                enabled = title.isNotBlank(),
                onClick = {
                    viewModel.saveSchedule(
                        Schedule(
                            id = scheduleId ?: IdGenerator.newId(),
                            title = title.trim(),
                            description = description.trim().ifBlank { null },
                            location = location.trim().ifBlank { null },
                            startTime = startMs,
                            endTime = endMs,
                            repeatRule = repeatRule,
                            colorHex = colorHex,
                            timezoneId = zone.id,
                            alarmEnabled = alarmEnabled,
                            reminderMinutesBefore = if (reminderOn) reminderMinutes else null,
                        ),
                    )
                    onBack()
                },
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
