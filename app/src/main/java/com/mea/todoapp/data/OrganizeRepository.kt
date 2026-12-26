package com.mea.todoapp.data

import androidx.room.withTransaction
import com.mea.todoapp.data.db.AppDatabase
import com.mea.todoapp.data.db.FilterEntity
import com.mea.todoapp.data.db.toDomain
import com.mea.todoapp.data.db.toEntity
import com.mea.todoapp.domain.ListSection
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.domain.Tag
import com.mea.todoapp.domain.TaskFilter
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.domain.named
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

data class SavedFilter(val id: Long, val name: String, val filter: TaskFilter)

/** Lists, tags and saved filters. */
@Singleton
class OrganizeRepository @Inject constructor(
    private val db: AppDatabase,
    private val clock: Clock,
) {
    private val dao = db.organizeDao()
    private val json = Json { ignoreUnknownKeys = true }

    val lists: Flow<List<TaskList>> = dao.observeLists().map { rows -> rows.map { it.list.toDomain(it.openCount) } }

    /** Those of all lists, each in the order of its list. */
    val sections: Flow<List<ListSection>> = dao.observeSections().map { rows -> rows.map { it.toDomain() } }

    val tags: Flow<List<Tag>> = dao.observeTags().map { rows -> rows.map { it.toDomain() } }

    val filters: Flow<List<SavedFilter>> = dao.observeFilters().map { rows ->
        rows.mapNotNull { row ->
            runCatching { SavedFilter(row.id, row.name, json.decodeFromString<TaskFilter>(row.criteria)) }.getOrNull()
        }
    }

    suspend fun saveList(list: TaskList): Long {
        val row = list.toEntity()
        if (row.id != 0L) return row.id.also { dao.upsertList(row) }
        val last = dao.lists().maxOfOrNull { it.sortOrder } ?: 0
        return dao.upsertList(row.copy(sortOrder = last + 1))
    }

    /** Matches ignoring case and Turkish letters, and creates the list when there is none by that name. */
    suspend fun resolveList(name: String): TaskList {
        dao.lists().named(name) { it.name }?.let { return it.toDomain() }
        val list = TaskList(0, name, Palette.colorFor(name), Palette.emojiFor(name), 0)
        return list.copy(id = saveList(list))
    }

    /** Tasks either move to the inbox or go to the trash with the list. */
    suspend fun deleteList(id: Long, deleteTasks: Boolean) = db.withTransaction {
        if (deleteTasks) db.taskDao().trashList(id, clock.millis())
        dao.deleteList(id)
    }

    suspend fun reorderLists(orderedIds: List<Long>) = db.withTransaction {
        val rows = dao.lists().associateBy { it.id }
        orderedIds.mapNotNull(rows::get).forEachIndexed { index, row -> dao.upsertList(row.copy(sortOrder = index)) }
    }

    suspend fun sectionsOf(listId: Long): List<ListSection> = dao.sections(listId).map { it.toDomain() }

    suspend fun addSection(listId: Long, name: String): ListSection {
        val last = dao.sections(listId).maxOfOrNull { it.sortOrder } ?: -1
        val section = ListSection(0, listId, name.trim(), last + 1)
        return section.copy(id = dao.upsertSection(section.toEntity()))
    }

    suspend fun saveSection(section: ListSection) {
        dao.upsertSection(section.toEntity())
    }

    /** Its tasks stay on the list, where they no longer belong to any section. */
    suspend fun deleteSection(id: Long) = dao.deleteSection(id)

    /** Moves a section [by] places within its list. */
    suspend fun moveSection(section: ListSection, by: Int) = db.withTransaction {
        val rows = dao.sections(section.listId).toMutableList()
        val from = rows.indexOfFirst { it.id == section.id }
        if (from < 0) return@withTransaction
        rows.add((from + by).coerceIn(0, rows.lastIndex), rows.removeAt(from))
        rows.forEachIndexed { index, row -> dao.upsertSection(row.copy(sortOrder = index)) }
    }

    /** Returns false when another tag already has this name. */
    suspend fun saveTag(tag: Tag): Boolean {
        val taken = dao.tags().any { it.id != tag.id && it.name.equals(tag.name, ignoreCase = true) }
        if (!taken) dao.upsertTag(tag.toEntity())
        return !taken
    }

    suspend fun deleteTag(tag: Tag) = dao.deleteTag(tag.toEntity())

    suspend fun saveFilter(name: String, filter: TaskFilter, id: Long = 0) {
        dao.upsertFilter(FilterEntity(id, name, json.encodeToString(TaskFilter.serializer(), filter)))
    }

    suspend fun deleteFilter(id: Long) = dao.deleteFilter(id)
}
