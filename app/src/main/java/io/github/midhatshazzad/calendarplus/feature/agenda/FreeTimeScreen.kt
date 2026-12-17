package io.github.midhatshazzad.calendarplus.feature.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.domain.freetime.FreeTimeFinder
import io.github.midhatshazzad.calendarplus.domain.freetime.FreeTimeSlot
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class FreeTimeViewModel @Inject constructor(repository: CalendarRepository) : ViewModel() {
    private val today = LocalDate.now()
    val slots = repository.observeOccurrences(today, today.plusDays(6))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun freeSlotsFor(date: LocalDate, occurrences: List<io.github.midhatshazzad.calendarplus.domain.model.Occurrence>): List<FreeTimeSlot> =
        FreeTimeFinder.find(date, occurrences)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreeTimeScreen(onBack: () -> Unit, viewModel: FreeTimeViewModel = hiltViewModel()) {
    val occurrences by viewModel.slots.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Free Time · Next 7 Days") }, navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        })
    }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items((0L..6L).toList()) { offset ->
                val date = today.plusDays(offset)
                Text(date.format(DateTimeFormatter.ofPattern("EEEE, MMM d")), style = MaterialTheme.typography.titleSmall)
                val free = viewModel.freeSlotsFor(date, occurrences)
                if (free.isEmpty()) {
                    Text("No free blocks of 30 minutes or longer between 8:00 and 22:00", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    free.forEach { slot ->
                        Text("• ${slot.start.toLocalTime()}–${slot.end.toLocalTime()} (${slot.durationMinutes / 60}h ${slot.durationMinutes % 60}m)")
                    }
                }
            }
        }
    }
}
