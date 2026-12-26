package com.mea.todoapp.data.db

import com.mea.todoapp.domain.FocusSession
import com.mea.todoapp.domain.Habit
import com.mea.todoapp.domain.ListSection
import com.mea.todoapp.domain.Priority
import com.mea.todoapp.domain.Recurrence
import com.mea.todoapp.domain.Subtask
import com.mea.todoapp.domain.Tag
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.domain.minuteOfDay
import com.mea.todoapp.domain.toMinuteOfDay
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

fun ListEntity.toDomain(openCount: Int = 0) = TaskList(id, name, color, emoji, sortOrder, isArchived, openCount)
fun TaskList.toEntity() = ListEntity(id, name, color, emoji, sortOrder, isArchived)

fun SectionEntity.toDomain() = ListSection(id, listId, name, sortOrder)
fun ListSection.toEntity() = SectionEntity(id, listId, name, sortOrder)

fun TagEntity.toDomain() = Tag(id, name, color)
fun Tag.toEntity() = TagEntity(id, name, color)

fun TaskWithDetails.toDomain() = Task(
    id = task.id,
    title = task.title,
    notes = task.notes,
    list = list?.toDomain(),
    priority = Priority.entries.getOrElse(task.priority) { Priority.NONE },
    dueDate = task.dueDay?.let(LocalDate::ofEpochDay),
    dueTime = task.dueMinute?.let(::minuteOfDay),
    recurrence = Recurrence.decode(task.recurrence),
    isPinned = task.isPinned,
    isCompleted = task.isCompleted,
    completedAt = task.completedAt?.let(Instant::ofEpochMilli),
    createdAt = Instant.ofEpochMilli(task.createdAt),
    deletedAt = task.deletedAt?.let(Instant::ofEpochMilli),
    sortOrder = task.sortOrder,
    subtasks = subtasks.sortedBy { it.sortOrder }.map { Subtask(it.id, it.title, it.isDone) },
    tags = tags.map { it.toDomain() }.sortedBy { it.name.lowercase() },
    reminders = reminders.map { it.minutesBefore }.sorted(),
    durationMinutes = task.durationMinutes,
    sectionId = task.sectionId,
)

private fun Set<DayOfWeek>.toMask(): Int = fold(0) { mask, day -> mask or (1 shl day.ordinal) }
private fun Int.toWeekdays(): Set<DayOfWeek> = DayOfWeek.entries.filter { this and (1 shl it.ordinal) != 0 }.toSet()

fun HabitWithLogs.toDomain() = Habit(
    id = habit.id,
    name = habit.name,
    emoji = habit.emoji,
    color = habit.color,
    weekdays = habit.weekdays.toWeekdays(),
    target = habit.target,
    reminder = habit.reminderMinute?.let(::minuteOfDay),
    startDate = LocalDate.ofEpochDay(habit.startDay),
    sortOrder = habit.sortOrder,
    log = logs.associate { LocalDate.ofEpochDay(it.day) to it.count },
)

fun Habit.toEntity() = HabitEntity(
    id = id,
    name = name,
    emoji = emoji,
    color = color,
    weekdays = weekdays.toMask(),
    target = target,
    reminderMinute = reminder?.toMinuteOfDay(),
    startDay = startDate.toEpochDay(),
    sortOrder = sortOrder,
)

fun FocusSessionEntity.toDomain() = FocusSession(taskId, taskTitle, Instant.ofEpochMilli(startedAt), minutes)
