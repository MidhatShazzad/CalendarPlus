package io.github.midhatshazzad.calendarplus.domain.freetime

import io.github.midhatshazzad.calendarplus.domain.model.EventType
import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class FreeTimeFinderTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val date = LocalDate.of(2026, 12, 16)

    @Test
    fun mergesOverlappingEventsAndReturnsOnlyGapsAboveMinimum() {
        val events = listOf(
            occurrence("A", date.atTime(9, 0), date.atTime(10, 0)),
            occurrence("B", date.atTime(9, 30), date.atTime(11, 0)),
            occurrence("C", date.atTime(14, 0), date.atTime(15, 0)),
        )

        val free = FreeTimeFinder.find(date, events, zone, minimumDurationMinutes = 60)

        assertEquals(3, free.size)
        assertEquals(date.atTime(8, 0).atZone(zone), free[0].start)
        assertEquals(date.atTime(9, 0).atZone(zone), free[0].end)
        assertEquals(date.atTime(11, 0).atZone(zone), free[1].start)
        assertEquals(date.atTime(14, 0).atZone(zone), free[1].end)
        assertEquals(date.atTime(15, 0).atZone(zone), free[2].start)
        assertEquals(date.atTime(22, 0).atZone(zone), free[2].end)
    }

    @Test
    fun clipsBusyEventsToWorkdayWindow() {
        val events = listOf(
            occurrence("Early", date.atTime(6, 0), date.atTime(9, 0)),
            occurrence("Late", date.atTime(21, 0), date.plusDays(1).atTime(1, 0)),
        )

        val free = FreeTimeFinder.find(date, events, zone)

        assertEquals(1, free.size)
        assertEquals(date.atTime(9, 0).atZone(zone), free.single().start)
        assertEquals(date.atTime(21, 0).atZone(zone), free.single().end)
    }

    private fun occurrence(title: String, start: LocalDateTime, end: LocalDateTime) = Occurrence(
        eventId = title.hashCode().toLong(),
        calendarId = 1,
        categoryId = null,
        colorArgb = null,
        title = title,
        description = "",
        location = "",
        eventType = EventType.STANDARD,
        isAllDay = false,
        isRecurring = false,
        isException = false,
        originalStartLocal = start,
        startZoned = start.atZone(zone),
        endZoned = end.atZone(zone),
        startDate = null,
        endDate = null,
        zoneId = zone,
    )
}
