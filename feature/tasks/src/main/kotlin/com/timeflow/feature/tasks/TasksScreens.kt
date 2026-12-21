package com.timeflow.feature.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.timeflow.core.common.IdGenerator
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.design.components.EmptyStateCard
import com.timeflow.core.design.components.PrimaryPillButton
import com.timeflow.core.design.components.PriorityBadge
import com.timeflow.core.design.components.SegmentedControl
import com.timeflow.core.design.components.TimeflowCard
import com.timeflow.core.design.i18n.tr
import com.timeflow.core.design.theme.TimeflowPalette
import com.timeflow.domain.model.Subtask
import com.timeflow.domain.model.TaskItem
import com.timeflow.domain.model.TaskPriority
import com.timeflow.domain.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class TasksViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
) : ViewModel() {
    val tasks: StateFlow<List<TaskItem>> = taskRepository.observeTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun observeTask(taskId: String): Flow<TaskItem?> = taskRepository.observeTaskWithSubtasks(taskId)

    fun addTask(title: String, desc: String, priority: TaskPriority, dueToday: Boolean, tags: String) = viewModelScope.launch {
        val zone = ZoneId.systemDefault()
        val due = if (dueToday) TimeUtils.combineEpochMs(LocalDate.now(zone), 19, 0, zone) else null
        taskRepository.upsertTask(
            TaskItem(
                id = IdGenerator.newId(),
                title = title.trim(),
                description = desc.trim().ifBlank { null },
                priority = priority,
                dueAt = due,
                tags = tags.trim(),
            ),
        )
    }

    fun updateTask(task: TaskItem) = viewModelScope.launch { taskRepository.upsertTask(task) }
    fun toggleTask(id: String, completed: Boolean) = viewModelScope.launch { taskRepository.setTaskCompleted(id, completed) }
    fun deleteTask(id: String) = viewModelScope.launch { taskRepository.deleteTask(id) }
    fun addSubtask(taskId: String, title: String) = viewModelScope.launch {
        taskRepository.upsertSubtask(Subtask(IdGenerator.newId(), taskId, title.trim()))
    }
    fun toggleSubtask(id: String, completed: Boolean) = viewModelScope.launch { taskRepository.toggleSubtask(id, completed) }
    fun deleteSubtask(id: String) = viewModelScope.launch { taskRepository.deleteSubtask(id) }
    fun rescheduleOverdue() = viewModelScope.launch { taskRepository.rescheduleOverdueToToday() }
}

