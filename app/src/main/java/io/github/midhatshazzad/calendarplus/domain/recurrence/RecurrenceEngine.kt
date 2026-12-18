package io.github.midhatshazzad.calendarplus.domain.recurrence

import io.github.midhatshazzad.calendarplus.core.time.TimeUtils
import io.github.midhatshazzad.calendarplus.domain.model.Event
import io.github.midhatshazzad.calendarplus.domain.model.EventException
import io.github.midhatshazzad.calendarplus.domain.model.EventType
import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import org.dmfs.rfc5545.DateTime
import org.dmfs.rfc5545.recur.Freq
import org.dmfs.rfc5545.recur.RecurrenceRule
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

data class SeriesSplitResult(
    val updatedParent: Event,
    val newSeries: Event,
    val exceptionsToMove: List<EventException>,
)

@Singleton
class RecurrenceEngine @Inject constructor() {

    fun expand(
        event: Event,
        exceptions: List<EventException> = emptyList(),
        rangeStart: LocalDate,
        rangeEndInclusive: LocalDate,
        displayZone: ZoneId = ZoneId.systemDefault(),
    ): List<Occurrence> {
        if (rangeEndInclusive.isBefore(rangeStart)) return emptyList()

        return if (!event.isRecurring) {
            expandSingle(event, rangeStart, rangeEndInclusive, displayZone)
        } else if (event.isAllDay) {
            expandRecurringAllDay(event, exceptions, rangeStart, rangeEndInclusive, displayZone)
        } else {
            expandRecurringTimed(event, exceptions, rangeStart, rangeEndInclusive, displayZone)
        }
    }

    private fun expandSingle(
        event: Event,
        rangeStart: LocalDate,
        rangeEndInclusive: LocalDate,
        displayZone: ZoneId,
    ): List<Occurrence> {
        if (event.isAllDay) {
            val startDate = event.startDate ?: return emptyList()
            val endDate = event.endDate ?: startDate
            if (!TimeUtils.overlapsAllDayRange(startDate, endDate, rangeStart, rangeEndInclusive)) {
                return emptyList()
            }
            return listOf(
                Occurrence(
                    eventId = event.id,
                    calendarId = event.calendarId,
                    categoryId = event.categoryId,
                    colorArgb = event.colorArgb,
                    title = event.title,
                    description = event.description,
                    location = event.location,
                    eventType = event.eventType,
                    isAllDay = true,
                    isRecurring = false,
                    isException = false,
                    originalStartLocal = startDate.atStartOfDay(),
                    startZoned = null,
                    endZoned = null,
                    startDate = startDate,
                    endDate = endDate,
                    zoneId = displayZone,
                ),
            )
        } else {
            val zone = event.zoneId ?: displayZone
            val startLocal = event.startLocal ?: return emptyList()
            val endLocal = event.endLocal ?: startLocal.plusMinutes(event.durationMinutes ?: 60L)
            val startZoned = startLocal.atZone(zone)
            val endZoned = endLocal.atZone(zone)
            val rangeStartZoned = rangeStart.atStartOfDay(displayZone)
            val rangeEndZoned = rangeEndInclusive.plusDays(1).atStartOfDay(displayZone)

            if (!TimeUtils.overlapsTimedRange(startZoned, endZoned, rangeStartZoned, rangeEndZoned)) {
                return emptyList()
            }
            return listOf(
                Occurrence(
                    eventId = event.id,
                    calendarId = event.calendarId,
                    categoryId = event.categoryId,
                    colorArgb = event.colorArgb,
                    title = event.title,
                    description = event.description,
                    location = event.location,
                    eventType = event.eventType,
                    isAllDay = false,
                    isRecurring = false,
                    isException = false,
                    originalStartLocal = startLocal,
                    startZoned = startZoned,
                    endZoned = endZoned,
                    startDate = null,
                    endDate = null,
                    zoneId = zone,
                ),
            )
        }
    }

