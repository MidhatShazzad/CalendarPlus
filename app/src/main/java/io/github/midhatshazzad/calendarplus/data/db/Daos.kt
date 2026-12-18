package io.github.midhatshazzad.calendarplus.data.db

import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Relation
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime

@Dao
interface CalendarDao {
    @Query("SELECT * FROM calendars ORDER BY isDefault DESC, id ASC")
    fun observeAll(): Flow<List<CalendarEntity>>

    @Query("SELECT * FROM calendars ORDER BY isDefault DESC, id ASC")
    suspend fun getAll(): List<CalendarEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(calendar: CalendarEntity): Long

    @Update
    suspend fun update(calendar: CalendarEntity)

    @Query("DELETE FROM calendars WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface EventDao {
    @Query(
        """
        SELECT e.* FROM events e
        INNER JOIN calendars c ON e.calendarId = c.id
        WHERE c.isVisible = 1
          AND (
            (e.rrule IS NOT NULL AND (e.recurrenceEndUtcMillis IS NULL OR e.recurrenceEndUtcMillis >= :rangeStartUtcMillis))
            OR (e.isAllDay = 1 AND e.startDate <= :rangeEndDate AND e.endDate >= :rangeStartDate)
            OR (e.isAllDay = 0 AND e.startUtcMillis < :rangeEndUtcMillis AND e.endUtcMillis > :rangeStartUtcMillis)
          )
        """,
    )
    fun observeCandidateEvents(
        rangeStartUtcMillis: Long,
        rangeEndUtcMillis: Long,
        rangeStartDate: LocalDate,
        rangeEndDate: LocalDate,
    ): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun getById(id: Long): EventEntity?

    @Query(
        """
        SELECT e.* FROM events e
        INNER JOIN calendars c ON e.calendarId = c.id
        WHERE c.isVisible = 1
          AND (
            e.title LIKE '%' || :query || '%' ESCAPE '\'
            OR e.description LIKE '%' || :query || '%' ESCAPE '\'
            OR e.location LIKE '%' || :query || '%' ESCAPE '\'
          )
        ORDER BY e.updatedAtUtcMillis DESC
        LIMIT 100
        """,
    )
    fun searchEvents(query: String): Flow<List<EventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: EventEntity): Long

    @Update
    suspend fun update(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM event_exceptions WHERE eventId IN (:eventIds)")
    fun observeExceptionsForEvents(eventIds: List<Long>): Flow<List<EventExceptionEntity>>

    @Query("SELECT * FROM event_exceptions WHERE eventId = :eventId")
    suspend fun getExceptionsForEvent(eventId: Long): List<EventExceptionEntity>

    @Query("SELECT * FROM event_exceptions WHERE eventId = :eventId AND originalStartLocal = :originalStartLocal LIMIT 1")
    suspend fun getException(eventId: Long, originalStartLocal: LocalDateTime): EventExceptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertException(exception: EventExceptionEntity): Long

    @Query("DELETE FROM event_exceptions WHERE eventId = :eventId AND originalStartLocal >= :fromLocal")
    suspend fun deleteExceptionsFrom(eventId: Long, fromLocal: LocalDateTime)

    @Transaction
    suspend fun applySeriesSplit(
        updatedParent: EventEntity,
        newSeries: EventEntity,
        splitPointLocal: LocalDateTime,
        exceptionsToMove: List<EventExceptionEntity>,
    ): Long {
        update(updatedParent)
        val newEventId = insert(newSeries)
        deleteExceptionsFrom(updatedParent.id, splitPointLocal)
        for (ex in exceptionsToMove) {
            upsertException(ex.copy(id = 0, eventId = newEventId))
        }
        return newEventId
    }
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE eventId = :eventId ORDER BY minutesBefore ASC")
    suspend fun getForEvent(eventId: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders")
    suspend fun getAll(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reminders: List<ReminderEntity>)

    @Query("DELETE FROM reminders WHERE eventId = :eventId")
    suspend fun deleteForEvent(eventId: Long)

    @Transaction
    suspend fun replaceForEvent(eventId: Long, reminders: List<ReminderEntity>) {
        deleteForEvent(eventId)
        if (reminders.isNotEmpty()) {
            insertAll(reminders.map { it.copy(id = 0, eventId = eventId) })
        }
    }
}

data class ScheduleWithSlots(
    @Embedded val schedule: RoutineScheduleEntity,
    @Relation(
        parentColumns = ["id"],
        entityColumns = ["scheduleId"],
    )
    val slots: List<RoutineSlotEntity>,
)

@Dao
interface ScheduleDao {
    @Transaction
    @Query("SELECT * FROM routine_schedules ORDER BY createdAtUtcMillis DESC, id DESC")
    fun observeAllWithSlots(): Flow<List<ScheduleWithSlots>>

    @Transaction
    @Query("SELECT * FROM routine_schedules WHERE id = :id")
    suspend fun getWithSlots(id: Long): ScheduleWithSlots?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: RoutineScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: RoutineScheduleEntity)

    @Query("DELETE FROM routine_schedules WHERE id = :id")
    suspend fun deleteScheduleById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSlots(slots: List<RoutineSlotEntity>)

    @Query("DELETE FROM routine_slots WHERE scheduleId = :scheduleId")
    suspend fun deleteSlotsForSchedule(scheduleId: Long)
}
