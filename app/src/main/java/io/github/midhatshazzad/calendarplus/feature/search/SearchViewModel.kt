package io.github.midhatshazzad.calendarplus.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.domain.model.Category
import io.github.midhatshazzad.calendarplus.domain.model.Event
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val results: List<Event> = emptyList(),
    val categoriesById: Map<Long, Category> = emptyMap(),
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: CalendarRepository,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    private val resultsFlow = queryFlow
        .map { it.trim() }
        .debounce(200)
        .distinctUntilChanged()
        .flatMapLatest { trimmed ->
            if (trimmed.isEmpty()) flowOf(emptyList()) else repository.searchEvents(trimmed)
        }

    val uiState: StateFlow<SearchUiState> = combine(
        queryFlow,
        resultsFlow,
        repository.observeCategories(),
    ) { query, results, categories ->
        SearchUiState(
            query = query,
            results = results,
            categoriesById = categories.associateBy { it.id },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState(),
    )

    fun updateQuery(value: String) {
        queryFlow.value = value
    }
}
