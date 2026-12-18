package io.github.midhatshazzad.calendarplus.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetUpdater @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    suspend fun hasWidgets(): Boolean {
        val manager = GlanceAppWidgetManager(context)
        return manager.getGlanceIds(CalendarWidget::class.java).isNotEmpty() ||
            manager.getGlanceIds(WeeklyCalendarWidget::class.java).isNotEmpty()
    }

    suspend fun updateAll() {
        val manager = GlanceAppWidgetManager(context)
        if (manager.getGlanceIds(CalendarWidget::class.java).isNotEmpty()) {
            CalendarWidget().updateAll(context)
        }
        if (manager.getGlanceIds(WeeklyCalendarWidget::class.java).isNotEmpty()) {
            WeeklyCalendarWidget().updateAll(context)
        }
    }
}
