package io.github.midhatshazzad.calendarplus.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.midhatshazzad.calendarplus.core.time.DateTicker
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.domain.model.EventType
import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class AnnualEventCountdown(
    val occurrence: Occurrence,
    val daysRemaining: Long,
)

@HiltViewModel
class AnnualEventsViewModel @Inject constructor(
    repository: CalendarRepository,
    dateTicker: DateTicker,
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val countdowns: StateFlow<List<AnnualEventCountdown>> =
        dateTicker.currentDate.flatMapLatest { today ->
            // Exclusive of today+1 year so an event happening today does not appear twice.
            val rangeEnd = today.plusYears(1).minusDays(1)
            repository.observeOccurrences(today, rangeEnd)
                .map { occurrences ->
                    occurrences
                        .filter { it.eventType == EventType.BIRTHDAY || it.eventType == EventType.ANNIVERSARY }
                        .mapNotNull { occurrence ->
                            val date = occurrence.startDate ?: occurrence.startZoned?.toLocalDate()
                            date?.let { AnnualEventCountdown(occurrence, ChronoUnit.DAYS.between(today, it)) }
                        }
                        .sortedBy { it.daysRemaining }
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
