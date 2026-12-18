package io.github.midhatshazzad.calendarplus.data.repo

import io.github.midhatshazzad.calendarplus.data.db.ChecklistDao
import io.github.midhatshazzad.calendarplus.data.db.ChecklistItemEntity
import io.github.midhatshazzad.calendarplus.data.db.ChecklistItemStateEntity
import io.github.midhatshazzad.calendarplus.data.db.ChecklistTemplateItemEntity
import io.github.midhatshazzad.calendarplus.data.db.toDomain
import io.github.midhatshazzad.calendarplus.domain.model.ChecklistItem
import io.github.midhatshazzad.calendarplus.domain.model.ChecklistTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChecklistRepository @Inject constructor(private val dao: ChecklistDao) {
    fun observeItems(eventId: Long): Flow<List<ChecklistItem>> =
        dao.observeItems(eventId).map { list -> list.map { it.toDomain() } }

    fun observeTemplates(): Flow<List<ChecklistTemplate>> =
        dao.observeTemplates().map { list -> list.map { it.toDomain() } }

    fun observeStates(eventId: Long, occurrence: String): Flow<Map<Long, Boolean>> =
        dao.observeStates(eventId, occurrence).map { states -> states.associate { it.checklistItemId to it.isComplete } }

    suspend fun saveItems(eventId: Long, items: List<ChecklistItem>) {
        val cleaned = items.mapNotNull { item ->
            val cleanTitle = item.title.trim()
            if (cleanTitle.isEmpty()) null else ChecklistItemEntity(id = item.id, eventId = eventId, title = cleanTitle, position = item.position)
        }
        dao.syncEventItems(eventId, cleaned)
    }

    suspend fun setComplete(itemId: Long, occurrence: String, complete: Boolean) =
        dao.setState(ChecklistItemStateEntity(itemId, occurrence, complete))

    suspend fun saveTemplate(name: String, titles: List<String>) {
        val cleanName = name.trim()
        val cleanTitles = titles.map(String::trim).filter(String::isNotEmpty)
        if (cleanName.isNotEmpty() && cleanTitles.isNotEmpty()) dao.saveTemplate(cleanName, cleanTitles)
    }

    suspend fun templateItems(templateId: Long): List<String> =
        dao.getTemplateItems(templateId).map(ChecklistTemplateItemEntity::title)

    suspend fun deleteTemplate(templateId: Long) = dao.deleteTemplate(templateId)

    suspend fun getItems(eventId: Long): List<ChecklistItem> =
        dao.getItems(eventId).map { it.toDomain() }

    suspend fun getTemplates(): List<ChecklistTemplate> =
        dao.getTemplates().map { it.toDomain() }
}
