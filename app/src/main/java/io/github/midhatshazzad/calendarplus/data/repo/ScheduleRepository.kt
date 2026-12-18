package io.github.midhatshazzad.calendarplus.data.repo

import io.github.midhatshazzad.calendarplus.core.time.TimeUtils
import io.github.midhatshazzad.calendarplus.data.db.ScheduleDao
import io.github.midhatshazzad.calendarplus.data.db.toDomain
import io.github.midhatshazzad.calendarplus.data.db.toEntity
import io.github.midhatshazzad.calendarplus.domain.conflicts.ConflictDetector
import io.github.midhatshazzad.calendarplus.domain.conflicts.ScheduleConflict
import io.github.midhatshazzad.calendarplus.domain.model.Event
import io.github.midhatshazzad.calendarplus.domain.model.EventType
import io.github.midhatshazzad.calendarplus.domain.model.RoutineSchedule
import io.github.midhatshazzad.calendarplus.domain.model.RoutineSlot
import io.github.midhatshazzad.calendarplus.domain.model.ScheduleKind
import io.github.midhatshazzad.calendarplus.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class RoutineScheduleDetails(
    val schedule: RoutineSchedule,
    val slots: List<RoutineSlot>,
)

@Singleton
class ScheduleRepository @Inject constructor(
    private val scheduleDao: ScheduleDao,
    private val calendarRepository: CalendarRepository,
    private val conflictDetector: ConflictDetector,
    private val reminderScheduler: ReminderScheduler,
) {

    fun observeSchedules(): Flow<List<RoutineScheduleDetails>> =
        scheduleDao.observeAllWithSlots().map { list ->
            list.map { item ->
                RoutineScheduleDetails(
                    schedule = item.schedule.toDomain(),
                    slots = item.slots.map { it.toDomain() },
                )
            }
        }

    suspend fun getSchedule(scheduleId: Long): RoutineScheduleDetails? =
        scheduleDao.getWithSlots(scheduleId)?.let { item ->
            RoutineScheduleDetails(
                schedule = item.schedule.toDomain(),
                slots = item.slots.map { it.toDomain() },
            )
        }

    suspend fun checkConflicts(
        startDate: LocalDate,
        endDate: LocalDate,
        slots: List<RoutineSlot>,
        editingScheduleId: Long? = null,
    ): List<ScheduleConflict> {
        val internal = conflictDetector.findInternalSlotConflicts(slots)
        val excludeEventIds = if (editingScheduleId != null) {
            scheduleDao.getWithSlots(editingScheduleId)?.slots?.mapNotNull { it.eventId }?.toSet().orEmpty()
        } else {
            emptySet()
        }
        val previewEnd = minOf(endDate, startDate.plusDays(30))
        val existingOccurrences = if (!previewEnd.isBefore(startDate)) {
            calendarRepository.getOccurrencesOnce(startDate, previewEnd)
        } else {
            emptyList()
        }
        val external = conflictDetector.findExternalConflicts(
            slots = slots,
            rangeStart = startDate,
            rangeEndInclusive = previewEnd,
            existingOccurrences = existingOccurrences,
            excludeEventIds = excludeEventIds,
        )
        return internal + external
    }

    suspend fun saveScheduleAndGenerateEvents(
        schedule: RoutineSchedule,
        slots: List<RoutineSlot>,
    ): Long {
        val calendarId = calendarRepository.ensureDefaultCalendar()
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()

        val existingDetails = if (schedule.id != 0L) scheduleDao.getWithSlots(schedule.id) else null
        val existingSlotsById = existingDetails?.slots?.associateBy { it.id }.orEmpty()

        val scheduleId = if (schedule.id == 0L) {
            scheduleDao.insertSchedule(schedule.copy(createdAtUtcMillis = now).toEntity())
        } else {
            scheduleDao.updateSchedule(schedule.toEntity())
            schedule.id
        }

        val untilInstant = schedule.endDate.atTime(23, 59, 59).atZone(zone).toInstant()
        val untilFormatted = TimeUtils.formatRfc5545UtcUntil(untilInstant)
        val eventType = when (schedule.kind) {
            ScheduleKind.ACADEMIC -> EventType.CLASS
            ScheduleKind.WORK -> EventType.WORK_SHIFT
            else -> EventType.STANDARD
        }

        val retainedEventIds = mutableSetOf<Long>()
        val savedSlotEntities = slots.mapNotNull { slot ->
            if (slot.title.isBlank() || slot.daysOfWeek.isEmpty() || !slot.endTime.isAfter(slot.startTime)) {
                return@mapNotNull null
            }
            val firstDate = findFirstMatchingDate(schedule.startDate, schedule.endDate, slot.daysOfWeek)
                ?: return@mapNotNull null

            val byDay = slot.daysOfWeek
                .distinct()
                .sortedBy { it.value }
                .joinToString(",") { it.toRfcByDay() }
            val rrule = "FREQ=WEEKLY;BYDAY=$byDay;UNTIL=$untilFormatted"

            val startLocal = LocalDateTime.of(firstDate, slot.startTime)
            val endLocal = LocalDateTime.of(firstDate, slot.endTime)
            val durationMinutes = Duration.between(slot.startTime, slot.endTime).toMinutes().coerceAtLeast(15L)

            val priorSlot = existingSlotsById[slot.id]
            val priorEventId = slot.eventId ?: priorSlot?.eventId

            val generatedEventId = if (schedule.isActive) {
                val existingEvent = priorEventId?.let { calendarRepository.getEventById(it) }
                val targetEvent = if (existingEvent != null) {
                    existingEvent.copy(
                        calendarId = calendarId,
                        colorArgb = schedule.colorArgb,
                        title = slot.title.trim(),
                        description = "${schedule.name.trim()} (${schedule.kind.label})",
                        location = slot.location.trim(),
                        eventType = eventType,
                        isAllDay = false,
                        startLocal = startLocal,
                        endLocal = endLocal,
                        zoneId = zone,
                        rrule = rrule,
                        durationMinutes = durationMinutes,
                        recurrenceEndUtcMillis = untilInstant.toEpochMilli(),
                    )
                } else {
                    Event(
                        calendarId = calendarId,
                        colorArgb = schedule.colorArgb,
                        title = slot.title.trim(),
                        description = "${schedule.name.trim()} (${schedule.kind.label})",
                        location = slot.location.trim(),
                        eventType = eventType,
                        isAllDay = false,
                        startLocal = startLocal,
                        endLocal = endLocal,
                        zoneId = zone,
                        rrule = rrule,
                        durationMinutes = durationMinutes,
                        recurrenceEndUtcMillis = untilInstant.toEpochMilli(),
                    )
                }
                val eventId = calendarRepository.saveEvent(targetEvent)
                retainedEventIds += eventId
                if (existingEvent == null || priorSlot?.reminderMinutes != slot.reminderMinutes) {
                    calendarRepository.replaceRemindersForEvent(eventId, listOfNotNull(slot.reminderMinutes))
                }
                eventId
            } else {
                null
            }

            slot.copy(
                id = 0,
                scheduleId = scheduleId,
                eventId = generatedEventId,
                title = slot.title.trim(),
                location = slot.location.trim(),
            ).toEntity()
        }

        // Delete events for removed slots or when toggling schedule inactive
        existingDetails?.slots?.mapNotNull { it.eventId }?.forEach { oldEventId ->
            if (oldEventId !in retainedEventIds) {
                calendarRepository.deleteEvent(oldEventId)
            }
        }
        if (schedule.id != 0L) {
            scheduleDao.deleteSlotsForSchedule(schedule.id)
        }

        if (savedSlotEntities.isNotEmpty()) {
            scheduleDao.insertSlots(savedSlotEntities)
        }

        reminderScheduler.scheduleNext()
        return scheduleId
    }

    suspend fun deleteSchedule(scheduleId: Long) {
        val existing = scheduleDao.getWithSlots(scheduleId)
        existing?.slots?.mapNotNull { it.eventId }?.forEach { eventId ->
            calendarRepository.deleteEvent(eventId)
        }
        scheduleDao.deleteScheduleById(scheduleId)
        reminderScheduler.scheduleNext()
    }

    private fun findFirstMatchingDate(
        start: LocalDate,
        end: LocalDate,
        daysOfWeek: List<DayOfWeek>,
    ): LocalDate? {
        val targetDays = daysOfWeek.toSet()
        var cursor = start
        val limit = minOf(end, start.plusDays(7))
        while (!cursor.isAfter(limit)) {
            if (cursor.dayOfWeek in targetDays) return cursor
            cursor = cursor.plusDays(1)
        }
        return null
    }

    private fun DayOfWeek.toRfcByDay(): String = when (this) {
        DayOfWeek.MONDAY -> "MO"
        DayOfWeek.TUESDAY -> "TU"
        DayOfWeek.WEDNESDAY -> "WE"
        DayOfWeek.THURSDAY -> "TH"
        DayOfWeek.FRIDAY -> "FR"
        DayOfWeek.SATURDAY -> "SA"
        DayOfWeek.SUNDAY -> "SU"
    }
}
