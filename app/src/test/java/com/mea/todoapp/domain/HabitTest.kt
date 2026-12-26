package com.mea.todoapp.domain

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitTest {
    /** A Wednesday. */
    private val today = LocalDate.of(2026, 7, 15)

    private fun habit(vararg daysAgo: Int, weekdays: Set<DayOfWeek> = DayOfWeek.entries.toSet()) = Habit(
        name = "Su iç", emoji = "💧", color = 0, weekdays = weekdays, startDate = today.minusDays(60),
        log = daysAgo.associate { today.minusDays(it.toLong()) to 1 },
    )

    @Test
    fun `an unfinished today does not break the streak`() {
        assertEquals(3, habit(1, 2, 3).currentStreak(today))
        assertEquals(4, habit(0, 1, 2, 3).currentStreak(today))
        assertEquals(0, habit(2, 3).currentStreak(today))
    }

    @Test
    fun `unscheduled days are skipped`() {
        val monWedFri = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
        assertEquals(3, habit(0, 2, 5, weekdays = monWedFri).currentStreak(today))
    }

    @Test
    fun `best streak`() {
        assertEquals(3, habit(1, 10, 11, 12, 20).bestStreak())
        assertEquals(0, habit().bestStreak())
    }

    @Test
    fun `partial days do not count`() {
        val habit = habit(0).copy(target = 3)
        assertEquals(0, habit.currentStreak(today))
    }

    @Test
    fun `completion rate`() {
        assertEquals(0.1f, habit(0, 1, 2).completionRate(today), 0.001f)
        assertEquals(1f, habit(0, 1).copy(startDate = today.minusDays(1)).completionRate(today), 0.001f)
    }
}
