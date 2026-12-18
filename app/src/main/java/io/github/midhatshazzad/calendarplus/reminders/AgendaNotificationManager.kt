package io.github.midhatshazzad.calendarplus.reminders

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.midhatshazzad.calendarplus.MainActivity
import io.github.midhatshazzad.calendarplus.R
import io.github.midhatshazzad.calendarplus.core.notifications.NotificationChannels
import io.github.midhatshazzad.calendarplus.data.prefs.AppPreferences
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AgendaNotificationManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: CalendarRepository,
    private val preferences: AppPreferences,
) {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    suspend fun refresh() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!preferences.isAgendaNotificationEnabled() || !hasNotificationPermission()) {
            manager.cancel(AGENDA_NOTIFICATION_ID)
            return
        }

        val today = LocalDate.now()
        val now = ZonedDateTime.now()
        val occurrences = repository.getOccurrencesOnce(today, today)

        val upcoming = occurrences.filter { occ ->
            occ.isAllDay || occ.endZoned?.isAfter(now) == true
        }

        val title = when (upcoming.size) {
            0 -> "No more events today"
            1 -> "1 event today"
            else -> "${upcoming.size} events today"
        }

        val body = if (upcoming.isEmpty()) {
            "Your schedule is clear for the rest of the day."
        } else {
            upcoming.take(3).joinToString(" · ") { occ ->
                val prefix = if (occ.isAllDay) "All day" else occ.startZoned?.format(timeFormatter).orEmpty()
                "$prefix ${occ.title}"
            }
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.AGENDA_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_calendar)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .build()

        manager.notify(AGENDA_NOTIFICATION_ID, notification)
    }

    fun showReminderNotification(
        eventId: Long,
        occurrenceStartLocal: String,
        title: String,
        subtitle: String,
    ) {
        if (!hasNotificationPermission()) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_EVENT_ID, eventId)
            putExtra(EXTRA_OCCURRENCE_START, occurrenceStartLocal)
        }
        val notifKey = (eventId.toString() + "|" + occurrenceStartLocal).hashCode() and 0x0FFFFFFF
        val contentIntent = PendingIntent.getActivity(
            context,
            notifKey,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.REMINDERS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_calendar)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        manager.notify(REMINDER_NOTIFICATION_BASE_ID + notifKey, notification)
    }

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        const val EXTRA_EVENT_ID = "extra_open_event_id"
        const val EXTRA_OCCURRENCE_START = "extra_open_occurrence_start"
        private const val AGENDA_NOTIFICATION_ID = 1001
        private const val REMINDER_NOTIFICATION_BASE_ID = 10_000
    }
}
