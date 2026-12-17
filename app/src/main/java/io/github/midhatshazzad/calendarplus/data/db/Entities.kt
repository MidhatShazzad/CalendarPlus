package io.github.midhatshazzad.calendarplus.data.db

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.midhatshazzad.calendarplus.domain.model.EventType
import io.github.midhatshazzad.calendarplus.domain.model.ScheduleKind
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@Entity(tableName = "calendars")
data class CalendarEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Long,
    val isVisible: Boolean = true,
    val isDefault: Boolean = false,
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Long,
    val iconKey: String? = null,
)

@Entity(
    tableName = "events",
    foreignKeys = [
        ForeignKey(
            entity = CalendarEntity::class,
            parentColumns = ["id"],
            childColumns = ["calendarId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("calendarId"),
        Index("categoryId"),
        Index("startUtcMillis", "endUtcMillis"),
        Index("startDate", "endDate"),
        Index("rrule", "recurrenceEndUtcMillis"),
    ],
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val calendarId: Long,
    val categoryId: Long? = null,
    val title: String,
    val description: String = "",
    val location: String = "",
    val eventType: EventType = EventType.STANDARD,
    val isAllDay: Boolean = false,
    val startLocal: LocalDateTime? = null,
    val endLocal: LocalDateTime? = null,
    val zoneId: ZoneId? = null,
    val startUtcMillis: Long? = null,
    val endUtcMillis: Long? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val rrule: String? = null,
    val durationMinutes: Long? = null,
    val recurrenceEndUtcMillis: Long? = null,
    val colorArgb: Long? = null,
    val createdAtUtcMillis: Long = 0L,
    val updatedAtUtcMillis: Long = 0L,
)

@Entity(
    tableName = "event_exceptions",
    foreignKeys = [
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["overrideCategoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["eventId", "originalStartLocal"], unique = true),
        Index("overrideCategoryId"),
    ],
)
data class EventExceptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("eventId"),
    ],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val minutesBefore: Int,
)

@Entity(
    tableName = "checklist_items",
    foreignKeys = [ForeignKey(entity = EventEntity::class, parentColumns = ["id"], childColumns = ["eventId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("eventId")],
)
data class ChecklistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val title: String,
    val position: Int,
)

@Entity(
    tableName = "checklist_item_states",
    primaryKeys = ["checklistItemId", "occurrenceStartLocal"],
    foreignKeys = [ForeignKey(entity = ChecklistItemEntity::class, parentColumns = ["id"], childColumns = ["checklistItemId"], onDelete = ForeignKey.CASCADE)],
)
data class ChecklistItemStateEntity(
    val checklistItemId: Long,
    val occurrenceStartLocal: String,
    val isComplete: Boolean,
)

@Entity(tableName = "checklist_templates")
data class ChecklistTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(
    tableName = "checklist_template_items",
    foreignKeys = [ForeignKey(entity = ChecklistTemplateEntity::class, parentColumns = ["id"], childColumns = ["templateId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("templateId")],
)
data class ChecklistTemplateItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: Long,
    val title: String,
    val position: Int,
)

@Entity(tableName = "routine_schedules")
data class RoutineScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: ScheduleKind,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val colorArgb: Long? = null,
    val isActive: Boolean = true,
    val createdAtUtcMillis: Long = 0L,
)

@Entity(
    tableName = "routine_slots",
    foreignKeys = [
        ForeignKey(
            entity = RoutineScheduleEntity::class,
            parentColumns = ["id"],
            childColumns = ["scheduleId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("scheduleId"),
        Index("eventId"),
    ],
)
data class RoutineSlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scheduleId: Long,
    val eventId: Long? = null,
    val title: String,
    val location: String = "",
    val daysOfWeek: List<DayOfWeek>,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val reminderMinutes: Int? = null,
)
