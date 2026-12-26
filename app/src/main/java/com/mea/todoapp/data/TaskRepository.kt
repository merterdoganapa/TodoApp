package com.mea.todoapp.data

import androidx.room.withTransaction
import com.mea.todoapp.data.db.AppDatabase
import com.mea.todoapp.data.db.ReminderEntity
import com.mea.todoapp.data.db.SubtaskEntity
import com.mea.todoapp.data.db.TagEntity
import com.mea.todoapp.data.db.TaskEntity
import com.mea.todoapp.data.db.TaskTagEntity
import com.mea.todoapp.data.db.TaskWithDetails
import com.mea.todoapp.data.db.toDomain
import com.mea.todoapp.di.AppScope
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.domain.Priority
import com.mea.todoapp.domain.Recurrence
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.folded
import com.mea.todoapp.domain.named
import com.mea.todoapp.domain.toMinuteOfDay
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

@Singleton
class TaskRepository @Inject constructor(
    private val db: AppDatabase,
    private val clock: Clock,
    @AppScope scope: CoroutineScope,
) {
    private val dao = db.taskDao()

    /** Everything not completed and not in the trash. Screens narrow this down in memory. */
    val openTasks: Flow<List<Task>> = dao.observeOpen().toTasks()
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    val trash: Flow<List<Task>> = dao.observeTrash().toTasks()

    fun completedTasks(since: Instant = Instant.EPOCH, limit: Int = 1_000): Flow<List<Task>> =
        dao.observeCompleted(since.toEpochMilli(), limit).toTasks()

    suspend fun openTasksNow(): List<Task> = dao.open().map { it.toDomain() }

    suspend fun task(id: Long): Task? = dao.details(id)?.toDomain()

    /** Creates or updates [task] together with its subtasks, tags and reminders. Returns its id. */
    suspend fun save(task: Task): Long = db.withTransaction {
        val existing = if (task.id == 0L) null else dao.get(task.id)
        val moved = existing != null &&
            (existing.dueDay != task.dueDate?.toEpochDay() || existing.dueMinute != task.dueTime?.toMinuteOfDay())
        val row = TaskEntity(
            id = existing?.id ?: 0,
            title = task.title.trim(),
            notes = task.notes.trim(),
            listId = task.list?.id,
            priority = task.priority.ordinal,
            dueDay = task.dueDate?.toEpochDay(),
            dueMinute = task.dueTime?.takeIf { task.dueDate != null }?.toMinuteOfDay(),
            recurrence = task.recurrence?.takeIf { task.dueDate != null }?.encode(),
            isPinned = task.isPinned,
            isCompleted = existing?.isCompleted ?: false,
            completedAt = existing?.completedAt,
            createdAt = existing?.createdAt ?: clock.millis(),
            deletedAt = existing?.deletedAt,
            sortOrder = existing?.sortOrder ?: topSortOrder(),
            snoozedUntil = existing?.snoozedUntil?.takeUnless { moved },
            nextOccurrenceId = existing?.nextOccurrenceId,
            durationMinutes = task.durationMinutes,
            sectionId = task.sectionId?.takeIf { task.list != null },
        )
        val id = if (existing == null) dao.insert(row) else row.id.also { dao.update(row) }
        writeDetails(
            id = id,
            subtasks = task.subtasks.filter { it.title.isNotBlank() }.map { it.title.trim() to it.isDone },
            tagIds = task.tags.map { it.id },
            reminders = if (task.dueDate == null) emptyList() else task.reminders,
        )
        id
    }

    /**
     * Completes a task. A repeating one leaves this occurrence in the history and continues as a new
     * task on the next date.
     */
    suspend fun complete(id: Long): Unit = db.withTransaction {
        val details = dao.details(id) ?: return@withTransaction
        val task = details.task
        if (task.isCompleted) return@withTransaction
        val rule = Recurrence.decode(task.recurrence)
        val nextDate = task.dueDay?.let { due -> rule?.nextDate(LocalDate.ofEpochDay(due), today()) }
        val nextId = if (rule != null && nextDate != null) {
            val nextRow = task.copy(
                id = 0,
                dueDay = nextDate.toEpochDay(),
                recurrence = rule.advanced().encode(),
                createdAt = clock.millis(),
                snoozedUntil = null,
            )
            dao.insert(nextRow).also { newId ->
                writeDetails(
                    id = newId,
                    subtasks = details.subtasks.sortedBy { it.sortOrder }.map { it.title to false },
                    tagIds = details.tags.map { it.id },
                    reminders = details.reminders.map { it.minutesBefore },
                )
            }
        } else {
            null
        }
        dao.update(
            task.copy(
                isCompleted = true,
                completedAt = clock.millis(),
                snoozedUntil = null,
                nextOccurrenceId = nextId,
            ),
        )
    }

    /** Reopens a task, taking back the next occurrence that completing it had created. */
    suspend fun reopen(id: Long): Unit = db.withTransaction {
        val task = dao.get(id) ?: return@withTransaction
        if (!task.isCompleted) return@withTransaction
        val next = task.nextOccurrenceId?.let { dao.get(it) }
        val canTakeBack = next != null && !next.isCompleted && next.deletedAt == null
        if (canTakeBack) dao.deleteForever(listOf(next.id))
        dao.update(
            task.copy(
                isCompleted = false,
                completedAt = null,
                nextOccurrenceId = null,
                // The series already went on elsewhere: reopening must not start a second one.
                recurrence = task.recurrence.takeIf { canTakeBack || task.nextOccurrenceId == null },
            ),
        )
    }

    suspend fun setCompleted(id: Long, completed: Boolean) = if (completed) complete(id) else reopen(id)

    suspend fun setSubtaskDone(subtaskId: Long, done: Boolean) = dao.setSubtaskDone(subtaskId, done)

    suspend fun reschedule(ids: Collection<Long>, date: LocalDate?) = change(ids) {
        it.copy(
            dueDay = date?.toEpochDay(),
            dueMinute = it.dueMinute.takeIf { date != null },
            recurrence = it.recurrence.takeIf { date != null },
            snoozedUntil = null,
        )
    }

    /** Puts tasks on the day at the given minutes. One that had no time yet also gets [reminder]. */
    suspend fun setTimes(minutes: Map<Long, Int>, reminder: Int?) = db.withTransaction {
        minutes.keys.chunked(CHUNK).flatMap { dao.get(it) }.forEach { row ->
            dao.update(row.copy(dueMinute = minutes[row.id], snoozedUntil = null))
            val hasReminders = dao.details(row.id)?.reminders?.isNotEmpty() == true
            if (row.dueMinute == null && reminder != null && !hasReminders) dao.insertReminders(listOf(ReminderEntity(row.id, reminder)))
        }
    }

    suspend fun setDuration(id: Long, minutes: Int?) = change(listOf(id)) { it.copy(durationMinutes = minutes) }

    suspend fun setPriority(ids: Collection<Long>, priority: Priority) =
        change(ids) { it.copy(priority = priority.ordinal) }

    suspend fun setPinned(ids: Collection<Long>, pinned: Boolean) = change(ids) { it.copy(isPinned = pinned) }

    suspend fun moveToList(ids: Collection<Long>, listId: Long?) = change(ids) {
        it.copy(listId = listId, sectionId = it.sectionId.takeIf { _ -> it.listId == listId })
    }

    /** Puts a task into a section of its list. [orderedIds] is what the section looks like afterwards. */
    suspend fun place(id: Long, sectionId: Long?, orderedIds: List<Long>) = db.withTransaction {
        change(listOf(id)) { it.copy(sectionId = sectionId) }
        reorder(orderedIds)
    }

    suspend fun moveToTrash(ids: Collection<Long>) = change(ids) { it.copy(deletedAt = clock.millis()) }

    suspend fun restore(ids: Collection<Long>) = change(ids) { it.copy(deletedAt = null) }

    suspend fun deleteForever(ids: Collection<Long>) = ids.chunked(CHUNK).forEach { dao.deleteForever(it) }

    suspend fun purgeOldTrash() = dao.purgeTrash(clock.instant().minus(TRASH_LIFETIME).toEpochMilli())

    suspend fun snooze(id: Long, until: Instant) = dao.snooze(id, until.toEpochMilli())

    /** Due moments of snoozed tasks, by task id. */
    suspend fun snoozes(): Map<Long, Instant> = dao.open()
        .mapNotNull { row -> row.task.snoozedUntil?.let { row.task.id to Instant.ofEpochMilli(it) } }
        .toMap()

    suspend fun duplicate(id: Long): Long? {
        val task = task(id) ?: return null
        return save(task.copy(id = 0, subtasks = task.subtasks.map { it.copy(isDone = false) }))
    }

    /** Stores the order shown on screen. Reuses the existing sort keys so other lists are unaffected. */
    suspend fun reorder(orderedIds: List<Long>) = db.withTransaction {
        val rows = orderedIds.chunked(CHUNK).flatMap { dao.get(it) }.associateBy { it.id }
        val ordered = orderedIds.mapNotNull(rows::get)
        var previous = Long.MIN_VALUE
        val keys = ordered.map { it.sortOrder }.sorted().map { key ->
            maxOf(key, previous + if (previous == Long.MIN_VALUE) 0 else 1).also { previous = it }
        }
        dao.update(ordered.mapIndexed { index, row -> row.copy(sortOrder = keys[index]) })
    }

    /** Finds tags by name, ignoring case and Turkish letters, and creates the ones that do not exist yet. */
    suspend fun resolveTags(names: List<String>) = db.withTransaction {
        val organize = db.organizeDao()
        val known = organize.tags()
        names.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy(::folded).map { name ->
            val tag = known.named(name) { it.name }
                ?: TagEntity(name = name, color = Palette.colorFor(name)).let { it.copy(id = organize.upsertTag(it)) }
            tag.toDomain()
        }
    }

    private suspend fun change(ids: Collection<Long>, transform: (TaskEntity) -> TaskEntity) = db.withTransaction {
        ids.chunked(CHUNK).forEach { chunk -> dao.update(dao.get(chunk).map(transform)) }
    }

    private suspend fun writeDetails(
        id: Long,
        subtasks: List<Pair<String, Boolean>>,
        tagIds: List<Long>,
        reminders: List<Int>,
    ) {
        dao.clearSubtasks(id)
        dao.insertSubtasks(
            subtasks.mapIndexed { index, (title, done) ->
                SubtaskEntity(taskId = id, title = title, isDone = done, sortOrder = index)
            },
        )
        dao.clearTaskTags(id)
        dao.insertTaskTags(tagIds.map { TaskTagEntity(id, it) })
        dao.clearReminders(id)
        dao.insertReminders(reminders.map { ReminderEntity(id, it) })
    }

    private suspend fun topSortOrder(): Long = (dao.minSortOrder() ?: 0) - 1

    private fun today(): LocalDate = LocalDate.now(clock)

    private fun Flow<List<TaskWithDetails>>.toTasks() = map { rows -> rows.map { it.toDomain() } }

    companion object {
        val TRASH_LIFETIME: Duration = Duration.ofDays(30)

        /** SQLite limits the number of bound arguments per statement. */
        private const val CHUNK = 500
    }
}
