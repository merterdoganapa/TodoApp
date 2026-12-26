package com.mea.todoapp.domain

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class PlanningTest {
    private val today = LocalDate.of(2026, 7, 15)

    private fun task(id: Long, due: LocalDate? = null, priority: Priority = Priority.NONE) =
        Task(id, "Task $id", dueDate = due, priority = priority, createdAt = Instant.ofEpochMilli(id))

    private fun plan(vararg tasks: Task, someday: Map<Long, LocalDate> = emptyMap()) = tasksToPlan(tasks.toList(), today, someday).map { it.id }

    @Test
    fun `late tasks come first, then those without a day`() {
        val order = plan(
            task(1), task(2, priority = Priority.HIGH), task(3, today.minusDays(1)), task(4, today.minusDays(5)),
            task(5, today), task(6, today.plusDays(1)),
        )
        assertEquals(listOf(4L, 3L, 2L, 1L), order)
    }

    @Test
    fun `what was put off stays away for a week`() {
        val tasks = arrayOf(task(1), task(2))
        assertEquals(listOf(2L), plan(*tasks, someday = mapOf(1L to today)))
        assertEquals(listOf(2L), plan(*tasks, someday = mapOf(1L to today.minusDays(6))))
        assertEquals(listOf(1L, 2L), plan(*tasks, someday = mapOf(1L to today.minusDays(7))))
    }

    @Test
    fun `putting off does not hide a task that is late`() {
        assertEquals(listOf(1L), plan(task(1, today.minusDays(1)), someday = mapOf(1L to today)))
    }

    @Test
    fun `ideas come a few at a time`() {
        assertEquals(7, plan(*Array(20) { task(it + 1L) }).size)
        assertEquals(12, plan(*Array(12) { task(it + 1L, today.minusDays(1)) }).size)
    }
}
