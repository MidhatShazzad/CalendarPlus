package io.github.midhatshazzad.calendarplus.data.repo

import io.github.midhatshazzad.calendarplus.data.db.ChecklistDao
import io.github.midhatshazzad.calendarplus.data.db.ChecklistItemEntity
import io.github.midhatshazzad.calendarplus.data.db.ChecklistItemStateEntity
import io.github.midhatshazzad.calendarplus.data.db.ChecklistTemplateEntity
import io.github.midhatshazzad.calendarplus.data.db.ChecklistTemplateItemEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChecklistRepository @Inject constructor(private val dao: ChecklistDao) {
    fun observeItems(eventId: Long): Flow<List<ChecklistItemEntity>> = dao.observeItems(eventId)
    fun observeTemplates(): Flow<List<ChecklistTemplateEntity>> = dao.observeTemplates()
    fun observeStates(eventId: Long, occurrence: String): Flow<Map<Long, Boolean>> =
        dao.observeStates(eventId, occurrence).map { states -> states.associate { it.checklistItemId to it.isComplete } }

    suspend fun saveItems(eventId: Long, titles: List<String>) = dao.replaceEventItems(
        eventId,
        titles.map(String::trim).filter(String::isNotEmpty),
    )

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
    suspend fun getItems(eventId: Long): List<String> = dao.getItems(eventId).map(ChecklistItemEntity::title)
    suspend fun getTemplates(): List<ChecklistTemplateEntity> = dao.getTemplates()
}
