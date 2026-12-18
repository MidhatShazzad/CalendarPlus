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
                    val triggerMillis = intent.getLongExtra(EXTRA_TRIGGER_MILLIS, -1L)
                    val eventIds = intent.getLongArrayExtra(EXTRA_EVENT_IDS) ?: LongArray(0)
                    val occStarts = intent.getStringArrayExtra(EXTRA_OCCURRENCE_STARTS) ?: emptyArray()
                    val titles = intent.getStringArrayExtra(EXTRA_TITLES) ?: emptyArray()
                    val subtitles = intent.getStringArrayExtra(EXTRA_SUBTITLES) ?: emptyArray()

                    val delivered = mutableSetOf<Pair<Long, String>>()
                    for (i in eventIds.indices) {
                        val eventId = eventIds[i]
                        val occStart = occStarts.getOrNull(i).orEmpty()
                        val title = titles.getOrNull(i).orEmpty()
                        val subtitle = subtitles.getOrNull(i).orEmpty()
                        if (eventId > 0L && title.isNotBlank()) {
                            agendaNotificationManager.showReminderNotification(
                                eventId = eventId,
                                occurrenceStartLocal = occStart,
                                title = title,
                                subtitle = subtitle,
                            )
                            delivered += eventId to occStart
                        }
                    }

                    if (triggerMillis > 0L) {
                        scheduler.deliverDueBetween(
                            afterMillis = triggerMillis,
                            upToMillis = System.currentTimeMillis(),
                            excludeKeys = delivered,
                        )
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
        const val EXTRA_TRIGGER_MILLIS = "extra_trigger_millis"
        const val EXTRA_EVENT_IDS = "extra_event_ids"
        const val EXTRA_OCCURRENCE_STARTS = "extra_occurrence_starts"
        const val EXTRA_TITLES = "extra_titles"
        const val EXTRA_SUBTITLES = "extra_subtitles"
    }
}
