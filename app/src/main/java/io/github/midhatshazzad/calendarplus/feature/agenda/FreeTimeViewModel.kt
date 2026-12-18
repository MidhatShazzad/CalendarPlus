package io.github.midhatshazzad.calendarplus.feature.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.midhatshazzad.calendarplus.core.time.DateTicker
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.domain.freetime.FreeTimeFinder
import io.github.midhatshazzad.calendarplus.domain.freetime.FreeTimeSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

data class FreeTimeDay(
    val date: LocalDate,
    val slots: List<FreeTimeSlot>,
)

@HiltViewModel
class FreeTimeViewModel @Inject constructor(
    repository: CalendarRepository,
    dateTicker: DateTicker,
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val days: StateFlow<List<FreeTimeDay>> = dateTicker.currentDate
        .flatMapLatest { today ->
            repository.observeOccurrences(today, today.plusDays(6))
                .map { occurrences ->
                    (0L..6L).map { offset ->
                        val date = today.plusDays(offset)
                        FreeTimeDay(
                            date = date,
                            slots = FreeTimeFinder.find(date, occurrences),
                        )
                    }
                }
                .flowOn(Dispatchers.Default)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
