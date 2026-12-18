package io.github.midhatshazzad.calendarplus.data.db

import io.github.midhatshazzad.calendarplus.domain.model.Calendar
import io.github.midhatshazzad.calendarplus.domain.model.Category
import io.github.midhatshazzad.calendarplus.domain.model.ChecklistItem
import io.github.midhatshazzad.calendarplus.domain.model.ChecklistTemplate
import io.github.midhatshazzad.calendarplus.domain.model.Event
import io.github.midhatshazzad.calendarplus.domain.model.EventException
import io.github.midhatshazzad.calendarplus.domain.model.Reminder
import io.github.midhatshazzad.calendarplus.domain.model.RoutineSchedule
import io.github.midhatshazzad.calendarplus.domain.model.RoutineSlot

fun CalendarEntity.toDomain() = Calendar(
    id = id,
    name = name,
    colorArgb = colorArgb,
    isVisible = isVisible,
    isDefault = isDefault,
)

fun Calendar.toEntity() = CalendarEntity(
    id = id,
    name = name,
    colorArgb = colorArgb,
    isVisible = isVisible,
    isDefault = isDefault,
)

fun CategoryEntity.toDomain() = Category(
    id = id,
    name = name,
    colorArgb = colorArgb,
    iconKey = iconKey,
)

fun Category.toEntity() = CategoryEntity(
    id = id,
    name = name,
    colorArgb = colorArgb,
    iconKey = iconKey,
)

fun EventEntity.toDomain() = Event(
    id = id,
    calendarId = calendarId,
    categoryId = categoryId,
    title = title,
    description = description,
    location = location,
    eventType = eventType,
    isAllDay = isAllDay,
    startLocal = startLocal,
    endLocal = endLocal,
    zoneId = zoneId,
    startUtcMillis = startUtcMillis,
    endUtcMillis = endUtcMillis,
    startDate = startDate,
    endDate = endDate,
    rrule = rrule,
    durationMinutes = durationMinutes,
    recurrenceEndUtcMillis = recurrenceEndUtcMillis,
    colorArgb = colorArgb,
    createdAtUtcMillis = createdAtUtcMillis,
    updatedAtUtcMillis = updatedAtUtcMillis,
)

fun Event.toEntity() = EventEntity(
    id = id,
    calendarId = calendarId,
    categoryId = categoryId,
    title = title,
    description = description,
    location = location,
    eventType = eventType,
    isAllDay = isAllDay,
    startLocal = startLocal,
    endLocal = endLocal,
    zoneId = zoneId,
    startUtcMillis = startUtcMillis,
    endUtcMillis = endUtcMillis,
    startDate = startDate,
    endDate = endDate,
    rrule = rrule,
    durationMinutes = durationMinutes,
    recurrenceEndUtcMillis = recurrenceEndUtcMillis,
    colorArgb = colorArgb,
    createdAtUtcMillis = createdAtUtcMillis,
    updatedAtUtcMillis = updatedAtUtcMillis,
)

fun EventExceptionEntity.toDomain() = EventException(
    id = id,
    eventId = eventId,
    originalStartLocal = originalStartLocal,
    isCancelled = isCancelled,
    overrideTitle = overrideTitle,
    overrideDescription = overrideDescription,
    overrideLocation = overrideLocation,
    overrideStartLocal = overrideStartLocal,
    overrideEndLocal = overrideEndLocal,
    overrideStartDate = overrideStartDate,
    overrideEndDate = overrideEndDate,
    overrideZoneId = overrideZoneId,
    overrideCategoryId = overrideCategoryId,
    overrideColorArgb = overrideColorArgb,
)

fun EventException.toEntity() = EventExceptionEntity(
    id = id,
    eventId = eventId,
    originalStartLocal = originalStartLocal,
    isCancelled = isCancelled,
    overrideTitle = overrideTitle,
    overrideDescription = overrideDescription,
    overrideLocation = overrideLocation,
    overrideStartLocal = overrideStartLocal,
    overrideEndLocal = overrideEndLocal,
    overrideStartDate = overrideStartDate,
    overrideEndDate = overrideEndDate,
    overrideZoneId = overrideZoneId,
    overrideCategoryId = overrideCategoryId,
    overrideColorArgb = overrideColorArgb,
)

fun ReminderEntity.toDomain() = Reminder(
    id = id,
    eventId = eventId,
    minutesBefore = minutesBefore,
)

fun Reminder.toEntity() = ReminderEntity(
    id = id,
    eventId = eventId,
    minutesBefore = minutesBefore,
)

fun RoutineScheduleEntity.toDomain() = RoutineSchedule(
    id = id,
    name = name,
    kind = kind,
    startDate = startDate,
    endDate = endDate,
    colorArgb = colorArgb,
    isActive = isActive,
    createdAtUtcMillis = createdAtUtcMillis,
)

fun RoutineSchedule.toEntity() = RoutineScheduleEntity(
    id = id,
    name = name,
    kind = kind,
    startDate = startDate,
    endDate = endDate,
    colorArgb = colorArgb,
    isActive = isActive,
    createdAtUtcMillis = createdAtUtcMillis,
)

fun RoutineSlotEntity.toDomain() = RoutineSlot(
    id = id,
    scheduleId = scheduleId,
    eventId = eventId,
    title = title,
    location = location,
    daysOfWeek = daysOfWeek,
    startTime = startTime,
    endTime = endTime,
    reminderMinutes = reminderMinutes,
)

fun RoutineSlot.toEntity() = RoutineSlotEntity(
    id = id,
    scheduleId = scheduleId,
    eventId = eventId,
    title = title,
    location = location,
    daysOfWeek = daysOfWeek,
    startTime = startTime,
    endTime = endTime,
    reminderMinutes = reminderMinutes,
)

fun ChecklistItemEntity.toDomain() = ChecklistItem(
    id = id,
    eventId = eventId,
    title = title,
    position = position,
)

fun ChecklistItem.toEntity() = ChecklistItemEntity(
    id = id,
    eventId = eventId,
    title = title,
    position = position,
)

fun ChecklistTemplateEntity.toDomain() = ChecklistTemplate(
    id = id,
    name = name,
)

fun ChecklistTemplate.toEntity() = ChecklistTemplateEntity(
    id = id,
    name = name,
)
