package io.github.midhatshazzad.calendarplus.feature.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.midhatshazzad.calendarplus.data.repo.RoutineScheduleDetails
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val scheduleDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")
private val slotTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun PlannerScreen(
    onScheduleClick: (Long) -> Unit,
    onAnnualEventsClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlannerViewModel = hiltViewModel(),
) {
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = "Routine Schedules",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Set semesters, work quarters, gym, or routine blocks in one session",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onAnnualEventsClick, modifier = Modifier.padding(top = 8.dp)) {
                Text("Birthdays & anniversaries")
            }
        }

        if (schedules.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No routine schedules yet.\nTap + to set up classes, work shifts, gym, or recurring routines on your calendar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(schedules, key = { it.schedule.id }) { details ->
                    ScheduleCard(
                        details = details,
                        onClick = { onScheduleClick(details.schedule.id) },
                        onToggleActive = { viewModel.toggleActive(details) },
                        onDelete = { viewModel.deleteSchedule(details.schedule.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduleCard(
    details: RoutineScheduleDetails,
    onClick: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit,
) {
    val schedule = details.schedule
    val accent = schedule.colorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.primary

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(40.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accent),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = schedule.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${schedule.kind.label} · ${schedule.startDate.format(scheduleDateFormatter)} – ${schedule.endDate.format(scheduleDateFormatter)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = schedule.isActive,
                    onCheckedChange = { onToggleActive() },
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete schedule")
                }
            }

            if (details.slots.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                details.slots.take(3).forEach { slot ->
                    val days = slot.daysOfWeek.sortedBy { it.value }
                        .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
                    Text(
                        text = "• ${slot.title}: $days ${slot.startTime.format(slotTimeFormatter)}–${slot.endTime.format(slotTimeFormatter)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (details.slots.size > 3) {
                    Text(
                        text = "+${details.slots.size - 3} more slots",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
