package io.github.midhatshazzad.calendarplus.widget

import androidx.glance.appwidget.SizeMode

/**
 * The tall picker entry is a dedicated provider so launchers can offer it separately
 * from the compact widget and initialize it at its two-row size.
 */
class WeeklyCalendarWidget : CalendarWidget() {
    override val sizeMode: SizeMode = SizeMode.Single
}
