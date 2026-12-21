package com.timeflow.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.timeflow.core.design.components.EmptyStateCard
import com.timeflow.core.design.components.TimeflowCard
import com.timeflow.core.design.i18n.tr
import com.timeflow.domain.model.GlobalSearchResult
import com.timeflow.domain.repository.SearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepository: SearchRepository,
) : ViewModel() {
    val query = MutableStateFlow("")
    val results: StateFlow<GlobalSearchResult> = query
        .debounce(180)
        .mapLatest { q -> searchRepository.searchAll(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GlobalSearchResult())

    fun updateQuery(value: String) { query.value = value }
}

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenSchedule: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val q by viewModel.query.collectAsStateWithLifecycle()
    val res by viewModel.results.collectAsStateWithLifecycle()

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text(tr("Global Search", "සෙවුම"), style = MaterialTheme.typography.headlineMedium)
            }
            OutlinedTextField(
                value = q,
                onValueChange = viewModel::updateQuery,
                placeholder = { Text(tr("Search schedules, tasks, notes, alarms...", "සියල්ල සොයන්න...")) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (q.isBlank()) {
                    item { EmptyStateCard(Icons.Rounded.Search, tr("Search offline", "නොබැඳි සෙවුම"), tr("Instant local search across all modules.", "සියලු දත්ත ඉක්මනින් සොයන්න.")) }
                } else if (res.isEmpty) {
                    item { EmptyStateCard(Icons.Rounded.Search, tr("No matches", "ප්‍රතිඵල නැත"), tr("Try another keyword.", "වෙනත් වචනයක් උත්සාහ කරන්න.")) }
                } else {
                    if (res.schedules.isNotEmpty()) {
                        item { Text("Schedules (${res.schedules.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        items(res.schedules, key = { "s_${it.id}" }) { s ->
                            TimeflowCard(onClick = { onOpenSchedule(s.id) }) { Text(s.title, style = MaterialTheme.typography.titleSmall) }
                        }
                    }
                    if (res.tasks.isNotEmpty()) {
                        item { Text("Tasks (${res.tasks.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        items(res.tasks, key = { "t_${it.id}" }) { t ->
                            TimeflowCard(onClick = { onOpenTask(t.id) }) { Text(t.title, style = MaterialTheme.typography.titleSmall) }
                        }
                    }
                    if (res.alarms.isNotEmpty()) {
                        item { Text("Alarms (${res.alarms.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        items(res.alarms, key = { "a_${it.id}" }) { a ->
                            TimeflowCard { Text("${"%02d:%02d".format(a.hourOfDay, a.minute)} · ${a.label}", style = MaterialTheme.typography.titleSmall) }
                        }
                    }
                    if (res.notes.isNotEmpty()) {
                        item { Text("Notes (${res.notes.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        items(res.notes, key = { "n_${it.id}" }) { n ->
                            TimeflowCard { Text(n.title, style = MaterialTheme.typography.titleSmall) }
                        }
                    }
                    if (res.habits.isNotEmpty()) {
                        item { Text("Habits (${res.habits.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        items(res.habits, key = { "h_${it.id}" }) { h ->
                            TimeflowCard { Text(h.title, style = MaterialTheme.typography.titleSmall) }
                        }
                    }
                    if (res.events.isNotEmpty()) {
                        item { Text("Events (${res.events.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                        items(res.events, key = { "e_${it.id}" }) { e ->
                            TimeflowCard { Text(e.title, style = MaterialTheme.typography.titleSmall) }
                        }
                    }
                }
            }
        }
    }
}
