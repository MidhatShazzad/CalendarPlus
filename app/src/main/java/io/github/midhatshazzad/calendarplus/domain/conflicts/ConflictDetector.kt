package io.github.midhatshazzad.calendarplus.domain.conflicts

import io.github.midhatshazzad.calendarplus.core.time.TimeUtils
import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import io.github.midhatshazzad.calendarplus.domain.model.RoutineSlot
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class ScheduleConflict(
    val sourceTitle: String,
    val conflictingTitle: String,
    val dayLabel: String,
    val startTime: LocalTime,
    val endTime: LocalTime,
)

@Singleton
class ConflictDetector @Inject constructor() {

    fun findInternalSlotConflicts(slots: List<RoutineSlot>): List<ScheduleConflict> {
        val conflicts = mutableListOf<ScheduleConflict>()
        for (i in slots.indices) {
            for (j in i + 1 until slots.size) {
                val a = slots[i]
                val b = slots[j]
                val sharedDays = a.daysOfWeek.intersect(b.daysOfWeek.toSet())
                if (sharedDays.isEmpty()) continue
                if (timesOverlap(a.startTime, a.endTime, b.startTime, b.endTime)) {
                    val dayText = sharedDays.sortedBy { it.value }
                        .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
                    conflicts.add(
                        ScheduleConflict(
                            sourceTitle = a.title.ifBlank { "Slot ${i + 1}" },
                            conflictingTitle = b.title.ifBlank { "Slot ${j + 1}" },
                            dayLabel = dayText,
                            startTime = maxOf(a.startTime, b.startTime),
                            endTime = minOf(a.endTime, b.endTime),
                        ),
                    )
                }
            }
        }
        return conflicts
    }

    fun findExternalConflicts(
        slots: List<RoutineSlot>,
        rangeStart: LocalDate,
        rangeEndInclusive: LocalDate,
        existingOccurrences: List<Occurrence>,
        excludeEventIds: Set<Long> = emptySet(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<ScheduleConflict> {
        if (rangeEndInclusive.isBefore(rangeStart) || slots.isEmpty()) return emptyList()

        val timedOccurrences = existingOccurrences.filter {
            !it.isAllDay && it.eventId !in excludeEventIds && it.startZoned != null && it.endZoned != null
        }
        if (timedOccurrences.isEmpty()) return emptyList()

        val seenKeys = mutableSetOf<String>()
        val conflicts = mutableListOf<ScheduleConflict>()

        // Check each day in range (capped at 30 days for quick live preview)
        val previewEnd = minOf(rangeEndInclusive, rangeStart.plusDays(30))
        var cursor = rangeStart
        while (!cursor.isAfter(previewEnd)) {
            val dow = cursor.dayOfWeek
            for (slot in slots) {
                if (dow !in slot.daysOfWeek || !slot.endTime.isAfter(slot.startTime)) continue
                val slotStart = cursor.atTime(slot.startTime).atZone(zoneId)
                val slotEnd = cursor.atTime(slot.endTime).atZone(zoneId)

                for (occ in timedOccurrences) {
                    val occStart = occ.startZoned!!
                    val occEnd = occ.endZoned!!
                    if (TimeUtils.overlapsTimedRange(slotStart, slotEnd, occStart, occEnd)) {
                        val overlapStart = if (slotStart.toInstant().isAfter(occStart.toInstant())) slotStart else occStart
                        val overlapEnd = if (slotEnd.toInstant().isBefore(occEnd.toInstant())) slotEnd else occEnd
                        val key = "${slot.title}|${occ.eventId}|${dow.value}"
                        if (seenKeys.add(key)) {
                            conflicts.add(
                                ScheduleConflict(
                                    sourceTitle = slot.title.ifBlank { "New slot" },
                                    conflictingTitle = occ.title,
                                    dayLabel = dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                                    startTime = overlapStart.withZoneSameInstant(zoneId).toLocalTime(),
                                    endTime = overlapEnd.withZoneSameInstant(zoneId).toLocalTime(),
                                ),
                            )
                        }
                    }
                }
            }
            cursor = cursor.plusDays(1)
        }
        return conflicts
    }

    fun findTimedEventConflicts(
        startZoned: ZonedDateTime,
        endZoned: ZonedDateTime,
        existingOccurrences: List<Occurrence>,
        excludeEventId: Long? = null,
    ): List<Occurrence> = existingOccurrences.filter { occ ->
        !occ.isAllDay &&
            occ.eventId != excludeEventId &&
            occ.startZoned != null &&
            occ.endZoned != null &&
            TimeUtils.overlapsTimedRange(startZoned, endZoned, occ.startZoned, occ.endZoned)
    }

    private fun timesOverlap(aStart: LocalTime, aEnd: LocalTime, bStart: LocalTime, bEnd: LocalTime): Boolean =
        aStart.isBefore(bEnd) && aEnd.isAfter(bStart)
}
