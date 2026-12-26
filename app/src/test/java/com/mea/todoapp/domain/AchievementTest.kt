package com.mea.todoapp.domain

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementTest {
    private val monday = LocalDate.of(2026, 7, 13)

    private fun finished(day: Long, hour: Int = 12, due: LocalDate? = null) = FinishedTask(monday.plusDays(day).atTime(hour, 30), due)

    private fun progress(vararg tasks: FinishedTask, goal: Int = 5) = Progress.of(tasks.toList(), emptyList(), emptyList(), goal)

    @Test
    fun `nothing done means nothing reached`() {
        assertEquals(Progress(), progress())
        assertTrue(Achievement.entries.none { it.isReached(progress()) })
    }

    @Test
    fun `the first task counts`() {
        val progress = progress(finished(0))
        assertTrue(Achievement.FIRST_TASK.isReached(progress))
        assertFalse(Achievement.TASKS_10.isReached(progress))
        assertEquals(1, Achievement.TASKS_10.reached(progress))
    }

    @Test
    fun `progress stops at the target`() {
        assertEquals(10, Achievement.TASKS_10.reached(Progress(completed = 73)))
    }

    @Test
    fun `the best streak is the longest run of days`() {
        // Two on the same day are one day, and the gap on day 3 ends the run.
        assertEquals(3, progress(finished(0), finished(1), finished(1), finished(2), finished(4), finished(5)).bestStreak)
        assertEquals(1, progress(finished(0), finished(2)).bestStreak)
    }

    @Test
    fun `days are counted by how much was done in them`() {
        val progress = progress(finished(0), finished(0), finished(0), finished(1), finished(2), finished(2), goal = 2)
        assertEquals(3, progress.busiestDay)
        assertEquals(2, progress.goalDays)
    }

    @Test
    fun `hours at both ends of the day`() {
        val hours = listOf(4, 5, 7, 8, 22, 23, 0, 3).map { finished(0, it) }.toTypedArray()
        assertEquals(2, progress(*hours).early)
        assertEquals(3, progress(*hours).late)
    }

    @Test
    fun `only what was finished after its day is overdue`() {
        val progress = progress(finished(1, due = monday), finished(0, due = monday), finished(0, due = monday.plusDays(3)), finished(0))
        assertEquals(1, progress.overdue)
    }

    @Test
    fun `habits and focus`() {
        val habit = Habit(name = "Su iç", emoji = "💧", color = 0, startDate = monday, log = (0L..6L).associate { monday.plusDays(it) to 1 })
        val focus = List(2) { FocusSession(null, null, Instant.EPOCH, 25) }
        val progress = Progress.of(emptyList(), listOf(habit), focus, dailyGoal = 5).copy(pokes = 20)
        assertEquals(7, progress.habitStreak)
        assertEquals(50, progress.focusMinutes)
        assertEquals(
            setOf(Achievement.HABIT_7, Achievement.FOCUS_1, Achievement.POKES_20),
            Achievement.entries.filter { it.isReached(progress) }.toSet(),
        )
    }

    @Test
    fun `tips come in order, once, and only when they are of use`() {
        val new = Usage()
        assertEquals(Tip.TYPE_DATES, nextTip(emptySet(), new))
        // Nothing to swipe yet.
        assertEquals(Tip.HABITS, nextTip(setOf(Tip.TYPE_DATES), new))
        assertEquals(Tip.SWIPE, nextTip(setOf(Tip.TYPE_DATES), new.copy(openTasks = 1)))
        assertEquals(Tip.WIDGET, nextTip(setOf(Tip.TYPE_DATES), new.copy(hasHabits = true, hasFocused = true)))
        assertNull(nextTip(Tip.entries.toSet(), new))
    }
}