    private fun expandRecurringTimed(
        event: Event,
        exceptions: List<EventException>,
        rangeStart: LocalDate,
        rangeEndInclusive: LocalDate,
        displayZone: ZoneId,
    ): List<Occurrence> {
        val rruleStr = event.rrule ?: return emptyList()
        val dtStartLocal = event.startLocal ?: return emptyList()
        val zone = event.zoneId ?: displayZone
        val durationMinutes = event.durationMinutes ?: 60L

        val rangeStartZoned = rangeStart.atStartOfDay(displayZone)
        val rangeEndZoned = rangeEndInclusive.plusDays(1).atStartOfDay(displayZone)

        val exceptionsByOrig = exceptions.associateBy { it.originalStartLocal }
        val visitedExceptionStarts = mutableSetOf<LocalDateTime>()
        val results = mutableListOf<Occurrence>()

        val rule = parseRuleOrNull(rruleStr) ?: return emptyList()
        val iterator = rule.iterator(dtStartLocal.toRfcDateTime(zone))

        var iterations = 0
        while (iterator.hasNext() && iterations < MAX_EXPANSION_ITERATIONS) {
            iterations++
            val dt = iterator.nextDateTime()
            val origLocal = dt.toLocalDateTime()
            val origStartZoned = origLocal.atZone(zone)

            if (!origStartZoned.isBefore(rangeEndZoned)) {
                break
            }

            // Skip past occurrences that end well before the query window (excluding exceptions handled below)
            val occEndZoned = origStartZoned.plusMinutes(durationMinutes)
            val ex = exceptionsByOrig[origLocal]
            if (ex == null && !occEndZoned.isAfter(rangeStartZoned)) {
                continue
            }

            if (ex != null) {
                visitedExceptionStarts.add(origLocal)
                if (ex.isCancelled) continue
                val occ = buildTimedOccurrence(event, origLocal, zone, durationMinutes, ex)
                if (TimeUtils.overlapsTimedRange(occ.startZoned!!, occ.endZoned!!, rangeStartZoned, rangeEndZoned)) {
                    results.add(occ)
                }
            } else {
                results.add(buildTimedOccurrence(event, origLocal, zone, durationMinutes, null))
            }
        }

        // Include any modified exceptions that were moved from outside the range into the range
        for (ex in exceptions) {
            if (!ex.isCancelled && ex.originalStartLocal !in visitedExceptionStarts) {
                val occ = buildTimedOccurrence(event, ex.originalStartLocal, zone, durationMinutes, ex)
                if (TimeUtils.overlapsTimedRange(occ.startZoned!!, occ.endZoned!!, rangeStartZoned, rangeEndZoned)) {
                    results.add(occ)
                }
            }
        }

        return results.sortedBy { it.startZoned?.toInstant() }
    }

    private fun expandRecurringAllDay(
        event: Event,
        exceptions: List<EventException>,
        rangeStart: LocalDate,
        rangeEndInclusive: LocalDate,
        displayZone: ZoneId,
    ): List<Occurrence> {
        val rruleStr = event.rrule ?: return emptyList()
        val startDate = event.startDate ?: return emptyList()
        val endDate = event.endDate ?: startDate
        val durationDays = ChronoUnit.DAYS.between(startDate, endDate).coerceAtLeast(0L)

        val exceptionsByOrig = exceptions.associateBy { it.originalStartLocal }
        val visitedExceptionStarts = mutableSetOf<LocalDateTime>()
        val results = mutableListOf<Occurrence>()

        val rule = parseRuleOrNull(rruleStr) ?: return emptyList()
        val isLeapBirthday = (event.eventType == EventType.BIRTHDAY || event.eventType == EventType.ANNIVERSARY) &&
            startDate.month == Month.FEBRUARY &&
            startDate.dayOfMonth == 29 &&
            rule.freq == Freq.YEARLY &&
            rule.interval == 1

        if (isLeapBirthday) {
            val firstYear = maxOf(startDate.year, rangeStart.year - 1)
            val lastYear = rangeEndInclusive.year + 1
            for (year in firstYear..lastYear) {
                val occDate = TimeUtils.resolveAnnualDate(2, 29, year)
                if (occDate.isBefore(startDate)) continue
                val origLocal = occDate.atStartOfDay()
                val ex = exceptionsByOrig[origLocal]
                if (ex != null) {
                    visitedExceptionStarts.add(origLocal)
                    if (ex.isCancelled) continue
                }
                val occ = buildAllDayOccurrence(event, occDate, durationDays, displayZone, ex)
                if (TimeUtils.overlapsAllDayRange(occ.startDate!!, occ.endDate!!, rangeStart, rangeEndInclusive)) {
                    results.add(occ)
                }
            }
        } else {
            val startRfc = DateTime(startDate.year, startDate.monthValue - 1, startDate.dayOfMonth)
            val iterator = rule.iterator(startRfc)
            var iterations = 0
            while (iterator.hasNext() && iterations < MAX_EXPANSION_ITERATIONS) {
                iterations++
                val dt = iterator.nextDateTime()
                val occDate = LocalDate.of(dt.year, dt.month + 1, dt.dayOfMonth)
                if (occDate.isAfter(rangeEndInclusive)) {
                    break
                }
                val origLocal = occDate.atStartOfDay()
                val ex = exceptionsByOrig[origLocal]
                if (ex != null) {
                    visitedExceptionStarts.add(origLocal)
                    if (ex.isCancelled) continue
                }
                val occ = buildAllDayOccurrence(event, occDate, durationDays, displayZone, ex)
                if (TimeUtils.overlapsAllDayRange(occ.startDate!!, occ.endDate!!, rangeStart, rangeEndInclusive)) {
                    results.add(occ)
                }
            }
        }

        for (ex in exceptions) {
            if (!ex.isCancelled && ex.originalStartLocal !in visitedExceptionStarts) {
                val occ = buildAllDayOccurrence(
                    event,
                    ex.originalStartLocal.toLocalDate(),
                    durationDays,
                    displayZone,
                    ex,
                )
                if (TimeUtils.overlapsAllDayRange(occ.startDate!!, occ.endDate!!, rangeStart, rangeEndInclusive)) {
                    results.add(occ)
                }
            }
        }

        return results.sortedBy { it.startDate }
    }

