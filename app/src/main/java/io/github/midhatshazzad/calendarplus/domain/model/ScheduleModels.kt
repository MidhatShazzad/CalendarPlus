package io.github.midhatshazzad.calendarplus.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

enum class ScheduleKind(val label: String) {
    ACADEMIC("Classes / Academic"),
    WORK("Work Shifts"),
    FITNESS("Gym / Fitness"),
    ERRAND_PICKUP("Pickups / Routine"),
    CUSTOM("Custom Routine"),
}

data class RoutineSchedule(
    val id: Long = 0,
    val name: String,
    val kind: ScheduleKind,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val colorArgb: Long? = null,
    val isActive: Boolean = true,
    val createdAtUtcMillis: Long = 0L,
)

data class RoutineSlot(
    val id: Long = 0,
    val scheduleId: Long = 0,
    val eventId: Long? = null,
    val title: String,
    val location: String = "",
    val daysOfWeek: List<DayOfWeek>,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val reminderMinutes: Int? = null,
)
