package io.github.midhatshazzad.calendarplus.domain.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class EventType {
    STANDARD,
    CLASS,
    WORK_SHIFT,
    BIRTHDAY,
    ANNIVERSARY,
    TIME_BLOCK,
}

data class Calendar(
    val id: Long = 0,
    val name: String,
    val colorArgb: Long,
    val isVisible: Boolean = true,
    val isDefault: Boolean = false,
)

data class Category(
    val id: Long = 0,
    val name: String,
    val colorArgb: Long,
    val iconKey: String? = null,
)

data class Event(
    val id: Long = 0,
    val calendarId: Long,
    val categoryId: Long? = null,
    val title: String,
    val description: String = "",
    val location: String = "",
    val eventType: EventType = EventType.STANDARD,
    val isAllDay: Boolean = false,
    // Timed event fields
    val startLocal: LocalDateTime? = null,
    val endLocal: LocalDateTime? = null,
    val zoneId: ZoneId? = null,
    val startUtcMillis: Long? = null,
    val endUtcMillis: Long? = null,
    // All-day event fields (inclusive dates, no timezone)
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    // Recurrence fields
    val rrule: String? = null,
    val durationMinutes: Long? = null,
    val recurrenceEndUtcMillis: Long? = null,
    val colorArgb: Long? = null,
    val createdAtUtcMillis: Long = 0L,
    val updatedAtUtcMillis: Long = 0L,
) {
    val isRecurring: Boolean get() = !rrule.isNullOrBlank()
}

data class EventException(
    val id: Long = 0,
    val eventId: Long,
    val originalStartLocal: LocalDateTime,
    val isCancelled: Boolean = false,
    val overrideTitle: String? = null,
    val overrideDescription: String? = null,
    val overrideLocation: String? = null,
    val overrideStartLocal: LocalDateTime? = null,
    val overrideEndLocal: LocalDateTime? = null,
    val overrideStartDate: LocalDate? = null,
    val overrideEndDate: LocalDate? = null,
    val overrideZoneId: ZoneId? = null,
    val overrideCategoryId: Long? = null,
    val overrideColorArgb: Long? = null,
)

data class Occurrence(
    val eventId: Long,
    val calendarId: Long,
    val categoryId: Long?,
    val colorArgb: Long?,
    val title: String,
    val description: String,
    val location: String,
    val eventType: EventType,
    val isAllDay: Boolean,
    val isRecurring: Boolean,
    val isException: Boolean,
    val originalStartLocal: LocalDateTime,
    val startZoned: ZonedDateTime?,
    val endZoned: ZonedDateTime?,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val zoneId: ZoneId,
)

data class Reminder(
    val id: Long = 0,
    val eventId: Long,
    val minutesBefore: Int,
)
