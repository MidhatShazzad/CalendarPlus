package io.github.midhatshazzad.calendarplus

import org.dmfs.rfc5545.DateTime
import org.dmfs.rfc5545.recur.RecurrenceRule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone

class LibRecurSpikeTest {

    private fun LocalDateTime.toRfcDateTime(zoneId: ZoneId): DateTime {
        val tz = TimeZone.getTimeZone(zoneId)
        val zdt = this.atZone(zoneId)
        return DateTime(
            tz,
            zdt.year,
            zdt.monthValue - 1,
            zdt.dayOfMonth,
            zdt.hour,
            zdt.minute,
            zdt.second,
        )
    }

    private fun DateTime.toZonedDateTime(zoneId: ZoneId): ZonedDateTime =
        ZonedDateTime.of(
            year,
            month + 1,
            dayOfMonth,
            hours,
            minutes,
            seconds,
            0,
            zoneId,
        )

    @Test
    fun weeklyByDay_expandsCorrectly() {
        val zone = ZoneId.of("UTC")
        val rule = RecurrenceRule("FREQ=WEEKLY;BYDAY=MO,WE,FR;COUNT=5")
        val start = LocalDateTime.of(2026, 3, 2, 10, 0).toRfcDateTime(zone)
        val iterator = rule.iterator(start)

        val dates = mutableListOf<String>()
        while (iterator.hasNext()) {
            val next = iterator.nextDateTime().toZonedDateTime(zone)
            dates.add(next.toLocalDate().toString())
        }

        assertEquals(
            listOf("2026-03-02", "2026-03-04", "2026-03-06", "2026-03-09", "2026-03-11"),
            dates,
        )
    }

    @Test
    fun monthlyBySetPos_lastWeekdayOfMonth() {
        val zone = ZoneId.of("UTC")
        val rule = RecurrenceRule("FREQ=MONTHLY;BYDAY=MO,TU,WE,TH,FR;BYSETPOS=-1;COUNT=3")
        val start = LocalDateTime.of(2026, 1, 30, 9, 0).toRfcDateTime(zone)
        val iterator = rule.iterator(start)

        val dates = mutableListOf<String>()
        while (iterator.hasNext()) {
            dates.add(iterator.nextDateTime().toZonedDateTime(zone).toLocalDate().toString())
        }

        assertEquals(listOf("2026-01-30", "2026-02-27", "2026-03-31"), dates)
    }

    @Test
    fun dstSpringForward_americaNewYork_preservesWallClockTime() {
        // America/New_York springs forward on 2026-03-08 at 02:00 -> 03:00
        val zone = ZoneId.of("America/New_York")
        val rule = RecurrenceRule("FREQ=DAILY;COUNT=4")
        val start = LocalDateTime.of(2026, 3, 7, 10, 0).toRfcDateTime(zone)
        val iterator = rule.iterator(start)

        val results = mutableListOf<ZonedDateTime>()
        while (iterator.hasNext()) {
            results.add(iterator.nextDateTime().toZonedDateTime(zone))
        }

        assertEquals(4, results.size)
        results.forEach { zdt ->
            assertEquals(10, zdt.hour)
            assertEquals(0, zdt.minute)
        }
        assertEquals("-05:00", results[0].offset.id) // Mar 7 EST
        assertEquals("-04:00", results[1].offset.id) // Mar 8 EDT
    }

    @Test
    fun dstSpringForward_europeLondon_preservesWallClockTime() {
        // Europe/London springs forward on 2026-03-29 at 01:00 -> 02:00
        val zone = ZoneId.of("Europe/London")
        val rule = RecurrenceRule("FREQ=DAILY;UNTIL=20260331T235959Z")
        val start = LocalDateTime.of(2026, 3, 28, 10, 0).toRfcDateTime(zone)
        val iterator = rule.iterator(start)

        val results = mutableListOf<ZonedDateTime>()
        while (iterator.hasNext()) {
            results.add(iterator.nextDateTime().toZonedDateTime(zone))
        }

        assertEquals(4, results.size)
        results.forEach { zdt ->
            assertEquals(10, zdt.hour)
            assertEquals(0, zdt.minute)
        }
        assertEquals("Z", results[0].offset.id)      // Mar 28 GMT
        assertEquals("+01:00", results[1].offset.id) // Mar 29 BST
    }
}
