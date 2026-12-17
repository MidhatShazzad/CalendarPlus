package io.github.midhatshazzad.calendarplus.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.midhatshazzad.calendarplus.data.repo.RoutineScheduleDetails
import io.github.midhatshazzad.calendarplus.data.repo.ScheduleRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlannerViewModel @Inject constructor(
    private val scheduleRepository: ScheduleRepository,
) : ViewModel() {

    val schedules: StateFlow<List<RoutineScheduleDetails>> = scheduleRepository.observeSchedules()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    fun toggleActive(details: RoutineScheduleDetails) {
        viewModelScope.launch {
            scheduleRepository.saveScheduleAndGenerateEvents(
                schedule = details.schedule.copy(isActive = !details.schedule.isActive),
                slots = details.slots,
            )
        }
    }

    fun deleteSchedule(scheduleId: Long) {
        viewModelScope.launch {
            scheduleRepository.deleteSchedule(scheduleId)
        }
    }
}
