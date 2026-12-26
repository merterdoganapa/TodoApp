package com.mea.todoapp.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

class FinishedRow(val completedAt: Long, val dueDay: Long?)

@Dao
interface TaskDao {
    @Transaction
    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND deletedAt IS NULL ORDER BY sortOrder, id")
    fun observeOpen(): Flow<List<TaskWithDetails>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND deletedAt IS NULL ORDER BY sortOrder, id")
    suspend fun open(): List<TaskWithDetails>

    @Transaction
    @Query(
        "SELECT * FROM tasks WHERE isCompleted = 1 AND deletedAt IS NULL AND completedAt >= :since " +
            "ORDER BY completedAt DESC LIMIT :limit",
    )
    fun observeCompleted(since: Long, limit: Int): Flow<List<TaskWithDetails>>

    /** All that was ever finished, even if it is in the trash by now, and only what counting needs. */
    @Query("SELECT completedAt, dueDay FROM tasks WHERE isCompleted = 1 AND completedAt IS NOT NULL")
    fun observeFinished(): Flow<List<FinishedRow>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<TaskWithDetails>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun details(id: Long): TaskWithDetails?

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE id IN (:ids)")
    suspend fun get(ids: Collection<Long>): List<TaskEntity>

    @Query("SELECT MIN(sortOrder) FROM tasks")
    suspend fun minSortOrder(): Long?

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Update
    suspend fun update(tasks: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id IN (:ids)")
    suspend fun deleteForever(ids: Collection<Long>)

    @Query("DELETE FROM tasks WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeTrash(before: Long)

    @Query("UPDATE tasks SET deletedAt = :at WHERE listId = :listId AND deletedAt IS NULL")
    suspend fun trashList(listId: Long, at: Long)

    @Query("UPDATE tasks SET snoozedUntil = :until WHERE id = :id")
    suspend fun snooze(id: Long, until: Long?)

    @Insert
    suspend fun insertSubtasks(subtasks: List<SubtaskEntity>)

    @Query("DELETE FROM subtasks WHERE taskId = :taskId")
    suspend fun clearSubtasks(taskId: Long)

    @Query("UPDATE subtasks SET isDone = :done WHERE id = :id")
    suspend fun setSubtaskDone(id: Long, done: Boolean)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTaskTags(tags: List<TaskTagEntity>)

    @Query("DELETE FROM task_tags WHERE taskId = :taskId")
    suspend fun clearTaskTags(taskId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReminders(reminders: List<ReminderEntity>)

    @Query("DELETE FROM reminders WHERE taskId = :taskId")
    suspend fun clearReminders(taskId: Long)
}

@Dao
interface OrganizeDao {
    @Query(
        "SELECT lists.*, (SELECT COUNT(*) FROM tasks WHERE listId = lists.id AND isCompleted = 0 " +
            "AND deletedAt IS NULL) AS openCount FROM lists ORDER BY sortOrder, id",
    )
    fun observeLists(): Flow<List<ListWithCount>>

    @Query("SELECT * FROM lists ORDER BY sortOrder, id")
    suspend fun lists(): List<ListEntity>

    @Upsert
    suspend fun upsertList(list: ListEntity): Long

    @Query("DELETE FROM lists WHERE id = :id")
    suspend fun deleteList(id: Long)

    @Query("SELECT * FROM sections ORDER BY listId, sortOrder, id")
    fun observeSections(): Flow<List<SectionEntity>>

    @Query("SELECT * FROM sections WHERE listId = :listId ORDER BY sortOrder, id")
    suspend fun sections(listId: Long): List<SectionEntity>

    @Upsert
    suspend fun upsertSection(section: SectionEntity): Long

    @Query("DELETE FROM sections WHERE id = :id")
    suspend fun deleteSection(id: Long)

    @Query("SELECT * FROM templates ORDER BY name COLLATE NOCASE")
    fun observeTemplates(): Flow<List<TemplateEntity>>

    @Upsert
    suspend fun upsertTemplate(template: TemplateEntity): Long

    @Query("DELETE FROM templates WHERE id = :id")
    suspend fun deleteTemplate(id: Long)

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE")
    fun observeTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags")
    suspend fun tags(): List<TagEntity>

    @Upsert
    suspend fun upsertTag(tag: TagEntity): Long

    @Delete
    suspend fun deleteTag(tag: TagEntity)

    @Query("SELECT * FROM filters ORDER BY name COLLATE NOCASE")
    fun observeFilters(): Flow<List<FilterEntity>>

    @Upsert
    suspend fun upsertFilter(filter: FilterEntity): Long

    @Query("DELETE FROM filters WHERE id = :id")
    suspend fun deleteFilter(id: Long)
}

@Dao
interface HabitDao {
    @Transaction
    @Query("SELECT * FROM habits ORDER BY sortOrder, id")
    fun observe(): Flow<List<HabitWithLogs>>

    @Transaction
    @Query("SELECT * FROM habits ORDER BY sortOrder, id")
    suspend fun all(): List<HabitWithLogs>

    @Upsert
    suspend fun upsert(habit: HabitEntity): Long

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT count FROM habit_logs WHERE habitId = :habitId AND day = :day")
    suspend fun count(habitId: Long, day: Long): Int?

    @Upsert
    suspend fun upsertLog(log: HabitLogEntity)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND day = :day")
    suspend fun deleteLog(habitId: Long, day: Long)
}

@Dao
interface FocusDao {
    @Query("SELECT * FROM focus_sessions WHERE startedAt >= :since ORDER BY startedAt DESC")
    fun observeSince(since: Long): Flow<List<FocusSessionEntity>>

    @Insert
    suspend fun insert(session: FocusSessionEntity)
}

/** Whole-table access for backup and restore. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM lists") suspend fun lists(): List<ListEntity>
    @Query("SELECT * FROM sections") suspend fun sections(): List<SectionEntity>
    @Query("SELECT * FROM templates") suspend fun templates(): List<TemplateEntity>
    @Query("SELECT * FROM tasks") suspend fun tasks(): List<TaskEntity>
    @Query("SELECT * FROM subtasks") suspend fun subtasks(): List<SubtaskEntity>
    @Query("SELECT * FROM tags") suspend fun tags(): List<TagEntity>
    @Query("SELECT * FROM task_tags") suspend fun taskTags(): List<TaskTagEntity>
    @Query("SELECT * FROM reminders") suspend fun reminders(): List<ReminderEntity>
    @Query("SELECT * FROM filters") suspend fun filters(): List<FilterEntity>
    @Query("SELECT * FROM habits") suspend fun habits(): List<HabitEntity>
    @Query("SELECT * FROM habit_logs") suspend fun habitLogs(): List<HabitLogEntity>
    @Query("SELECT * FROM focus_sessions") suspend fun focusSessions(): List<FocusSessionEntity>

    @Insert suspend fun insertLists(rows: List<ListEntity>)
    @Insert suspend fun insertSections(rows: List<SectionEntity>)
    @Insert suspend fun insertTemplates(rows: List<TemplateEntity>)
    @Insert suspend fun insertTasks(rows: List<TaskEntity>)
    @Insert suspend fun insertSubtasks(rows: List<SubtaskEntity>)
    @Insert suspend fun insertTags(rows: List<TagEntity>)
    @Insert suspend fun insertTaskTags(rows: List<TaskTagEntity>)
    @Insert suspend fun insertReminders(rows: List<ReminderEntity>)
    @Insert suspend fun insertFilters(rows: List<FilterEntity>)
    @Insert suspend fun insertHabits(rows: List<HabitEntity>)
    @Insert suspend fun insertHabitLogs(rows: List<HabitLogEntity>)
    @Insert suspend fun insertFocusSessions(rows: List<FocusSessionEntity>)

    // Subtasks, tags on tasks, reminders, sections and habit logs go with their parents.
    @Query("DELETE FROM focus_sessions") suspend fun clearFocusSessions()
    @Query("DELETE FROM tasks") suspend fun clearTasks()
    @Query("DELETE FROM lists") suspend fun clearLists()
    @Query("DELETE FROM templates") suspend fun clearTemplates()
    @Query("DELETE FROM tags") suspend fun clearTags()
    @Query("DELETE FROM filters") suspend fun clearFilters()
    @Query("DELETE FROM habits") suspend fun clearHabits()
}
