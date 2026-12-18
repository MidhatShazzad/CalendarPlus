package io.github.midhatshazzad.calendarplus.feature.events

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.data.repo.ChecklistRepository
import io.github.midhatshazzad.calendarplus.domain.model.Category
import io.github.midhatshazzad.calendarplus.domain.model.ChecklistItem
import io.github.midhatshazzad.calendarplus.domain.model.ChecklistTemplate
import io.github.midhatshazzad.calendarplus.domain.model.Event
import io.github.midhatshazzad.calendarplus.domain.model.EventException
import io.github.midhatshazzad.calendarplus.domain.model.EventType
import io.github.midhatshazzad.calendarplus.reminders.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

enum class RecurrencePreset(val label: String, val rrule: String?) {
    NONE("Does not repeat", null),
    DAILY("Daily", "FREQ=DAILY"),
    WEEKDAYS("Weekdays (Mon–Fri)", "FREQ=WEEKLY;BYDAY=MO,TU,WE,TH,FR"),
    WEEKLY("Weekly", "FREQ=WEEKLY"),
    MONTHLY("Monthly", "FREQ=MONTHLY"),
    YEARLY("Yearly", "FREQ=YEARLY"),
}

enum class RecurrenceEditScope {
    THIS_OCCURRENCE,
    THIS_AND_FUTURE,
    ENTIRE_SERIES,
}

data class EventEditorUiState(
    val eventId: Long? = null,
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val eventType: EventType = EventType.STANDARD,
    val isAllDay: Boolean = false,
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate = LocalDate.now(),
    val startTime: LocalTime = LocalTime.of(9, 0),
    val endTime: LocalTime = LocalTime.of(10, 0),
    val categoryId: Long? = null,
    val colorArgb: Long? = null,
    val recurrencePreset: RecurrencePreset = RecurrencePreset.NONE,
    val categories: List<Category> = emptyList(),
    val selectedReminderMinutes: Set<Int> = emptySet(),
    val isSaving: Boolean = false,
    val titleError: Boolean = false,
    val timeRangeError: String? = null,
    val isRecurringSeries: Boolean = false,
    val hasOccurrenceContext: Boolean = false,
    val checklistDrafts: List<ChecklistItem> = emptyList(),
    val checklistItems: List<ChecklistItem> = emptyList(),
    val checklistTemplates: List<ChecklistTemplate> = emptyList(),
    val completedChecklistIds: Set<Long> = emptySet(),
)

