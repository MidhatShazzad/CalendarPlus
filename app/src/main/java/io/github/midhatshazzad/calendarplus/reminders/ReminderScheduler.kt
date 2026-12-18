package io.github.midhatshazzad.calendarplus.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.midhatshazzad.calendarplus.data.prefs.AppPreferences
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.domain.reminders.ReminderTriggerCalculator
import io.github.midhatshazzad.calendarplus.widget.WidgetUpdater
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: CalendarRepository,
    private val preferences: AppPreferences,
    private val agendaNotificationManager: AgendaNotificationManager,
    private val widgetUpdater: WidgetUpdater,
) {

    suspend fun scheduleNext() {
        agendaNotificationManager.refresh()
        widgetUpdater.updateAll()

        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val now = ZonedDateTime.now()
        val nowMillis = now.toInstant().toEpochMilli()
        val today = now.toLocalDate()
        val zone = ZoneId.systemDefault()
        val occurrences = repository.getOccurrencesOnce(today, today.plusDays(14))

        // 1. Arm soonest upcoming reminder batch (all events sharing the earliest trigger timestamp)
        val remindersByEvent = repository.getAllReminders().groupBy { it.eventId }
        val nextBatch = ReminderTriggerCalculator.selectNextBatch(
            occurrences = occurrences,
            remindersByEvent = remindersByEvent,
            nowMillis = nowMillis,
            zone = zone,
        )

        val reminderIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_REMINDER
            if (nextBatch != null) {
                putExtra(ReminderReceiver.EXTRA_TRIGGER_MILLIS, nextBatch.triggerMillis)
                putExtra(ReminderReceiver.EXTRA_EVENT_IDS, nextBatch.items.map { it.eventId }.toLongArray())
                putExtra(
                    ReminderReceiver.EXTRA_OCCURRENCE_STARTS,
                    nextBatch.items.map { it.occurrenceStartLocal }.toTypedArray(),
                )
                putExtra(ReminderReceiver.EXTRA_TITLES, nextBatch.items.map { it.title }.toTypedArray())
                putExtra(ReminderReceiver.EXTRA_SUBTITLES, nextBatch.items.map { it.subtitle }.toTypedArray())
            }
        }
        val reminderPi = PendingIntent.getBroadcast(
            context,
            REQ_REMINDER,
            reminderIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (nextBatch != null) {
            armExactOrIdle(alarmManager, nextBatch.triggerMillis, reminderPi)
        } else {
            alarmManager.cancel(reminderPi)
        }

        // 2. Arm next agenda boundary (next event start/end today or midnight)
        val agendaIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_UPDATE_AGENDA
        }
        val agendaPi = PendingIntent.getBroadcast(
            context,
            REQ_AGENDA,
            agendaIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (preferences.isAgendaNotificationEnabled() || widgetUpdater.hasWidgets()) {
            val midnightMillis = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val boundaryCandidates = buildList {
                add(midnightMillis)
                for (occ in occurrences) {
                    occ.startZoned?.toInstant()?.toEpochMilli()?.takeIf { it > nowMillis && it < midnightMillis }?.let(::add)
                    occ.endZoned?.toInstant()?.toEpochMilli()?.takeIf { it > nowMillis && it < midnightMillis }?.let(::add)
                }
            }
            val nextBoundary = boundaryCandidates.minOrNull()
            if (nextBoundary != null) {
                armExactOrIdle(alarmManager, nextBoundary, agendaPi)
            }
        } else {
            alarmManager.cancel(agendaPi)
        }
    }

    suspend fun deliverDueBetween(afterMillis: Long, upToMillis: Long, excludeKeys: Set<Pair<Long, String>>) {
        if (upToMillis <= afterMillis) return
        val today = ZonedDateTime.now().toLocalDate()
        val zone = ZoneId.systemDefault()
        val occurrences = repository.getOccurrencesOnce(today.minusDays(1), today.plusDays(14))
        val remindersByEvent = repository.getAllReminders().groupBy { it.eventId }
        val missed = ReminderTriggerCalculator.collectUpcoming(
            occurrences = occurrences,
            remindersByEvent = remindersByEvent,
            afterMillis = afterMillis,
            zone = zone,
        ).filter { it.triggerMillis <= upToMillis && (it.eventId to it.occurrenceStartLocal) !in excludeKeys }

        missed.distinctBy { it.eventId to it.occurrenceStartLocal }.forEach { item ->
            agendaNotificationManager.showReminderNotification(
                eventId = item.eventId,
                occurrenceStartLocal = item.occurrenceStartLocal,
                title = item.title,
                subtitle = item.subtitle,
            )
        }
    }

    private fun armExactOrIdle(alarmManager: AlarmManager, triggerAtMillis: Long, pendingIntent: PendingIntent) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    companion object {
        private const val REQ_REMINDER = 2001
        private const val REQ_AGENDA = 2002
    }
}
