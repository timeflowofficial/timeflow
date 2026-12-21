package com.timeflow.feature.habits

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.timeflow.core.common.IdGenerator
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.design.components.ColorDotPicker
import com.timeflow.core.design.components.EmptyStateCard
import com.timeflow.core.design.components.TimeflowCard
import com.timeflow.core.design.i18n.tr
import com.timeflow.core.design.theme.TimeflowPalette
import com.timeflow.core.design.theme.parseHexColor
import com.timeflow.domain.model.Habit
import com.timeflow.domain.model.HabitWithStats
import com.timeflow.domain.planner.SmartPlannerEngine
import com.timeflow.domain.repository.HabitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val habitRepository: HabitRepository,
) : ViewModel() {
    val habitsWithStats: StateFlow<List<HabitWithStats>> = combine(
        habitRepository.observeHabits(),
        habitRepository.observeHabitLogs(),
    ) { habits, logs ->
        val today = LocalDate.now()
        habits.map { SmartPlannerEngine.computeHabitStats(it, logs, today) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addHabit(title: String, desc: String, colorHex: String, weeklyTarget: Int) = viewModelScope.launch {
        habitRepository.upsertHabit(
            Habit(IdGenerator.newId(), title.trim(), desc.trim().ifBlank { null }, colorHex, "check_circle", weeklyTarget),
        )
    }

    fun toggleDate(habitId: String, date: LocalDate) = viewModelScope.launch {
        habitRepository.toggleHabitForDate(habitId, date)
    }

    fun deleteHabit(id: String) = viewModelScope.launch { habitRepository.deleteHabit(id) }
}

@Composable
fun HabitsScreen(
    onBack: () -> Unit,
    viewModel: HabitsViewModel = hiltViewModel(),
) {
    val statsList by viewModel.habitsWithStats.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val last7Dates = (6L downTo 0L).map { today.minusDays(it) }
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
            ) { Icon(Icons.Rounded.Add, "New habit") }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text(tr("Habits", "පුරුදු"), style = MaterialTheme.typography.headlineMedium)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                if (statsList.isEmpty()) {
                    item {
                        EmptyStateCard(Icons.Rounded.TrackChanges, tr("Build strong streaks", "හොඳ පුරුදු ගොඩනගන්න"), tr("Tap + to add a daily habit.", "දෛනික පුරුද්දක් එක් කරන්න."))
                    }
                } else {
                    items(statsList, key = { it.habit.id }) { s ->
                        val accent = parseHexColor(s.habit.colorHex)
                        TimeflowCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(s.habit.title, style = MaterialTheme.typography.titleMedium)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Rounded.LocalFireDepartment, null, tint = TimeflowPalette.OrangeLight, modifier = Modifier.size(16.dp))
                                        Text("${s.currentStreak}d streak · Best ${s.longestStreak}d · ${s.weekCompletedCount}/${s.habit.weeklyTarget} wk", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = { viewModel.deleteHabit(s.habit.id) }) { Icon(Icons.Rounded.Delete, "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                last7Dates.forEach { d ->
                                    val iso = TimeUtils.formatIsoDate(d)
                                    val done = iso in s.completedDatesLast7
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(d.dayOfWeek.name.take(1), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(if (done) accent else MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable { viewModel.toggleDate(s.habit.id, d) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (done) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            else Text("${d.dayOfMonth}", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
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
        var color by remember { mutableStateOf("#34C759") }
        var target by remember { mutableIntStateOf(7) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(tr("New Habit", "නව පුරුද්ද")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text(tr("Title", "මාතෘකාව")) }, singleLine = true)
                    OutlinedTextField(desc, { desc = it }, label = { Text(tr("Description", "විස්තරය")) })
                    Text(tr("Color", "වර්ණය"), style = MaterialTheme.typography.labelMedium)
                    ColorDotPicker(selectedHex = color, onSelect = { color = it })
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Weekly goal: $target/7", fontWeight = FontWeight.Medium)
                        TextButton(onClick = { target = if (target <= 1) 7 else target - 1 }) { Text("-") }
                        TextButton(onClick = { target = if (target >= 7) 1 else target + 1 }) { Text("+") }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(tr("Cancel", "අවලංගු")) } },
            confirmButton = {
                TextButton(enabled = title.isNotBlank(), onClick = { viewModel.addHabit(title, desc, color, target); showAdd = false }) { Text(tr("Save", "සුරකින්න")) }
            },
        )
    }
}
