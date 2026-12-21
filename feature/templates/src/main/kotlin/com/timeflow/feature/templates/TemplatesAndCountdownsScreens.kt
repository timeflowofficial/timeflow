package com.timeflow.feature.templates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.timeflow.core.common.IdGenerator
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.design.components.EmptyStateCard
import com.timeflow.core.design.components.PrimaryPillButton
import com.timeflow.core.design.components.TimeflowCard
import com.timeflow.core.design.i18n.tr
import com.timeflow.core.design.theme.TimeflowPalette
import com.timeflow.domain.model.RoutineTemplate
import com.timeflow.domain.model.SpecialEvent
import com.timeflow.domain.model.SpecialEventType
import com.timeflow.domain.repository.EventRepository
import com.timeflow.domain.repository.TemplateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

@HiltViewModel
class TemplatesViewModel @Inject constructor(
    private val templateRepository: TemplateRepository,
    private val eventRepository: EventRepository,
) : ViewModel() {
    val templates: StateFlow<List<RoutineTemplate>> = templateRepository.observeTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val events: StateFlow<List<SpecialEvent>> = eventRepository.observeEvents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun applyToday(templateId: String) = viewModelScope.launch {
        templateRepository.applyTemplateToDate(templateId, LocalDate.now())
    }

    fun addEvent(title: String, desc: String, type: SpecialEventType, daysAhead: Int) = viewModelScope.launch {
        val zone = ZoneId.systemDefault()
        eventRepository.upsertEvent(
            SpecialEvent(
                id = IdGenerator.newId(),
                title = title.trim(),
                description = desc.trim().ifBlank { null },
                eventType = type,
                targetEpochMs = TimeUtils.combineEpochMs(LocalDate.now(zone).plusDays(daysAhead.toLong()), 9, 0, zone),
                colorHex = when (type) {
                    SpecialEventType.EXAM -> "#FF9500"
                    SpecialEventType.DEADLINE -> "#FF3B30"
                    SpecialEventType.BIRTHDAY -> "#FF2D55"
                    SpecialEventType.EVENT -> "#007AFF"
                },
            ),
        )
    }

    fun deleteEvent(id: String) = viewModelScope.launch { eventRepository.deleteEvent(id) }
}

@Composable
fun TemplatesScreen(
    onBack: () -> Unit,
    viewModel: TemplatesViewModel = hiltViewModel(),
) {
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text(tr("Routine Templates", "දෛනික සැකිලි"), style = MaterialTheme.typography.headlineMedium)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(templates, key = { it.id }) { tpl ->
                    TimeflowCard {
                        Text(tpl.name, style = MaterialTheme.typography.titleMedium)
                        Text(tpl.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        tpl.items.forEach { item ->
                            Text(
                                "• %02d:%02d — %s (%dm)".format(item.startHour, item.startMinute, item.title, item.durationMinutes),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        PrimaryPillButton(
                            text = tr("Apply to Today", "අදට යොදන්න"),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                viewModel.applyToday(tpl.id)
                                scope.launch { snackbar.showSnackbar("${tpl.name} added to today's timetable") }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CountdownsScreen(
    onBack: () -> Unit,
    viewModel: TemplatesViewModel = hiltViewModel(),
) {
    val events by viewModel.events.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
            ) { Icon(Icons.Rounded.Add, "Add event") }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text(tr("Countdowns", "විභාග / සිදුවීම්"), style = MaterialTheme.typography.headlineMedium)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                if (events.isEmpty()) {
                    item { EmptyStateCard(Icons.Rounded.Event, tr("No countdowns", "සිදුවීම් නැත"), tr("Track exams, deadlines and birthdays.", "විභාග සහ වැදගත් දින එක් කරන්න.")) }
                } else {
                    items(events, key = { it.id }) { ev ->
                        val date = TimeUtils.toLocalDate(ev.targetEpochMs, zone)
                        val days = ChronoUnit.DAYS.between(today, date)
                        TimeflowCard {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(ev.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${ev.eventType.name} · ${TimeUtils.formatDayLabel(date)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    ev.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(if (days >= 0) "${days}d" else "Past", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    IconButton(onClick = { viewModel.deleteEvent(ev.id) }) { Icon(Icons.Rounded.Delete, "Delete", tint = TimeflowPalette.RedLight) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var days by remember { mutableIntStateOf(30) }
        var type by remember { mutableStateOf(SpecialEventType.EXAM) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(tr("New Countdown", "නව ගණන් කිරීම")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text(tr("Title", "මාතෘකාව")) }, singleLine = true)
                    OutlinedTextField(desc, { desc = it }, label = { Text(tr("Description", "විස්තරය")) }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SpecialEventType.entries.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.name.take(5)) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7, 14, 30, 60, 90).forEach { d ->
                            FilterChip(selected = days == d, onClick = { days = d }, label = { Text("${d}d") })
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(tr("Cancel", "අවලංගු")) } },
            confirmButton = { TextButton(enabled = title.isNotBlank(), onClick = { viewModel.addEvent(title, desc, type, days); showAdd = false }) { Text(tr("Save", "සුරකින්න")) } },
        )
    }
}
