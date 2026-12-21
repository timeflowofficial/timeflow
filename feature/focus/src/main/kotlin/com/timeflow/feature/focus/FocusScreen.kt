package com.timeflow.feature.focus

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.timeflow.core.common.IdGenerator
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.design.components.PrimaryPillButton
import com.timeflow.core.design.components.SegmentedControl
import com.timeflow.core.design.components.TimeflowCard
import com.timeflow.core.design.i18n.tr
import com.timeflow.core.design.theme.TimeflowPalette
import com.timeflow.domain.model.FocusSession
import com.timeflow.domain.model.FocusSessionType
import com.timeflow.domain.repository.FocusRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val focusRepository: FocusRepository,
) : ViewModel() {
    val sessions: StateFlow<List<FocusSession>> = focusRepository.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveSession(label: String, type: FocusSessionType, plannedMinutes: Int, actualSeconds: Int, startedAt: Long, completed: Boolean) {
        viewModelScope.launch {
            focusRepository.recordSession(
                FocusSession(
                    id = IdGenerator.newId(),
                    label = label.ifBlank { type.name },
                    sessionType = type,
                    plannedMinutes = plannedMinutes,
                    actualSeconds = actualSeconds.coerceAtLeast(1),
                    startedAt = startedAt,
                    endedAt = System.currentTimeMillis(),
                    completed = completed,
                ),
            )
        }
    }
}

@Composable
fun FocusScreen(
    onBack: () -> Unit,
    viewModel: FocusViewModel = hiltViewModel(),
) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    var presetIdx by remember { mutableIntStateOf(0) } // 0=Focus 25, 1=Short 5, 2=Long 15
    val plannedMins = when (presetIdx) { 0 -> 25; 1 -> 5; else -> 15 }
    val sessionType = when (presetIdx) { 0 -> FocusSessionType.FOCUS; 1 -> FocusSessionType.SHORT_BREAK; else -> FocusSessionType.LONG_BREAK }

    var label by remember { mutableStateOf("Deep Study") }
    var running by remember { mutableStateOf(false) }
    var remainingSec by remember(presetIdx) { mutableIntStateOf(plannedMins * 60) }
    var startedAt by remember { mutableLongStateOf(0L) }

    LaunchedEffect(running) {
        if (running) {
            if (startedAt == 0L) startedAt = System.currentTimeMillis()
            while (running && remainingSec > 0) {
                delay(1000L)
                remainingSec--
            }
            if (remainingSec == 0 && running) {
                running = false
                viewModel.saveSession(label, sessionType, plannedMins, plannedMins * 60, startedAt, true)
                startedAt = 0L
                remainingSec = plannedMins * 60
            }
        }
    }

    val totalSec = plannedMins * 60
    val progress = 1f - (remainingSec.toFloat() / totalSec.toFloat())
    val accent = when (presetIdx) { 0 -> MaterialTheme.colorScheme.primary; 1 -> TimeflowPalette.GreenLight; else -> TimeflowPalette.Purple }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val todayStart = TimeUtils.startOfDayEpochMs(LocalDate.now())
    val todayFocusMin = sessions.filter { it.startedAt >= todayStart && it.sessionType == FocusSessionType.FOCUS }.sumOf { it.actualSeconds / 60 }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text(tr("Focus Mode", "අවධාන ප්‍රකාරය"), style = MaterialTheme.typography.headlineMedium)
            }

            SegmentedControl(
                listOf(tr("Focus 25m", "අවධානය 25"), tr("Short 5m", "විවේක 5"), tr("Long 15m", "විවේක 15")),
                presetIdx,
            ) {
                if (!running) presetIdx = it
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text(tr("Session goal", "සැසියේ අරමුණ")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
                Canvas(modifier = Modifier.size(210.dp)) {
                    drawArc(trackColor, -90f, 360f, false, style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(accent, -90f, 360f * progress, false, style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "%02d:%02d".format(remainingSec / 60, remainingSec % 60),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        tr("Today: ${todayFocusMin} min", "අද: මිනිත්තු $todayFocusMin"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = {
                    val elapsed = totalSec - remainingSec
                    if (elapsed >= 60 && startedAt > 0L) {
                        viewModel.saveSession(label, sessionType, plannedMins, elapsed, startedAt, false)
                    }
                    running = false
                    startedAt = 0L
                    remainingSec = totalSec
                }) {
                    Icon(Icons.Rounded.Refresh, "Reset")
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Reset", "නැවත"))
                }
                PrimaryPillButton(
                    text = if (running) tr("Pause", "විරාමය") else tr("Start", "අරඹන්න"),
                    onClick = { running = !running },
                    modifier = Modifier.width(150.dp),
                )
            }

            Text(tr("Recent Sessions", "මෑත සැසි"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())

            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(sessions.take(10), key = { it.id }) { s ->
                    TimeflowCard(contentPadding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(s.label, style = MaterialTheme.typography.titleSmall)
                                Text(s.sessionType.name.replace("_", " "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("${(s.actualSeconds / 60).coerceAtLeast(1)}m", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
