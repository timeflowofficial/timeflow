package com.timeflow.core.common

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

enum class RepeatFrequency {
    NONE,
    DAILY,
    WEEKDAYS,
    WEEKLY,
    MONTHLY,
    CUSTOM,
}

data class RecurrenceSpec(
    val frequency: RepeatFrequency,
    val interval: Int = 1,
    val daysOfWeek: Set<DayOfWeek> = emptySet(),
    val endDateEpochMs: Long? = null,
)

object RecurrenceEngine {

    /**
     * Parses a compact repeat token stored on schedules/alarms/reminders:
     * e.g. "NONE", "DAILY", "WEEKDAYS", "WEEKLY:1,3,5", "MONTHLY", "CUSTOM:2:1,4".
     */
    fun parseToken(token: String?): RecurrenceSpec {
        if (token.isNullOrBlank() || token.equals("NONE", ignoreCase = true)) {
            return RecurrenceSpec(RepeatFrequency.NONE)
        }
        val parts = token.trim().uppercase().split(":")
        return when (parts.firstOrNull()) {
            "DAILY" -> RecurrenceSpec(RepeatFrequency.DAILY, interval = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1)
            "WEEKDAYS" -> RecurrenceSpec(
                RepeatFrequency.WEEKDAYS,
                daysOfWeek = setOf(
                    DayOfWeek.MONDAY,
                    DayOfWeek.TUESDAY,
                    DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY,
                    DayOfWeek.FRIDAY,
                ),
            )
            "WEEKLY" -> RecurrenceSpec(
                RepeatFrequency.WEEKLY,
                daysOfWeek = parts.getOrNull(1)?.let { TimeUtils.parseIsoDays(it) }.orEmpty(),
            )
            "MONTHLY" -> RecurrenceSpec(RepeatFrequency.MONTHLY)
            "CUSTOM" -> RecurrenceSpec(
                RepeatFrequency.CUSTOM,
                interval = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                daysOfWeek = parts.getOrNull(2)?.let { TimeUtils.parseIsoDays(it) }.orEmpty(),
            )
            else -> RecurrenceSpec(RepeatFrequency.NONE)
        }
    }

    fun toToken(spec: RecurrenceSpec): String = when (spec.frequency) {
        RepeatFrequency.NONE -> "NONE"
        RepeatFrequency.DAILY -> if (spec.interval > 1) "DAILY:${spec.interval}" else "DAILY"
        RepeatFrequency.WEEKDAYS -> "WEEKDAYS"
        RepeatFrequency.WEEKLY -> if (spec.daysOfWeek.isEmpty()) "WEEKLY" else "WEEKLY:${TimeUtils.encodeIsoDays(spec.daysOfWeek)}"
        RepeatFrequency.MONTHLY -> "MONTHLY"
        RepeatFrequency.CUSTOM -> "CUSTOM:${spec.interval.coerceAtLeast(1)}:${TimeUtils.encodeIsoDays(spec.daysOfWeek)}"
    }

    /**
     * Returns true if a recurring item anchored at [anchorDate] occurs on [targetDate].
     */
    fun occursOnDate(
        anchorDate: LocalDate,
        targetDate: LocalDate,
        spec: RecurrenceSpec,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        if (targetDate.isBefore(anchorDate)) return false
        spec.endDateEpochMs?.let { endMs ->
            if (targetDate.isAfter(TimeUtils.toLocalDate(endMs, zoneId))) return false
        }
        return when (spec.frequency) {
            RepeatFrequency.NONE -> targetDate == anchorDate
            RepeatFrequency.DAILY -> {
                val days = java.time.temporal.ChronoUnit.DAYS.between(anchorDate, targetDate)
                days % spec.interval.coerceAtLeast(1).toLong() == 0L
            }
            RepeatFrequency.WEEKDAYS -> targetDate.dayOfWeek !in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
            RepeatFrequency.WEEKLY -> {
                val allowed = spec.daysOfWeek.ifEmpty { setOf(anchorDate.dayOfWeek) }
                targetDate.dayOfWeek in allowed
            }
            RepeatFrequency.MONTHLY -> {
                val desiredDay = anchorDate.dayOfMonth.coerceAtMost(targetDate.lengthOfMonth())
                targetDate.dayOfMonth == desiredDay
            }
            RepeatFrequency.CUSTOM -> {
                if (spec.daysOfWeek.isNotEmpty()) {
                    val weeksBetween = java.time.temporal.ChronoUnit.WEEKS.between(
                        anchorDate.with(DayOfWeek.MONDAY),
                        targetDate.with(DayOfWeek.MONDAY),
                    )
                    weeksBetween % spec.interval.coerceAtLeast(1).toLong() == 0L && targetDate.dayOfWeek in spec.daysOfWeek
                } else {
                    val days = java.time.temporal.ChronoUnit.DAYS.between(anchorDate, targetDate)
                    days % spec.interval.coerceAtLeast(1).toLong() == 0L
                }
            }
        }
    }

    /**
     * Computes the next alarm trigger epoch ms strictly after [afterEpochMs] in [zoneId],
     * respecting DST transitions because arithmetic happens on LocalDate/LocalTime before zonal conversion.
     */
    fun computeNextAlarmTrigger(
        hour: Int,
        minute: Int,
        repeatDays: Set<DayOfWeek>,
        zoneId: ZoneId,
        afterEpochMs: Long,
    ): Long {
        val nowZoned = Instant.ofEpochMilli(afterEpochMs).atZone(zoneId)
        val alarmTime = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        val todayCandidate = LocalDateTime.of(nowZoned.toLocalDate(), alarmTime).atZone(zoneId).toInstant().toEpochMilli()

        if (repeatDays.isEmpty()) {
            return if (todayCandidate > afterEpochMs) {
                todayCandidate
            } else {
                LocalDateTime.of(nowZoned.toLocalDate().plusDays(1), alarmTime)
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()
            }
        }

        for (offset in 0L..7L) {
            val candidateDate = nowZoned.toLocalDate().plusDays(offset)
            if (candidateDate.dayOfWeek in repeatDays) {
                val candidateMs = LocalDateTime.of(candidateDate, alarmTime)
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()
                if (candidateMs > afterEpochMs) {
                    return candidateMs
                }
            }
        }
        return LocalDateTime.of(nowZoned.toLocalDate().plusDays(1), alarmTime)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }
}
