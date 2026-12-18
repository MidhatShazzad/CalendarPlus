package io.github.midhatshazzad.calendarplus

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.github.midhatshazzad.calendarplus.core.notifications.NotificationChannels
import io.github.midhatshazzad.calendarplus.reminders.ReminderScheduler
import io.github.midhatshazzad.calendarplus.reminders.ReminderSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class CalendarPlusApp : Application() {

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.createAll(this)
        ReminderSyncWorker.enqueueDaily(this)
        appScope.launch {
            reminderScheduler.scheduleNext()
        }
    }
}
