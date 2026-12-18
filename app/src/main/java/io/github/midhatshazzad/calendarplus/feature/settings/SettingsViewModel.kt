package io.github.midhatshazzad.calendarplus.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.midhatshazzad.calendarplus.data.prefs.AppPreferences
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.domain.model.Category
import io.github.midhatshazzad.calendarplus.reminders.AgendaNotificationManager
import io.github.midhatshazzad.calendarplus.reminders.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: CalendarRepository,
    private val preferences: AppPreferences,
    private val reminderScheduler: ReminderScheduler,
    private val agendaNotificationManager: AgendaNotificationManager,
) : ViewModel() {

    val categories: StateFlow<List<Category>> = repository.observeCategories()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val agendaNotificationEnabled: StateFlow<Boolean> = preferences.agendaNotificationEnabled

    fun hasNotificationPermission(): Boolean = agendaNotificationManager.hasNotificationPermission()

    fun setAgendaNotificationEnabled(enabled: Boolean) {
        preferences.setAgendaNotificationEnabled(enabled)
        viewModelScope.launch {
            reminderScheduler.scheduleNext()
        }
    }

    fun addCategory(name: String, colorArgb: Long) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.saveCategory(Category(name = name.trim(), colorArgb = colorArgb))
        }
    }

    fun updateCategory(category: Category, name: String, colorArgb: Long) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.updateCategory(category.copy(name = name.trim(), colorArgb = colorArgb))
            reminderScheduler.scheduleNext()
        }
    }

    fun deleteCategory(categoryId: Long) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
            reminderScheduler.scheduleNext()
        }
    }
}
