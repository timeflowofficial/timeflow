package com.timeflow.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.timeflow.core.common.AppResult
import com.timeflow.core.common.TimeUtils
import com.timeflow.core.design.components.PrimaryPillButton
import com.timeflow.core.design.components.SegmentedControl
import com.timeflow.core.design.components.TimeflowCard
import com.timeflow.core.design.i18n.tr
import com.timeflow.core.design.theme.TimeflowPalette
import com.timeflow.domain.model.AppLanguage
import com.timeflow.domain.model.AppPreferences
import com.timeflow.domain.model.ConflictResolutionChoice
import com.timeflow.domain.model.SyncConflict
import com.timeflow.domain.model.SyncState
import com.timeflow.domain.model.ThemeMode
import com.timeflow.domain.model.UserProfile
import com.timeflow.domain.repository.AuthController
import com.timeflow.domain.repository.BackupController
import com.timeflow.domain.repository.PreferencesRepository
import com.timeflow.domain.repository.SyncController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val authController: AuthController,
    private val syncController: SyncController,
    private val backupController: BackupController,
) : ViewModel() {
    val prefs: StateFlow<AppPreferences> = preferencesRepository.observePreferences()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

    val user: StateFlow<UserProfile?> = authController.observeCurrentUser()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val syncState: StateFlow<SyncState> = syncController.observeSyncState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncState())

    val conflicts: StateFlow<List<SyncConflict>> = syncController.observeConflicts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val statusMessage = MutableStateFlow<String?>(null)

    fun completeOnboarding() = viewModelScope.launch {
        preferencesRepository.update { it.copy(hasCompletedOnboarding = true) }
    }

    fun updatePrefs(transform: (AppPreferences) -> AppPreferences) = viewModelScope.launch {
        preferencesRepository.update(transform)
    }

    fun signIn(email: String, password: String) = viewModelScope.launch {
        statusMessage.value = when (val r = authController.signIn(email, password)) {
            is AppResult.Success -> "Signed in as ${r.data.email}"
            is AppResult.Error -> r.message
        }
    }

    fun signUp(email: String, password: String, name: String) = viewModelScope.launch {
        statusMessage.value = when (val r = authController.signUp(email, password, name)) {
            is AppResult.Success -> "Welcome, ${r.data.displayName}!"
            is AppResult.Error -> r.message
        }
    }

    fun resetPassword(email: String) = viewModelScope.launch {
        statusMessage.value = when (val r = authController.sendPasswordReset(email)) {
            is AppResult.Success -> "Reset email sent."
            is AppResult.Error -> r.message
        }
    }

    fun signOut() = viewModelScope.launch {
        authController.signOut()
        statusMessage.value = "Signed out (local data preserved)."
    }

    fun deleteAccount() = viewModelScope.launch {
        statusMessage.value = when (val r = authController.deleteAccount()) {
            is AppResult.Success -> "Account deleted from Supabase."
            is AppResult.Error -> r.message
        }
    }

    fun syncNow() = viewModelScope.launch {
        statusMessage.value = when (val r = syncController.syncNow()) {
            is AppResult.Success -> "Synced ${r.data} record(s)."
            is AppResult.Error -> r.message
        }
    }

    fun retryFailed() = viewModelScope.launch { syncController.retryFailedItems() }
    fun resolveConflict(id: String, choice: ConflictResolutionChoice) = viewModelScope.launch {
        syncController.resolveConflict(id, choice)
    }
    fun configureSupabase(url: String, key: String) = viewModelScope.launch {
        syncController.configureSupabase(url, key)
        statusMessage.value = "Supabase configuration saved."
    }

    suspend fun exportJson(): AppResult<String> = backupController.exportToJson()
    suspend fun importJson(raw: String): AppResult<Int> = backupController.importFromJson(raw)
    fun uploadCloudBackup() = viewModelScope.launch {
        statusMessage.value = when (val r = backupController.uploadCloudBackup()) {
            is AppResult.Success -> "Cloud backup saved to Supabase Storage."
            is AppResult.Error -> r.message
        }
    }
    fun restoreCloudBackup() = viewModelScope.launch {
        statusMessage.value = when (val r = backupController.restoreLatestCloudBackup()) {
            is AppResult.Success -> "Restored ${r.data} items from cloud backup."
            is AppResult.Error -> r.message
        }
    }
}

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    var step by remember { mutableIntStateOf(0) }
    val slides = listOf(
        Triple(Icons.Rounded.CalendarMonth, tr("Your Time. Organized.", "ඔබේ කාලය සැලසුම් කරන්න."), tr("Daily, weekly & monthly smart timetable with repeat schedules and conflict detection.", "දිනපතා, සතිපතා සහ මාසික කාලසටහන් එකම තැනකින්.")),
        Triple(Icons.Rounded.Alarm, tr("Alarms You Can Trust", "විශ්වාසදායක එලාම්"), tr("Exact AlarmManager engine with reboot recovery, snooze, vibration and gradual volume.", "දුරකථනය restart වුණත් නියමිත වෙලාවට වැඩ කරන එලාම්.")),
        Triple(Icons.Rounded.CloudDone, tr("Offline-First + Supabase", "Offline + Cloud Sync"), tr("Everything works with zero internet. Sign in optionally for Supabase multi-device sync.", "Internet නැතිව සම්පූර්ණයෙන්ම වැඩ කරයි. කැමති නම් Supabase sync භාවිත කරන්න.")),
    )
    val (icon, title, body) = slides[step]

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(Modifier.height(20.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp)) }
            Spacer(Modifier.height(28.dp))
            Text(title, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { i ->
                    Box(Modifier.size(if (i == step) 10.dp else 8.dp).clip(CircleShape).background(if (i == step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline))
                }
            }
            PrimaryPillButton(
                text = if (step < 2) tr("Continue", "ඉදිරියට") else tr("Get Started", "ආරම්භ කරන්න"),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (step < 2) step++ else {
                        viewModel.completeOnboarding()
                        onFinish()
                    }
                },
            )
            TextButton(onClick = { viewModel.completeOnboarding(); onFinish() }) {
                Text(tr("Skip", "මඟ හරින්න"))
            }
        }
    }
}

