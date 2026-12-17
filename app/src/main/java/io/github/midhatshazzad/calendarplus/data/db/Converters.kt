package io.github.midhatshazzad.calendarplus.data.db

import androidx.room3.ColumnTypeConverter
import io.github.midhatshazzad.calendarplus.domain.model.EventType
import io.github.midhatshazzad.calendarplus.domain.model.ScheduleKind
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class Converters {

    @ColumnTypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @ColumnTypeConverter
    fun toLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @ColumnTypeConverter
    fun fromLocalTime(value: LocalTime?): String? = value?.toString()

    @ColumnTypeConverter
    fun toLocalTime(value: String?): LocalTime? = value?.let(LocalTime::parse)

    @ColumnTypeConverter
    fun fromLocalDateTime(value: LocalDateTime?): String? = value?.toString()

    @ColumnTypeConverter
    fun toLocalDateTime(value: String?): LocalDateTime? = value?.let(LocalDateTime::parse)

    @ColumnTypeConverter
    fun fromZoneId(value: ZoneId?): String? = value?.id

    @ColumnTypeConverter
    fun toZoneId(value: String?): ZoneId? = value?.let(ZoneId::of)

    @ColumnTypeConverter
    fun fromEventType(value: EventType): String = value.name

    @ColumnTypeConverter
    fun toEventType(value: String): EventType = EventType.valueOf(value)

    @ColumnTypeConverter
    fun fromScheduleKind(value: ScheduleKind): String = value.name

    @ColumnTypeConverter
    fun toScheduleKind(value: String): ScheduleKind = ScheduleKind.valueOf(value)

    @ColumnTypeConverter
    fun fromDayOfWeekList(value: List<DayOfWeek>): String =
        value.joinToString(",") { it.name }

    @ColumnTypeConverter
    fun toDayOfWeekList(value: String): List<DayOfWeek> =
        if (value.isBlank()) emptyList() else value.split(",").map(DayOfWeek::valueOf)
}
