package com.timeflow.core.navigation

object TimeflowRoutes {
    const val ONBOARDING = "onboarding"
    const val AUTH = "auth"
    const val DASHBOARD = "dashboard"
    const val TIMETABLE = "timetable"
    const val SCHEDULE_EDITOR = "schedule_editor?scheduleId={scheduleId}&dateIso={dateIso}"
    const val TASKS = "tasks"
    const val TASK_DETAILS = "task_details/{taskId}"
    const val ALARMS = "alarms"
    const val REMINDERS = "reminders"
    const val FOCUS = "focus"
    const val HABITS = "habits"
    const val ANALYTICS = "analytics"
    const val NOTES = "notes"
    const val SEARCH = "search"
    const val TEMPLATES = "templates"
    const val COUNTDOWNS = "countdowns"
    const val MORE = "more"
    const val SYNC_CENTER = "sync_center"
    const val BACKUP_RESTORE = "backup_restore"
    const val SETTINGS = "settings"

    fun scheduleEditor(scheduleId: String? = null, dateIso: String? = null): String {
        val params = buildList {
            if (!scheduleId.isNullOrBlank()) add("scheduleId=$scheduleId")
            if (!dateIso.isNullOrBlank()) add("dateIso=$dateIso")
        }
        return if (params.isEmpty()) "schedule_editor" else "schedule_editor?${params.joinToString("&")}"
    }

    fun taskDetails(taskId: String): String = "task_details/$taskId"
}

enum class TopLevelTab(val route: String) {
    TODAY(TimeflowRoutes.DASHBOARD),
    PLAN(TimeflowRoutes.TIMETABLE),
    TASKS(TimeflowRoutes.TASKS),
    ALARMS(TimeflowRoutes.ALARMS),
    MORE(TimeflowRoutes.MORE),
}
