package io.github.midhatshazzad.calendarplus.data.repo

import io.github.midhatshazzad.calendarplus.core.time.TimeUtils
import io.github.midhatshazzad.calendarplus.data.db.CalendarDao
import io.github.midhatshazzad.calendarplus.data.db.CalendarEntity
import io.github.midhatshazzad.calendarplus.data.db.CategoryDao
import io.github.midhatshazzad.calendarplus.data.db.EventDao
import io.github.midhatshazzad.calendarplus.data.db.ReminderDao
import io.github.midhatshazzad.calendarplus.data.db.ReminderEntity
import io.github.midhatshazzad.calendarplus.data.db.toDomain
import io.github.midhatshazzad.calendarplus.data.db.toEntity
import io.github.midhatshazzad.calendarplus.domain.model.Calendar
import io.github.midhatshazzad.calendarplus.domain.model.Category
import io.github.midhatshazzad.calendarplus.domain.model.Event
import io.github.midhatshazzad.calendarplus.domain.model.EventException
import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import io.github.midhatshazzad.calendarplus.domain.model.Reminder
import io.github.midhatshazzad.calendarplus.domain.recurrence.RecurrenceEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CalendarRepository @Inject constructor(
    private val calendarDao: CalendarDao,
    private val categoryDao: CategoryDao,
    private val eventDao: EventDao,
    private val reminderDao: ReminderDao,
    private val recurrenceEngine: RecurrenceEngine,
) {
    private val defaultCalendarMutex = Mutex()

    fun observeCalendars(): Flow<List<Calendar>> =
        calendarDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeOccurrences(
        rangeStart: LocalDate,
        rangeEndInclusive: LocalDate,
        displayZone: ZoneId = ZoneId.systemDefault(),
    ): Flow<List<Occurrence>> {
        val rangeStartUtc = rangeStart.atStartOfDay(displayZone).toInstant().toEpochMilli()
        val rangeEndUtc = rangeEndInclusive.plusDays(1).atStartOfDay(displayZone).toInstant().toEpochMilli()

        return eventDao.observeCandidateEvents(
            rangeStartUtcMillis = rangeStartUtc,
            rangeEndUtcMillis = rangeEndUtc,
            rangeStartDate = rangeStart,
            rangeEndDate = rangeEndInclusive,
        ).flatMapLatest { entities ->
            if (entities.isEmpty()) {
                flowOf(emptyList())
            } else {
                val events = entities.map { it.toDomain() }
                val exceptionFlows = events.map { it.id }
                    .chunked(500)
                    .map { chunk -> eventDao.observeExceptionsForEvents(chunk) }
                combine(exceptionFlows) { chunks ->
                    val exceptionsByEvent = chunks.asSequence()
                        .flatMap { it.asSequence() }
                        .map { it.toDomain() }
                        .groupBy { it.eventId }
                    events.flatMap { event ->
                        recurrenceEngine.expand(
                            event = event,
                            exceptions = exceptionsByEvent[event.id].orEmpty(),
                            rangeStart = rangeStart,
                            rangeEndInclusive = rangeEndInclusive,
                            displayZone = displayZone,
                        )
                    }.sortedWith(
                        compareBy<Occurrence>(
                            { !it.isAllDay },
                            { it.startDate ?: it.startZoned?.toLocalDate() },
                            { it.startZoned?.toInstant()?.toEpochMilli() ?: 0L },
                            { it.title },
                        ),
                    )
                }
            }
        }.flowOn(Dispatchers.Default)
    }

    suspend fun ensureDefaultCalendar(): Long = defaultCalendarMutex.withLock {
        val existing = calendarDao.getAll()
        val default = existing.firstOrNull { it.isDefault } ?: existing.firstOrNull()
        if (default != null) return@withLock default.id

        calendarDao.insert(
            CalendarEntity(
                name = "Personal",
                colorArgb = 0xFF3F51B5,
                isVisible = true,
                isDefault = true,
            ),
        )
    }

    suspend fun getEventById(eventId: Long): Event? =
        eventDao.getById(eventId)?.toDomain()

    fun searchEvents(query: String): Flow<List<Event>> {
        val escaped = query
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        return eventDao.searchEvents(escaped).map { list -> list.map { it.toDomain() } }
    }

    suspend fun saveEvent(event: Event): Long {
        val now = System.currentTimeMillis()
        val normalized = normalizeEventTimestamps(event, now)
        return if (normalized.id == 0L) {
            eventDao.insert(normalized.toEntity())
        } else {
            eventDao.update(normalized.toEntity())
            normalized.id
        }
    }

    suspend fun deleteEvent(eventId: Long) {
        eventDao.deleteById(eventId)
    }

    suspend fun getOccurrencesOnce(
        rangeStart: LocalDate,
        rangeEndInclusive: LocalDate,
        displayZone: ZoneId = ZoneId.systemDefault(),
    ): List<Occurrence> = observeOccurrences(rangeStart, rangeEndInclusive, displayZone).first()

    suspend fun getRemindersForEvent(eventId: Long): List<Reminder> =
        reminderDao.getForEvent(eventId).map { it.toDomain() }

    suspend fun getAllReminders(): List<Reminder> =
        reminderDao.getAll().map { it.toDomain() }

    suspend fun replaceRemindersForEvent(eventId: Long, minutesBeforeList: List<Int>) {
        reminderDao.replaceForEvent(
            eventId = eventId,
            reminders = minutesBeforeList.distinct().map {
                ReminderEntity(eventId = eventId, minutesBefore = it)
            },
        )
    }

    suspend fun saveCategory(category: Category): Long =
        categoryDao.insert(category.toEntity())

    suspend fun updateCategory(category: Category) {
        categoryDao.update(category.toEntity())
    }

    suspend fun deleteCategory(categoryId: Long) {
        categoryDao.deleteById(categoryId)
    }

    suspend fun getExceptionForOccurrence(eventId: Long, originalStartLocal: LocalDateTime): EventException? =
        eventDao.getException(eventId, originalStartLocal)?.toDomain()

    suspend fun saveException(exception: EventException): Long =
        eventDao.upsertException(exception.toEntity())

    suspend fun splitSeries(
        parent: Event,
        splitPointLocal: LocalDateTime,
        newSeriesTemplate: Event,
    ): Long {
        val exceptions = eventDao.getExceptionsForEvent(parent.id).map { it.toDomain() }
        val result = recurrenceEngine.splitSeries(
            parent = parent,
            splitPointLocal = splitPointLocal,
            allExceptions = exceptions,
            newSeriesTemplate = normalizeEventTimestamps(newSeriesTemplate, System.currentTimeMillis()),
        )
        return eventDao.applySeriesSplit(
            updatedParent = result.updatedParent.toEntity(),
            newSeries = result.newSeries.toEntity(),
            splitPointLocal = splitPointLocal,
            exceptionsToMove = result.exceptionsToMove.map { it.toEntity() },
        )
    }

    suspend fun truncateSeriesFrom(
        parent: Event,
        fromLocal: LocalDateTime,
    ) {
        val result = recurrenceEngine.splitSeries(
            parent = parent,
            splitPointLocal = fromLocal,
            allExceptions = emptyList(),
            newSeriesTemplate = parent,
        )
        eventDao.update(result.updatedParent.toEntity())
        eventDao.deleteExceptionsFrom(parent.id, fromLocal)
    }

    private fun normalizeEventTimestamps(event: Event, nowUtcMillis: Long): Event {
        val created = if (event.createdAtUtcMillis == 0L) nowUtcMillis else event.createdAtUtcMillis
        if (event.isAllDay) {
            return event.copy(
                startUtcMillis = null,
                endUtcMillis = null,
                createdAtUtcMillis = created,
                updatedAtUtcMillis = nowUtcMillis,
            )
        }
        val zone = event.zoneId ?: ZoneId.systemDefault()
        val startLocal = event.startLocal
        val endLocal = event.endLocal ?: startLocal?.plusMinutes(event.durationMinutes ?: 60L)
        return event.copy(
            zoneId = zone,
            endLocal = endLocal,
            startUtcMillis = startLocal?.let { TimeUtils.toUtcMillis(it, zone) },
            endUtcMillis = endLocal?.let { TimeUtils.toUtcMillis(it, zone) },
            createdAtUtcMillis = created,
            updatedAtUtcMillis = nowUtcMillis,
        )
    }
}
