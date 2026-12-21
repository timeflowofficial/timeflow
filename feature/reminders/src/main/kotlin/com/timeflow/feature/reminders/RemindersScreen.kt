package com.timeflow.feature.reminders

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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.timeflow.core.common.IdGenerator
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.design.components.EmptyStateCard
import com.timeflow.core.design.components.SegmentedControl
import com.timeflow.core.design.components.TimeflowCard
import com.timeflow.core.design.i18n.tr
import com.timeflow.core.design.theme.LocalUse24Hour
import com.timeflow.core.design.theme.TimeflowPalette
import com.timeflow.domain.model.Reminder
import com.timeflow.domain.repository.ReminderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RemindersViewModel @Inject constructor(
    private val reminderRepository: ReminderRepository,
) : ViewModel() {
    val reminders: StateFlow<List<Reminder>> = reminderRepository.observeReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(title: String, notes: String, inMinutes: Int) = viewModelScope.launch {
        reminderRepository.upsert(
            Reminder(
                id = IdGenerator.newId(),
                title = title.trim(),
                notes = notes.trim().ifBlank { null },
                triggerAt = System.currentTimeMillis() + inMinutes * 60_000L,
            ),
        )
    }

    fun toggleDone(id: String, done: Boolean) = viewModelScope.launch { reminderRepository.setCompleted(id, done) }
    fun snooze(id: String, mins: Int = 10) = viewModelScope.launch { reminderRepository.snooze(id, mins) }
    fun delete(id: String) = viewModelScope.launch { reminderRepository.delete(id) }
}

@Composable
fun RemindersScreen(
    onBack: () -> Unit,
    viewModel: RemindersViewModel = hiltViewModel(),
) {
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val use24h = LocalUse24Hour.current
    var tab by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }

    val filtered = if (tab == 0) reminders.filter { !it.isCompleted } else reminders.filter { it.isCompleted }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
            ) { Icon(Icons.Rounded.Add, "Add reminder") }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text(tr("Reminders", "සිහිකැඳවීම්"), style = MaterialTheme.typography.headlineMedium)
            }
            SegmentedControl(listOf(tr("Active", "ක්‍රියාකාරී"), tr("Completed", "අවසන්")), tab) { tab = it }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(Icons.Rounded.NotificationsActive, tr("No reminders here", "සිහිකැඳවීම් නැත"), tr("Tap + to schedule a quick reminder.", "+ ඔබා සිහිකැඳවීමක් එක් කරන්න."))
                    }
                } else {
                    items(filtered, key = { it.id }) { rem ->
                        TimeflowCard {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = rem.isCompleted, onCheckedChange = { viewModel.toggleDone(rem.id, it) })
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        rem.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        textDecoration = if (rem.isCompleted) TextDecoration.LineThrough else null,
                                    )
                                    Text(
                                        "${TimeUtils.formatDayLabel(TimeUtils.toLocalDate(rem.triggerAt))} · ${TimeUtils.formatTime(rem.triggerAt, use24h)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    rem.notes?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                }
                                if (!rem.isCompleted) {
                                    TextButton(onClick = { viewModel.snooze(rem.id, 10) }) { Text("+10m") }
                                }
                                IconButton(onClick = { viewModel.delete(rem.id) }) { Icon(Icons.Rounded.Delete, "Delete", tint = TimeflowPalette.RedLight) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var inMin by remember { mutableIntStateOf(30) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(tr("New Reminder", "නව සිහිකැඳවීම")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text(tr("Title", "මාතෘකාව")) }, singleLine = true)
                    OutlinedTextField(notes, { notes = it }, label = { Text(tr("Notes", "සටහන")) }, singleLine = true)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15 to "15m", 30 to "30m", 60 to "1h", 180 to "3h").forEach { (m, l) ->
                            TextButton(onClick = { inMin = m }) { Text(if (inMin == m) "[$l]" else l) }
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(tr("Cancel", "අවලංගු")) } },
            confirmButton = {
                TextButton(enabled = title.isNotBlank(), onClick = { viewModel.add(title, notes, inMin); showAdd = false }) { Text(tr("Save", "සුරකින්න")) }
            },
        )
    }
}
