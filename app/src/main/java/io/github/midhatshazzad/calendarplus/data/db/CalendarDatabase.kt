package io.github.midhatshazzad.calendarplus.data.db

import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

@Database(
    entities = [
        CalendarEntity::class,
        CategoryEntity::class,
        EventEntity::class,
        EventExceptionEntity::class,
        ReminderEntity::class,
        RoutineScheduleEntity::class,
        RoutineSlotEntity::class,
        ChecklistItemEntity::class,
        ChecklistItemStateEntity::class,
        ChecklistTemplateEntity::class,
        ChecklistTemplateItemEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
@ColumnTypeConverters(Converters::class)
abstract class CalendarDatabase : RoomDatabase() {
    abstract fun calendarDao(): CalendarDao
    abstract fun categoryDao(): CategoryDao
    abstract fun eventDao(): EventDao
    abstract fun reminderDao(): ReminderDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun checklistDao(): ChecklistDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE events ADD COLUMN colorArgb INTEGER DEFAULT NULL")
                connection.execSQL("ALTER TABLE event_exceptions ADD COLUMN overrideColorArgb INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reminders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `eventId` INTEGER NOT NULL,
                        `minutesBefore` INTEGER NOT NULL,
                        FOREIGN KEY(`eventId`) REFERENCES `events`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                connection.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_eventId` ON `reminders` (`eventId`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL("CREATE TABLE IF NOT EXISTS checklist_items (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, eventId INTEGER NOT NULL, title TEXT NOT NULL, position INTEGER NOT NULL, FOREIGN KEY(eventId) REFERENCES events(id) ON DELETE CASCADE)")
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_checklist_items_eventId ON checklist_items(eventId)")
                connection.execSQL("CREATE TABLE IF NOT EXISTS checklist_item_states (checklistItemId INTEGER NOT NULL, occurrenceStartLocal TEXT NOT NULL, isComplete INTEGER NOT NULL, PRIMARY KEY(checklistItemId, occurrenceStartLocal), FOREIGN KEY(checklistItemId) REFERENCES checklist_items(id) ON DELETE CASCADE)")
                connection.execSQL("CREATE TABLE IF NOT EXISTS checklist_templates (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL)")
                connection.execSQL("CREATE TABLE IF NOT EXISTS checklist_template_items (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, templateId INTEGER NOT NULL, title TEXT NOT NULL, position INTEGER NOT NULL, FOREIGN KEY(templateId) REFERENCES checklist_templates(id) ON DELETE CASCADE)")
                connection.execSQL("CREATE INDEX IF NOT EXISTS index_checklist_template_items_templateId ON checklist_template_items(templateId)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `routine_schedules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `startDate` TEXT NOT NULL,
                        `endDate` TEXT NOT NULL,
                        `colorArgb` INTEGER,
                        `isActive` INTEGER NOT NULL,
                        `createdAtUtcMillis` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `routine_slots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `scheduleId` INTEGER NOT NULL,
                        `eventId` INTEGER,
                        `title` TEXT NOT NULL,
                        `location` TEXT NOT NULL,
                        `daysOfWeek` TEXT NOT NULL,
                        `startTime` TEXT NOT NULL,
                        `endTime` TEXT NOT NULL,
                        `reminderMinutes` INTEGER,
                        FOREIGN KEY(`scheduleId`) REFERENCES `routine_schedules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`eventId`) REFERENCES `events`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent(),
                )
                connection.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_slots_scheduleId` ON `routine_slots` (`scheduleId`)")
                connection.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_slots_eventId` ON `routine_slots` (`eventId`)")
            }
        }
    }
}
