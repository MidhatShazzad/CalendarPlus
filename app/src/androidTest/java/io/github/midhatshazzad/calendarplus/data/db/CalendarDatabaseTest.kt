package io.github.midhatshazzad.calendarplus.data.db

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.midhatshazzad.calendarplus.domain.model.EventType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class CalendarDatabaseTest {

    private lateinit var db: CalendarDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder<CalendarDatabase>(context)
            .setDriver(BundledSQLiteDriver())
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertAndCascadeDelete_calendarAndEventExceptions() = runBlocking {
        val calId = db.calendarDao().insert(
            CalendarEntity(name = "Work", colorArgb = 0xFF1E88E5, isDefault = true),
        )
        val catId = db.categoryDao().insert(
            CategoryEntity(name = "Meetings", colorArgb = 0xFF43A047),
        )

        val zone = ZoneId.of("UTC")
        val start = LocalDateTime.of(2026, 4, 1, 9, 0)
        val end = LocalDateTime.of(2026, 4, 1, 10, 0)
        val eventId = db.eventDao().insert(
            EventEntity(
                calendarId = calId,
                categoryId = catId,
                title = "Daily Standup",
                eventType = EventType.STANDARD,
                isAllDay = false,
                startLocal = start,
                endLocal = end,
                zoneId = zone,
                startUtcMillis = start.atZone(zone).toInstant().toEpochMilli(),
                endUtcMillis = end.atZone(zone).toInstant().toEpochMilli(),
                rrule = "FREQ=DAILY",
                durationMinutes = 60L,
            ),
        )

        db.eventDao().upsertException(
            EventExceptionEntity(
                eventId = eventId,
                originalStartLocal = LocalDateTime.of(2026, 4, 2, 9, 0),
                isCancelled = true,
            ),
        )

        val candidates = db.eventDao().observeCandidateEvents(
            rangeStartUtcMillis = 0L,
            rangeEndUtcMillis = Long.MAX_VALUE / 2,
            rangeStartDate = LocalDate.of(2026, 4, 1),
            rangeEndDate = LocalDate.of(2026, 4, 30),
        ).first()
        assertEquals(1, candidates.size)
        assertEquals(1, db.eventDao().getExceptionsForEvent(eventId).size)

        // Deleting calendar cascades to events and event_exceptions
        db.calendarDao().deleteById(calId)
        val afterDelete = db.eventDao().observeCandidateEvents(
            rangeStartUtcMillis = 0L,
            rangeEndUtcMillis = Long.MAX_VALUE / 2,
            rangeStartDate = LocalDate.of(2026, 4, 1),
            rangeEndDate = LocalDate.of(2026, 4, 30),
        ).first()
        assertTrue(afterDelete.isEmpty())
        assertTrue(db.eventDao().getExceptionsForEvent(eventId).isEmpty())
    }

    @Test
    fun applySeriesSplit_movesFutureExceptionsAtomically() = runBlocking {
        val calId = db.calendarDao().insert(
            CalendarEntity(name = "Personal", colorArgb = 0xFF3F51B5, isDefault = true),
        )
        val zone = ZoneId.of("UTC")
        val parentStart = LocalDateTime.of(2026, 1, 5, 10, 0)
        val parentId = db.eventDao().insert(
            EventEntity(
                calendarId = calId,
                title = "Sync",
                isAllDay = false,
                startLocal = parentStart,
                endLocal = parentStart.plusHours(1),
                zoneId = zone,
                rrule = "FREQ=WEEKLY",
                durationMinutes = 60L,
            ),
        )

        val exBefore = EventExceptionEntity(
            eventId = parentId,
            originalStartLocal = LocalDateTime.of(2026, 1, 12, 10, 0),
            isCancelled = true,
        )
        val exAfter = EventExceptionEntity(
            eventId = parentId,
            originalStartLocal = LocalDateTime.of(2026, 1, 26, 10, 0),
            overrideTitle = "Special Sync",
        )
        db.eventDao().upsertException(exBefore)
        db.eventDao().upsertException(exAfter)

        val splitPoint = LocalDateTime.of(2026, 1, 19, 10, 0)
        val parent = db.eventDao().getById(parentId)!!
        val newSeriesId = db.eventDao().applySeriesSplit(
            updatedParent = parent.copy(rrule = "FREQ=WEEKLY;UNTIL=20260119T095959Z"),
            newSeries = parent.copy(id = 0, title = "Updated Sync", startLocal = splitPoint),
            splitPointLocal = splitPoint,
            exceptionsToMove = listOf(exAfter),
        )

        val parentExceptions = db.eventDao().getExceptionsForEvent(parentId)
        val newSeriesExceptions = db.eventDao().getExceptionsForEvent(newSeriesId)

        assertEquals(1, parentExceptions.size)
        assertEquals(exBefore.originalStartLocal, parentExceptions[0].originalStartLocal)
        assertEquals(1, newSeriesExceptions.size)
        assertEquals("Special Sync", newSeriesExceptions[0].overrideTitle)
    }
}
