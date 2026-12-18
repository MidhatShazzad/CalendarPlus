package io.github.midhatshazzad.calendarplus.domain.recurrence

import io.github.midhatshazzad.calendarplus.domain.model.Event
import io.github.midhatshazzad.calendarplus.domain.model.EventException
import io.github.midhatshazzad.calendarplus.domain.model.EventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class RecurrenceEngineTest {

    private val engine = RecurrenceEngine()

    @Test
    fun timedRecurring_preservesWallClockAcrossDst_newYorkAndLondon() {
        val nyZone = ZoneId.of("America/New_York")
        val nyEvent = Event(
            id = 1L,
            calendarId = 1L,
            title = "Standup",
            isAllDay = false,
            startLocal = LocalDateTime.of(2026, 3, 7, 10, 0),
            zoneId = nyZone,
            rrule = "FREQ=DAILY",
            durationMinutes = 30L,
        )

        val nyOccs = engine.expand(
            event = nyEvent,
            rangeStart = LocalDate.of(2026, 3, 7),
            rangeEndInclusive = LocalDate.of(2026, 3, 9),
            displayZone = nyZone,
        )

        assertEquals(3, nyOccs.size)
        nyOccs.forEach { occ ->
            assertEquals(10, occ.startZoned?.hour)
            assertEquals(0, occ.startZoned?.minute)
        }
        assertEquals("-05:00", nyOccs[0].startZoned?.offset?.id)
        assertEquals("-04:00", nyOccs[1].startZoned?.offset?.id)

        val londonZone = ZoneId.of("Europe/London")
        val londonEvent = nyEvent.copy(
            id = 2L,
            startLocal = LocalDateTime.of(2026, 3, 28, 10, 0),
            zoneId = londonZone,
        )
        val londonOccs = engine.expand(
            event = londonEvent,
            rangeStart = LocalDate.of(2026, 3, 28),
            rangeEndInclusive = LocalDate.of(2026, 3, 30),
            displayZone = londonZone,
        )

        assertEquals(3, londonOccs.size)
        assertEquals("Z", londonOccs[0].startZoned?.offset?.id)
        assertEquals("+01:00", londonOccs[1].startZoned?.offset?.id)
    }

    @Test
    fun allDayEvent_doesNotShiftAcrossTimezones() {
        val allDay = Event(
            id = 3L,
            calendarId = 1L,
            title = "Conference",
            isAllDay = true,
            startDate = LocalDate.of(2026, 5, 10),
            endDate = LocalDate.of(2026, 5, 11),
        )

        val tokyoOccs = engine.expand(
            event = allDay,
            rangeStart = LocalDate.of(2026, 5, 10),
            rangeEndInclusive = LocalDate.of(2026, 5, 10),
            displayZone = ZoneId.of("Asia/Tokyo"),
        )
        val laOccs = engine.expand(
            event = allDay,
            rangeStart = LocalDate.of(2026, 5, 11),
            rangeEndInclusive = LocalDate.of(2026, 5, 11),
            displayZone = ZoneId.of("America/Los_Angeles"),
        )

        assertEquals(1, tokyoOccs.size)
        assertEquals(LocalDate.of(2026, 5, 10), tokyoOccs[0].startDate)
        assertEquals(1, laOccs.size)
        assertEquals(LocalDate.of(2026, 5, 11), laOccs[0].endDate)
    }

    @Test
    fun feb29Birthday_showsOnFeb28InNonLeapYears() {
        val birthday = Event(
            id = 4L,
            calendarId = 1L,
            title = "Leap Birthday",
            eventType = EventType.BIRTHDAY,
            isAllDay = true,
            startDate = LocalDate.of(2024, 2, 29),
            endDate = LocalDate.of(2024, 2, 29),
            rrule = "FREQ=YEARLY",
        )

        val occs = engine.expand(
            event = birthday,
            rangeStart = LocalDate.of(2024, 1, 1),
            rangeEndInclusive = LocalDate.of(2028, 12, 31),
        )

        assertEquals(
            listOf(
                LocalDate.of(2024, 2, 29),
                LocalDate.of(2025, 2, 28),
                LocalDate.of(2026, 2, 28),
                LocalDate.of(2027, 2, 28),
                LocalDate.of(2028, 2, 29),
            ),
            occs.map { it.startDate },
        )
    }

    @Test
    fun exceptions_cancelAndModifyOccurrences() {
        val zone = ZoneId.of("UTC")
        val event = Event(
            id = 5L,
            calendarId = 1L,
            title = "Class",
            isAllDay = false,
            startLocal = LocalDateTime.of(2026, 4, 1, 9, 0),
            zoneId = zone,
            rrule = "FREQ=DAILY;COUNT=4",
            durationMinutes = 60L,
        )

        val exceptions = listOf(
            EventException(
                id = 1L,
                eventId = 5L,
                originalStartLocal = LocalDateTime.of(2026, 4, 2, 9, 0),
                isCancelled = true,
            ),
            EventException(
                id = 2L,
                eventId = 5L,
                originalStartLocal = LocalDateTime.of(2026, 4, 3, 9, 0),
                overrideTitle = "Class (Room 202)",
                overrideStartLocal = LocalDateTime.of(2026, 4, 3, 11, 0),
            ),
        )

        val occs = engine.expand(
            event = event,
            exceptions = exceptions,
            rangeStart = LocalDate.of(2026, 4, 1),
            rangeEndInclusive = LocalDate.of(2026, 4, 4),
            displayZone = zone,
        )

        assertEquals(3, occs.size)
        assertFalse(occs[0].isException)
        assertTrue(occs[1].isException)
        assertEquals("Class (Room 202)", occs[1].title)
        assertEquals(11, occs[1].startZoned?.hour)
        assertEquals(LocalDateTime.of(2026, 4, 4, 9, 0), occs[2].startZoned?.toLocalDateTime())
    }

    @Test
    fun midnightCrossingEvent_overlapsBothDays() {
        val zone = ZoneId.of("UTC")
        val shift = Event(
            id = 6L,
            calendarId = 1L,
            title = "Night Shift",
            eventType = EventType.WORK_SHIFT,
            isAllDay = false,
            startLocal = LocalDateTime.of(2026, 6, 1, 22, 0),
            endLocal = LocalDateTime.of(2026, 6, 2, 6, 0),
            zoneId = zone,
        )

        val day1 = engine.expand(shift, rangeStart = LocalDate.of(2026, 6, 1), rangeEndInclusive = LocalDate.of(2026, 6, 1), displayZone = zone)
        val day2 = engine.expand(shift, rangeStart = LocalDate.of(2026, 6, 2), rangeEndInclusive = LocalDate.of(2026, 6, 2), displayZone = zone)

        assertEquals(1, day1.size)
        assertEquals(1, day2.size)
    }

    @Test
    fun splitSeries_truncatesParentAndIdentifiesMovedExceptions() {
        val zone = ZoneId.of("UTC")
        val parent = Event(
            id = 7L,
            calendarId = 1L,
            title = "Weekly Sync",
            isAllDay = false,
            startLocal = LocalDateTime.of(2026, 1, 5, 10, 0),
            zoneId = zone,
            rrule = "FREQ=WEEKLY;COUNT=10",
            durationMinutes = 60L,
        )

        val splitPoint = LocalDateTime.of(2026, 1, 19, 10, 0)
        val exBefore = EventException(id = 10L, eventId = 7L, originalStartLocal = LocalDateTime.of(2026, 1, 12, 10, 0), isCancelled = true)
        val exAfter = EventException(id = 11L, eventId = 7L, originalStartLocal = LocalDateTime.of(2026, 1, 26, 10, 0), overrideTitle = "Special Sync")

        val split = engine.splitSeries(
            parent = parent,
            splitPointLocal = splitPoint,
            allExceptions = listOf(exBefore, exAfter),
            newSeriesTemplate = parent.copy(
                title = "Updated Sync",
                startLocal = splitPoint,
                rrule = "FREQ=WEEKLY",
            ),
        )

        assertTrue(split.updatedParent.rrule!!.contains("UNTIL=20260119T095959Z"))
        assertFalse(split.updatedParent.rrule!!.contains("COUNT="))
        assertEquals(listOf(exAfter), split.exceptionsToMove)

        val oldOccs = engine.expand(
            event = split.updatedParent,
            exceptions = listOf(exBefore),
            rangeStart = LocalDate.of(2026, 1, 1),
            rangeEndInclusive = LocalDate.of(2026, 2, 15),
            displayZone = zone,
        )
        assertEquals(listOf(LocalDate.of(2026, 1, 5)), oldOccs.map { it.startZoned?.toLocalDate() })
    }

    @Test
    fun splitSeries_allDayUsesDateUntilAcrossNonUtcZones() {
        val dhakaZone = ZoneId.of("Asia/Dhaka")
        val parent = Event(
            id = 8L,
            calendarId = 1L,
            title = "All-Day Standup",
            isAllDay = true,
            startDate = LocalDate.of(2026, 3, 1),
            endDate = LocalDate.of(2026, 3, 1),
            zoneId = dhakaZone,
            rrule = "FREQ=DAILY",
        )
        val splitPoint = LocalDate.of(2026, 3, 4).atStartOfDay()
        val split = engine.splitSeries(
            parent = parent,
            splitPointLocal = splitPoint,
            allExceptions = emptyList(),
            newSeriesTemplate = parent.copy(startDate = LocalDate.of(2026, 3, 4), endDate = LocalDate.of(2026, 3, 4)),
        )

        assertTrue(split.updatedParent.rrule!!.endsWith("UNTIL=20260303"))

        val oldOccs = engine.expand(
            event = split.updatedParent,
            rangeStart = LocalDate.of(2026, 3, 1),
            rangeEndInclusive = LocalDate.of(2026, 3, 10),
            displayZone = ZoneId.of("America/New_York"),
        )
        assertEquals(
            listOf(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 3)),
            oldOccs.map { it.startDate },
        )
    }

    @Test
    fun malformedRrule_returnsEmptySafely() {
        val broken = Event(
            id = 9L,
            calendarId = 1L,
            title = "Broken",
            isAllDay = false,
            startLocal = LocalDateTime.of(2026, 5, 1, 9, 0),
            zoneId = ZoneId.of("UTC"),
            rrule = "NOT_A_VALID_RRULE",
            durationMinutes = 30L,
        )
        val occs = engine.expand(
            event = broken,
            rangeStart = LocalDate.of(2026, 5, 1),
            rangeEndInclusive = LocalDate.of(2026, 5, 7),
        )
        assertTrue(occs.isEmpty())
    }
}
