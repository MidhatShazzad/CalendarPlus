package io.github.midhatshazzad.calendarplus.feature.events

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
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.midhatshazzad.calendarplus.core.ui.ColorPresets
import io.github.midhatshazzad.calendarplus.domain.model.EventType
import java.time.format.DateTimeFormatter

private val editorDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")
private val editorTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private enum class PendingScopeAction {
    SAVE,
    DELETE,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventEditorScreen(
    onBack: () -> Unit,
    viewModel: EventEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }
    var pickingStartTime by remember { mutableStateOf(false) }
    var pickingEndTime by remember { mutableStateOf(false) }
    var showCustomReminderDialog by remember { mutableStateOf(false) }
    var pendingScopeAction by remember { mutableStateOf<PendingScopeAction?>(null) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.eventId == null) "New Event" else "Edit Event") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.eventId != null) {
                        IconButton(
                            onClick = {
                                if (state.isRecurringSeries && state.hasOccurrenceContext) {
                                    pendingScopeAction = PendingScopeAction.DELETE
                                } else {
                                    viewModel.delete(onDeleted = onBack)
                                }
                            },
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                        }
                    }
                    IconButton(
                        onClick = {
                            if (!viewModel.validate()) return@IconButton
                            if (state.isRecurringSeries && state.hasOccurrenceContext) {
                                pendingScopeAction = PendingScopeAction.SAVE
                            } else {
                                viewModel.save(onSaved = onBack)
                            }
                        },
                        enabled = !state.isSaving,
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Save")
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
                value = state.title,
                onValueChange = viewModel::updateTitle,
                label = { Text("Title") },
                isError = state.titleError,
                supportingText = if (state.titleError) {
                    { Text("Title is required") }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Type", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val typeLabels = listOf(
                    EventType.STANDARD to "Standard",
                    EventType.BIRTHDAY to "Birthday",
                    EventType.ANNIVERSARY to "Anniversary",
                    EventType.CLASS to "Class",
                    EventType.WORK_SHIFT to "Work Shift",
                    EventType.TIME_BLOCK to "Time Block",
                )
                typeLabels.forEach { (type, label) ->
                    FilterChip(
                        selected = state.eventType == type,
                        onClick = { viewModel.updateEventType(type) },
                        label = { Text(label) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "All-day",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = state.isAllDay,
                    onCheckedChange = viewModel::updateIsAllDay,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PickerField(
                    label = "Start Date",
                    value = state.startDate.format(editorDateFormatter),
                    onClick = { pickingStartDate = true },
                    modifier = Modifier.weight(1f),
                )
                if (!state.isAllDay) {
                    PickerField(
                        label = "Start Time",
                        value = state.startTime.format(editorTimeFormatter),
                        onClick = { pickingStartTime = true },
                        modifier = Modifier.weight(0.7f),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PickerField(
                    label = "End Date",
                    value = state.endDate.format(editorDateFormatter),
                    onClick = { pickingEndDate = true },
                    modifier = Modifier.weight(1f),
                )
                if (!state.isAllDay) {
                    PickerField(
                        label = "End Time",
                        value = state.endTime.format(editorTimeFormatter),
                        onClick = { pickingEndTime = true },
                        modifier = Modifier.weight(0.7f),
                    )
                }
            }

            state.timeRangeError?.let { errorMsg ->
                Text(
                    text = errorMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Text("Event Color", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val isDefaultSelected = state.colorArgb == null
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .then(
                            if (isDefaultSelected) {
                                Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            } else {
                                Modifier
                            },
                        )
                        .clickable { viewModel.updateColorArgb(null) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Default color",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ColorPresets.eventColors.forEach { color ->
                    val selected = state.colorArgb == color
                    Box(
                        modifier = Modifier
                            .size(30.dp)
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

            if (state.categories.isNotEmpty()) {
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.categoryId == null,
                        onClick = { viewModel.updateCategoryId(null) },
                        label = { Text("None") },
                    )
                    state.categories.forEach { cat ->
                        FilterChip(
                            selected = state.categoryId == cat.id,
                            onClick = { viewModel.updateCategoryId(cat.id) },
                            label = { Text(cat.name) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(cat.colorArgb)),
                                )
                            },
                        )
                    }
                }
            }

            Text("Repeat", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RecurrencePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = state.recurrencePreset == preset,
                        onClick = { viewModel.updateRecurrence(preset) },
                        label = { Text(preset.label) },
                    )
                }
            }

            Text("Checklist", style = MaterialTheme.typography.labelLarge)
            state.checklistDrafts.forEachIndexed { index, item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.id > 0L) {
                        Checkbox(
                            checked = item.id in state.completedChecklistIds,
                            onCheckedChange = { viewModel.toggleChecklistItem(item.id, it) },
                        )
                    }
                    OutlinedTextField(
                        value = item.title,
                        onValueChange = { viewModel.updateChecklistTitle(index, it) },
                        label = { Text("Checklist item ${index + 1}") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { viewModel.removeChecklistItem(index) }) {
                        Icon(Icons.Default.Close, contentDescription = "Remove checklist item")
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = viewModel::addChecklistItem) { Text("Add item") }
                OutlinedButton(
                    onClick = { showSaveTemplateDialog = true },
                    enabled = state.checklistDrafts.any { it.title.isNotBlank() },
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Text("Save template")
                }
            }
            state.checklistTemplates.forEach { template ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(template.name, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.applyChecklistTemplate(template.id) }) { Text("Apply") }
                    IconButton(onClick = { viewModel.deleteChecklistTemplate(template.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete ${template.name} template")
                    }
                }
            }

            Text("Reminders", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val presetMinutes = listOf(0, 10, 30, 60, 1440, 4320, 10080)
                val customMinutes = state.selectedReminderMinutes.filter { it !in presetMinutes }.sorted()
                (presetMinutes + customMinutes).forEach { minutes ->
                    FilterChip(
                        selected = minutes in state.selectedReminderMinutes,
                        onClick = { viewModel.toggleReminderMinutes(minutes) },
                        label = { Text(formatReminderMinutes(minutes)) },
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = { showCustomReminderDialog = true },
                    label = { Text("Custom") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }

            OutlinedTextField(
                value = state.location,
                onValueChange = viewModel::updateLocation,
                label = { Text("Location") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = state.description,
                onValueChange = viewModel::updateDescription,
                label = { Text("Description") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.size(24.dp))
        }
    }

    if (showSaveTemplateDialog) {
        SaveChecklistTemplateDialog(
            onDismiss = { showSaveTemplateDialog = false },
            onSave = { name ->
                viewModel.saveChecklistTemplate(name)
                showSaveTemplateDialog = false
            },
        )
    }

    pendingScopeAction?.let { action ->
        RecurrenceScopeDialog(
            title = if (action == PendingScopeAction.SAVE) "Edit recurring event" else "Delete recurring event",
            onDismiss = { pendingScopeAction = null },
            onSelectScope = { scope ->
                pendingScopeAction = null
                when (action) {
                    PendingScopeAction.SAVE -> viewModel.save(scope = scope, onSaved = onBack)
                    PendingScopeAction.DELETE -> viewModel.delete(scope = scope, onDeleted = onBack)
                }
            },
        )
    }

    if (pickingStartDate) {
        CalendarDatePickerDialog(
            initialDate = state.startDate,
            onDismiss = { pickingStartDate = false },
            onConfirm = {
                viewModel.updateStartDate(it)
                pickingStartDate = false
            },
        )
    }
    if (pickingEndDate) {
        CalendarDatePickerDialog(
            initialDate = state.endDate,
            onDismiss = { pickingEndDate = false },
            onConfirm = {
                viewModel.updateEndDate(it)
                pickingEndDate = false
            },
        )
    }
    if (pickingStartTime) {
        CalendarTimePickerDialog(
            initialTime = state.startTime,
            onDismiss = { pickingStartTime = false },
            onConfirm = {
                viewModel.updateStartTime(it)
                pickingStartTime = false
            },
        )
    }
    if (pickingEndTime) {
        CalendarTimePickerDialog(
            initialTime = state.endTime,
            onDismiss = { pickingEndTime = false },
            onConfirm = {
                viewModel.updateEndTime(it)
                pickingEndTime = false
            },
        )
    }
    if (showCustomReminderDialog) {
        CustomReminderDialog(
            onDismiss = { showCustomReminderDialog = false },
            onAdd = { minutes ->
                viewModel.addCustomReminderMinutes(minutes)
                showCustomReminderDialog = false
            },
        )
    }
}

@Composable
private fun PickerField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
