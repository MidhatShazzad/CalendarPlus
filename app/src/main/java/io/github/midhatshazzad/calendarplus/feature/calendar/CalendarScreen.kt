package io.github.midhatshazzad.calendarplus.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.midhatshazzad.calendarplus.core.ui.OccurrenceCard
import io.github.midhatshazzad.calendarplus.domain.model.Category
import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
private val weekRangeFormatter = DateTimeFormatter.ofPattern("MMM d")
private val dayHeaderFormatter = DateTimeFormatter.ofPattern("EEEE, MMM d")

@Composable
fun CalendarScreen(
    onEventClick: (eventId: Long, occurrenceStart: String) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectedDateChange: (LocalDate) -> Unit = {},
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.selectedDate) {
        onSelectedDateChange(state.selectedDate)
    }

    Column(modifier = modifier.fillMaxSize()) {
        CalendarHeader(
            state = state,
            onPrevious = viewModel::previousPeriod,
            onNext = viewModel::nextPeriod,
            onToday = viewModel::goToToday,
            onSearch = onSearchClick,
            onViewModeChange = viewModel::setViewMode,
        )

        when (state.viewMode) {
            CalendarViewMode.MONTH -> MonthGrid(
                state = state,
                onDateSelect = viewModel::selectDate,
            )
            CalendarViewMode.WEEK -> WeekStrip(
                state = state,
                onDateSelect = viewModel::selectDate,
            )
            CalendarViewMode.DAY -> Unit
        }

        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

        DayOccurrencesList(
            date = state.selectedDate,
            occurrences = state.occurrencesByDate[state.selectedDate].orEmpty(),
            categoriesById = state.categoriesById,
            onEventClick = onEventClick,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CalendarHeader(
    state: CalendarUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onSearch: () -> Unit,
    onViewModeChange: (CalendarViewMode) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val headerTitle = when (state.viewMode) {
                CalendarViewMode.MONTH -> state.visibleMonth.format(monthYearFormatter)
                CalendarViewMode.WEEK -> {
                    val weekStart = state.selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    val weekEnd = weekStart.plusDays(6)
                    "${weekStart.format(weekRangeFormatter)} – ${weekEnd.format(weekRangeFormatter)}, ${weekEnd.year}"
                }
                CalendarViewMode.DAY -> state.selectedDate.format(dayHeaderFormatter)
            }
            Text(
                text = headerTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onSearch) {
                Icon(Icons.Default.Search, contentDescription = "Search")
            }
            IconButton(onClick = onToday) {
                Icon(Icons.Default.Today, contentDescription = "Today")
            }
            IconButton(onClick = onPrevious) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous")
            }
            IconButton(onClick = onNext) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next")
            }
        }

        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        ) {
            CalendarViewMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = state.viewMode == mode,
                    onClick = { onViewModeChange(mode) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = CalendarViewMode.entries.size,
                    ),
                    label = {
                        Text(
                            text = when (mode) {
                                CalendarViewMode.MONTH -> "Month"
                                CalendarViewMode.WEEK -> "Week"
                                CalendarViewMode.DAY -> "Day"
                            },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun DayOfWeekHeader() {
    val locale = LocalLocale.current.platformLocale
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        val days = listOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY,
            DayOfWeek.SUNDAY,
        )
        for (day in days) {
            Text(
                text = day.getDisplayName(TextStyle.SHORT, locale),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MonthGrid(
    state: CalendarUiState,
    onDateSelect: (LocalDate) -> Unit,
) {
    val firstOfMonth = state.visibleMonth.atDay(1)
    val gridStart = firstOfMonth.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val today = state.today

    DayOfWeekHeader()
    Column(modifier = Modifier.padding(horizontal = 8.dp)) {
        for (week in 0 until 6) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (dayIdx in 0 until 7) {
                    val date = gridStart.plusDays((week * 7 + dayIdx).toLong())
                    val inMonth = date.month == state.visibleMonth.month
                    DayCell(
                        date = date,
                        isSelected = date == state.selectedDate,
                        isToday = date == today,
                        isInCurrentMonth = inMonth,
                        occurrences = state.occurrencesByDate[date].orEmpty(),
                        categoriesById = state.categoriesById,
                        onClick = { onDateSelect(date) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekStrip(
    state: CalendarUiState,
    onDateSelect: (LocalDate) -> Unit,
) {
    val weekStart = state.selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val today = state.today

    DayOfWeekHeader()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    ) {
        for (dayIdx in 0 until 7) {
            val date = weekStart.plusDays(dayIdx.toLong())
            DayCell(
                date = date,
                isSelected = date == state.selectedDate,
                isToday = date == today,
                isInCurrentMonth = true,
                occurrences = state.occurrencesByDate[date].orEmpty(),
                categoriesById = state.categoriesById,
                onClick = { onDateSelect(date) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    isInCurrentMonth: Boolean,
    occurrences: List<Occurrence>,
    categoriesById: Map<Long, Category>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        isToday -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
        else -> Color.Transparent
    }
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
        !isInCurrentMonth -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
        isToday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
            color = textColor,
        )
        if (occurrences.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                occurrences.take(3).forEach { occ ->
                    val dotColor = (occ.colorArgb ?: occ.categoryId?.let { categoriesById[it]?.colorArgb })
                        ?.let { Color(it) }
                        ?: MaterialTheme.colorScheme.primary
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(5.dp))
        }
    }
}

@Composable
private fun DayOccurrencesList(
    date: LocalDate,
    occurrences: List<Occurrence>,
    categoriesById: Map<Long, Category>,
    onEventClick: (eventId: Long, occurrenceStart: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = date.format(dayHeaderFormatter),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
        if (occurrences.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No events on this day. Tap + to add one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = occurrences,
                    key = { "${it.eventId}_${it.originalStartLocal}" },
                ) { occ ->
                    OccurrenceCard(
                        occurrence = occ,
                        category = occ.categoryId?.let { categoriesById[it] },
                        onClick = { onEventClick(occ.eventId, occ.originalStartLocal.toString()) },
                    )
                }
            }
        }
    }
}
