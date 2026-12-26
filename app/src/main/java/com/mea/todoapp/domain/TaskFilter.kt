package com.mea.todoapp.domain

import java.text.Collator
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.serialization.Serializable

enum class DueRange { ANY, OVERDUE, TODAY, WEEK, MONTH, NONE }

/** Search criteria. Saved filters store this as JSON. An empty set means "any". */
@Serializable
data class TaskFilter(
    val query: String = "",
    val priorities: Set<Priority> = emptySet(),
    /** Ids of lists; [INBOX] stands for tasks without a list. */
    val lists: Set<Long> = emptySet(),
    val tags: Set<Long> = emptySet(),
    val due: DueRange = DueRange.ANY,
) {
    val isEmpty: Boolean get() = this == TaskFilter()

    fun matches(task: Task, now: LocalDateTime): Boolean =
        matchesQuery(task) &&
            (priorities.isEmpty() || task.priority in priorities) &&
            (lists.isEmpty() || (task.list?.id ?: INBOX) in lists) &&
            (tags.isEmpty() || task.tags.any { it.id in tags }) &&
            matchesDue(task, now)

    private fun matchesQuery(task: Task): Boolean {
        if (query.isBlank()) return true
        // Folded, so "cicek" finds "Çiçek" and "ISPARTA" finds "ısparta".
        val haystack = fold(
            buildString {
                append(task.title).append('\n').append(task.notes)
                task.subtasks.forEach { append('\n').append(it.title) }
                task.tags.forEach { append("\n#").append(it.name) }
                task.list?.let { append('\n').append(it.name) }
            },
        )
        return fold(query).split(' ').filter { it.isNotBlank() }.all { it in haystack }
    }

    private fun matchesDue(task: Task, now: LocalDateTime): Boolean {
        val today: LocalDate = now.toLocalDate()
        val due = task.dueDate
        return when (this.due) {
            DueRange.ANY -> true
            DueRange.NONE -> due == null
            DueRange.OVERDUE -> task.isOverdue(now)
            DueRange.TODAY -> due == today
            DueRange.WEEK -> due != null && due >= today && due < today.plusDays(7)
            DueRange.MONTH -> due != null && due >= today && due < today.plusMonths(1)
        }
    }

    companion object {
        const val INBOX = 0L
    }
}

enum class SortBy { MANUAL, DUE, PRIORITY, TITLE, CREATED }

/** Pinned tasks always lead. */
fun List<Task>.sortedBy(sort: SortBy): List<Task> {
    val byDue = compareBy<Task, LocalDate?>(nullsLast()) { it.dueDate }.thenBy(nullsLast()) { it.dueTime }
    val order: Comparator<Task> = when (sort) {
        SortBy.MANUAL -> compareBy { it.sortOrder }
        SortBy.DUE -> byDue.thenByDescending { it.priority }
        SortBy.PRIORITY -> compareByDescending<Task> { it.priority }.then(byDue)
        SortBy.TITLE -> compareBy(Collator.getInstance()) { it.title }
        SortBy.CREATED -> compareByDescending { it.createdAt }
    }
    return sortedWith(compareByDescending<Task> { it.isPinned }.then(order).thenBy { it.sortOrder })
}