@Composable
fun MoreHubScreen(
    onOpenFocus: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenCountdowns: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val sync by viewModel.syncState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(tr("More", "තවත්"), style = MaterialTheme.typography.displaySmall) }
        item {
            TimeflowCard(onClick = onOpenAuth) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(user?.displayName ?: tr("Offline Guest Mode", "Offline ආකාරය"), style = MaterialTheme.typography.titleMedium)
                        Text(user?.email ?: tr("Optional Supabase Cloud Sign In", "Supabase Cloud සම්බන්ධ කරන්න"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                }
            }
        }
        item {
            MoreMenuGroup(
                listOf(
                    Triple(Icons.Rounded.Timer, tr("Focus Mode (Pomodoro)", "අවධාන ප්‍රකාරය"), onOpenFocus),
                    Triple(Icons.Rounded.TrackChanges, tr("Habit Tracker", "පුරුදු සටහන"), onOpenHabits),
                    Triple(Icons.Rounded.Analytics, tr("Productivity Analytics", "ඵලදායිතා විශ්ලේෂණ"), onOpenAnalytics),
                    Triple(Icons.Rounded.NoteAlt, tr("Quick Notes", "සටහන්"), onOpenNotes),
                    Triple(Icons.Rounded.NotificationsActive, tr("Reminders", "සිහිකැඳවීම්"), onOpenReminders),
                    Triple(Icons.Rounded.ViewQuilt, tr("Routine Templates", "දෛනික සැකිලි"), onOpenTemplates),
                    Triple(Icons.Rounded.Event, tr("Exam & Event Countdowns", "විභාග ගණන් කිරීම"), onOpenCountdowns),
                    Triple(Icons.Rounded.Search, tr("Global Search", "සෙවුම"), onOpenSearch),
                ),
            )
        }
        item {
            MoreMenuGroup(
                listOf(
                    Triple(
                        if (sync.isSignedIn) Icons.Rounded.CloudSync else Icons.Rounded.CloudOff,
                        "${tr("Supabase Sync Center", "Sync මධ්‍යස්ථානය")} (${sync.pendingCount})",
                        onOpenSync,
                    ),
                    Triple(Icons.Rounded.Backup, tr("Backup & Restore", "උපස්ථ / ප්‍රතිසාධනය"), onOpenBackup),
                    Triple(Icons.Rounded.Settings, tr("Settings", "සැකසුම්"), onOpenSettings),
                ),
            )
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MoreMenuGroup(items: List<Triple<ImageVector, String, () -> Unit>>) {
    TimeflowCard(contentPadding = PaddingValues(vertical = 4.dp)) {
        items.forEachIndexed { idx, (icon, label, onClick) ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
                Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (idx < items.lastIndex) {
                Box(Modifier.fillMaxWidth().padding(start = 50.dp).height(0.5.dp).background(MaterialTheme.colorScheme.outline))
            }
        }
    }
}

@Composable
fun AuthScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val status by viewModel.statusMessage.collectAsStateWithLifecycle()
    var mode by remember { mutableIntStateOf(0) } // 0=Sign In, 1=Sign Up
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text(tr("Supabase Account", "Supabase ගිණුම"), style = MaterialTheme.typography.headlineMedium)
            }
            if (user != null) {
                TimeflowCard {
                    Text(user!!.displayName, style = MaterialTheme.typography.headlineSmall)
                    Text(user!!.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Sign Out", "ඉවත් වන්න"))
                    }
                }
            } else {
                SegmentedControl(listOf(tr("Sign In", "පිවිසෙන්න"), tr("Sign Up", "ලියාපදිංචි")), mode) { mode = it }
                if (mode == 1) {
                    OutlinedTextField(name, { name = it }, label = { Text(tr("Name", "නම")) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), singleLine = true)
                }
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), singleLine = true)
                OutlinedTextField(
                    password, { password = it },
                    label = { Text(tr("Password", "මුරපදය")) },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), singleLine = true,
                )
                PrimaryPillButton(
                    text = if (mode == 0) tr("Sign In", "පිවිසෙන්න") else tr("Create Account", "ගිණුම සාදන්න"),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = email.isNotBlank() && password.length >= 6,
                    onClick = { if (mode == 0) viewModel.signIn(email, password) else viewModel.signUp(email, password, name) },
                )
                if (mode == 0) {
                    TextButton(onClick = { viewModel.resetPassword(email) }, enabled = email.isNotBlank()) {
                        Text(tr("Forgot Password?", "මුරපදය අමතකද?"))
                    }
                }
            }
            status?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
        }
    }
}

