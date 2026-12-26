package com.mea.todoapp.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class Priority { NONE, LOW, MEDIUM, HIGH }

data class Tag(val id: Long, val name: String, val color: Int)

data class TaskList(
    val id: Long,
    val name: String,
    val color: Int,
    val emoji: String,
    val sortOrder: Int,
    val isArchived: Boolean = false,
    val openCount: Int = 0,
)

/** A part of a list, or a column when the list is shown as a board. */
data class ListSection(val id: Long, val listId: Long, val name: String, val sortOrder: Int = 0)

data class Subtask(val id: Long = 0, val title: String, val isDone: Boolean = false)

data class Task(
    val id: Long = 0,
    val title: String,
    val notes: String = "",
    /** Null means the inbox. */
    val list: TaskList? = null,
    val priority: Priority = Priority.NONE,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val recurrence: Recurrence? = null,
    val isPinned: Boolean = false,
    val isCompleted: Boolean = false,
    val completedAt: Instant? = null,
    val createdAt: Instant = Instant.EPOCH,
    val deletedAt: Instant? = null,
    val sortOrder: Long = 0,
    val subtasks: List<Subtask> = emptyList(),
    val tags: List<Tag> = emptyList(),
    /** Minutes before the due moment. */
    val reminders: List<Int> = emptyList(),
    /** How long it is expected to take. */
    val durationMinutes: Int? = null,
    /** Where on its list it stands. */
    val sectionId: Long? = null,
) : DayItem {
    val doneSubtasks: Int get() = subtasks.count { it.isDone }

    fun isOverdue(now: LocalDateTime): Boolean {
        if (isCompleted || dueDate == null) return false
        val today = now.toLocalDate()
        return dueDate < today || (dueDate == today && dueTime != null && dueTime < now.toLocalTime())
    }

    /** Eisenhower "important": medium or high priority. */
    val isImportant: Boolean get() = priority >= Priority.MEDIUM

    /** Eisenhower "urgent": due within the next two days, or already late. */
    fun isUrgent(today: LocalDate): Boolean = dueDate != null && dueDate <= today.plusDays(URGENT_DAYS)

    companion object {
        const val URGENT_DAYS = 2L
    }
}

enum class Quadrant { DO, SCHEDULE, DELEGATE, DROP }

fun Task.quadrant(today: LocalDate): Quadrant = when {
    isImportant && isUrgent(today) -> Quadrant.DO
    isImportant -> Quadrant.SCHEDULE
    isUrgent(today) -> Quadrant.DELEGATE
    else -> Quadrant.DROP
}

data class Habit(
    val id: Long = 0,
    val name: String,
    val emoji: String,
    val color: Int,
    val weekdays: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val target: Int = 1,
    val reminder: LocalTime? = null,
    val startDate: LocalDate,
    val sortOrder: Int = 0,
    /** Completions per day. Days without any are absent. */
    val log: Map<LocalDate, Int> = emptyMap(),
) {
    fun isScheduled(day: LocalDate): Boolean = day.dayOfWeek in weekdays
    fun isDone(day: LocalDate): Boolean = (log[day] ?: 0) >= target

    /** Consecutive scheduled days completed. Today only counts once done, but never breaks the streak. */
    fun currentStreak(today: LocalDate): Int {
        val first = log.keys.minOrNull() ?: return 0
        var day = if (isDone(today)) today else today.minusDays(1)
        var streak = 0
        while (day >= first) {
            if (isDone(day)) streak++ else if (isScheduled(day)) break
            day = day.minusDays(1)
        }
        return streak
    }

    fun bestStreak(): Int {
        val last = log.keys.maxOrNull() ?: return 0
        var day = log.keys.min()
        var best = 0
        var streak = 0
        while (day <= last) {
            if (isDone(day)) best = maxOf(best, ++streak) else if (isScheduled(day)) streak = 0
            day = day.plusDays(1)
        }
        return best
    }

    /** Share of scheduled days completed over the [days] days ending [today], ignoring days before the habit began. */
    fun completionRate(today: LocalDate, days: Int = 30): Float {
        val from = maxOf(today.minusDays(days - 1L), minOf(startDate, log.keys.minOrNull() ?: startDate))
        val scheduled = generateSequence(from) { it.plusDays(1) }.takeWhile { it <= today }.filter(::isScheduled).toList()
        return if (scheduled.isEmpty()) 0f else scheduled.count(::isDone).toFloat() / scheduled.size
    }
}

data class FocusSession(
    val taskId: Long?,
    val taskTitle: String?,
    val startedAt: Instant,
    val minutes: Int,
)