@Composable
fun TasksScreen(
    onOpenTask: (String) -> Unit,
    viewModel: TasksViewModel = hiltViewModel(),
) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    var filter by remember { mutableIntStateOf(0) } // 0=All Active, 1=High/Urgent, 2=Completed
    var showAdd by remember { mutableStateOf(false) }

    val startOfToday = TimeUtils.startOfDayEpochMs(LocalDate.now())
    val overdueCount = tasks.count { !it.isCompleted && it.dueAt != null && it.dueAt!! < startOfToday }
    val completedCount = tasks.count { it.isCompleted }
    val progress = if (tasks.isEmpty()) 0f else completedCount.toFloat() / tasks.size.toFloat()

    val filtered = when (filter) {
        0 -> tasks.filter { !it.isCompleted }
        1 -> tasks.filter { !it.isCompleted && (it.priority == TaskPriority.HIGH || it.priority == TaskPriority.URGENT) }
        else -> tasks.filter { it.isCompleted }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
            ) { Icon(Icons.Rounded.Add, "New task") }
        },
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(tr("Tasks", "කාර්යයන්"), style = MaterialTheme.typography.displaySmall)

            TimeflowCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Overall Progress", "සමස්ත ප්‍රගතිය"), style = MaterialTheme.typography.titleSmall)
                    Text("$completedCount / ${tasks.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = TimeflowPalette.GreenLight,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }

            if (overdueCount > 0) {
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFFFFEBEB), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, null, tint = TimeflowPalette.RedLight)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("$overdueCount overdue task(s)", "කල් ඉකුත් වූ කාර්යයන් $overdueCount"), color = Color(0xFFB42318), style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(onClick = viewModel::rescheduleOverdue) { Text(tr("Move to Today", "අදට දමන්න")) }
                    }
                }
            }

            SegmentedControl(
                listOf(tr("Active", "ක්‍රියාකාරී"), tr("Priority", "ප්‍රමුඛ"), tr("Done", "අවසන්")),
                filter,
            ) { filter = it }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 80.dp),
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            Icons.Rounded.CheckCircle,
                            tr("All caught up!", "සියල්ල අවසන්!"),
                            tr("Tap + to capture your next task.", "නව කාර්යයක් එක් කිරීමට + ඔබන්න."),
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { task ->
                        TimeflowCard(onClick = { onOpenTask(task.id) }) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = task.isCompleted, onCheckedChange = { viewModel.toggleTask(task.id, it) })
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        task.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                                        color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        PriorityBadge(task.priority)
                                        task.dueAt?.let {
                                            Text(TimeUtils.formatDayLabel(TimeUtils.toLocalDate(it)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (task.subtasks.isNotEmpty()) {
                                            val sd = task.subtasks.count { it.isCompleted }
                                            Text("$sd/${task.subtasks.size} subtasks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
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
        var tags by remember { mutableStateOf("") }
        var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
        var dueToday by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(tr("New Task", "නව කාර්යය")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text(tr("Title", "මාතෘකාව")) }, singleLine = true)
                    OutlinedTextField(desc, { desc = it }, label = { Text(tr("Description", "විස්තරය")) })
                    OutlinedTextField(tags, { tags = it }, label = { Text("Tags (comma separated)") }, singleLine = true)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.name) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = dueToday, onCheckedChange = { dueToday = it })
                        Text(tr("Due today", "අද අවසන් කළ යුතුයි"))
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(tr("Cancel", "අවලංගු")) } },
            confirmButton = {
                TextButton(enabled = title.isNotBlank(), onClick = { viewModel.addTask(title, desc, priority, dueToday, tags); showAdd = false }) {
                    Text(tr("Add", "එක් කරන්න"))
                }
            },
        )
    }
}

@Composable
fun TaskDetailsScreen(
    taskId: String,
    onBack: () -> Unit,
    viewModel: TasksViewModel = hiltViewModel(),
) {
    val task by viewModel.observeTask(taskId).collectAsStateWithLifecycle(initialValue = null)
    var newSubtask by remember { mutableStateOf("") }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        val current = task
        if (current == null) {
            Column(Modifier.fillMaxSize().padding(pad).padding(20.dp)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text(tr("Task not found", "කාර්යය හමු නොවීය"))
            }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(pad).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Text(tr("Task Details", "කාර්ය විස්තර"), style = MaterialTheme.typography.headlineSmall)
                }
                IconButton(onClick = { viewModel.deleteTask(current.id); onBack() }) {
                    Icon(Icons.Rounded.Delete, "Delete", tint = TimeflowPalette.RedLight)
                }
            }

            TimeflowCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = current.isCompleted, onCheckedChange = { viewModel.toggleTask(current.id, it) })
                    Column(Modifier.weight(1f)) {
                        Text(current.title, style = MaterialTheme.typography.headlineSmall)
                        current.description?.let {
                            Spacer(Modifier.height(4.dp))
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = current.priority == p,
                            onClick = { viewModel.updateTask(current.copy(priority = p)) },
                            label = { Text(p.name) },
                        )
                    }
                }
            }

            Text(tr("Subtasks", "උප කාර්යයන්"), style = MaterialTheme.typography.titleMedium)

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newSubtask,
                    onValueChange = { newSubtask = it },
                    placeholder = { Text(tr("Add a step...", "පියවරක් එක් කරන්න...")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                )
                PrimaryPillButton(
                    text = "+",
                    enabled = newSubtask.isNotBlank(),
                    onClick = { viewModel.addSubtask(current.id, newSubtask); newSubtask = "" },
                )
            }

            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(current.subtasks, key = { it.id }) { sub ->
                    TimeflowCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                        Row(Modifier.fillMaxWidth().clickable { viewModel.toggleSubtask(sub.id, !sub.isCompleted) }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = sub.isCompleted, onCheckedChange = { viewModel.toggleSubtask(sub.id, it) })
                            Text(
                                sub.title,
                                modifier = Modifier.weight(1f),
                                textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else null,
                            )
                            IconButton(onClick = { viewModel.deleteSubtask(sub.id) }) {
                                Icon(Icons.Rounded.Delete, "Delete subtask", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