    /**
     * Splits a recurring series at [splitPointLocal] ("this and future" edit).
     *
     * Truncates [parent] with an RFC 5545 `UNTIL` 1 second before [splitPointLocal],
     * creates [newSeries] starting at [splitPointLocal], and identifies exceptions on or after
     * [splitPointLocal] that should move to the new series.
     */
    fun splitSeries(
        parent: Event,
        splitPointLocal: LocalDateTime,
        allExceptions: List<EventException>,
        newSeriesTemplate: Event,
    ): SeriesSplitResult {
        val zone = parent.zoneId ?: ZoneId.systemDefault()
        val (untilParam, endUtcMillis) = if (parent.isAllDay) {
            // All-day rules use floating DATE values (no timezone); UNTIL must match DATE format.
            val lastOldDate = splitPointLocal.toLocalDate().minusDays(1)
            val endMillis = lastOldDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() - 1L
            TimeUtils.formatRfc5545DateUntil(lastOldDate) to endMillis
        } else {
            val untilInstant = splitPointLocal.atZone(zone).minusSeconds(1).toInstant()
            TimeUtils.formatRfc5545UtcUntil(untilInstant) to untilInstant.toEpochMilli()
        }

        val updatedRrule = parent.rrule?.let { raw ->
            val parts = raw.split(";")
                .filter { !it.startsWith("UNTIL=", ignoreCase = true) && !it.startsWith("COUNT=", ignoreCase = true) }
            (parts + "UNTIL=$untilParam").joinToString(";")
        }

        val updatedParent = parent.copy(
            rrule = updatedRrule,
            recurrenceEndUtcMillis = endUtcMillis,
        )

        val exceptionsToMove = allExceptions.filter { !it.originalStartLocal.isBefore(splitPointLocal) }

        return SeriesSplitResult(
            updatedParent = updatedParent,
            newSeries = newSeriesTemplate.copy(id = 0),
            exceptionsToMove = exceptionsToMove,
        )
    }

    private fun parseRuleOrNull(rruleStr: String): RecurrenceRule? =
        runCatching { RecurrenceRule(rruleStr) }.getOrNull()

    private fun buildTimedOccurrence(
        event: Event,
        origLocal: LocalDateTime,
        defaultZone: ZoneId,
        durationMinutes: Long,
        ex: EventException?,
    ): Occurrence {
        val zone = ex?.overrideZoneId ?: defaultZone
        val startLocal = ex?.overrideStartLocal ?: origLocal
        val startZoned = startLocal.atZone(zone)
        val endZoned = ex?.overrideEndLocal?.atZone(zone) ?: startZoned.plusMinutes(durationMinutes)

        return Occurrence(
            eventId = event.id,
            calendarId = event.calendarId,
            categoryId = ex?.overrideCategoryId ?: event.categoryId,
            colorArgb = ex?.overrideColorArgb ?: event.colorArgb,
            title = ex?.overrideTitle ?: event.title,
            description = ex?.overrideDescription ?: event.description,
            location = ex?.overrideLocation ?: event.location,
            eventType = event.eventType,
            isAllDay = false,
            isRecurring = true,
            isException = ex != null,
            originalStartLocal = origLocal,
            startZoned = startZoned,
            endZoned = endZoned,
            startDate = null,
            endDate = null,
            zoneId = zone,
        )
    }

    private fun buildAllDayOccurrence(
        event: Event,
        origDate: LocalDate,
        durationDays: Long,
        displayZone: ZoneId,
        ex: EventException?,
    ): Occurrence {
        val startDate = ex?.overrideStartDate ?: origDate
        val endDate = ex?.overrideEndDate ?: startDate.plusDays(durationDays)

        return Occurrence(
            eventId = event.id,
            calendarId = event.calendarId,
            categoryId = ex?.overrideCategoryId ?: event.categoryId,
            colorArgb = ex?.overrideColorArgb ?: event.colorArgb,
            title = ex?.overrideTitle ?: event.title,
            description = ex?.overrideDescription ?: event.description,
            location = ex?.overrideLocation ?: event.location,
            eventType = event.eventType,
            isAllDay = true,
            isRecurring = true,
            isException = ex != null,
            originalStartLocal = origDate.atStartOfDay(),
            startZoned = null,
            endZoned = null,
            startDate = startDate,
            endDate = endDate,
            zoneId = displayZone,
        )
    }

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

    private fun DateTime.toLocalDateTime(): LocalDateTime =
        LocalDateTime.of(year, month + 1, dayOfMonth, hours, minutes, seconds)

    companion object {
        private const val MAX_EXPANSION_ITERATIONS = 100_000
    }
}
