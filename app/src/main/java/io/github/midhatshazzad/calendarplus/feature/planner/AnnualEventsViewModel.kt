package io.github.midhatshazzad.calendarplus.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.domain.model.EventType
import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class AnnualEventCountdown(
    val occurrence: Occurrence,
    val daysRemaining: Long,
)

@HiltViewModel
class AnnualEventsViewModel @Inject constructor(
    repository: CalendarRepository,
) : ViewModel() {
    private val today = LocalDate.now()

    val countdowns: StateFlow<List<AnnualEventCountdown>> =
        repository.observeOccurrences(today, today.plusDays(366))
            .map { occurrences ->
                occurrences
                    .filter { it.eventType == EventType.BIRTHDAY || it.eventType == EventType.ANNIVERSARY }
                    .mapNotNull { occurrence ->
                        val date = occurrence.startDate ?: occurrence.startZoned?.toLocalDate()
                        date?.let { AnnualEventCountdown(occurrence, ChronoUnit.DAYS.between(today, it)) }
                    }
                    .sortedBy { it.daysRemaining }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
