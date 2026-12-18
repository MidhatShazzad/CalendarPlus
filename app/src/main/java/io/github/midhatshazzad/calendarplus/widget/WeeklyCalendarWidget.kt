package io.github.midhatshazzad.calendarplus.widget

import androidx.compose.ui.unit.DpSize
import androidx.glance.appwidget.SizeMode

/**
 * The tall picker entry is a dedicated provider so launchers can offer it separately
 * from the compact widget and always render the weekly layout.
 */
class WeeklyCalendarWidget : CalendarWidget() {
    override val sizeMode: SizeMode = SizeMode.Single
    override fun isCompactLayout(size: DpSize): Boolean = false
}
