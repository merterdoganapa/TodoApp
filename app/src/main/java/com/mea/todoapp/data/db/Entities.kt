package com.mea.todoapp.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlinx.serialization.Serializable

/*
 * Columns hold plain numbers (epoch days, minutes of the day, epoch milliseconds) so the same classes
 * can be written to backups as they are. Mappers.kt turns them into the domain types the app uses.
 */

@Serializable
@Entity(tableName = "lists")
data class ListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int,
    val emoji: String,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
)

/** A part of a list, or a column when the list is shown as a board. */
@Serializable
@Entity(
    tableName = "sections",
    foreignKeys = [ForeignKey(ListEntity::class, ["id"], ["listId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("listId")],
)
data class SectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listId: Long,
    val name: String,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(ListEntity::class, ["id"], ["listId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("listId"), Index("dueDay"), Index("isCompleted", "completedAt"), Index("deletedAt")],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val listId: Long? = null,
    val priority: Int = 0,
    val dueDay: Long? = null,
    val dueMinute: Int? = null,
    val recurrence: String? = null,
    val isPinned: Boolean = false,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long,
    val deletedAt: Long? = null,
    val sortOrder: Long = 0,
    /** Set by "snooze": one extra alert at this moment. */
    val snoozedUntil: Long? = null,
    /** On a completed occurrence of a repeating task: the occurrence created in its place. */
    val nextOccurrenceId: Long? = null,
    val durationMinutes: Int? = null,
    /** May point to a section that is gone, which means the same as none. */
    val sectionId: Long? = null,
)

@Serializable
@Entity(
    tableName = "subtasks",
    foreignKeys = [ForeignKey(TaskEntity::class, ["id"], ["taskId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("taskId")],
)
data class SubtaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val title: String,
    val isDone: Boolean = false,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(tableName = "tags", indices = [Index("name", unique = true)])
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int,
)

@Serializable
@Entity(
    tableName = "task_tags",
    primaryKeys = ["taskId", "tagId"],
    foreignKeys = [
        ForeignKey(TaskEntity::class, ["id"], ["taskId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(TagEntity::class, ["id"], ["tagId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("tagId")],
)
data class TaskTagEntity(val taskId: Long, val tagId: Long)

@Serializable
@Entity(
    tableName = "reminders",
    primaryKeys = ["taskId", "minutesBefore"],
    foreignKeys = [ForeignKey(TaskEntity::class, ["id"], ["taskId"], onDelete = ForeignKey.CASCADE)],
)
data class ReminderEntity(val taskId: Long, val minutesBefore: Int)

@Serializable
@Entity(tableName = "filters")
data class FilterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** A serialized TaskFilter. */
    val criteria: String,
)

@Serializable
@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val color: Int,
    /** The serialized tasks and sections. */
    val content: String,
)

@Serializable
@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val color: Int,
    /** Bit 0 is Monday. */
    val weekdays: Int,
    val target: Int = 1,
    val reminderMinute: Int? = null,
    val startDay: Long,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(
    tableName = "habit_logs",
    primaryKeys = ["habitId", "day"],
    foreignKeys = [ForeignKey(HabitEntity::class, ["id"], ["habitId"], onDelete = ForeignKey.CASCADE)],
)
data class HabitLogEntity(val habitId: Long, val day: Long, val count: Int)

@Serializable
@Entity(
    tableName = "focus_sessions",
    foreignKeys = [ForeignKey(TaskEntity::class, ["id"], ["taskId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("taskId"), Index("startedAt")],
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long?,
    /** Kept so the history stays readable after the task is gone. */
    val taskTitle: String?,
    val startedAt: Long,
    val minutes: Int,
)

data class TaskWithDetails(
    @Embedded val task: TaskEntity,
    @Relation(parentColumn = "listId", entityColumn = "id") val list: ListEntity?,
    @Relation(parentColumn = "id", entityColumn = "taskId") val subtasks: List<SubtaskEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(TaskTagEntity::class, parentColumn = "taskId", entityColumn = "tagId"),
    ) val tags: List<TagEntity>,
    @Relation(parentColumn = "id", entityColumn = "taskId") val reminders: List<ReminderEntity>,
)

data class ListWithCount(@Embedded val list: ListEntity, val openCount: Int)

data class HabitWithLogs(
    @Embedded val habit: HabitEntity,
    @Relation(parentColumn = "id", entityColumn = "habitId") val logs: List<HabitLogEntity>,
)
