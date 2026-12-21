package com.timeflow.domain.planner

import com.timeflow.core.common.RecurrenceEngine
import com.timeflow.core.common.TimeUtils
import com.timeflow.domain.model.Alarm
import com.timeflow.domain.model.Habit
import com.timeflow.domain.model.HabitLog
import com.timeflow.domain.model.HabitWithStats
import com.timeflow.domain.model.Reminder
import com.timeflow.domain.model.Schedule
import com.timeflow.domain.model.ScheduleConflict
import com.timeflow.domain.model.SmartDailySummary
import com.timeflow.domain.model.TaskItem
import com.timeflow.domain.model.TimeSlot
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

object SmartPlannerEngine {

    /**
     * Expands enabled schedules onto [targetDate] preserving duration and handling recurrence.
     */
    fun schedulesForDate(
        allSchedules: List<Schedule>,
        targetDate: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<Schedule> {
        return allSchedules
            .filter { it.deletedAt == null && it.isEnabled }
            .mapNotNull { schedule ->
                val itemZone = TimeUtils.safeZoneId(schedule.timezoneId)
                val anchorDate = TimeUtils.toLocalDate(schedule.startTime, itemZone)
                val spec = RecurrenceEngine.parseToken(schedule.repeatRule)
                if (!RecurrenceEngine.occursOnDate(anchorDate, targetDate, spec, itemZone)) {
                    null
                } else if (anchorDate == targetDate) {
                    schedule
                } else {
                    val startLocal = TimeUtils.toLocalTime(schedule.startTime, itemZone)
                    val durationMs = (schedule.endTime - schedule.startTime).coerceAtLeast(0L)
                    val newStart = TimeUtils.combineEpochMs(targetDate, startLocal.hour, startLocal.minute, itemZone)
                    schedule.copy(startTime = newStart, endTime = newStart + durationMs)
                }
            }
            .sortedBy { it.startTime }
    }

    /**
     * Detects pairwise overlapping timetable schedules on a given day.
     */
    fun detectScheduleConflicts(daySchedules: List<Schedule>): List<ScheduleConflict> {
        val sorted = daySchedules
            .filter { it.deletedAt == null && it.isEnabled && !it.isAllDay }
            .sortedBy { it.startTime }
        val conflicts = mutableListOf<ScheduleConflict>()
        for (i in sorted.indices) {
            val a = sorted[i]
            for (j in i + 1 until sorted.size) {
                val b = sorted[j]
                if (b.startTime >= a.endTime) break
                val overlapMs = minOf(a.endTime, b.endTime) - maxOf(a.startTime, b.startTime)
                if (overlapMs > 0) {
                    conflicts += ScheduleConflict(
                        first = a,
                        second = b,
                        overlapMinutes = overlapMs / 60_000L,
                    )
                }
            }
        }
        return conflicts
    }

    /**
     * Detects enabled alarms configured within [windowMinutes] of each other.
     */
    fun detectOverlappingAlarms(alarms: List<Alarm>, windowMinutes: Int = 5): List<Pair<Alarm, Alarm>> {
        val enabled = alarms.filter { it.deletedAt == null && it.isEnabled }
            .sortedBy { it.hourOfDay * 60 + it.minute }
        val overlaps = mutableListOf<Pair<Alarm, Alarm>>()
        for (i in enabled.indices) {
            for (j in i + 1 until enabled.size) {
                val a = enabled[i]
                val b = enabled[j]
                val diff = abs((b.hourOfDay * 60 + b.minute) - (a.hourOfDay * 60 + a.minute))
                if (diff <= windowMinutes) {
                    overlaps += a to b
                }
            }
        }
        return overlaps
    }

    /**
     * Finds free gaps >= [minSlotMinutes] within [dayStartHour]..[dayEndHour] on [date].
     */
    fun findFreeTimeSlots(
        daySchedules: List<Schedule>,
        date: LocalDate,
        dayStartHour: Int = 6,
        dayEndHour: Int = 22,
        minSlotMinutes: Long = 30,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<TimeSlot> {
        val dayStart = TimeUtils.combineEpochMs(date, dayStartHour, 0, zoneId)
        val dayEnd = TimeUtils.combineEpochMs(date, dayEndHour, 0, zoneId)
        val mergedBusy = mutableListOf<Pair<Long, Long>>()

        daySchedules
            .filter { it.deletedAt == null && it.isEnabled && !it.isAllDay }
            .map { it.startTime.coerceAtLeast(dayStart) to it.endTime.coerceAtMost(dayEnd) }
            .filter { it.second > it.first }
            .sortedBy { it.first }
            .forEach { interval ->
                if (mergedBusy.isEmpty() || interval.first > mergedBusy.last().second) {
                    mergedBusy += interval
                } else {
                    val last = mergedBusy.removeAt(mergedBusy.lastIndex)
                    mergedBusy += last.first to maxOf(last.second, interval.second)
                }
            }

        val free = mutableListOf<TimeSlot>()
        var cursor = dayStart
        for ((busyStart, busyEnd) in mergedBusy) {
            val gapMin = (busyStart - cursor) / 60_000L
            if (gapMin >= minSlotMinutes) {
                free += TimeSlot(cursor, busyStart, gapMin)
            }
            cursor = maxOf(cursor, busyEnd)
        }
        val tailMin = (dayEnd - cursor) / 60_000L
        if (tailMin >= minSlotMinutes) {
            free += TimeSlot(cursor, dayEnd, tailMin)
        }
        return free
    }

    fun buildDailySummary(
        daySchedules: List<Schedule>,
        tasks: List<TaskItem>,
        reminders: List<Reminder>,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): SmartDailySummary {
        val schedCount = daySchedules.count { it.deletedAt == null && it.isEnabled }
        val pendingTasks = tasks.count { it.deletedAt == null && !it.isCompleted }
        val todayEnd = TimeUtils.endOfDayEpochMs(TimeUtils.toLocalDate(nowEpochMs, zoneId), zoneId)
        val upcomingReminders = reminders.count {
            it.deletedAt == null && !it.isCompleted && it.isEnabled && it.triggerAt in nowEpochMs..todayEnd
        }
        val conflicts = detectScheduleConflicts(daySchedules).size

        val en = buildString {
            append("Today you have $schedCount scheduled ")
            append(if (schedCount == 1) "activity" else "activities")
            append(", $pendingTasks pending ")
            append(if (pendingTasks == 1) "task" else "tasks")
            append(" and $upcomingReminders upcoming ")
            append(if (upcomingReminders == 1) "reminder" else "reminders")
            if (conflicts > 0) append(". $conflicts time conflict${if (conflicts > 1) "s" else ""} detected")
            append(".")
        }

        val si = buildString {
            append("අද ඔබට කාලසටහන් ක්‍රියාකාරකම් $schedCount ක්, ")
            append("කළ යුතු කාර්යයන් $pendingTasks ක් සහ ")
            append("ඉදිරි සිහිකැඳවීම් $upcomingReminders ක් තිබේ")
            if (conflicts > 0) append(". කාල ගැටුම් $conflicts ක් හඳුනාගන්නා ලදී")
            append(".")
        }

        return SmartDailySummary(schedCount, pendingTasks, upcomingReminders, conflicts, en, si)
    }

    fun computeHabitStats(
        habit: Habit,
        logs: List<HabitLog>,
        today: LocalDate,
    ): HabitWithStats {
        val completedDates = logs
            .filter { it.habitId == habit.id && it.deletedAt == null && it.completed }
            .mapNotNull { TimeUtils.parseIsoDate(it.logDate) }
            .toSet()

        val completedToday = today in completedDates

        // Current streak (counts backwards from today, or yesterday if today not checked yet)
        var currentStreak = 0
        var cursor = if (completedToday) today else today.minusDays(1)
        while (cursor in completedDates) {
            currentStreak++
            cursor = cursor.minusDays(1)
        }

        // Longest streak across all logs
        var longest = 0
        var run = 0
        var prev: LocalDate? = null
        for (date in completedDates.sorted()) {
            run = if (prev != null && prev.plusDays(1) == date) run + 1 else 1
            if (run > longest) longest = run
            prev = date
        }

        val last7 = (0L..6L).map { today.minusDays(it) }.toSet()
        val last7Done = last7.intersect(completedDates).map { TimeUtils.formatIsoDate(it) }.toSet()

        return HabitWithStats(
            habit = habit,
            completedToday = completedToday,
            currentStreak = currentStreak,
            longestStreak = longest,
            completedDatesLast7 = last7Done,
            weekCompletedCount = last7Done.size,
        )
    }
}
