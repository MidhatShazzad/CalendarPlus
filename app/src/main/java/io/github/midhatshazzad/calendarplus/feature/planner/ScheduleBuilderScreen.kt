package io.github.midhatshazzad.calendarplus.feature.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.midhatshazzad.calendarplus.core.ui.ColorPresets
import io.github.midhatshazzad.calendarplus.domain.model.ScheduleKind
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private val builderDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")
private val builderTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private sealed interface TimePickTarget {
    data class Start(val slotKey: Int, val initial: LocalTime) : TimePickTarget
    data class End(val slotKey: Int, val initial: LocalTime) : TimePickTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleBuilderScreen(
    onBack: () -> Unit,
    viewModel: ScheduleBuilderViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }
    var timePickTarget by remember { mutableStateOf<TimePickTarget?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.scheduleId == null) "New Routine Schedule" else "Edit Schedule") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.scheduleId != null) {
                        IconButton(onClick = { viewModel.delete(onBack) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                        }
                    }
                    IconButton(
                        onClick = { viewModel.save(onBack) },
                        enabled = !state.isSaving,
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Save & Generate")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::updateName,
                label = { Text("Schedule Name (e.g. Spring Semester, Q1 Shifts)") },
                isError = state.nameError,
                supportingText = if (state.nameError) {
                    { Text("Schedule name is required") }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Category", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScheduleKind.entries.forEach { kind ->
                    FilterChip(
                        selected = state.kind == kind,
                        onClick = { viewModel.updateKind(kind) },
                        label = { Text(kind.label) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BuilderPickerCard(
                    label = "Term / Block Start",
                    value = state.startDate.format(builderDateFormatter),
                    onClick = { pickingStartDate = true },
                    modifier = Modifier.weight(1f),
                )
                BuilderPickerCard(
                    label = "Term / Block End",
                    value = state.endDate.format(builderDateFormatter),
                    onClick = { pickingEndDate = true },
                    modifier = Modifier.weight(1f),
                )
            }

            Text("Color", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ColorPresets.eventColors.forEach { color ->
                    val selected = state.colorArgb == color
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(color))
                            .then(
                                if (selected) {
                                    Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { viewModel.updateColorArgb(color) },
                    )
                }
            }

            if (state.conflicts.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "${state.conflicts.size} schedule conflict(s) detected",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                        state.conflicts.take(4).forEach { conflict ->
                            Text(
                                text = "• ${conflict.sourceTitle} overlaps ${conflict.conflictingTitle} (${conflict.dayLabel} ${conflict.startTime.format(builderTimeFormatter)}–${conflict.endTime.format(builderTimeFormatter)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            state.validationError?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Weekly Slots (${state.slots.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = viewModel::addSlot) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Add Slot")
                }
            }

            state.slots.forEachIndexed { index, slot ->
                SlotEditorCard(
                    index = index,
                    slot = slot,
                    canRemove = state.slots.size > 1,
                    onUpdate = { transform -> viewModel.updateSlot(slot.key, transform) },
                    onPickStartTime = { timePickTarget = TimePickTarget.Start(slot.key, slot.startTime) },
                    onPickEndTime = { timePickTarget = TimePickTarget.End(slot.key, slot.endTime) },
                    onRemove = { viewModel.removeSlot(slot.key) },
                )
            }

            Spacer(modifier = Modifier.size(32.dp))
        }
    }

    if (pickingStartDate) {
        BuilderDatePickerDialog(
            initialDate = state.startDate,
            onDismiss = { pickingStartDate = false },
            onConfirm = {
                viewModel.updateStartDate(it)
                pickingStartDate = false
            },
        )
    }
    if (pickingEndDate) {
        BuilderDatePickerDialog(
            initialDate = state.endDate,
            onDismiss = { pickingEndDate = false },
            onConfirm = {
                viewModel.updateEndDate(it)
                pickingEndDate = false
            },
        )
    }
    timePickTarget?.let { target ->
        val initial = when (target) {
            is TimePickTarget.Start -> target.initial
            is TimePickTarget.End -> target.initial
        }
        BuilderTimePickerDialog(
            initialTime = initial,
            onDismiss = { timePickTarget = null },
            onConfirm = { picked ->
                when (target) {
                    is TimePickTarget.Start -> viewModel.updateSlot(target.slotKey) { s ->
                        val nextEnd = if (!s.endTime.isAfter(picked)) picked.plusHours(1) else s.endTime
                        s.copy(startTime = picked, endTime = nextEnd)
                    }
                    is TimePickTarget.End -> viewModel.updateSlot(target.slotKey) { s ->
                        s.copy(endTime = picked)
                    }
                }
                timePickTarget = null
            },
        )
    }
}

@Composable
private fun SlotEditorCard(
    index: Int,
    slot: RoutineSlotDraft,
    canRemove: Boolean,
    onUpdate: ((RoutineSlotDraft) -> RoutineSlotDraft) -> Unit,
    onPickStartTime: () -> Unit,
    onPickEndTime: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Slot ${index + 1}",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                if (canRemove) {
                    IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Remove slot", modifier = Modifier.size(18.dp))
                    }
                }
            }

            OutlinedTextField(
                value = slot.title,
                onValueChange = { v -> onUpdate { it.copy(title = v) } },
                label = { Text("Title (e.g. CS 101, Morning Shift, Gym)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = slot.location,
                onValueChange = { v -> onUpdate { it.copy(location = v) } },
                label = { Text("Location / Room (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            val locale = LocalLocale.current.platformLocale
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DayOfWeek.entries.forEach { day ->
                    val selected = day in slot.daysOfWeek
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onUpdate {
                                val next = if (selected) it.daysOfWeek - day else it.daysOfWeek + day
                                it.copy(daysOfWeek = next)
                            }
                        },
                        label = {
                            Text(day.getDisplayName(TextStyle.SHORT, locale))
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BuilderPickerCard(
                    label = "Start Time",
                    value = slot.startTime.format(builderTimeFormatter),
                    onClick = onPickStartTime,
                    modifier = Modifier.weight(1f),
                )
                BuilderPickerCard(
                    label = "End Time",
                    value = slot.endTime.format(builderTimeFormatter),
                    onClick = onPickEndTime,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val reminderChoices = listOf(null to "No reminder", 10 to "10m", 15 to "15m", 30 to "30m", 60 to "1h")
                reminderChoices.forEach { (mins, label) ->
                    FilterChip(
                        selected = slot.reminderMinutes == mins,
                        onClick = { onUpdate { it.copy(reminderMinutes = mins) } },
                        label = { Text(label) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BuilderPickerCard(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(modifier = modifier.clickable(onClick = onClick)) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BuilderDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    } else {
                        onDismiss()
                    }
                },
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BuilderTimePickerDialog(
    initialTime: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) {
                Text("OK")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = { TimePicker(state = state) },
    )
}
