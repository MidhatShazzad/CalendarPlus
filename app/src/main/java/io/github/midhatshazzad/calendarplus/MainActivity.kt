package io.github.midhatshazzad.calendarplus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import io.github.midhatshazzad.calendarplus.core.ui.theme.CalendarPlusTheme
import io.github.midhatshazzad.calendarplus.navigation.CalendarPlusNav
import io.github.midhatshazzad.calendarplus.navigation.EventDeepLink
import io.github.midhatshazzad.calendarplus.reminders.AgendaNotificationManager

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var pendingDeepLink by mutableStateOf<EventDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            CalendarPlusTheme {
                CalendarPlusNav(
                    pendingDeepLink = pendingDeepLink,
                    onDeepLinkConsumed = { pendingDeepLink = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val eventId = intent?.getLongExtra(AgendaNotificationManager.EXTRA_EVENT_ID, -1L) ?: -1L
        if (eventId > 0L) {
            val occStart = intent?.getStringExtra(AgendaNotificationManager.EXTRA_OCCURRENCE_START).orEmpty()
            pendingDeepLink = EventDeepLink(eventId = eventId, occurrenceStart = occStart)
            intent?.removeExtra(AgendaNotificationManager.EXTRA_EVENT_ID)
            intent?.removeExtra(AgendaNotificationManager.EXTRA_OCCURRENCE_START)
        }
    }
}
