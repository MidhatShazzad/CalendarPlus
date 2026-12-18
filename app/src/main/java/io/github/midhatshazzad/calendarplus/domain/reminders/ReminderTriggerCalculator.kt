package io.github.midhatshazzad.calendarplus.domain.reminders

import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import io.github.midhatshazzad.calendarplus.domain.model.Reminder
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class ScheduledReminderItem(
    val triggerMillis: Long,
    val eventId: Long,
    val occurrenceStartLocal: String,
    val title: String,
    val subtitle: String,
)

data class NextReminderBatch(
    val triggerMillis: Long,
    val items: List<ScheduledReminderItem>,
)

/**
 * Pure-Kotlin selector that computes upcoming reminder triggers and groups
 * simultaneous triggers so co-occurring alarms are never dropped.
 */
object ReminderTriggerCalculator {

    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun collectUpcoming(
        occurrences: List<Occurrence>,
        remindersByEvent: Map<Long, List<Reminder>>,
        afterMillis: Long,
        zone: ZoneId,
    ): List<ScheduledReminderItem> {
        val candidates = mutableListOf<ScheduledReminderItem>()
        for (occ in occurrences) {
            val eventReminders = remindersByEvent[occ.eventId].orEmpty()
            if (eventReminders.isEmpty()) continue

            val occStartZoned = occ.startZoned ?: occ.startDate?.atStartOfDay()?.atZone(zone) ?: continue
            val occStartMillis = occStartZoned.toInstant().toEpochMilli()
            val subtitle = if (occ.isAllDay) {
                "All-day event"
            } else {
                "Starts at ${occStartZoned.format(timeFormatter)}"
            }

            for (rem in eventReminders) {
                val triggerMillis = occStartMillis - rem.minutesBefore * 60_000L
                if (triggerMillis > afterMillis) {
                    candidates += ScheduledReminderItem(
                        triggerMillis = triggerMillis,
                        eventId = occ.eventId,
                        occurrenceStartLocal = occ.originalStartLocal.toString(),
                        title = occ.title,
                        subtitle = subtitle,
                    )
                }
            }
        }
        return candidates.sortedBy { it.triggerMillis }
    }

    fun selectNextBatch(
        occurrences: List<Occurrence>,
        remindersByEvent: Map<Long, List<Reminder>>,
        nowMillis: Long,
        zone: ZoneId,
    ): NextReminderBatch? {
        val upcoming = collectUpcoming(occurrences, remindersByEvent, nowMillis, zone)
        val firstTrigger = upcoming.firstOrNull()?.triggerMillis ?: return null
        val batch = upcoming
            .takeWhile { it.triggerMillis == firstTrigger }
            .distinctBy { it.eventId to it.occurrenceStartLocal }
        return NextReminderBatch(triggerMillis = firstTrigger, items = batch)
    }
}
