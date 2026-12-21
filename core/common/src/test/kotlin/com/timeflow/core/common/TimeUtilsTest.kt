package com.timeflow.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class TimeUtilsTest {

    @Test
    fun `deterministicRequestCode is stable and positive`() {
        val a = TimeUtils.deterministicRequestCode("ALARM", "abc-123")
        val b = TimeUtils.deterministicRequestCode("ALARM", "abc-123")
        val c = TimeUtils.deterministicRequestCode("REMINDER", "abc-123")
        assertEquals(a, b)
        assertTrue(a > 0)
        assertNotEquals(a, c)
    }

    @Test
    fun `parse and encode ISO days`() {
        val days = setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)
        val encoded = TimeUtils.encodeIsoDays(days)
        assertEquals("1,3,5", encoded)
        assertEquals(days, TimeUtils.parseIsoDays(encoded))
    }

    @Test
    fun `greeting periods cover full day`() {
        assertEquals(GreetingPeriod.MORNING, TimeUtils.greetingKey(8))
        assertEquals(GreetingPeriod.AFTERNOON, TimeUtils.greetingKey(14))
        assertEquals(GreetingPeriod.EVENING, TimeUtils.greetingKey(19))
        assertEquals(GreetingPeriod.NIGHT, TimeUtils.greetingKey(23))
    }
}
