package io.github.midhatshazzad.calendarplus.feature.agenda

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.midhatshazzad.calendarplus.core.ui.OccurrenceCard
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val agendaDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d")

@Composable
fun AgendaScreen(
    onEventClick: (eventId: Long, occurrenceStart: String) -> Unit,
    onSearchClick: () -> Unit,
    onFreeTimeClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AgendaViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val today = LocalDate.now()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Upcoming (30 days)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onFreeTimeClick) {
                Icon(Icons.Default.Schedule, contentDescription = null)
                Text("Free time")
            }
            IconButton(onClick = onSearchClick) {
                Icon(Icons.Default.Search, contentDescription = "Search")
            }
        }

        if (state.groupedOccurrences.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No upcoming events in the next 30 days.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.groupedOccurrences.forEach { (date, occurrences) ->
                    item(key = "header_$date") {
                        val label = when (date) {
                            today -> "Today · ${date.format(agendaDateFormatter)}"
                            today.plusDays(1) -> "Tomorrow · ${date.format(agendaDateFormatter)}"
                            else -> date.format(agendaDateFormatter)
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                        )
                    }
                    items(
                        items = occurrences,
                        key = { "${date}_${it.eventId}_${it.originalStartLocal}" },
                    ) { occ ->
                        OccurrenceCard(
                            occurrence = occ,
                            category = occ.categoryId?.let { state.categoriesById[it] },
                            onClick = { onEventClick(occ.eventId, occ.originalStartLocal.toString()) },
                        )
                    }
                }
            }
        }
    }
}
