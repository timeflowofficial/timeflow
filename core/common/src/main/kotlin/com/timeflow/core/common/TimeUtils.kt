package com.timeflow.core.common

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

object IdGenerator {
    fun newId(): String = UUID.randomUUID().toString()
}

object TimeUtils {
    private val fmt24 = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val fmt12 = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)
    private val dateIso = DateTimeFormatter.ISO_LOCAL_DATE
    private val dayLabel = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
    private val fullDateLabel = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.US)

    fun safeZoneId(zoneId: String?): ZoneId = try {
        if (zoneId.isNullOrBlank()) ZoneId.systemDefault() else ZoneId.of(zoneId)
    } catch (_: Exception) {
        ZoneId.systemDefault()
    }

    fun startOfDayEpochMs(date: LocalDate, zoneId: ZoneId = ZoneId.systemDefault()): Long =
        date.atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun endOfDayEpochMs(date: LocalDate, zoneId: ZoneId = ZoneId.systemDefault()): Long =
        date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L

    fun toLocalDate(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()

    fun toLocalTime(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalTime =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalTime()

    fun combineEpochMs(
        date: LocalDate,
        hour: Int,
        minute: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long = LocalDateTime.of(date, LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        .atZone(zoneId)
        .toInstant()
        .toEpochMilli()

    fun formatTime(epochMs: Long, use24Hour: Boolean, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val local = toLocalTime(epochMs, zoneId)
        return local.format(if (use24Hour) fmt24 else fmt12)
    }

    fun formatHourMinute(hour: Int, minute: Int, use24Hour: Boolean): String {
        val local = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        return local.format(if (use24Hour) fmt24 else fmt12)
    }

    fun formatIsoDate(date: LocalDate): String = date.format(dateIso)

    fun parseIsoDate(raw: String): LocalDate? = try {
        LocalDate.parse(raw, dateIso)
    } catch (_: Exception) {
        null
    }

    fun formatDayLabel(date: LocalDate): String = date.format(dayLabel)

    fun formatFullDateLabel(date: LocalDate): String = date.format(fullDateLabel)

    fun formatTimeRange(
        startMs: Long,
        endMs: Long,
        use24Hour: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String = "${formatTime(startMs, use24Hour, zoneId)} – ${formatTime(endMs, use24Hour, zoneId)}"

    /**
     * Generates a deterministic, collision-resistant non-negative PendingIntent request code
     * per (role, entityId) so rescheduling always updates instead of creating duplicate alarms.
     */
    fun deterministicRequestCode(role: String, entityId: String): Int {
        val combined = "$role::$entityId"
        var h = 1125899907L
        for (ch in combined) {
            h = (h * 31L + ch.code.toLong()) and 0x7FFFFFFFL
        }
        val value = abs(h.toInt())
        return if (value == 0) 1 else value
    }

    fun parseIsoDays(raw: String): Set<DayOfWeek> = raw.split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in 1..7 }
        .map { DayOfWeek.of(it) }
        .toSet()

    fun encodeIsoDays(days: Set<DayOfWeek>): String = days
        .map { it.value }
        .sorted()
        .joinToString(",")

    fun greetingKey(hourOfDay: Int): GreetingPeriod = when (hourOfDay) {
        in 5..11 -> GreetingPeriod.MORNING
        in 12..16 -> GreetingPeriod.AFTERNOON
        in 17..20 -> GreetingPeriod.EVENING
        else -> GreetingPeriod.NIGHT
    }
}

enum class GreetingPeriod {
    MORNING,
    AFTERNOON,
    EVENING,
    NIGHT,
}
