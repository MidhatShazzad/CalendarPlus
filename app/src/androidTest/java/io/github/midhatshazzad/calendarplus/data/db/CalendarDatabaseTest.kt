package io.github.midhatshazzad.calendarplus.data.db

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.midhatshazzad.calendarplus.domain.model.EventType
import io.github.midhatshazzad.calendarplus.domain.model.ScheduleKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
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

    @Test
    fun checklistSync_preservesItemIdsAndCompletionStates() = runBlocking {
        val calId = db.calendarDao().insert(CalendarEntity(name = "Personal", colorArgb = 0xFF1E88E5, isDefault = true))
        val eventId = db.eventDao().insert(
            EventEntity(calendarId = calId, title = "Trip", isAllDay = true, startDate = LocalDate.of(2026, 7, 1), endDate = LocalDate.of(2026, 7, 1)),
        )
        val occKey = "2026-07-01T00:00"
        db.checklistDao().syncEventItems(
            eventId,
            listOf(
                ChecklistItemEntity(eventId = eventId, title = "Passport", position = 0),
                ChecklistItemEntity(eventId = eventId, title = "Charger", position = 1),
            ),
        )
        val initial = db.checklistDao().getItems(eventId)
        assertEquals(2, initial.size)
        val passportId = initial[0].id
        db.checklistDao().setState(ChecklistItemStateEntity(passportId, occKey, true))

        // Reorder and rename Passport -> Passport & Tickets, keeping its ID
        db.checklistDao().syncEventItems(
            eventId,
            listOf(
                ChecklistItemEntity(id = initial[1].id, eventId = eventId, title = "Charger", position = 0),
                ChecklistItemEntity(id = passportId, eventId = eventId, title = "Passport & Tickets", position = 1),
                ChecklistItemEntity(id = 0L, eventId = eventId, title = "Snacks", position = 2),
            ),
        )

        val updated = db.checklistDao().getItems(eventId)
        assertEquals(3, updated.size)
        assertEquals(passportId, updated[1].id)
        val states = db.checklistDao().observeStates(eventId, occKey).first()
        assertTrue(states.any { it.checklistItemId == passportId && it.isComplete })
    }

    @Test
    fun migrate_1To5_preservesDataAndValidatesSchema() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration_test_1_to_5.db")
        if (dbFile.exists()) dbFile.delete()

        val driver = BundledSQLiteDriver()
        val v1Conn = driver.open(dbFile.absolutePath)
        try {
            v1Conn.execSQL("CREATE TABLE IF NOT EXISTS `calendars` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `colorArgb` INTEGER NOT NULL, `isVisible` INTEGER NOT NULL, `isDefault` INTEGER NOT NULL)")
            v1Conn.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `colorArgb` INTEGER NOT NULL, `iconKey` TEXT)")
            v1Conn.execSQL("CREATE TABLE IF NOT EXISTS `events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `calendarId` INTEGER NOT NULL, `categoryId` INTEGER, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `location` TEXT NOT NULL, `eventType` TEXT NOT NULL, `isAllDay` INTEGER NOT NULL, `startLocal` TEXT, `endLocal` TEXT, `zoneId` TEXT, `startUtcMillis` INTEGER, `endUtcMillis` INTEGER, `startDate` TEXT, `endDate` TEXT, `rrule` TEXT, `durationMinutes` INTEGER, `recurrenceEndUtcMillis` INTEGER, `createdAtUtcMillis` INTEGER NOT NULL, `updatedAtUtcMillis` INTEGER NOT NULL, FOREIGN KEY(`calendarId`) REFERENCES `calendars`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
            v1Conn.execSQL("CREATE INDEX IF NOT EXISTS `index_events_calendarId` ON `events` (`calendarId`)")
            v1Conn.execSQL("CREATE INDEX IF NOT EXISTS `index_events_categoryId` ON `events` (`categoryId`)")
            v1Conn.execSQL("CREATE INDEX IF NOT EXISTS `index_events_startUtcMillis_endUtcMillis` ON `events` (`startUtcMillis`, `endUtcMillis`)")
            v1Conn.execSQL("CREATE INDEX IF NOT EXISTS `index_events_startDate_endDate` ON `events` (`startDate`, `endDate`)")
            v1Conn.execSQL("CREATE INDEX IF NOT EXISTS `index_events_rrule_recurrenceEndUtcMillis` ON `events` (`rrule`, `recurrenceEndUtcMillis`)")
            v1Conn.execSQL("CREATE TABLE IF NOT EXISTS `event_exceptions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `eventId` INTEGER NOT NULL, `originalStartLocal` TEXT NOT NULL, `isCancelled` INTEGER NOT NULL, `overrideTitle` TEXT, `overrideDescription` TEXT, `overrideLocation` TEXT, `overrideStartLocal` TEXT, `overrideEndLocal` TEXT, `overrideStartDate` TEXT, `overrideEndDate` TEXT, `overrideZoneId` TEXT, `overrideCategoryId` INTEGER, FOREIGN KEY(`eventId`) REFERENCES `events`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`overrideCategoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
            v1Conn.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_event_exceptions_eventId_originalStartLocal` ON `event_exceptions` (`eventId`, `originalStartLocal`)")
            v1Conn.execSQL("CREATE INDEX IF NOT EXISTS `index_event_exceptions_overrideCategoryId` ON `event_exceptions` (`overrideCategoryId`)")
            v1Conn.execSQL("INSERT INTO `calendars` (`id`, `name`, `colorArgb`, `isVisible`, `isDefault`) VALUES (1, 'Personal', 4282339765, 1, 1)")
            v1Conn.execSQL("INSERT INTO `events` (`id`, `calendarId`, `categoryId`, `title`, `description`, `location`, `eventType`, `isAllDay`, `startDate`, `endDate`, `createdAtUtcMillis`, `updatedAtUtcMillis`) VALUES (1, 1, NULL, 'Legacy Event', '', '', 'STANDARD', 1, '2026-05-01', '2026-05-01', 100, 100)")
            v1Conn.execSQL("PRAGMA user_version = 1")
        } finally {
            v1Conn.close()
        }

        val migratedDb = Room.databaseBuilder<CalendarDatabase>(context, dbFile.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .addMigrations(
                CalendarDatabase.MIGRATION_1_2,
                CalendarDatabase.MIGRATION_2_3,
                CalendarDatabase.MIGRATION_3_4,
                CalendarDatabase.MIGRATION_4_5,
            )
            .build()

        try {
            val legacyEvent = migratedDb.eventDao().getById(1L)
            assertEquals("Legacy Event", legacyEvent?.title)

            migratedDb.reminderDao().replaceForEvent(1L, listOf(ReminderEntity(eventId = 1L, minutesBefore = 15)))
            assertEquals(1, migratedDb.reminderDao().getForEvent(1L).size)

            val schedId = migratedDb.scheduleDao().insertSchedule(
                RoutineScheduleEntity(
                    name = "Spring",
                    kind = ScheduleKind.ACADEMIC,
                    startDate = LocalDate.of(2026, 1, 1),
                    endDate = LocalDate.of(2026, 5, 1),
                ),
            )
            migratedDb.scheduleDao().insertSlots(
                listOf(
                    RoutineSlotEntity(
                        scheduleId = schedId,
                        eventId = 1L,
                        title = "Math",
                        daysOfWeek = listOf(DayOfWeek.MONDAY),
                        startTime = LocalTime.of(9, 0),
                        endTime = LocalTime.of(10, 0),
                    ),
                ),
            )
            assertEquals(1, migratedDb.scheduleDao().getWithSlots(schedId)?.slots?.size)

            migratedDb.checklistDao().syncEventItems(1L, listOf(ChecklistItemEntity(eventId = 1L, title = "Notes", position = 0)))
            assertEquals(1, migratedDb.checklistDao().getItems(1L).size)
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }
}
