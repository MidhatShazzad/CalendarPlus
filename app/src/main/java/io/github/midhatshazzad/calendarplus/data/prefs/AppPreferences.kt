package io.github.midhatshazzad.calendarplus.data.prefs

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("calendar_plus_prefs", Context.MODE_PRIVATE)

    private val _agendaNotificationEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_AGENDA_NOTIFICATION, false),
    )
    val agendaNotificationEnabled: StateFlow<Boolean> = _agendaNotificationEnabled.asStateFlow()

    fun setAgendaNotificationEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_AGENDA_NOTIFICATION, enabled) }
        _agendaNotificationEnabled.value = enabled
    }

    fun isAgendaNotificationEnabled(): Boolean = prefs.getBoolean(KEY_AGENDA_NOTIFICATION, false)

    companion object {
        private const val KEY_AGENDA_NOTIFICATION = "agenda_notification_enabled"
    }
}
