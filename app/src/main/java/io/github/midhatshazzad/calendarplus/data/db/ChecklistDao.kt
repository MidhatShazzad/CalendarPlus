package io.github.midhatshazzad.calendarplus.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ChecklistDao {
    @Query("SELECT * FROM checklist_items WHERE eventId = :eventId ORDER BY position, id")
    fun observeItems(eventId: Long): Flow<List<ChecklistItemEntity>>

    @Query("SELECT * FROM checklist_item_states WHERE occurrenceStartLocal = :occurrenceStartLocal AND checklistItemId IN (SELECT id FROM checklist_items WHERE eventId = :eventId)")
    fun observeStates(eventId: Long, occurrenceStartLocal: String): Flow<List<ChecklistItemStateEntity>>

    @Insert
    suspend fun insertItem(item: ChecklistItemEntity): Long

    @Query("DELETE FROM checklist_items WHERE id = :itemId AND eventId = :eventId")
    suspend fun deleteItem(itemId: Long, eventId: Long)

    @Insert(onConflict = androidx.room3.OnConflictStrategy.REPLACE)
    suspend fun setState(state: ChecklistItemStateEntity)

    @Query("SELECT * FROM checklist_templates ORDER BY name")
    fun observeTemplates(): Flow<List<ChecklistTemplateEntity>>

    @Query("DELETE FROM checklist_items WHERE eventId = :eventId")
    suspend fun deleteItemsForEvent(eventId: Long)

    @Query("SELECT * FROM checklist_templates ORDER BY name")
    suspend fun getTemplates(): List<ChecklistTemplateEntity>

    @Query("SELECT * FROM checklist_items WHERE eventId = :eventId ORDER BY position, id")
    suspend fun getItems(eventId: Long): List<ChecklistItemEntity>

    @Query("SELECT * FROM checklist_template_items WHERE templateId = :templateId ORDER BY position, id")
    suspend fun getTemplateItems(templateId: Long): List<ChecklistTemplateItemEntity>

    @Insert
    suspend fun insertTemplate(template: ChecklistTemplateEntity): Long

    @Insert
    suspend fun insertTemplateItems(items: List<ChecklistTemplateItemEntity>)

    @Insert
    suspend fun insertItems(items: List<ChecklistItemEntity>)

    @Query("DELETE FROM checklist_templates WHERE id = :templateId")
    suspend fun deleteTemplate(templateId: Long)

    @Transaction
    suspend fun replaceEventItems(eventId: Long, titles: List<String>) {
        deleteItemsForEvent(eventId)
        insertItems(titles.mapIndexed { index, title ->
            ChecklistItemEntity(eventId = eventId, title = title, position = index)
        })
    }

    @Transaction
    suspend fun saveTemplate(name: String, titles: List<String>) {
        val id = insertTemplate(ChecklistTemplateEntity(name = name))
        insertTemplateItems(titles.mapIndexed { index, title -> ChecklistTemplateItemEntity(templateId = id, title = title, position = index) })
    }
}
