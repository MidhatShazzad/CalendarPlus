package io.github.midhatshazzad.calendarplus.feature.events

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.data.repo.ChecklistRepository
import io.github.midhatshazzad.calendarplus.data.db.ChecklistTemplateEntity
import io.github.midhatshazzad.calendarplus.data.db.ChecklistItemEntity
import kotlinx.coroutines.flow.first
import io.github.midhatshazzad.calendarplus.domain.model.Category
import io.github.midhatshazzad.calendarplus.domain.model.Event
import io.github.midhatshazzad.calendarplus.domain.model.EventException
import io.github.midhatshazzad.calendarplus.domain.model.EventType
import io.github.midhatshazzad.calendarplus.reminders.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    val isRecurringSeries: Boolean = false,
    val hasOccurrenceContext: Boolean = false,
    val checklistTitles: List<String> = emptyList(),
    val checklistTemplates: List<ChecklistTemplateEntity> = emptyList(),
    val completedChecklistIds: Set<Long> = emptySet(),
    val checklistItems: List<ChecklistItemEntity> = emptyList(),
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
            val existingEvent = argEventId?.let { repository.getEventById(it) }
            val items = argEventId?.let { checklistRepository.getItems(it) }.orEmpty()
            val itemEntities = argEventId?.let { checklistRepository.observeItems(it).first() }.orEmpty()
            val occurrence = (argOccurrenceStart ?: existingEvent?.startLocal ?: existingEvent?.startDate?.atStartOfDay()
                ?: LocalDateTime.of(formState.value.startDate, formState.value.startTime)).toString()
            val completed = argEventId?.let { checklistRepository.observeStates(it, occurrence).first() }.orEmpty()
                .filterValues { it }.keys
            formState.update {
                it.copy(
                    checklistTemplates = templates,
                    checklistTitles = items,
                    checklistItems = itemEntities,
                    completedChecklistIds = completed,
                )
            }
        }
        if (argEventId != null) {
            viewModelScope.launch {
                val existing = repository.getEventById(argEventId) ?: return@launch
                loadedEvent = existing
                val preset = RecurrencePreset.entries.firstOrNull { it.rrule == existing.rrule }
                    ?: RecurrencePreset.NONE
                val occStart = argOccurrenceStart
                val startD = occStart?.toLocalDate()
                    ?: existing.startDate
                    ?: existing.startLocal?.toLocalDate()
                    ?: argInitialDate
                val endD = if (occStart != null && existing.isAllDay && existing.startDate != null && existing.endDate != null) {
                    val days = Duration.between(existing.startDate.atStartOfDay(), existing.endDate.atStartOfDay()).toDays()
                    startD.plusDays(days)
                } else if (occStart != null) {
                    startD
                } else {
                    existing.endDate ?: existing.endLocal?.toLocalDate() ?: startD
                }
                val startT = occStart?.toLocalTime() ?: existing.startLocal?.toLocalTime() ?: LocalTime.of(9, 0)
                val endT = existing.durationMinutes?.let { startT.plusMinutes(it) }
                    ?: existing.endLocal?.toLocalTime()
                    ?: startT.plusHours(1)

                val reminders = repository.getRemindersForEvent(argEventId)

                formState.update {
                    it.copy(
                        eventId = existing.id,
                        title = existing.title,
                        description = existing.description,
                        location = existing.location,
                        eventType = existing.eventType,
                        isAllDay = existing.isAllDay,
                        startDate = startD,
                        endDate = endD,
                        startTime = startT,
                        endTime = endT,
                        categoryId = existing.categoryId,
                        colorArgb = existing.colorArgb,
                        recurrencePreset = preset,
                        selectedReminderMinutes = reminders.map { r -> r.minutesBefore }.toSet(),
                        isRecurringSeries = existing.isRecurring,
                    )
                }
            }
        }
    }

    fun updateChecklistTitle(index: Int, title: String) = formState.update { state ->
        state.copy(checklistTitles = state.checklistTitles.mapIndexed { i, old -> if (i == index) title else old })
    }
    fun addChecklistItem() = formState.update { it.copy(checklistTitles = it.checklistTitles + "") }
    fun removeChecklistItem(index: Int) = formState.update { it.copy(checklistTitles = it.checklistTitles.filterIndexed { i, _ -> i != index }) }
    fun applyChecklistTemplate(templateId: Long) {
        viewModelScope.launch {
            val titles = checklistRepository.templateItems(templateId)
            formState.update { it.copy(checklistTitles = titles) }
        }
    }
    fun saveChecklistTemplate(name: String) {
        viewModelScope.launch {
            checklistRepository.saveTemplate(name, formState.value.checklistTitles)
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
            )
        } else {
            it.copy(isAllDay = false)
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
        it.copy(startDate = value, endDate = end)
    }
    fun updateEndDate(value: LocalDate) = formState.update {
        val clamped = if (value.isBefore(it.startDate)) it.startDate else value
        it.copy(endDate = clamped)
    }
    fun updateStartTime(value: LocalTime) = formState.update {
        val end = if (it.startDate == it.endDate && !it.endTime.isAfter(value)) {
            value.plusHours(1)
        } else {
            it.endTime
        }
        it.copy(startTime = value, endTime = end)
    }
    fun updateEndTime(value: LocalTime) = formState.update { it.copy(endTime = value) }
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
        if (formState.value.title.isBlank()) {
            formState.update { it.copy(titleError = true) }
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
            var checklistEventId = existing?.id ?: current.eventId

            if (existing != null && existing.isRecurring && occStart != null) {
                when (scope) {
                    RecurrenceEditScope.THIS_OCCURRENCE -> {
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

            val existingChecklistTitles = current.checklistItems.map { it.title }
            if (current.checklistTitles.map(String::trim).filter(String::isNotEmpty) != existingChecklistTitles) {
                checklistEventId?.let { checklistRepository.saveItems(it, current.checklistTitles) }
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
}
