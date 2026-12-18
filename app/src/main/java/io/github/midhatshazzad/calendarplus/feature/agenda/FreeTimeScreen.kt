package io.github.midhatshazzad.calendarplus.feature.agenda

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.format.DateTimeFormatter

private val freeTimeDayFormatter = DateTimeFormatter.ofPattern("EEEE, MMM d")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreeTimeScreen(
    onBack: () -> Unit,
    viewModel: FreeTimeViewModel = hiltViewModel(),
) {
    val days by viewModel.days.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Free Time · Next 7 Days") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(days, key = { it.date }) { day ->
                Text(
                    text = day.date.format(freeTimeDayFormatter),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (day.slots.isEmpty()) {
                    Text(
                        text = "No free blocks of 30 minutes or longer between 8:00 and 22:00",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    day.slots.forEach { slot ->
                        Text(
                            text = "• ${slot.start.toLocalTime()}–${slot.end.toLocalTime()} (${slot.durationMinutes / 60}h ${slot.durationMinutes % 60}m)",
                        )
                    }
                }
            }
        }
    }
}
