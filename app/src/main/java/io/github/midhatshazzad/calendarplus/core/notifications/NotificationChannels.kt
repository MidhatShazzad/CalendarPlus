package io.github.midhatshazzad.calendarplus.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object NotificationChannels {
    const val REMINDERS_CHANNEL_ID = "event_reminders"
    const val AGENDA_CHANNEL_ID = "daily_agenda"

    fun createAll(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val remindersChannel = NotificationChannel(
            REMINDERS_CHANNEL_ID,
            "Event Reminders",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Alerts for upcoming calendar events"
        }

        val agendaChannel = NotificationChannel(
            AGENDA_CHANNEL_ID,
            "Daily Agenda",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Persistent summary of today's upcoming events"
            setShowBadge(false)
        }

        manager.createNotificationChannel(remindersChannel)
        manager.createNotificationChannel(agendaChannel)
    }
}
