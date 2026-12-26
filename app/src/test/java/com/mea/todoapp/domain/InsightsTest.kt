package com.mea.todoapp.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InsightsTest {
    private val wednesday = LocalDate.of(2026, 7, 15)

    private fun done(daysAgo: Long, hour: Int = 9, times: Int = 1): List<LocalDateTime> = List(times) { wednesday.minusDays(daysAgo).atTime(hour, 0) }

    @Test
    fun `weeks are the last seven days and the seven before`() {
        val insights = Insights.of(done(0) + done(6) + done(7) + done(13, times = 2) + done(14), wednesday)
        assertEquals(2, insights.thisWeek)
        assertEquals(3, insights.weekBefore)
    }

    @Test
    fun `a few tasks do not make a habit`() {
        val insights = Insights.of(done(1, times = 9), wednesday)
        assertNull(insights.bestDay)
        assertNull(insights.bestPart)
        assertEquals(Insights(0, 0), Insights.of(emptyList(), wednesday))
    }

    @Test
    fun `the best day and time stand out`() {
        val insights = Insights.of(done(1, hour = 8, times = 6) + done(2, hour = 20, times = 4), wednesday)
        assertEquals(DayOfWeek.TUESDAY, insights.bestDay)
        assertEquals(PartOfDay.MORNING, insights.bestPart)
    }

    @Test
    fun `a tie has no winner`() {
        assertNull(Insights.of(done(1, times = 5) + done(2, times = 5), wednesday).bestDay)
    }

    @Test
    fun `leaves add up`() {
        val progress = Progress(completed = 10, habitDays = 4, focusMinutes = 59)
        assertEquals(20 + 4 + 5 + 40, leavesFor(progress, badges = 2))
    }
}
