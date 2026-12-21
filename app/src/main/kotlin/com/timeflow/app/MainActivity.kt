package com.timeflow.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.timeflow.core.design.i18n.tr
import com.timeflow.core.design.theme.TimeflowTheme
import com.timeflow.core.navigation.TimeflowRoutes
import com.timeflow.core.navigation.TopLevelTab
import com.timeflow.domain.model.AppPreferences
import com.timeflow.domain.repository.PreferencesRepository
import com.timeflow.feature.alarms.AlarmCenterScreen
import com.timeflow.feature.analytics.AnalyticsScreen
import com.timeflow.feature.dashboard.DashboardScreen
import com.timeflow.feature.focus.FocusScreen
import com.timeflow.feature.habits.HabitsScreen
import com.timeflow.feature.notes.NotesScreen
import com.timeflow.feature.reminders.RemindersScreen
import com.timeflow.feature.search.SearchScreen
import com.timeflow.feature.settings.AuthScreen
import com.timeflow.feature.settings.BackupRestoreScreen
import com.timeflow.feature.settings.MoreHubScreen
import com.timeflow.feature.settings.OnboardingScreen
import com.timeflow.feature.settings.SettingsScreen
import com.timeflow.feature.settings.SyncCenterScreen
import com.timeflow.feature.tasks.TaskDetailsScreen
import com.timeflow.feature.tasks.TasksScreen
import com.timeflow.feature.templates.CountdownsScreen
import com.timeflow.feature.templates.TemplatesScreen
import com.timeflow.feature.timetable.ScheduleEditorScreen
import com.timeflow.feature.timetable.TimetableScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var preferencesRepository: PreferencesRepository

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val prefs by preferencesRepository.observePreferences()
                .collectAsStateWithLifecycle(initialValue = AppPreferences())

            TimeflowTheme(
                themeMode = prefs.themeMode,
                language = prefs.language,
                use24Hour = prefs.use24HourClock,
            ) {
                TimeflowRootApp(hasCompletedOnboarding = prefs.hasCompletedOnboarding)
            }
        }
    }
}

private data class NavTabSpec(
    val tab: TopLevelTab,
    val icon: ImageVector,
    val en: String,
    val si: String,
)

