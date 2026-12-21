package com.timeflow.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class RecurrenceEngineTest {

    private val colombo = ZoneId.of("Asia/Colombo")

    @Test
    fun `parse and roundtrip repeat tokens`() {
        val weekly = RecurrenceSpec(RepeatFrequency.WEEKLY, daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        val token = RecurrenceEngine.toToken(weekly)
        assertEquals("WEEKLY:1,3,5", token)
        assertEquals(weekly, RecurrenceEngine.parseToken(token))
    }

    @Test
    fun `weekdays skips saturday and sunday`() {
        val spec = RecurrenceSpec(RepeatFrequency.WEEKDAYS)
        val anchor = LocalDate.of(2026, 12, 21) // Monday
        assertTrue(RecurrenceEngine.occursOnDate(anchor, LocalDate.of(2026, 12, 21), spec, colombo))
        assertTrue(RecurrenceEngine.occursOnDate(anchor, LocalDate.of(2026, 12, 25), spec, colombo))
        assertFalse(RecurrenceEngine.occursOnDate(anchor, LocalDate.of(2026, 12, 26), spec, colombo)) // Saturday
        assertFalse(RecurrenceEngine.occursOnDate(anchor, LocalDate.of(2026, 12, 27), spec, colombo)) // Sunday
    }

    @Test
    fun `monthly clamps to last day of shorter month`() {
        val spec = RecurrenceSpec(RepeatFrequency.MONTHLY)
        val anchor = LocalDate.of(2027, 1, 31)
        assertTrue(RecurrenceEngine.occursOnDate(anchor, LocalDate.of(2027, 2, 28), spec, colombo))
        assertFalse(RecurrenceEngine.occursOnDate(anchor, LocalDate.of(2027, 2, 27), spec, colombo))
    }

    @Test
    fun `daily interval 2 matches alternating days`() {
        val spec = RecurrenceSpec(RepeatFrequency.DAILY, interval = 2)
        val anchor = LocalDate.of(2026, 12, 21)
        assertTrue(RecurrenceEngine.occursOnDate(anchor, LocalDate.of(2026, 12, 21), spec, colombo))
        assertFalse(RecurrenceEngine.occursOnDate(anchor, LocalDate.of(2026, 12, 22), spec, colombo))
        assertTrue(RecurrenceEngine.occursOnDate(anchor, LocalDate.of(2026, 12, 23), spec, colombo))
    }

    @Test
    fun `next one-time alarm moves to tomorrow when time already passed`() {
        val now = LocalDateTime.of(2026, 12, 21, 9, 30).atZone(colombo).toInstant().toEpochMilli()
        val next = RecurrenceEngine.computeNextAlarmTrigger(7, 0, emptySet(), colombo, now)
        val nextDateTime = java.time.Instant.ofEpochMilli(next).atZone(colombo).toLocalDateTime()
        assertEquals(LocalDateTime.of(2026, 12, 22, 7, 0), nextDateTime)
    }

    @Test
    fun `next repeating alarm selects nearest matching weekday`() {
        val now = LocalDateTime.of(2026, 12, 21, 10, 0).atZone(colombo).toInstant().toEpochMilli() // Mon
        val next = RecurrenceEngine.computeNextAlarmTrigger(
            hour = 8,
            minute = 0,
            repeatDays = setOf(DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            zoneId = colombo,
            afterEpochMs = now,
        )
        val nextDateTime = java.time.Instant.ofEpochMilli(next).atZone(colombo).toLocalDateTime()
        assertEquals(LocalDate.of(2026, 12, 23), nextDateTime.toLocalDate())
        assertEquals(LocalTime.of(8, 0), nextDateTime.toLocalTime())
    }
}
