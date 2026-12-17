package io.github.midhatshazzad.calendarplus.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {

    @Inject
    lateinit var scheduler: ReminderScheduler

    @Inject
    lateinit var agendaNotificationManager: AgendaNotificationManager

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                if (intent.action == ACTION_TRIGGER_REMINDER) {
                    val eventId = intent.getLongExtra(EXTRA_EVENT_ID, -1L)
                    val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                    val subtitle = intent.getStringExtra(EXTRA_SUBTITLE).orEmpty()
                    if (eventId > 0L && title.isNotBlank()) {
                        agendaNotificationManager.showReminderNotification(eventId, title, subtitle)
                    }
                }
                scheduler.scheduleNext()
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_REMINDER = "io.github.midhatshazzad.calendarplus.ACTION_TRIGGER_REMINDER"
        const val ACTION_UPDATE_AGENDA = "io.github.midhatshazzad.calendarplus.ACTION_UPDATE_AGENDA"
        const val EXTRA_EVENT_ID = "extra_event_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBTITLE = "extra_subtitle"
    }
}
