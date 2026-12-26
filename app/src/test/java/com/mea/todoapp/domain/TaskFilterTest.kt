package com.mea.todoapp.domain

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskFilterTest {
    private val today = LocalDate.of(2026, 7, 15)
    private val now = today.atTime(10, 0)
    private val home = TaskList(3, "Ev", 0, "🏠", 0)
    private val task = Task(
        id = 1, title = "Çiçekleri sula", notes = "IŞIK alan köşe", list = home, priority = Priority.HIGH, dueDate = today,
        dueTime = LocalTime.of(9, 0), tags = listOf(Tag(5, "bahçe", 0)), subtasks = listOf(Subtask(title = "gübre")),
    )

    private fun matches(filter: TaskFilter) = filter.matches(task, now)

    @Test
    fun `text search ignores case and turkish letters`() {
        listOf("çiçek", "CICEK", "sula cicek", "ışık", "isik", "#bahçe", "gubre", "ev").forEach {
            assertTrue(it, matches(TaskFilter(query = it)))
        }
        assertFalse(matches(TaskFilter(query = "çiçek ekmek")))
    }

    @Test
    fun `criteria combine`() {
        assertTrue(matches(TaskFilter(priorities = setOf(Priority.HIGH), lists = setOf(3), tags = setOf(5, 6), due = DueRange.TODAY)))
        assertFalse(matches(TaskFilter(priorities = setOf(Priority.LOW), lists = setOf(3))))
        assertFalse(matches(TaskFilter(lists = setOf(TaskFilter.INBOX))))
        assertTrue(TaskFilter(lists = setOf(TaskFilter.INBOX)).matches(task.copy(list = null), now))
    }

    @Test
    fun `overdue looks at the time too`() {
        assertTrue(matches(TaskFilter(due = DueRange.OVERDUE)))
        assertFalse(TaskFilter(due = DueRange.OVERDUE).matches(task.copy(dueTime = null), now))
    }

    @Test
    fun `matrix follows priority and due date`() {
        assertEquals(Quadrant.DO, task.quadrant(today))
        assertEquals(Quadrant.SCHEDULE, task.copy(dueDate = today.plusDays(10)).quadrant(today))
        assertEquals(Quadrant.DELEGATE, task.copy(priority = Priority.LOW).quadrant(today))
        assertEquals(Quadrant.DROP, task.copy(priority = Priority.NONE, dueDate = null).quadrant(today))
    }

    @Test
    fun `sorting keeps pinned tasks first`() {
        val a = Task(id = 1, title = "a", dueDate = today.plusDays(1), sortOrder = 1)
        val b = Task(id = 2, title = "b", dueDate = today, sortOrder = 2)
        val c = Task(id = 3, title = "ç", isPinned = true, sortOrder = 3)
        assertEquals(listOf(c, b, a), listOf(a, b, c).sortedBy(SortBy.DUE))
        assertEquals(listOf(c, a, b), listOf(a, b, c).sortedBy(SortBy.MANUAL))
    }
}
