package com.mea.todoapp.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class StreaksTest {
    private val today = LocalDate.of(2026, 7, 15)
    private fun ago(vararg days: Int) = days.map { today.minusDays(it.toLong()) }.toSet()

    @Test
    fun `a day off neither counts nor breaks the streak`() {
        assertEquals(3, currentStreak(ago(1, 2, 3), emptySet(), today))
        assertEquals(4, currentStreak(ago(0, 1, 2, 3), emptySet(), today))
        assertEquals(1, currentStreak(ago(1, 3, 4), emptySet(), today))
        assertEquals(3, currentStreak(ago(1, 3, 4), ago(2), today))
        assertEquals(3, currentStreak(ago(1, 2, 3), ago(0), today))
        assertEquals(0, currentStreak(emptySet(), ago(1, 2), today))
    }

    @Test
    fun `the longest streak goes over days off, too`() {
        assertEquals(0, longestStreak(emptySet(), emptySet()))
        assertEquals(3, longestStreak(ago(1, 2, 3, 5, 6), emptySet()))
        assertEquals(5, longestStreak(ago(1, 2, 3, 5, 6), ago(4)))
        assertEquals(2, longestStreak(ago(1, 5), ago(2, 3, 4)))
        assertEquals(1, longestStreak(ago(1, 5), ago(2, 3)))
    }

    @Test
    fun `only a streak worth it is saved, and only as far as the permits go`() {
        assertEquals(ago(1).toList(), missedDays(ago(2, 3, 4), emptySet(), today, atMost = 1))
        assertEquals(emptyList<LocalDate>(), missedDays(ago(1, 2, 3), emptySet(), today, atMost = 1))
        assertEquals(emptyList<LocalDate>(), missedDays(ago(2, 3, 4), emptySet(), today, atMost = 0))
        assertEquals(emptyList<LocalDate>(), missedDays(ago(3, 4, 5), emptySet(), today, atMost = 1))
        assertEquals(ago(1, 2).toList(), missedDays(ago(3, 4, 5), emptySet(), today, atMost = 2))
        assertEquals("One day is no streak", emptyList<LocalDate>(), missedDays(ago(2), emptySet(), today, atMost = 3))
        assertEquals("Nothing was ever done", emptyList<LocalDate>(), missedDays(emptySet(), emptySet(), today, atMost = 3))
    }
}
