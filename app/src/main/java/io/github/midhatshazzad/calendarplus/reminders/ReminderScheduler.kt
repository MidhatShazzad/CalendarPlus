package io.github.midhatshazzad.calendarplus.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.midhatshazzad.calendarplus.data.prefs.AppPreferences
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.widget.WidgetUpdater
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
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
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    suspend fun scheduleNext() {
        agendaNotificationManager.refresh()
        widgetUpdater.updateAll()

        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val now = ZonedDateTime.now()
        val nowMillis = now.toInstant().toEpochMilli()
        val today = now.toLocalDate()
        val occurrences = repository.getOccurrencesOnce(today, today.plusDays(14))

        // 1. Arm soonest upcoming reminder
        val remindersByEvent = repository.getAllReminders().groupBy { it.eventId }
        var nextReminderTriggerMillis: Long? = null
        var nextReminderEventId: Long = -1L
        var nextReminderTitle = ""
        var nextReminderSubtitle = ""

        val zone = ZoneId.systemDefault()
        for (occ in occurrences) {
            val eventReminders = remindersByEvent[occ.eventId].orEmpty()
            if (eventReminders.isEmpty()) continue

            val occStartZoned = occ.startZoned ?: occ.startDate?.atStartOfDay()?.atZone(zone) ?: continue
            val occStartMillis = occStartZoned.toInstant().toEpochMilli()

            for (rem in eventReminders) {
                val triggerMillis = occStartMillis - rem.minutesBefore * 60_000L
                if (triggerMillis > nowMillis && (nextReminderTriggerMillis == null || triggerMillis < nextReminderTriggerMillis)) {
                    nextReminderTriggerMillis = triggerMillis
                    nextReminderEventId = occ.eventId
                    nextReminderTitle = occ.title
                    nextReminderSubtitle = if (occ.isAllDay) {
                        "All-day event"
                    } else {
                        "Starts at ${occStartZoned.format(timeFormatter)}"
                    }
                }
            }
        }

        val reminderIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_REMINDER
            putExtra(ReminderReceiver.EXTRA_EVENT_ID, nextReminderEventId)
            putExtra(ReminderReceiver.EXTRA_TITLE, nextReminderTitle)
            putExtra(ReminderReceiver.EXTRA_SUBTITLE, nextReminderSubtitle)
        }
        val reminderPi = PendingIntent.getBroadcast(
            context,
            REQ_REMINDER,
            reminderIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (nextReminderTriggerMillis != null) {
            armExactOrIdle(alarmManager, nextReminderTriggerMillis, reminderPi)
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
