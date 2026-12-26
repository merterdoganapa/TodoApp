package com.mea.todoapp.domain

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventTest {
    private val day = LocalDate.of(2026, 7, 15)

    private fun event(start: String, end: String, isAllDay: Boolean = false, title: String = "Event") =
        Event(1, title, LocalDateTime.parse(start), LocalDateTime.parse(end), isAllDay, color = 0)

    @Test
    fun `an event takes its hours`() {
        val meeting = event("2026-07-15T10:00", "2026-07-15T11:30")
        assertEquals(Stretch(600, 690), meeting.stretch(day))
        assertNull(meeting.stretch(day.plusDays(1)))
    }

    @Test
    fun `an event over midnight is on both days`() {
        val night = event("2026-07-15T22:00", "2026-07-16T01:00")
        assertEquals(Stretch(22 * 60, MINUTES_PER_DAY), night.stretch(day))
        assertEquals(Stretch(0, 60), night.stretch(day.plusDays(1)))
    }

    @Test
    fun `an event that ends at midnight does not touch the next day`() {
        val evening = event("2026-07-15T20:00", "2026-07-16T00:00")
        assertEquals(Stretch(20 * 60, MINUTES_PER_DAY), evening.stretch(day))
        assertFalse(evening.isOn(day.plusDays(1)))
    }

    @Test
    fun `an event without a length is still there`() {
        assertTrue(event("2026-07-15T00:00", "2026-07-15T00:00").isOn(day))
        assertFalse(event("2026-07-15T00:00", "2026-07-15T00:00").isOn(day.minusDays(1)))
    }

    @Test
    fun `whole days have no hours, however they were entered`() {
        assertNull(event("2026-07-15T00:00", "2026-07-16T00:00", isAllDay = true).stretch(day))
        assertNull(event("2026-07-14T09:00", "2026-07-17T18:00").stretch(day))
    }

    @Test
    fun `days list whole days first and leave out empty ones`() {
        val holiday = event("2026-07-15T00:00", "2026-07-17T00:00", isAllDay = true, title = "Holiday")
        val early = event("2026-07-15T08:00", "2026-07-15T09:00", title = "Early")
        val late = event("2026-07-15T18:00", "2026-07-15T19:00", title = "Late")
        val days = listOf(late, early, holiday).byDay(day.minusDays(2), day.plusDays(5))
        assertEquals(setOf(day, day.plusDays(1)), days.keys)
        assertEquals(listOf("Holiday", "Early", "Late"), days.getValue(day).map { it.title })
    }
}