@Composable
fun SyncCenterScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val sync by viewModel.syncState.collectAsStateWithLifecycle()
    val conflicts by viewModel.conflicts.collectAsStateWithLifecycle()
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val status by viewModel.statusMessage.collectAsStateWithLifecycle()

    var supaUrl by remember(prefs.customSupabaseUrl) { mutableStateOf(prefs.customSupabaseUrl) }
    var supaKey by remember(prefs.customSupabaseAnonKey) { mutableStateOf(prefs.customSupabaseAnonKey) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Text(tr("Sync Center", "Sync මධ්‍යස්ථානය"), style = MaterialTheme.typography.headlineMedium)
                }
            }
            item {
                TimeflowCard {
                    Text(
                        when {
                            !sync.isConfigured -> tr("Offline-Only (Supabase not connected)", "Offline පමණි")
                            !sync.isSignedIn -> tr("Configured — Sign in to sync", "සම්බන්ධයි — පිවිසෙන්න")
                            sync.isSyncing -> tr("Syncing with Supabase...", "Sync වෙමින්...")
                            else -> tr("Connected to Supabase", "Supabase සම්බන්ධයි")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (sync.isSignedIn) TimeflowPalette.GreenLight else MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Pending Queue: ${sync.pendingCount} · Failed: ${sync.failedCount} · Conflicts: ${sync.conflictCount}", style = MaterialTheme.typography.bodyMedium)
                    sync.lastSyncedAt?.let {
                        Text("Last synced: ${TimeUtils.formatTime(it, prefs.use24HourClock)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    sync.lastError?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = TimeflowPalette.RedLight) }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryPillButton(tr("Sync Now", "දැන් Sync"), onClick = viewModel::syncNow, modifier = Modifier.weight(1f))
                        if (sync.failedCount > 0) {
                            OutlinedButton(onClick = viewModel::retryFailed) { Text(tr("Retry Failed", "නැවත")) }
                        }
                    }
                }
            }
            item {
                TimeflowCard {
                    Text(tr("Supabase Project Credentials", "Supabase සම්බන්ධතාව"), style = MaterialTheme.typography.titleSmall)
                    Text(tr("Use Publishable / Anon key only. Never enter service_role key.", "Publishable / Anon key පමණක් භාවිත කරන්න."), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(supaUrl, { supaUrl = it }, label = { Text("Project URL (https://xxx.supabase.co)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(supaKey, { supaKey = it }, label = { Text("Publishable / Anon Key") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { viewModel.configureSupabase(supaUrl, supaKey) }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Save Supabase Config", "සුරකින්න"))
                    }
                }
            }
            if (conflicts.isNotEmpty()) {
                item { Text(tr("Pending Conflicts", "ගැටුම්"), style = MaterialTheme.typography.titleMedium) }
                items(conflicts, key = { it.id }) { c ->
                    TimeflowCard {
                        Text("${c.entityType}: ${c.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Local v${c.localVersion} vs Cloud v${c.remoteVersion}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.resolveConflict(c.id, ConflictResolutionChoice.KEEP_LOCAL) }, modifier = Modifier.weight(1f)) { Text("Keep Local") }
                            OutlinedButton(onClick = { viewModel.resolveConflict(c.id, ConflictResolutionChoice.KEEP_REMOTE) }, modifier = Modifier.weight(1f)) { Text("Keep Cloud") }
                        }
                    }
                }
            }
            status?.let { item { Text(it, color = MaterialTheme.colorScheme.primary) } }
        }
    }
}

@Composable
fun BackupRestoreScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by viewModel.statusMessage.collectAsStateWithLifecycle()
    var localMsg by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                when (val res = viewModel.exportJson()) {
                    is AppResult.Success -> {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(res.data.encodeToByteArray()) }
                        localMsg = "Backup JSON exported successfully."
                    }
                    is AppResult.Error -> localMsg = res.message
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                localMsg = when (val res = viewModel.importJson(raw)) {
                    is AppResult.Success -> "Restored ${res.data} items from backup."
                    is AppResult.Error -> res.message
                }
            }
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text(tr("Backup & Restore", "උපස්ථ / ප්‍රතිසාධනය"), style = MaterialTheme.typography.headlineMedium)
            }
            TimeflowCard {
                Text(tr("Local JSON Backup", "දේශීය JSON උපස්ථය"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                PrimaryPillButton(tr("Export JSON File", "JSON ලබාගන්න"), onClick = { exportLauncher.launch("timeflow-backup.json") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Import JSON File", "JSON ආනයනය"))
                }
            }
            TimeflowCard {
                Text(tr("Supabase Cloud Storage Backup", "Supabase Cloud උපස්ථය"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                PrimaryPillButton(tr("Upload Cloud Backup", "Cloud වෙත සුරකින්න"), onClick = viewModel::uploadCloudBackup, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = viewModel::restoreCloudBackup, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Restore Latest Cloud Backup", "Cloud වෙතින් ගන්න"))
                }
            }
            (localMsg ?: status)?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        }
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val user by viewModel.user.collectAsStateWithLifecycle()
    val status by viewModel.statusMessage.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text(tr("Settings", "සැකසුම්"), style = MaterialTheme.typography.headlineMedium)
            }
            TimeflowCard {
                Text(tr("Appearance", "පෙනුම"), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                SegmentedControl(
                    listOf(tr("System", "පද්ධති"), tr("Light", "දීප්තිමත්"), tr("Dark", "අඳුරු")),
                    prefs.themeMode.ordinal,
                ) { idx -> viewModel.updatePrefs { it.copy(themeMode = ThemeMode.entries[idx]) } }
                Spacer(Modifier.height(14.dp))
                Text(tr("Language / භාෂාව", "භාෂාව / Language"), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                SegmentedControl(
                    listOf("English", "සිංහල"),
                    if (prefs.language == AppLanguage.EN) 0 else 1,
                ) { idx -> viewModel.updatePrefs { it.copy(language = if (idx == 0) AppLanguage.EN else AppLanguage.SI) } }
            }
            TimeflowCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("24-Hour Clock", "පැය 24 ඔරලෝසුව"))
                    Switch(prefs.use24HourClock, { v -> viewModel.updatePrefs { it.copy(use24HourClock = v) } })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Smart Conflict Warnings", "කාල ගැටුම් අනතුරු ඇඟවීම්"))
                    Switch(prefs.smartConflictWarnings, { v -> viewModel.updatePrefs { it.copy(smartConflictWarnings = v) } })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Realtime Cloud Sync", "සජීවී Cloud Sync"))
                    Switch(prefs.realtimeSyncEnabled, { v -> viewModel.updatePrefs { it.copy(realtimeSyncEnabled = v) } })
                }
            }
            if (user != null) {
                TimeflowCard {
                    Text(tr("Danger Zone", "ගිණුම ඉවත් කිරීම"), style = MaterialTheme.typography.titleSmall, color = TimeflowPalette.RedLight)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TimeflowPalette.RedLight),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr("Delete Cloud Account & Data", "ගිණුම සහ දත්ත මකන්න")) }
                }
            }
            status?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            Text("TIMEFLOW v1.0.0 · Room + AlarmManager + Supabase · MIT License", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(tr("Delete Account?", "ගිණුම මකන්නද?")) },
            text = { Text(tr("This permanently deletes your Supabase account and cloud backups.", "මෙය ඔබේ Supabase ගිණුම සහ cloud දත්ත ස්ථිරවම මකයි.")) },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel", "අවලංගු")) } },
            confirmButton = { TextButton(onClick = { viewModel.deleteAccount(); confirmDelete = false }) { Text(tr("Delete", "මකන්න"), color = TimeflowPalette.RedLight) } },
        )
    }
}
