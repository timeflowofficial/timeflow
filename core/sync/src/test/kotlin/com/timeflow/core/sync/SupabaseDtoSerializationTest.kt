package com.timeflow.core.sync

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class SupabaseDtoSerializationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `RemoteTaskDto uses snake_case keys matching Postgres migration`() {
        val dto = RemoteTaskDto(
            id = "t1",
            userId = "u1",
            title = "Study Biology",
            description = "Ch 4",
            categoryId = "cat-1",
            priority = "HIGH",
            dueAt = 1766300000000L,
            estimatedMinutes = 45,
            tags = "bio",
            isCompleted = false,
            completedAt = null,
            sortOrder = 0,
            isTemplate = false,
            version = 2L,
            createdAt = 1000L,
            updatedAt = 2000L,
            deletedAt = null,
        )
        val encoded = json.encodeToString(dto)
        assertEquals(true, encoded.contains("\"user_id\":\"u1\""))
        assertEquals(true, encoded.contains("\"is_completed\":false"))
        assertEquals(true, encoded.contains("\"due_at\":1766300000000"))
        val decoded = json.decodeFromString<RemoteTaskDto>(encoded)
        assertEquals(dto, decoded)
    }

    @Test
    fun `RemoteScheduleDto uses snake_case keys matching Postgres migration`() {
        val dto = RemoteScheduleDto(
            id = "s1",
            userId = "u1",
            title = "Chemistry Class",
            startTime = 1000L,
            endTime = 2000L,
            colorHex = "#5856D6",
            timezoneId = "Asia/Colombo",
            isAllDay = false,
            isEnabled = true,
            alarmEnabled = true,
            reminderMinutesBefore = 15,
            version = 1L,
            createdAt = 1000L,
            updatedAt = 1000L,
        )
        val encoded = json.encodeToString(dto)
        assertEquals(true, encoded.contains("\"start_time\":1000"))
        assertEquals(true, encoded.contains("\"alarm_enabled\":true"))
        assertEquals(true, encoded.contains("\"reminder_minutes_before\":15"))
        assertEquals(dto, json.decodeFromString<RemoteScheduleDto>(encoded))
    }
}
