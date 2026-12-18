package io.github.midhatshazzad.calendarplus.domain.reminders

import io.github.midhatshazzad.calendarplus.domain.model.EventType
import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import io.github.midhatshazzad.calendarplus.domain.model.Reminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderTriggerCalculatorTest {

    private val zone = ZoneId.of("America/New_York")

    @Test
    fun selectNextBatch_returnsAllSimultaneousRemindersAtEarliestTimestamp() {
        val date = LocalDate.of(2026, 6, 15)
        val nineAm = date.atTime(9, 0)
        val eightFifty = date.atTime(8, 50)
        val occs = listOf(
            timedOcc(id = 1L, title = "Standup", start = nineAm),
            timedOcc(id = 2L, title = "Client Call", start = nineAm),
            timedOcc(id = 3L, title = "Coffee Prep", start = eightFifty),
            timedOcc(id = 4L, title = "Afternoon Sync", start = date.atTime(14, 0)),
        )
        val reminders = mapOf(
            1L to listOf(Reminder(id = 1L, eventId = 1L, minutesBefore = 10)), // 08:50
            2L to listOf(Reminder(id = 2L, eventId = 2L, minutesBefore = 10)), // 08:50
            3L to listOf(Reminder(id = 3L, eventId = 3L, minutesBefore = 0)),  // 08:50
            4L to listOf(Reminder(id = 4L, eventId = 4L, minutesBefore = 15)), // 13:45
        )
        val nowMillis = date.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()

        val batch = ReminderTriggerCalculator.selectNextBatch(occs, reminders, nowMillis, zone)

        assertNotNull(batch)
        assertEquals(eightFifty.atZone(zone).toInstant().toEpochMilli(), batch!!.triggerMillis)
        assertEquals(listOf(1L, 2L, 3L), batch.items.map { it.eventId })
    }

    @Test
    fun selectNextBatch_ignoresPastTriggersAndReturnsNullWhenNoneLeft() {
        val date = LocalDate.of(2026, 6, 15)
        val occs = listOf(timedOcc(id = 1L, title = "Morning", start = date.atTime(9, 0)))
        val reminders = mapOf(1L to listOf(Reminder(id = 1L, eventId = 1L, minutesBefore = 10)))
        val afterTriggerMillis = date.atTime(8, 51).atZone(zone).toInstant().toEpochMilli()

        val batch = ReminderTriggerCalculator.selectNextBatch(occs, reminders, afterTriggerMillis, zone)
        assertNull(batch)
    }

    private fun timedOcc(id: Long, title: String, start: LocalDateTime) = Occurrence(
        eventId = id,
        calendarId = 1L,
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
        endZoned = start.plusHours(1).atZone(zone),
        startDate = null,
        endDate = null,
        zoneId = zone,
    )
}