@HiltViewModel
class EventEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CalendarRepository,
    private val reminderScheduler: ReminderScheduler,
    private val checklistRepository: ChecklistRepository,
) : ViewModel() {

    private val argEventId: Long? = savedStateHandle.get<Long>("eventId")?.takeIf { it > 0L }
    private val argInitialDate: LocalDate = savedStateHandle.get<String>("initialDate")
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?: LocalDate.now()
    private val argOccurrenceStart: LocalDateTime? = savedStateHandle.get<String>("occurrenceStart")
        ?.takeIf { it.isNotBlank() }
        ?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }

    private val formState = MutableStateFlow(
        EventEditorUiState(
            eventId = argEventId,
            startDate = argOccurrenceStart?.toLocalDate() ?: argInitialDate,
            endDate = argOccurrenceStart?.toLocalDate() ?: argInitialDate,
            startTime = argOccurrenceStart?.toLocalTime() ?: LocalTime.of(9, 0),
            endTime = (argOccurrenceStart?.toLocalTime() ?: LocalTime.of(9, 0)).plusHours(1),
            hasOccurrenceContext = argOccurrenceStart != null,
        ),
    )

    private var loadedEvent: Event? = null

    val uiState: StateFlow<EventEditorUiState> = combine(
        formState,
        repository.observeCategories(),
    ) { state, categories ->
        state.copy(categories = categories)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = formState.value,
    )

    init {
        viewModelScope.launch {
            val templates = checklistRepository.getTemplates()
            val existing = argEventId?.let { repository.getEventById(it) }
            if (existing == null) {
                formState.update { it.copy(checklistTemplates = templates) }
                return@launch
            }
            loadedEvent = existing
            val occStart = argOccurrenceStart
            val exception = occStart?.let { repository.getExceptionForOccurrence(existing.id, it) }
            val items = checklistRepository.getItems(existing.id)
            val occurrenceKey = (occStart ?: existing.startLocal ?: existing.startDate?.atStartOfDay()
                ?: LocalDateTime.of(formState.value.startDate, formState.value.startTime)).toString()
            val completed = checklistRepository.observeStates(existing.id, occurrenceKey).first()
                .filterValues { it }.keys
            val reminders = repository.getRemindersForEvent(existing.id)

            val preset = RecurrencePreset.entries.firstOrNull { it.rrule == existing.rrule }
                ?: RecurrencePreset.NONE
            val startD = exception?.overrideStartDate
                ?: exception?.overrideStartLocal?.toLocalDate()
                ?: occStart?.toLocalDate()
                ?: existing.startDate
                ?: existing.startLocal?.toLocalDate()
                ?: argInitialDate
            val endD = when {
                exception?.overrideEndDate != null -> exception.overrideEndDate
                exception?.overrideEndLocal != null -> exception.overrideEndLocal.toLocalDate()
                occStart != null && existing.isAllDay && existing.startDate != null && existing.endDate != null -> {
                    val days = Duration.between(existing.startDate.atStartOfDay(), existing.endDate.atStartOfDay()).toDays()
                    startD.plusDays(days)
                }
                occStart != null -> startD
                else -> existing.endDate ?: existing.endLocal?.toLocalDate() ?: startD
            }
            val startT = exception?.overrideStartLocal?.toLocalTime()
                ?: occStart?.toLocalTime()
                ?: existing.startLocal?.toLocalTime()
                ?: LocalTime.of(9, 0)
            val endT = exception?.overrideEndLocal?.toLocalTime()
                ?: existing.durationMinutes?.let { startT.plusMinutes(it) }
                ?: existing.endLocal?.toLocalTime()
                ?: startT.plusHours(1)

            formState.update {
                it.copy(
                    eventId = existing.id,
                    title = exception?.overrideTitle ?: existing.title,
                    description = exception?.overrideDescription ?: existing.description,
                    location = exception?.overrideLocation ?: existing.location,
                    eventType = existing.eventType,
                    isAllDay = existing.isAllDay,
                    startDate = startD,
                    endDate = endD,
                    startTime = startT,
                    endTime = endT,
                    categoryId = exception?.overrideCategoryId ?: existing.categoryId,
                    colorArgb = exception?.overrideColorArgb ?: existing.colorArgb,
                    recurrencePreset = preset,
                    selectedReminderMinutes = reminders.map { r -> r.minutesBefore }.toSet(),
                    isRecurringSeries = existing.isRecurring,
                    checklistTemplates = templates,
                    checklistItems = items,
                    checklistDrafts = items,
                    completedChecklistIds = completed,
                )
            }
        }
    }

    fun updateChecklistTitle(index: Int, title: String) = formState.update { state ->
        state.copy(
            checklistDrafts = state.checklistDrafts.mapIndexed { i, old ->
                if (i == index) old.copy(title = title) else old
            },
        )
    }

    fun addChecklistItem() = formState.update { state ->
        val nextPos = state.checklistDrafts.size
        val item = ChecklistItem(id = 0L, eventId = state.eventId ?: 0L, title = "", position = nextPos)
        state.copy(checklistDrafts = state.checklistDrafts + item)
    }

    fun removeChecklistItem(index: Int) = formState.update { state ->
        state.copy(checklistDrafts = state.checklistDrafts.filterIndexed { i, _ -> i != index })
    }

    fun applyChecklistTemplate(templateId: Long) {
        viewModelScope.launch {
            val titles = checklistRepository.templateItems(templateId)
            val eventId = formState.value.eventId ?: 0L
            formState.update { state ->
                state.copy(
                    checklistDrafts = titles.mapIndexed { idx, title ->
                        ChecklistItem(id = 0L, eventId = eventId, title = title, position = idx)
                    },
                )
            }
        }
    }

    fun saveChecklistTemplate(name: String) {
        viewModelScope.launch {
            checklistRepository.saveTemplate(name, formState.value.checklistDrafts.map { it.title })
            formState.update { it.copy(checklistTemplates = checklistRepository.getTemplates()) }
        }
    }

    fun deleteChecklistTemplate(templateId: Long) {
        viewModelScope.launch {
            checklistRepository.deleteTemplate(templateId)
            formState.update { it.copy(checklistTemplates = checklistRepository.getTemplates()) }
        }
    }

    fun toggleChecklistItem(itemId: Long, complete: Boolean) {
        if (itemId <= 0L) return
        val occurrence = (argOccurrenceStart ?: LocalDateTime.of(formState.value.startDate, formState.value.startTime)).toString()
        viewModelScope.launch {
            checklistRepository.setComplete(itemId, occurrence, complete)
            formState.update { state ->
                state.copy(completedChecklistIds = if (complete) state.completedChecklistIds + itemId else state.completedChecklistIds - itemId)
            }
        }
    }

    fun updateTitle(value: String) = formState.update { it.copy(title = value, titleError = false) }
    fun updateDescription(value: String) = formState.update { it.copy(description = value) }
    fun updateLocation(value: String) = formState.update { it.copy(location = value) }

    fun updateIsAllDay(value: Boolean) = formState.update {
        if (value) {
            it.copy(
                isAllDay = true,
                startTime = LocalTime.MIDNIGHT,
                endTime = LocalTime.of(23, 59),
                timeRangeError = null,
            )
        } else {
            it.copy(isAllDay = false, timeRangeError = null)
        }
    }

    fun updateEventType(type: EventType) = formState.update {
        val isAnnualAllDay = type == EventType.BIRTHDAY || type == EventType.ANNIVERSARY
        if (isAnnualAllDay) {
            it.copy(
                eventType = type,
                isAllDay = true,
                startTime = LocalTime.MIDNIGHT,
                endTime = LocalTime.of(23, 59),
                timeRangeError = null,
                recurrencePreset = if (it.eventId == null && it.recurrencePreset == RecurrencePreset.NONE) {
                    RecurrencePreset.YEARLY
                } else {
                    it.recurrencePreset
                },
            )
        } else {
            it.copy(eventType = type)
        }
    }

    fun updateStartDate(value: LocalDate) = formState.update {
        val end = if (it.endDate.isBefore(value)) value else it.endDate
        it.copy(startDate = value, endDate = end, timeRangeError = null)
    }

    fun updateEndDate(value: LocalDate) = formState.update {
        val clamped = if (value.isBefore(it.startDate)) it.startDate else value
        it.copy(endDate = clamped, timeRangeError = null)
    }

    fun updateStartTime(value: LocalTime) = formState.update {
        val end = if (it.startDate == it.endDate && !it.endTime.isAfter(value)) {
            value.plusHours(1)
        } else {
            it.endTime
        }
        it.copy(startTime = value, endTime = end, timeRangeError = null)
    }

    fun updateEndTime(value: LocalTime) = formState.update { it.copy(endTime = value, timeRangeError = null) }
    fun updateCategoryId(value: Long?) = formState.update { it.copy(categoryId = value) }
    fun updateColorArgb(value: Long?) = formState.update { it.copy(colorArgb = value) }
    fun updateRecurrence(value: RecurrencePreset) = formState.update { it.copy(recurrencePreset = value) }

    fun toggleReminderMinutes(minutes: Int) = formState.update {
        val next = if (minutes in it.selectedReminderMinutes) {
            it.selectedReminderMinutes - minutes
        } else {
            it.selectedReminderMinutes + minutes
        }
        it.copy(selectedReminderMinutes = next)
    }

    fun addCustomReminderMinutes(minutes: Int) = formState.update {
        it.copy(selectedReminderMinutes = it.selectedReminderMinutes + minutes.coerceAtLeast(0))
    }

    fun validate(): Boolean {
        val state = formState.value
        val titleInvalid = state.title.isBlank()
        val timeError = validateEventRange(state)
        if (titleInvalid || timeError != null) {
            formState.update { it.copy(titleError = titleInvalid, timeRangeError = timeError) }
            return false
        }
        return true
    }

    fun save(
        scope: RecurrenceEditScope = RecurrenceEditScope.ENTIRE_SERIES,
        onSaved: () -> Unit,
    ) {
        if (!validate()) return
        val current = formState.value
        formState.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            val existing = loadedEvent
            val occStart = argOccurrenceStart
            val calendarId = existing?.calendarId ?: repository.ensureDefaultCalendar()
            val zone = existing?.zoneId ?: ZoneId.systemDefault()
            val startLocal = LocalDateTime.of(current.startDate, current.startTime)
            val endLocal = LocalDateTime.of(current.endDate, current.endTime)
            val durationMinutes = Duration.between(startLocal, endLocal).toMinutes().coerceAtLeast(15L)
            var checklistEventId: Long? = existing?.id ?: current.eventId
            var saveChecklist = true

            if (existing != null && existing.isRecurring && occStart != null) {
                when (scope) {
                    RecurrenceEditScope.THIS_OCCURRENCE -> {
                        saveChecklist = false
                        repository.saveException(
                            EventException(
                                eventId = existing.id,
                                originalStartLocal = occStart,
                                isCancelled = false,
                                overrideTitle = current.title.trim(),
                                overrideDescription = current.description.trim(),
                                overrideLocation = current.location.trim(),
                                overrideStartLocal = if (current.isAllDay) null else startLocal,
                                overrideEndLocal = if (current.isAllDay) null else endLocal,
                                overrideStartDate = if (current.isAllDay) current.startDate else null,
                                overrideEndDate = if (current.isAllDay) current.endDate else null,
                                overrideCategoryId = current.categoryId,
                                overrideColorArgb = current.colorArgb,
                            ),
                        )
                    }
                    RecurrenceEditScope.THIS_AND_FUTURE -> {
                        val template = buildEventFromState(current, calendarId, zone, startLocal, endLocal, durationMinutes, 0L)
                        val newId = repository.splitSeries(existing, occStart, template)
                        checklistEventId = newId
                        repository.replaceRemindersForEvent(newId, current.selectedReminderMinutes.toList())
                    }
                    RecurrenceEditScope.ENTIRE_SERIES -> {
                        val updated = buildEventFromState(
                            current,
                            calendarId,
                            zone,
                            existing.startLocal ?: startLocal,
                            existing.endLocal ?: endLocal,
                            durationMinutes,
                            existing.createdAtUtcMillis,
                        ).copy(id = existing.id)
                        val savedId = repository.saveEvent(updated)
                        checklistEventId = savedId
                        repository.replaceRemindersForEvent(savedId, current.selectedReminderMinutes.toList())
                    }
                }
            } else {
                val event = buildEventFromState(
                    current,
                    calendarId,
                    zone,
                    startLocal,
                    endLocal,
                    durationMinutes,
                    existing?.createdAtUtcMillis ?: 0L,
                ).copy(id = current.eventId ?: 0L)
                val savedId = repository.saveEvent(event)
                checklistEventId = savedId
                repository.replaceRemindersForEvent(savedId, current.selectedReminderMinutes.toList())
            }

            if (saveChecklist && checklistEventId != null) {
                val normalizedDrafts = if (checklistEventId != current.eventId) {
                    current.checklistDrafts.map { it.copy(id = 0L, eventId = checklistEventId) }
                } else {
                    current.checklistDrafts
                }
                if (normalizedDrafts != current.checklistItems || checklistEventId != current.eventId) {
                    checklistRepository.saveItems(checklistEventId, normalizedDrafts)
                }
            }

            reminderScheduler.scheduleNext()
            formState.update { it.copy(isSaving = false) }
            onSaved()
        }
    }

    fun delete(
        scope: RecurrenceEditScope = RecurrenceEditScope.ENTIRE_SERIES,
        onDeleted: () -> Unit,
    ) {
        val existing = loadedEvent ?: return
        val occStart = argOccurrenceStart
        viewModelScope.launch {
            if (existing.isRecurring && occStart != null) {
                when (scope) {
                    RecurrenceEditScope.THIS_OCCURRENCE -> {
                        repository.saveException(
                            EventException(
                                eventId = existing.id,
                                originalStartLocal = occStart,
                                isCancelled = true,
                            ),
                        )
                    }
                    RecurrenceEditScope.THIS_AND_FUTURE -> {
                        if (!occStart.isAfter(existing.startLocal ?: occStart)) {
                            repository.deleteEvent(existing.id)
                        } else {
                            repository.truncateSeriesFrom(existing, occStart)
                        }
                    }
                    RecurrenceEditScope.ENTIRE_SERIES -> repository.deleteEvent(existing.id)
                }
            } else {
                repository.deleteEvent(existing.id)
            }
            reminderScheduler.scheduleNext()
            onDeleted()
        }
    }

    private fun buildEventFromState(
        state: EventEditorUiState,
        calendarId: Long,
        zone: ZoneId,
        startLocal: LocalDateTime,
        endLocal: LocalDateTime,
        durationMinutes: Long,
        createdAt: Long,
    ) = Event(
        calendarId = calendarId,
        categoryId = state.categoryId,
        colorArgb = state.colorArgb,
        title = state.title.trim(),
        description = state.description.trim(),
        location = state.location.trim(),
        eventType = state.eventType,
        isAllDay = state.isAllDay,
        startLocal = if (state.isAllDay) null else startLocal,
        endLocal = if (state.isAllDay) null else endLocal,
        zoneId = if (state.isAllDay) null else zone,
        startDate = if (state.isAllDay) state.startDate else null,
        endDate = if (state.isAllDay) state.endDate else null,
        rrule = state.recurrencePreset.rrule,
        durationMinutes = if (state.isAllDay) null else durationMinutes,
        createdAtUtcMillis = createdAt,
    )

    companion object {
        fun validateEventRange(state: EventEditorUiState): String? = if (state.isAllDay) {
            if (state.endDate.isBefore(state.startDate)) {
                "End date cannot be before start date"
            } else {
                null
            }
        } else {
            val start = LocalDateTime.of(state.startDate, state.startTime)
            val end = LocalDateTime.of(state.endDate, state.endTime)
            if (!end.isAfter(start)) {
                "End time must be after start time"
            } else {
                null
            }
        }
    }
}
