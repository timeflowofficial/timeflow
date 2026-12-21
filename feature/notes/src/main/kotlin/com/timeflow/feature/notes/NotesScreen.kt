package com.timeflow.feature.notes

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.PushPin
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.timeflow.core.common.IdGenerator
import com.timeflow.core.design.components.EmptyStateCard
import com.timeflow.core.design.components.TimeflowCard
import com.timeflow.core.design.i18n.tr
import com.timeflow.core.design.theme.TimeflowPalette
import com.timeflow.domain.model.Note
import com.timeflow.domain.repository.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
) : ViewModel() {
    val notes: StateFlow<List<Note>> = noteRepository.observeNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(existing: Note?, title: String, content: String, pinned: Boolean) = viewModelScope.launch {
        noteRepository.upsertNote(
            Note(
                id = existing?.id ?: IdGenerator.newId(),
                title = title.trim().ifBlank { "Untitled" },
                content = content.trim(),
                isPinned = pinned,
            ),
        )
    }

    fun togglePin(note: Note) = viewModelScope.launch { noteRepository.togglePinned(note.id, !note.isPinned) }
    fun delete(id: String) = viewModelScope.launch { noteRepository.deleteNote(id) }
}

@Composable
fun NotesScreen(
    onBack: () -> Unit,
    viewModel: NotesViewModel = hiltViewModel(),
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Note?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val filtered = if (query.isBlank()) notes else notes.filter {
        it.title.contains(query, ignoreCase = true) || it.content.contains(query, ignoreCase = true)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showEditor = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
            ) { Icon(Icons.Rounded.Add, "New note") }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text(tr("Quick Notes", "සටහන්"), style = MaterialTheme.typography.headlineMedium)
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(tr("Search notes...", "සටහන් සොයන්න...")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(Icons.Rounded.NoteAlt, tr("No notes yet", "සටහන් නැත"), tr("Capture study ideas or checklists quickly.", "ඉක්මන් සටහන් එක් කරන්න."))
                    }
                } else {
                    items(filtered, key = { it.id }) { note ->
                        TimeflowCard(onClick = { editing = note; showEditor = true }) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(note.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Row {
                                    IconButton(onClick = { viewModel.togglePin(note) }) {
                                        Icon(
                                            Icons.Rounded.PushPin, "Pin",
                                            tint = if (note.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { viewModel.delete(note.id) }) {
                                        Icon(Icons.Rounded.Delete, "Delete", tint = TimeflowPalette.RedLight)
                                    }
                                }
                            }
                            if (note.content.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(note.content, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        var title by remember { mutableStateOf(editing?.title.orEmpty()) }
        var content by remember { mutableStateOf(editing?.content.orEmpty()) }
        var pinned by remember { mutableStateOf(editing?.isPinned ?: false) }
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editing == null) tr("New Note", "නව සටහන") else tr("Edit Note", "සංස්කරණය")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text(tr("Title", "මාතෘකාව")) }, singleLine = true)
                    OutlinedTextField(content, { content = it }, label = { Text(tr("Content", "අන්තර්ගතය")) }, minLines = 4)
                }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text(tr("Cancel", "අවලංගු")) } },
            confirmButton = { TextButton(onClick = { viewModel.save(editing, title, content, pinned); showEditor = false }) { Text(tr("Save", "සුරකින්න")) } },
        )
    }
}
