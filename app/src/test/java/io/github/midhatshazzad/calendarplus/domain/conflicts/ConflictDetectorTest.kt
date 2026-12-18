package io.github.midhatshazzad.calendarplus.domain.conflicts

import io.github.midhatshazzad.calendarplus.domain.model.EventType
import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import io.github.midhatshazzad.calendarplus.domain.model.RoutineSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class ConflictDetectorTest {

    private val detector = ConflictDetector()

    @Test
    fun internalSlotConflicts_detectsOverlappingDaysAndTimes() {
        val slots = listOf(
            RoutineSlot(
                title = "CS 101",
                daysOfWeek = listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(10, 30),
            ),
            RoutineSlot(
                title = "Gym",
                daysOfWeek = listOf(DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                startTime = LocalTime.of(10, 0),
                endTime = LocalTime.of(11, 0),
            ),
            RoutineSlot(
                title = "Math 201",
                daysOfWeek = listOf(DayOfWeek.TUESDAY),
                startTime = LocalTime.of(9, 0),
                endTime = LocalTime.of(10, 0),
            ),
        )

        val conflicts = detector.findInternalSlotConflicts(slots)
        assertEquals(1, conflicts.size)
        assertEquals("CS 101", conflicts[0].sourceTitle)
        assertEquals("Gym", conflicts[0].conflictingTitle)
        assertEquals(LocalTime.of(10, 0), conflicts[0].startTime)
        assertEquals(LocalTime.of(10, 30), conflicts[0].endTime)
    }

    @Test
    fun externalConflicts_detectsOverlapWithExistingCalendarOccurrences() {
        val zone = ZoneId.of("UTC")
        val monday = LocalDate.of(2026, 9, 7) // Monday
        val existing = listOf(
            Occurrence(
                eventId = 99L,
                calendarId = 1L,
                categoryId = null,
                colorArgb = null,
                title = "Dentist",
                description = "",
                location = "",
                eventType = EventType.STANDARD,
                isAllDay = false,
                isRecurring = false,
                isException = false,
                originalStartLocal = LocalDateTime.of(2026, 9, 7, 14, 0),
                startZoned = LocalDateTime.of(2026, 9, 7, 14, 0).atZone(zone),
                endZoned = LocalDateTime.of(2026, 9, 7, 15, 0).atZone(zone),
                startDate = null,
                endDate = null,
                zoneId = zone,
            ),
        )

        val slots = listOf(
            RoutineSlot(
                title = "Afternoon Shift",
                daysOfWeek = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY),
                startTime = LocalTime.of(13, 0),
                endTime = LocalTime.of(14, 30),
            ),
        )

        val conflicts = detector.findExternalConflicts(
            slots = slots,
            rangeStart = monday,
            rangeEndInclusive = monday.plusDays(14),
            existingOccurrences = existing,
            zoneId = zone,
        )
        assertEquals(1, conflicts.size)
        assertEquals("Afternoon Shift", conflicts[0].sourceTitle)
        assertEquals("Dentist", conflicts[0].conflictingTitle)
        assertEquals(LocalTime.of(14, 0), conflicts[0].startTime)
        assertEquals(LocalTime.of(14, 30), conflicts[0].endTime)

        // Excluded event should not report a conflict
        val excluded = detector.findExternalConflicts(
            slots = slots,
            rangeStart = monday,
            rangeEndInclusive = monday.plusDays(14),
            existingOccurrences = existing,
            excludeEventIds = setOf(99L),
            zoneId = zone,
        )
        assertTrue(excluded.isEmpty())
    }

    @Test
    fun externalConflicts_midnightCrossingOccurrenceComputesValidOverlapRange() {
        val zone = ZoneId.of("UTC")
        val sunday = LocalDate.of(2026, 9, 6)
        val monday = LocalDate.of(2026, 9, 7)
        val nightShift = Occurrence(
            eventId = 100L,
            calendarId = 1L,
            categoryId = null,
            colorArgb = null,
            title = "Night Shift",
            description = "",
            location = "",
            eventType = EventType.WORK_SHIFT,
            isAllDay = false,
            isRecurring = false,
            isException = false,
            originalStartLocal = sunday.atTime(23, 0),
            startZoned = sunday.atTime(23, 0).atZone(zone),
            endZoned = monday.atTime(2, 0).atZone(zone),
            startDate = null,
            endDate = null,
            zoneId = zone,
        )
        val slots = listOf(
            RoutineSlot(
                title = "Early Study",
                daysOfWeek = listOf(DayOfWeek.MONDAY),
                startTime = LocalTime.of(1, 0),
                endTime = LocalTime.of(3, 0),
            ),
        )

        val conflicts = detector.findExternalConflicts(
            slots = slots,
            rangeStart = monday,
            rangeEndInclusive = monday,
            existingOccurrences = listOf(nightShift),
            zoneId = zone,
        )

        assertEquals(1, conflicts.size)
        assertEquals(LocalTime.of(1, 0), conflicts[0].startTime)
        assertEquals(LocalTime.of(2, 0), conflicts[0].endTime)
    }
}