@Composable
private fun TimeflowRootApp(hasCompletedOnboarding: Boolean) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val tabs = listOf(
        NavTabSpec(TopLevelTab.TODAY, Icons.Rounded.Today, "Today", "අද"),
        NavTabSpec(TopLevelTab.PLAN, Icons.Rounded.CalendarMonth, "Plan", "සැලසුම"),
        NavTabSpec(TopLevelTab.TASKS, Icons.Rounded.CheckCircle, "Tasks", "කාර්ය"),
        NavTabSpec(TopLevelTab.ALARMS, Icons.Rounded.Alarm, "Alarms", "එලාම්"),
        NavTabSpec(TopLevelTab.MORE, Icons.Rounded.GridView, "More", "තවත්"),
    )
    val showBottomBar = currentRoute in tabs.map { it.tab.route }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    tabs.forEach { spec ->
                        val selected = currentRoute == spec.tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(spec.tab.route) {
                                    popUpTo(TimeflowRoutes.DASHBOARD) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(spec.icon, contentDescription = spec.en) },
                            label = { Text(tr(spec.en, spec.si), style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            NavHost(
                navController = navController,
                startDestination = if (hasCompletedOnboarding) TimeflowRoutes.DASHBOARD else TimeflowRoutes.ONBOARDING,
            ) {
                composable(TimeflowRoutes.ONBOARDING) {
                    OnboardingScreen(
                        onFinish = {
                            navController.navigate(TimeflowRoutes.DASHBOARD) {
                                popUpTo(TimeflowRoutes.ONBOARDING) { inclusive = true }
                            }
                        },
                    )
                }
                composable(TimeflowRoutes.DASHBOARD) {
                    DashboardScreen(
                        onOpenSearch = { navController.navigate(TimeflowRoutes.SEARCH) },
                        onOpenTimetable = { navController.navigate(TimeflowRoutes.TIMETABLE) },
                        onOpenScheduleEditor = { id -> navController.navigate(TimeflowRoutes.scheduleEditor(id)) },
                        onOpenTasks = { navController.navigate(TimeflowRoutes.TASKS) },
                        onOpenAlarms = { navController.navigate(TimeflowRoutes.ALARMS) },
                        onOpenFocus = { navController.navigate(TimeflowRoutes.FOCUS) },
                        onOpenCountdowns = { navController.navigate(TimeflowRoutes.COUNTDOWNS) },
                    )
                }
                composable(TimeflowRoutes.TIMETABLE) {
                    TimetableScreen(
                        onOpenEditor = { id, dateIso ->
                            navController.navigate(TimeflowRoutes.scheduleEditor(id, dateIso))
                        },
                    )
                }
                composable(
                    route = TimeflowRoutes.SCHEDULE_EDITOR,
                    arguments = listOf(
                        navArgument("scheduleId") { type = NavType.StringType; nullable = true; defaultValue = null },
                        navArgument("dateIso") { type = NavType.StringType; nullable = true; defaultValue = null },
                    ),
                ) { entry ->
                    ScheduleEditorScreen(
                        scheduleId = entry.arguments?.getString("scheduleId"),
                        dateIso = entry.arguments?.getString("dateIso"),
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(TimeflowRoutes.TASKS) {
                    TasksScreen(onOpenTask = { id -> navController.navigate(TimeflowRoutes.taskDetails(id)) })
                }
                composable(
                    route = TimeflowRoutes.TASK_DETAILS,
                    arguments = listOf(navArgument("taskId") { type = NavType.StringType }),
                ) { entry ->
                    TaskDetailsScreen(
                        taskId = entry.arguments?.getString("taskId").orEmpty(),
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(TimeflowRoutes.ALARMS) { AlarmCenterScreen() }
                composable(TimeflowRoutes.REMINDERS) { RemindersScreen(onBack = { navController.popBackStack() }) }
                composable(TimeflowRoutes.FOCUS) { FocusScreen(onBack = { navController.popBackStack() }) }
                composable(TimeflowRoutes.HABITS) { HabitsScreen(onBack = { navController.popBackStack() }) }
                composable(TimeflowRoutes.ANALYTICS) { AnalyticsScreen(onBack = { navController.popBackStack() }) }
                composable(TimeflowRoutes.NOTES) { NotesScreen(onBack = { navController.popBackStack() }) }
                composable(TimeflowRoutes.SEARCH) {
                    SearchScreen(
                        onBack = { navController.popBackStack() },
                        onOpenSchedule = { id -> navController.navigate(TimeflowRoutes.scheduleEditor(id)) },
                        onOpenTask = { id -> navController.navigate(TimeflowRoutes.taskDetails(id)) },
                    )
                }
                composable(TimeflowRoutes.TEMPLATES) { TemplatesScreen(onBack = { navController.popBackStack() }) }
                composable(TimeflowRoutes.COUNTDOWNS) { CountdownsScreen(onBack = { navController.popBackStack() }) }
                composable(TimeflowRoutes.MORE) {
                    MoreHubScreen(
                        onOpenFocus = { navController.navigate(TimeflowRoutes.FOCUS) },
                        onOpenHabits = { navController.navigate(TimeflowRoutes.HABITS) },
                        onOpenAnalytics = { navController.navigate(TimeflowRoutes.ANALYTICS) },
                        onOpenNotes = { navController.navigate(TimeflowRoutes.NOTES) },
                        onOpenReminders = { navController.navigate(TimeflowRoutes.REMINDERS) },
                        onOpenTemplates = { navController.navigate(TimeflowRoutes.TEMPLATES) },
                        onOpenCountdowns = { navController.navigate(TimeflowRoutes.COUNTDOWNS) },
                        onOpenSearch = { navController.navigate(TimeflowRoutes.SEARCH) },
                        onOpenAuth = { navController.navigate(TimeflowRoutes.AUTH) },
                        onOpenSync = { navController.navigate(TimeflowRoutes.SYNC_CENTER) },
                        onOpenBackup = { navController.navigate(TimeflowRoutes.BACKUP_RESTORE) },
                        onOpenSettings = { navController.navigate(TimeflowRoutes.SETTINGS) },
                    )
                }
                composable(TimeflowRoutes.AUTH) { AuthScreen(onBack = { navController.popBackStack() }) }
                composable(TimeflowRoutes.SYNC_CENTER) { SyncCenterScreen(onBack = { navController.popBackStack() }) }
                composable(TimeflowRoutes.BACKUP_RESTORE) { BackupRestoreScreen(onBack = { navController.popBackStack() }) }
                composable(TimeflowRoutes.SETTINGS) { SettingsScreen(onBack = { navController.popBackStack() }) }
            }
        }
    }
}
