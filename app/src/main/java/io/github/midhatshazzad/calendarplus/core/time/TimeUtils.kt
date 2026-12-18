package io.github.midhatshazzad.calendarplus.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Time and date helpers for CalendarPlus.
 *
 * Timed events store wall-clock [LocalDateTime] + [ZoneId] so recurring events preserve
 * wall-clock time across DST transitions. All-day events store plain [LocalDate] values
 * with no zone conversion so they never shift when the device timezone changes.
 */
object TimeUtils {

    private val rfc5545UtcFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)

    private val rfc5545DateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd")

    /**
     * Converts a wall-clock [LocalDateTime] in [zoneId] to UTC epoch milliseconds.
     */
    fun toUtcMillis(localDateTime: LocalDateTime, zoneId: ZoneId): Long =
        localDateTime.atZone(zoneId).toInstant().toEpochMilli()

    /**
     * Resolves an annual month/day in [year], clamping Feb 29 to Feb 28 in non-leap years.
     */
    fun resolveAnnualDate(month: Int, dayOfMonth: Int, year: Int): LocalDate {
        val ym = YearMonth.of(year, month)
        return LocalDate.of(year, month, minOf(dayOfMonth, ym.lengthOfMonth()))
    }

    /**
     * Returns true if half-open timed interval [occStart, occEnd) overlaps [rangeStart, rangeEnd).
     */
    fun overlapsTimedRange(
        occStart: ZonedDateTime,
        occEnd: ZonedDateTime,
        rangeStart: ZonedDateTime,
        rangeEnd: ZonedDateTime,
    ): Boolean = occStart.isBefore(rangeEnd) && occEnd.isAfter(rangeStart)

    /**
     * Returns true if inclusive all-day range [occStartDate, occEndDate] overlaps [rangeStartDate, rangeEndDate].
     */
    fun overlapsAllDayRange(
        occStartDate: LocalDate,
        occEndDate: LocalDate,
        rangeStartDate: LocalDate,
        rangeEndDate: LocalDate,
    ): Boolean = !occStartDate.isAfter(rangeEndDate) && !occEndDate.isBefore(rangeStartDate)

    /**
     * Formats an [Instant] as an RFC 5545 UTC `UNTIL` value (e.g. `20260331T235959Z`).
     */
    fun formatRfc5545UtcUntil(instant: Instant): String = rfc5545UtcFormatter.format(instant)

    /**
     * Formats a [LocalDate] as an RFC 5545 `DATE` `UNTIL` value (e.g. `20260331`) for all-day rules.
     */
    fun formatRfc5545DateUntil(date: LocalDate): String = rfc5545DateFormatter.format(date)
}
