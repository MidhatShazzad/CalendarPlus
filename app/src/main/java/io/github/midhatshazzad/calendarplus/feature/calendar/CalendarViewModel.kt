package io.github.midhatshazzad.calendarplus.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.midhatshazzad.calendarplus.core.time.DateTicker
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.domain.model.Category
import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

enum class CalendarViewMode {
    MONTH,
    WEEK,
    DAY,
}

data class CalendarUiState(
    val viewMode: CalendarViewMode = CalendarViewMode.MONTH,
    val today: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val visibleMonth: YearMonth = YearMonth.from(LocalDate.now()),
    val occurrencesByDate: Map<LocalDate, List<Occurrence>> = emptyMap(),
    val categoriesById: Map<Long, Category> = emptyMap(),
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val repository: CalendarRepository,
    dateTicker: DateTicker,
) : ViewModel() {

    private val viewMode = MutableStateFlow(CalendarViewMode.MONTH)
    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val visibleMonth = MutableStateFlow(YearMonth.from(LocalDate.now()))

    init {
        viewModelScope.launch {
            repository.ensureDefaultCalendar()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val occurrencesFlow = combine(viewMode, selectedDate, visibleMonth) { mode, date, month ->
        when (mode) {
            CalendarViewMode.MONTH -> {
                val firstOfMonth = month.atDay(1)
                val gridStart = firstOfMonth.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val gridEnd = gridStart.plusDays(41)
                gridStart to gridEnd
            }
            CalendarViewMode.WEEK -> {
                val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                weekStart to weekStart.plusDays(6)
            }
            CalendarViewMode.DAY -> date to date
        }
    }.flatMapLatest { (start, end) ->
        repository.observeOccurrences(start, end).map { occs ->
            groupOccurrencesByDate(occs, start, end)
        }
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        viewMode,
        selectedDate,
        visibleMonth,
        dateTicker.currentDate,
        combine(occurrencesFlow, repository.observeCategories(), ::Pair),
    ) { mode, date, month, today, (occMap, categories) ->
        CalendarUiState(
            viewMode = mode,
            today = today,
            selectedDate = date,
            visibleMonth = month,
            occurrencesByDate = occMap,
            categoriesById = categories.associateBy { it.id },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState(),
    )

    fun setViewMode(mode: CalendarViewMode) {
        viewMode.value = mode
        visibleMonth.value = YearMonth.from(selectedDate.value)
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
        visibleMonth.value = YearMonth.from(date)
    }

    fun goToToday() {
        val today = LocalDate.now()
        selectedDate.value = today
        visibleMonth.value = YearMonth.from(today)
    }

    fun previousPeriod() {
        when (viewMode.value) {
            CalendarViewMode.MONTH -> {
                val prev = visibleMonth.value.minusMonths(1)
                visibleMonth.value = prev
                selectedDate.value = prev.atDay(minOf(selectedDate.value.dayOfMonth, prev.lengthOfMonth()))
            }
            CalendarViewMode.WEEK -> selectDate(selectedDate.value.minusWeeks(1))
            CalendarViewMode.DAY -> selectDate(selectedDate.value.minusDays(1))
        }
    }

    fun nextPeriod() {
        when (viewMode.value) {
            CalendarViewMode.MONTH -> {
                val next = visibleMonth.value.plusMonths(1)
                visibleMonth.value = next
                selectedDate.value = next.atDay(minOf(selectedDate.value.dayOfMonth, next.lengthOfMonth()))
            }
            CalendarViewMode.WEEK -> selectDate(selectedDate.value.plusWeeks(1))
            CalendarViewMode.DAY -> selectDate(selectedDate.value.plusDays(1))
        }
    }

    private fun groupOccurrencesByDate(
        occurrences: List<Occurrence>,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
    ): Map<LocalDate, List<Occurrence>> {
        val result = mutableMapOf<LocalDate, MutableList<Occurrence>>()
        for (occ in occurrences) {
            val startD = occ.startDate ?: occ.startZoned?.toLocalDate() ?: continue
            val endD = occ.endDate ?: occ.endZoned?.let { endZ ->
                // Exclusive midnight end (e.g. 00:00) belongs to previous day
                if (endZ.hour == 0 && endZ.minute == 0 && endZ.second == 0 && endZ.toLocalDate().isAfter(startD)) {
                    endZ.toLocalDate().minusDays(1)
                } else {
                    endZ.toLocalDate()
                }
            } ?: startD

            var cursor = maxOf(startD, rangeStart)
            val clampedEnd = minOf(endD, rangeEnd)
            while (!cursor.isAfter(clampedEnd)) {
                result.getOrPut(cursor) { mutableListOf() }.add(occ)
                cursor = cursor.plusDays(1)
            }
        }
        return result
    }
}
