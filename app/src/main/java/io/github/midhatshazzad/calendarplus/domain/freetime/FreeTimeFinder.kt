package io.github.midhatshazzad.calendarplus.domain.freetime

import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class FreeTimeSlot(
    val start: ZonedDateTime,
    val end: ZonedDateTime,
) {
    val durationMinutes: Long
        get() = java.time.Duration.between(start, end).toMinutes()
}

object FreeTimeFinder {
    fun find(
        date: LocalDate,
        occurrences: List<Occurrence>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        dayStart: LocalTime = LocalTime.of(8, 0),
        dayEnd: LocalTime = LocalTime.of(22, 0),
        minimumDurationMinutes: Long = 30,
    ): List<FreeTimeSlot> {
        require(dayEnd.isAfter(dayStart)) { "dayEnd must be after dayStart" }
        require(minimumDurationMinutes >= 0) { "minimum duration cannot be negative" }

        val windowStart = date.atTime(dayStart).atZone(zoneId)
        val windowEnd = date.atTime(dayEnd).atZone(zoneId)
        val busy = occurrences.mapNotNull { occurrence ->
            if (occurrence.isAllDay || occurrence.startZoned == null || occurrence.endZoned == null) return@mapNotNull null
            val start = maxOf(occurrence.startZoned, windowStart)
            val end = minOf(occurrence.endZoned, windowEnd)
            if (end.isAfter(start)) start to end else null
        }.sortedBy { it.first.toInstant() }

        val merged = mutableListOf<Pair<ZonedDateTime, ZonedDateTime>>()
        for ((start, end) in busy) {
            val last = merged.lastOrNull()
            if (last != null && !start.isAfter(last.second)) {
                merged[merged.lastIndex] = last.first to maxOf(last.second, end)
            } else {
                merged += start to end
            }
        }

        val free = mutableListOf<FreeTimeSlot>()
        var cursor = windowStart
        for ((busyStart, busyEnd) in merged) {
            if (java.time.Duration.between(cursor, busyStart).toMinutes() >= minimumDurationMinutes) {
                free += FreeTimeSlot(cursor, busyStart)
            }
            if (busyEnd.isAfter(cursor)) cursor = busyEnd
        }
        if (java.time.Duration.between(cursor, windowEnd).toMinutes() >= minimumDurationMinutes) {
            free += FreeTimeSlot(cursor, windowEnd)
        }
        return free
    }
}
