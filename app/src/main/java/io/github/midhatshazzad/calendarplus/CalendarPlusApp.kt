package io.github.midhatshazzad.calendarplus

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.github.midhatshazzad.calendarplus.core.notifications.NotificationChannels
import io.github.midhatshazzad.calendarplus.reminders.ReminderSyncWorker

@HiltAndroidApp
class CalendarPlusApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationChannels.createAll(this)
        ReminderSyncWorker.enqueueDaily(this)
    }
}
