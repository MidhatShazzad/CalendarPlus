package io.github.midhatshazzad.calendarplus.domain.model

data class ChecklistItem(
    val id: Long = 0,
    val eventId: Long,
    val title: String,
    val position: Int,
)

data class ChecklistItemState(
    val checklistItemId: Long,
    val occurrenceStartLocal: String,
    val isComplete: Boolean,
)

data class ChecklistTemplate(
    val id: Long = 0,
    val name: String,
)

data class ChecklistTemplateItem(
    val id: Long = 0,
    val templateId: Long,
    val title: String,
    val position: Int,
)
