package com.mea.todoapp.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekStoryTest {
    /** A Wednesday. */
    private val today = LocalDate.of(2026, 7, 15)
    private val monday = LocalDate.of(2026, 7, 6)
    private val work = TaskList(1, "İş", 0, "💼", 0)

    private fun done(day: Long, hour: Int, times: Int = 1, list: TaskList? = null): List<Pair<LocalDateTime, TaskList?>> =
        List(times) { monday.plusDays(day).atTime(hour, 0) to list }

    private fun story(
        finished: List<Pair<LocalDateTime, TaskList?>> = emptyList(), focus: List<Pair<LocalDate, Int>> = emptyList(), habits: List<Habit> = emptyList(), start: DayOfWeek = DayOfWeek.MONDAY,
    ) = WeekStory.of(finished, focus, habits, today, start)

    @Test
    fun `last week is told with its numbers`() {
        val story = story(
            done(0, 9, 2, work) + done(3, 14, 4, work) + done(6, 22) + done(-1, 9, 3) + done(8, 9, 9),
            listOf(monday to 25, monday.plusDays(6) to 50, monday.plusDays(7) to 100),
        )
        assertEquals(monday, story.first)
        assertTrue(story.isOver)
        assertEquals(listOf(2, 0, 0, 4, 0, 0, 1), story.perDay)
        assertEquals(3, story.weekBefore)
        assertEquals(DayOfWeek.THURSDAY, story.bestDay)
        assertEquals(PartOfDay.AFTERNOON, story.bestPart)
        assertEquals(work, story.topList)
        assertEquals(75, story.focusMinutes)
        assertEquals(WeekTitle.SPRINTER, story.title)
    }

    @Test
    fun `someone new hears about this week`() {
        val story = story(done(7, 9) + done(8, 9))
        assertEquals(monday.plusWeeks(1), story.first)
        assertFalse(story.isOver)
        assertEquals(2, story.done)
        assertNull(story.bestDay)
    }

    @Test
    fun `weeks can start on Sunday`() {
        assertEquals(LocalDate.of(2026, 7, 5), story(done(0, 9), start = DayOfWeek.SUNDAY).first)
    }

    @Test
    fun `habits count from the day they began`() {
        val reading = Habit(1, "Kitap", "📖", 0, startDate = monday.plusDays(4), log = mapOf(monday.plusDays(4) to 1, monday.plusDays(5) to 1))
        val water = Habit(2, "Su", "💧", 0, weekdays = setOf(DayOfWeek.MONDAY), target = 8, startDate = monday.minusMonths(1), log = mapOf(monday to 7))
        val story = story(habits = listOf(reading, water))
        assertEquals(2, story.habitsDone)
        assertEquals(3 + 1, story.habitsDue)
    }

    @Test
    fun `every kind of week has its title`() {
        fun title(finished: List<Pair<LocalDateTime, TaskList?>>, focus: Int = 0) = story(finished, if (focus > 0) listOf(monday to focus) else emptyList()).title
        assertEquals(WeekTitle.STEADY, title((0L..6L).flatMap { done(it, 9) }))
        assertEquals(WeekTitle.FOCUSED, title(done(0, 9), 300))
        assertEquals(WeekTitle.NIGHT_OWL, title(done(0, 23, 2) + done(1, 23, 2) + done(2, 13, 2)))
        assertEquals(WeekTitle.EARLY_BIRD, title(done(0, 8, 2) + done(1, 8, 2) + done(2, 13, 2)))
        assertEquals(WeekTitle.RISING, title(done(0, 8, 2) + done(-2, 8)))
        assertEquals(WeekTitle.CALM, title(done(0, 8, 2)))
        // Nothing at all, neither last week nor in this one.
        assertEquals(WeekTitle.RESTED, title(emptyList()))
        assertNull(story().bestDay)
    }
}
