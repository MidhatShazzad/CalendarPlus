package io.github.midhatshazzad.calendarplus.feature.planner

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.midhatshazzad.calendarplus.core.ui.ColorPresets
import io.github.midhatshazzad.calendarplus.data.repo.ScheduleRepository
import io.github.midhatshazzad.calendarplus.domain.conflicts.ScheduleConflict
import io.github.midhatshazzad.calendarplus.domain.model.RoutineSchedule
import io.github.midhatshazzad.calendarplus.domain.model.RoutineSlot
import io.github.midhatshazzad.calendarplus.domain.model.ScheduleKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class RoutineSlotDraft(
    val key: Int,
    val id: Long = 0L,
    val eventId: Long? = null,
    val title: String = "",
    val location: String = "",
    val daysOfWeek: Set<DayOfWeek> = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
    val startTime: LocalTime = LocalTime.of(9, 0),
    val endTime: LocalTime = LocalTime.of(10, 0),
    val reminderMinutes: Int? = 15,
) {
    fun toDomain(scheduleId: Long = 0L) = RoutineSlot(
        id = id,
        scheduleId = scheduleId,
        eventId = eventId,
        title = title,
        location = location,
        daysOfWeek = daysOfWeek.sortedBy { it.value },
        startTime = startTime,
        endTime = endTime,
        reminderMinutes = reminderMinutes,
    )
}

data class ScheduleBuilderUiState(
    val scheduleId: Long? = null,
    val name: String = "",
    val kind: ScheduleKind = ScheduleKind.ACADEMIC,
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate = LocalDate.now().plusMonths(3),
    val colorArgb: Long? = ColorPresets.eventColors.first(),
    val isActive: Boolean = true,
    val slots: List<RoutineSlotDraft> = listOf(RoutineSlotDraft(key = 1)),
    val conflicts: List<ScheduleConflict> = emptyList(),
    val nameError: Boolean = false,
    val validationError: String? = null,
    val isSaving: Boolean = false,
)

@HiltViewModel
class ScheduleBuilderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val scheduleRepository: ScheduleRepository,
) : ViewModel() {

    private val argScheduleId: Long? = savedStateHandle.get<Long>("scheduleId")?.takeIf { it > 0L }
    private var nextSlotKey = 2
    private var createdAtMillis = 0L
    private var conflictJob: Job? = null

    private val _uiState = MutableStateFlow(
        ScheduleBuilderUiState(scheduleId = argScheduleId),
    )
    val uiState: StateFlow<ScheduleBuilderUiState> = _uiState.asStateFlow()

    init {
        if (argScheduleId != null) {
            viewModelScope.launch {
                val existing = scheduleRepository.getSchedule(argScheduleId) ?: return@launch
                createdAtMillis = existing.schedule.createdAtUtcMillis
                val drafts = existing.slots.mapIndexed { idx, slot ->
                    RoutineSlotDraft(
                        key = idx + 1,
                        id = slot.id,
                        eventId = slot.eventId,
                        title = slot.title,
                        location = slot.location,
                        daysOfWeek = slot.daysOfWeek.toSet(),
                        startTime = slot.startTime,
                        endTime = slot.endTime,
                        reminderMinutes = slot.reminderMinutes,
                    )
                }.ifEmpty { listOf(RoutineSlotDraft(key = 1)) }
                nextSlotKey = drafts.size + 1

                _uiState.update {
                    it.copy(
                        scheduleId = existing.schedule.id,
                        name = existing.schedule.name,
                        kind = existing.schedule.kind,
                        startDate = existing.schedule.startDate,
                        endDate = existing.schedule.endDate,
                        colorArgb = existing.schedule.colorArgb,
                        isActive = existing.schedule.isActive,
                        slots = drafts,
                    )
                }
                refreshConflicts()
            }
        } else {
            refreshConflicts()
        }
    }

    fun updateName(value: String) = _uiState.update { it.copy(name = value, nameError = false, validationError = null) }
    fun updateKind(kind: ScheduleKind) = _uiState.update { it.copy(kind = kind) }
    fun updateColorArgb(color: Long?) = _uiState.update { it.copy(colorArgb = color) }

    fun updateStartDate(date: LocalDate) {
        _uiState.update {
            val end = if (it.endDate.isBefore(date)) date else it.endDate
            it.copy(startDate = date, endDate = end, validationError = null)
        }
        refreshConflicts()
    }

    fun updateEndDate(date: LocalDate) {
        _uiState.update {
            val clamped = if (date.isBefore(it.startDate)) it.startDate else date
            it.copy(endDate = clamped, validationError = null)
        }
        refreshConflicts()
    }

    fun addSlot() {
        val key = nextSlotKey++
        _uiState.update {
            it.copy(
                slots = it.slots + RoutineSlotDraft(key = key),
                validationError = null,
            )
        }
        refreshConflicts()
    }

    fun removeSlot(key: Int) {
        _uiState.update {
            if (it.slots.size <= 1) it else it.copy(slots = it.slots.filterNot { s -> s.key == key })
        }
        refreshConflicts()
    }

    fun updateSlot(key: Int, transform: (RoutineSlotDraft) -> RoutineSlotDraft) {
        _uiState.update { state ->
            state.copy(
                slots = state.slots.map { if (it.key == key) transform(it) else it },
                validationError = null,
            )
        }
        refreshConflicts()
    }

    private fun refreshConflicts() {
        conflictJob?.cancel()
        conflictJob = viewModelScope.launch {
            delay(150)
            val current = _uiState.value
            val validSlots = current.slots
                .filter { it.daysOfWeek.isNotEmpty() && it.endTime.isAfter(it.startTime) }
                .map { it.toDomain() }
            val found = scheduleRepository.checkConflicts(
                startDate = current.startDate,
                endDate = current.endDate,
                slots = validSlots,
                editingScheduleId = current.scheduleId,
            )
            _uiState.update { it.copy(conflicts = found) }
        }
    }

    fun save(onSaved: () -> Unit) {
        val current = _uiState.value
        if (current.name.isBlank()) {
            _uiState.update { it.copy(nameError = true) }
            return
        }
        val validSlots = current.slots.filter {
            it.title.isNotBlank() && it.daysOfWeek.isNotEmpty() && it.endTime.isAfter(it.startTime)
        }
        if (validSlots.isEmpty()) {
            _uiState.update {
                it.copy(validationError = "Add at least one slot with a title, day(s), and valid end time.")
            }
            return
        }

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val schedule = RoutineSchedule(
                id = current.scheduleId ?: 0L,
                name = current.name.trim(),
                kind = current.kind,
                startDate = current.startDate,
                endDate = current.endDate,
                colorArgb = current.colorArgb,
                isActive = current.isActive,
                createdAtUtcMillis = createdAtMillis,
            )
            scheduleRepository.saveScheduleAndGenerateEvents(
                schedule = schedule,
                slots = validSlots.map { it.toDomain(schedule.id) },
            )
            _uiState.update { it.copy(isSaving = false) }
            onSaved()
        }
    }

    fun delete(onDeleted: () -> Unit) {
        val id = _uiState.value.scheduleId ?: return
        viewModelScope.launch {
            scheduleRepository.deleteSchedule(id)
            onDeleted()
        }
    }
}
