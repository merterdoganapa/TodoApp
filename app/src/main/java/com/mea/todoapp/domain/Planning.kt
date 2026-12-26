package com.mea.todoapp.domain

import java.time.LocalDate

/** Someone who put an idea off for "some day" does not want to see it again tomorrow. */
const val SOMEDAY_DAYS = 7L
private const val IDEAS_AT_ONCE = 7

/**
 * The tasks that need a decision, a few at a time: first what is late, then what has no day yet.
 * [someday] says when an undated task was last put off.
 */
fun tasksToPlan(open: List<Task>, today: LocalDate, someday: Map<Long, LocalDate>): List<Task> {
    val late = open.filter { it.dueDate != null && it.dueDate < today }.sortedBy(SortBy.DUE)
    val ideas = open
        .filter { task -> task.dueDate == null && someday[task.id].let { it == null || it.plusDays(SOMEDAY_DAYS) <= today } }
        .sortedWith(compareByDescending<Task> { it.priority }.thenBy { it.createdAt })
    return late + ideas.take(IDEAS_AT_ONCE)
}
