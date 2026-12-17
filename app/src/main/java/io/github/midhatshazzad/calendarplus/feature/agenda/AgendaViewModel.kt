package io.github.midhatshazzad.calendarplus.feature.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.domain.model.Category
import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

data class AgendaUiState(
    val groupedOccurrences: Map<LocalDate, List<Occurrence>> = emptyMap(),
    val categoriesById: Map<Long, Category> = emptyMap(),
)

@HiltViewModel
class AgendaViewModel @Inject constructor(
    repository: CalendarRepository,
) : ViewModel() {

    private val today = LocalDate.now()
    private val end = today.plusDays(30)

    val uiState: StateFlow<AgendaUiState> = combine(
        repository.observeOccurrences(today, end),
        repository.observeCategories(),
    ) { occurrences, categories ->
        val grouped = linkedMapOf<LocalDate, MutableList<Occurrence>>()
        for (occ in occurrences) {
            val d = occ.startDate ?: occ.startZoned?.toLocalDate() ?: continue
            if (!d.isBefore(today) && !d.isAfter(end)) {
                grouped.getOrPut(d) { mutableListOf() }.add(occ)
            }
        }
        AgendaUiState(
            groupedOccurrences = grouped,
            categoriesById = categories.associateBy { it.id },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AgendaUiState(),
    )
}
