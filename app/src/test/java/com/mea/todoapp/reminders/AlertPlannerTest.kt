package com.mea.todoapp.reminders

import com.mea.todoapp.data.settings.Settings
import com.mea.todoapp.domain.Habit
import com.mea.todoapp.domain.Task
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertPlannerTest {
    /** A Wednesday. */
    private val today = LocalDate.of(2026, 7, 15)
    private val now = today.atTime(10, 0)

    private fun planner(
        tasks: List<Task> = emptyList(),
        snoozes: Map<Long, LocalDateTime> = emptyMap(),
        habits: List<Habit> = emptyList(),
        settings: Settings = Settings(),
    ) = AlertPlanner(tasks, snoozes, habits, settings)

    private fun habit(vararg days: DayOfWeek) = Habit(
        id = 1, name = "Koşu", emoji = "🏃", color = 0, weekdays = days.toSet(), reminder = LocalTime.of(9, 0), startDate = today,
    )

    @Test
    fun `picks the earliest reminder`() {
        val tasks = listOf(
            Task(id = 1, title = "a", dueDate = today, dueTime = LocalTime.of(15, 0), reminders = listOf(0, 60)),
            Task(id = 2, title = "b", dueDate = today, dueTime = LocalTime.of(14, 30), reminders = listOf(0)),
        )
        assertEquals(today.atTime(14, 0), planner(tasks).next(now))
    }

    @Test
    fun `tasks without a time use the configured hour`() {
        val task = Task(id = 1, title = "a", dueDate = today.plusDays(1), reminders = listOf(0))
        assertEquals(today.plusDays(1).atTime(9, 0), planner(listOf(task)).next(now))
    }

    @Test
    fun `nothing to do`() {
        val task = Task(id = 1, title = "a", dueDate = today.minusDays(1), reminders = listOf(0))
        assertNull(planner(listOf(task, Task(id = 2, title = "b"))).next(now))
    }

    @Test
    fun `window excludes its start and includes its end`() {
        val task = Task(id = 1, title = "a", dueDate = today, dueTime = LocalTime.of(10, 0), reminders = listOf(0))
        assertEquals(1, planner(listOf(task)).between(now.minusMinutes(1), now).size)
        assertTrue(planner(listOf(task)).between(now, now.plusMinutes(1)).isEmpty())
    }

    @Test
    fun `several missed reminders of a task become one`() {
        val task = Task(id = 1, title = "a", dueDate = today, dueTime = LocalTime.of(10, 0), reminders = listOf(0, 5, 10))
        assertEquals(now, planner(listOf(task)).between(now.minusHours(1), now).single().at)
    }

    @Test
    fun `snooze adds one alert`() {
        val task = Task(id = 7, title = "a", dueDate = today.minusDays(1))
        val until = now.plusMinutes(10)
        assertEquals(until, planner(listOf(task), mapOf(7L to until)).next(now))
    }

    @Test
    fun `habit waits for its next day and stays quiet when done`() {
        val habit = habit(DayOfWeek.WEDNESDAY)
        // Today's nine o'clock has passed, so a week from now.
        assertEquals(today.plusWeeks(1).atTime(9, 0), planner(habits = listOf(habit)).next(now))
        assertEquals(1, planner(habits = listOf(habit)).between(now.minusHours(2), now).size)
        val done = habit.copy(log = mapOf(today to 1))
        assertTrue(planner(habits = listOf(done)).between(now.minusHours(2), now).isEmpty())
    }

    @Test
    fun `digest counts today and overdue, and is skipped when empty`() {
        val settings = Settings(digestEnabled = true, digestTime = LocalTime.of(10, 0))
        val tasks = listOf(
            Task(id = 1, title = "a", dueDate = today), Task(id = 2, title = "b", dueDate = today),
            Task(id = 3, title = "c", dueDate = today.minusDays(3)), Task(id = 4, title = "d"),
        )
        assertEquals(Alert.Digest(now, 2, 1), planner(tasks, settings = settings).between(now.minusMinutes(1), now).single())
        assertTrue(planner(settings = settings).between(now.minusMinutes(1), now).isEmpty())
        assertEquals(today.plusDays(1).atTime(10, 0), planner(settings = settings).next(now))
    }

    @Test
    fun `a streak that would end speaks up in the evening`() {
        fun planner(days: Int, settings: Settings = Settings()) =
            AlertPlanner(emptyList(), emptyMap(), emptyList(), settings) { if (it == today) days else 0 }
        val evening = today.atTime(20, 30)
        assertEquals(evening, planner(5).next(now))
        assertEquals(listOf(Alert.StreakAtRisk(evening, 5)), planner(5).between(now, evening))
        // Too short to mind, not wanted, or safe by now.
        assertNull(planner(2).next(now))
        assertNull(planner(5, Settings(streakAlert = false)).next(now))
        assertTrue(planner(0).between(now, evening).isEmpty())
        // The phone was off: "today" is over by now.
        assertTrue(planner(5).between(now, today.plusDays(1).atTime(8, 0)).isEmpty())
    }
}
