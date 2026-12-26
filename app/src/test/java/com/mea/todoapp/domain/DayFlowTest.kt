package com.mea.todoapp.domain

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class DayFlowTest {
    private val day = LocalDate.of(2026, 7, 15)

    private fun task(id: Long, at: String? = null, minutes: Int? = null, priority: Priority = Priority.NONE) =
        Task(id, "Task $id", dueDate = day, dueTime = at?.let(LocalTime::parse), durationMinutes = minutes, priority = priority)

    private fun List<Task>.layOut(least: Int = STEP_MINUTES) = layOut(mapNotNull { task -> task.stretch()?.let { task to it } }, least)

    private fun hours(from: Int, until: Int) = Stretch(from * 60, until * 60)

    @Test
    fun `tasks that overlap share the width`() {
        val blocks = listOf(task(1, "09:00", 60), task(2, "09:30", 60), task(3, "10:00", 30), task(4, "12:00"), task(5)).layOut()
        assertEquals(listOf(1L, 2L, 3L, 4L), blocks.map { (it.item as Task).id })
        // The third one starts as the first one ends, so it goes below it.
        assertEquals(listOf(0, 1, 0, 0), blocks.map { it.column })
        assertEquals(listOf(2, 2, 2, 1), blocks.map { it.columns })
        assertEquals(Stretch(12 * 60, 12 * 60 + USUAL_MINUTES), blocks.last().stretch)
    }

    @Test
    fun `short tasks still need room to be read`() {
        val tasks = listOf(task(1, "09:00", 5), task(2, "09:10", 5))
        assertEquals(listOf(1, 1), tasks.layOut(5).map { it.columns })
        assertEquals(listOf(2, 2), tasks.layOut(20).map { it.columns })
    }

    @Test
    fun `a task never runs past midnight`() {
        assertEquals(Stretch(23 * 60 + 30, MINUTES_PER_DAY), task(1, "23:30", 120).stretch())
    }

    @Test
    fun `free time is what the tasks leave`() {
        val busy = listOf(Stretch(600, 660), hours(9, 10).copy(end = 630), Stretch(700, 720))
        assertEquals(listOf(Stretch(660, 700), Stretch(720, 780)), freeStretches(busy, Stretch(540, 780)))
        assertEquals(listOf(Stretch(720, 780)), freeStretches(busy, Stretch(540, 780), atLeast = 45))
        assertEquals(listOf(hours(9, 12)), freeStretches(emptyList(), hours(9, 12)))
    }

    @Test
    fun `important tasks get the first place`() {
        val placed = fitIn(
            listOf(task(1, minutes = 60), task(2, minutes = 60, priority = Priority.HIGH), task(3, minutes = 15)),
            busy = listOf(hours(10, 11)),
            within = hours(9, 14),
        )
        // The high one fills the hour before the meeting. The pause after each task pushes the next one on by a quarter.
        assertEquals(mapOf(2L to 9 * 60, 1L to 11 * 60, 3L to 12 * 60 + 15), placed)
    }

    @Test
    fun `what does not fit is left out`() {
        assertEquals(mapOf(2L to 9 * 60), fitIn(listOf(task(1, minutes = 120), task(2, minutes = 30)), emptyList(), hours(9, 10)))
    }

    @Test
    fun `a pause does not keep a task out`() {
        // Half an hour is left after the first one. With a pause that would be too little for the second.
        val placed = fitIn(listOf(task(1, minutes = 30), task(2, minutes = 25)), emptyList(), hours(18, 19))
        assertEquals(mapOf(1L to 18 * 60, 2L to 18 * 60 + 30), placed)
    }

    @Test
    fun `today starts with the next quarter`() {
        assertEquals(hours(9, 21), workingHours(null))
        assertEquals(hours(9, 21), workingHours(LocalTime.of(7, 5)))
        assertEquals(Stretch(14 * 60 + 15, 21 * 60), workingHours(LocalTime.of(14, 1)))
        assertEquals(Stretch(20 * 60 + 30, MINUTES_PER_DAY), workingHours(LocalTime.of(20, 20)))
    }
}
