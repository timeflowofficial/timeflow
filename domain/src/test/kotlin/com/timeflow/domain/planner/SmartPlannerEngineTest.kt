package com.timeflow.domain.planner

import com.timeflow.core.common.TimeUtils
import com.timeflow.domain.model.Alarm
import com.timeflow.domain.model.Habit
import com.timeflow.domain.model.HabitLog
import com.timeflow.domain.model.Reminder
import com.timeflow.domain.model.Schedule
import com.timeflow.domain.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SmartPlannerEngineTest {

    private val colombo = ZoneId.of("Asia/Colombo")
    private val today = LocalDate.of(2026, 12, 21)

    @Test
    fun `detectScheduleConflicts finds exact overlap duration`() {
        val bio = Schedule(
            id = "1",
            title = "Biology",
            startTime = TimeUtils.combineEpochMs(today, 8, 0, colombo),
            endTime = TimeUtils.combineEpochMs(today, 10, 0, colombo),
            timezoneId = colombo.id,
        )
        val chem = Schedule(
            id = "2",
            title = "Chemistry",
            startTime = TimeUtils.combineEpochMs(today, 9, 30, colombo),
            endTime = TimeUtils.combineEpochMs(today, 11, 0, colombo),
            timezoneId = colombo.id,
        )
        val conflicts = SmartPlannerEngine.detectScheduleConflicts(listOf(bio, chem))
        assertEquals(1, conflicts.size)
        assertEquals(30L, conflicts.first().overlapMinutes)
    }

    @Test
    fun `findFreeTimeSlots returns gaps between schedules`() {
        val s1 = Schedule(
            id = "1",
            title = "Morning",
            startTime = TimeUtils.combineEpochMs(today, 8, 0, colombo),
            endTime = TimeUtils.combineEpochMs(today, 10, 0, colombo),
            timezoneId = colombo.id,
        )
        val slots = SmartPlannerEngine.findFreeTimeSlots(listOf(s1), today, 6, 12, 30, colombo)
        assertEquals(2, slots.size)
        assertEquals(120L, slots[0].durationMinutes)
        assertEquals(120L, slots[1].durationMinutes)
    }

    @Test
    fun `detectOverlappingAlarms flags alarms within 5 minutes`() {
        val a1 = Alarm(id = "a1", label = "Wake", hourOfDay = 6, minute = 30, triggerAtEpochMs = 0L)
        val a2 = Alarm(id = "a2", label = "Backup", hourOfDay = 6, minute = 33, triggerAtEpochMs = 0L)
        val a3 = Alarm(id = "a3", label = "Class", hourOfDay = 8, minute = 0, triggerAtEpochMs = 0L)
        val overlaps = SmartPlannerEngine.detectOverlappingAlarms(listOf(a1, a2, a3), 5)
        assertEquals(1, overlaps.size)
        assertEquals("a1", overlaps.first().first.id)
    }

    @Test
    fun `computeHabitStats calculates current and longest streaks accurately`() {
        val habit = Habit(id = "h1", title = "Read 20 mins")
        val logs = listOf(
            HabitLog(id = "l1", habitId = "h1", logDate = "2026-12-15", completed = true),
            HabitLog(id = "l2", habitId = "h1", logDate = "2026-12-16", completed = true),
            HabitLog(id = "l3", habitId = "h1", logDate = "2026-12-17", completed = true),
            HabitLog(id = "l4", habitId = "h1", logDate = "2026-12-18", completed = true),
            HabitLog(id = "l5", habitId = "h1", logDate = "2026-12-20", completed = true),
            HabitLog(id = "l6", habitId = "h1", logDate = "2026-12-21", completed = true),
        )
        val stats = SmartPlannerEngine.computeHabitStats(habit, logs, today)
        assertTrue(stats.completedToday)
        assertEquals(2, stats.currentStreak)
        assertEquals(4, stats.longestStreak)
    }

    @Test
    fun `buildDailySummary formats English and Sinhala text`() {
        val s = Schedule(
            id = "s1",
            title = "Physics",
            startTime = TimeUtils.combineEpochMs(today, 14, 0, colombo),
            endTime = TimeUtils.combineEpochMs(today, 15, 30, colombo),
            timezoneId = colombo.id,
        )
        val t = TaskItem(id = "t1", title = "Past paper")
        val now = TimeUtils.combineEpochMs(today, 9, 0, colombo)
        val r = Reminder(id = "r1", title = "Pack bag", triggerAt = TimeUtils.combineEpochMs(today, 13, 30, colombo))
        val summary = SmartPlannerEngine.buildDailySummary(listOf(s), listOf(t), listOf(r), now, colombo)
        assertTrue(summary.messageEn.contains("1 scheduled activity"))
        assertTrue(summary.messageSi.contains("1"))
    }
}
