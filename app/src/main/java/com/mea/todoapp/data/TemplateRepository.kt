package com.mea.todoapp.data

import androidx.room.withTransaction
import com.mea.todoapp.data.db.AppDatabase
import com.mea.todoapp.data.db.TemplateEntity
import com.mea.todoapp.domain.ListSection
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.domain.Template
import com.mea.todoapp.domain.TemplateTask
import com.mea.todoapp.domain.named
import com.mea.todoapp.domain.templateOf
import com.mea.todoapp.domain.toTask
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private class TemplateContent(val sections: List<String> = emptyList(), val tasks: List<TemplateTask> = emptyList())

/** What came out of a template. */
class UsedTemplate(val listId: Long?, val isNewList: Boolean, val sections: List<Long>, val tasks: List<Long>)

/** Lists and tasks that were put aside to be used again. */
@Singleton
class TemplateRepository @Inject constructor(
    private val db: AppDatabase,
    private val tasks: TaskRepository,
    private val organize: OrganizeRepository,
) {
    private val dao = db.organizeDao()
    private val json = Json { ignoreUnknownKeys = true }

    val templates: Flow<List<Template>> = dao.observeTemplates().map { rows -> rows.mapNotNull { it.toDomain() } }

    suspend fun save(template: Template): Long {
        val content = json.encodeToString(TemplateContent.serializer(), TemplateContent(template.sections, template.tasks))
        return dao.upsertTemplate(TemplateEntity(template.id, template.name, template.emoji, template.color, content))
    }

    suspend fun delete(id: Long) = dao.deleteTemplate(id)

    /** Keeps the open tasks of [list], and the finished ones too if [withCompleted]. */
    suspend fun saveList(list: TaskList, name: String, withCompleted: Boolean): Long {
        val open = tasks.openTasksNow().filter { it.list?.id == list.id }
        // A repeating task is still open. Its finished turns would only come twice.
        val finished = if (!withCompleted) emptyList() else tasks.completedTasks().first()
            .filter { it.list?.id == list.id && it.recurrence == null }.sortedBy { it.sortOrder }
        return save(templateOf(name, list.emoji, list.color, open + finished, organize.sectionsOf(list.id)))
    }

    /** Puts the [chosen] tasks of [template] on [list], which is the inbox if it is null, or on a new list of its own. */
    suspend fun use(template: Template, chosen: List<TemplateTask>, list: TaskList?, isNewList: Boolean, start: LocalDate?): UsedTemplate = db.withTransaction {
        val target = if (!isNewList) list else TaskList(0, template.name, template.color, template.emoji, 0).let { it.copy(id = organize.saveList(it)) }
        val sections = target?.let { organize.sectionsOf(it.id) }.orEmpty().toMutableList()
        val needed = chosen.mapNotNull { it.section }.toSet()
        val added = mutableListOf<ListSection>()
        // A new list also gets those that stay empty: they were there for a reason.
        if (target != null) template.sections.filter { isNewList || it in needed }.forEach { name ->
            if (sections.named(name) { it.name } == null) added += organize.addSection(target.id, name).also { sections += it }
        }
        fun section(name: String?): ListSection? = name?.let { sections.named(it) { section -> section.name } }
        // Every new task goes on top, so the last one comes first.
        val ids = chosen.asReversed().map { task ->
            tasks.save(task.toTask(start, target, section(task.section), tasks.resolveTags(task.tags)))
        }
        UsedTemplate(target?.id, isNewList, added.map { it.id }, ids.asReversed())
    }

    /** Undoes [use]. */
    suspend fun takeBack(used: UsedTemplate) = db.withTransaction {
        tasks.deleteForever(used.tasks)
        used.sections.forEach { organize.deleteSection(it) }
        if (used.isNewList && used.listId != null) organize.deleteList(used.listId, deleteTasks = false)
    }

    private fun TemplateEntity.toDomain(): Template? = runCatching {
        val content = json.decodeFromString(TemplateContent.serializer(), content)
        Template(id, name, emoji, color, content.sections, content.tasks)
    }.getOrNull()
}
