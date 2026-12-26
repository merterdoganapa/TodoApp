package com.mea.todoapp.domain

import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecurrenceTest {
    private fun d(text: String) = LocalDate.parse(text)

    @Test
    fun `completed on time moves one step`() {
        assertEquals(d("2026-07-16"), Recurrence(Frequency.DAILY).nextDate(d("2026-07-15"), d("2026-07-15")))
        assertEquals(d("2026-07-29"), Recurrence(Frequency.WEEKLY, 2).nextDate(d("2026-07-15"), d("2026-07-15")))
    }

    @Test
    fun `completed early still moves past the due date`() {
        assertEquals(d("2026-07-21"), Recurrence(Frequency.DAILY).nextDate(d("2026-07-20"), d("2026-07-15")))
    }

    @Test
    fun `completed late skips missed days but keeps today`() {
        assertEquals(d("2026-07-15"), Recurrence(Frequency.DAILY).nextDate(d("2026-07-10"), d("2026-07-15")))
        // Every third day from the 10th: 13, 16.
        assertEquals(d("2026-07-16"), Recurrence(Frequency.DAILY, 3).nextDate(d("2026-07-10"), d("2026-07-15")))
        assertEquals(d("2026-07-15"), Recurrence(Frequency.DAILY).nextDate(d("2016-07-10"), d("2026-07-15")))
    }

    @Test
    fun `selected weekdays`() {
        val rule = Recurrence(Frequency.WEEKLY, weekdays = setOf(MONDAY, FRIDAY))
        assertEquals(d("2026-07-17"), rule.nextDate(d("2026-07-13"), d("2026-07-13")))
        assertEquals(d("2026-07-20"), rule.nextDate(d("2026-07-17"), d("2026-07-17")))
        assertEquals(d("2026-07-27"), rule.copy(interval = 2).nextDate(d("2026-07-17"), d("2026-07-17")))
    }

    @Test
    fun `month end does not drift`() {
        val rule = Recurrence.anchored(Recurrence(Frequency.MONTHLY), d("2026-01-31"))
        val february = rule.nextDate(d("2026-01-31"), d("2026-01-31"))!!
        assertEquals(d("2026-02-28"), february)
        assertEquals(d("2026-03-31"), rule.nextDate(february, february))
    }

    @Test
    fun `leap day returns in leap years`() {
        val rule = Recurrence.anchored(Recurrence(Frequency.YEARLY), d("2024-02-29"))
        assertEquals(d("2025-02-28"), rule.nextDate(d("2024-02-29"), d("2024-02-29")))
        assertEquals(d("2028-02-29"), rule.nextDate(d("2027-02-28"), d("2027-02-28")))
    }

    @Test
    fun `counting from completion`() {
        val rule = Recurrence(Frequency.WEEKLY, fromCompletion = true)
        assertEquals(d("2026-07-22"), rule.nextDate(d("2026-07-01"), d("2026-07-15")))
    }

    @Test
    fun `series ends`() {
        val due = d("2026-07-15")
        assertNull(Recurrence(Frequency.DAILY, until = due).nextDate(due, due))
        assertNull(Recurrence(Frequency.DAILY, remaining = 1).nextDate(due, due))
        val twoLeft = Recurrence(Frequency.DAILY, remaining = 2)
        assertEquals(d("2026-07-16"), twoLeft.nextDate(due, due))
        assertEquals(1, twoLeft.advanced().remaining)
    }

    @Test
    fun `occurrences preview respects limits`() {
        val due = d("2026-07-15")
        val end = d("2026-07-31")
        assertEquals(16, Recurrence(Frequency.DAILY).occurrencesAfter(due, end).count())
        assertEquals(2, Recurrence(Frequency.DAILY, remaining = 3).occurrencesAfter(due, end).count())
        assertEquals(1, Recurrence(Frequency.DAILY, until = d("2026-07-16")).occurrencesAfter(due, end).count())
    }

    @Test
    fun `encoding round trip`() {
        listOf(
            Recurrence(Frequency.DAILY),
            Recurrence(Frequency.WEEKLY, 2, setOf(MONDAY, FRIDAY), remaining = 4),
            Recurrence(Frequency.MONTHLY, monthDay = 31, until = d("2027-01-01"), fromCompletion = true),
        ).forEach { assertEquals(it, Recurrence.decode(it.encode())) }
        assertNull(Recurrence.decode("FREQ=SOMETIMES"))
        assertNull(Recurrence.decode(""))
    }
}
