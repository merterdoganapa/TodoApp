package com.mea.todoapp.domain

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JourneyTest {
    @Test
    fun `the walk goes from stop to stop`() {
        val start = Journey(0)
        assertEquals(emptyList<Stop>(), start.reached)
        assertEquals(Stop.GATE, start.next)
        assertEquals(25, start.minutesLeft)

        // The first round of focus takes it to the gate.
        val gate = Journey(25)
        assertEquals(listOf(Stop.GATE), gate.reached)
        assertEquals(0f, gate.leg)
        assertEquals(Stop.BUS_STOP, gate.next)

        val between = Journey(26)
        assertEquals(104, between.meters)
        assertEquals(74, between.minutesLeft)
        assertEquals(4f / 300, between.leg, 0.0001f)
    }

    @Test
    fun `it ends on the island`() {
        val end = Journey(20_000)
        assertEquals(Stop.entries, end.reached)
        assertNull(end.next)
        assertEquals(0, end.minutesLeft)
        assertEquals(0f, end.leg)
    }

    @Test
    fun `stops are further and further apart`() {
        val gaps = Stop.entries.map { it.meters }.zipWithNext { a, b -> b - a }
        assertEquals(gaps.sorted(), gaps)
    }

    @Test
    fun `cards carry the day they were reached on`() {
        val day = LocalDate.of(2026, 7, 1)
        fun session(offset: Long, minutes: Int) = FocusSession(null, null, day.plusDays(offset).atTime(9, 0).toInstant(ZoneOffset.UTC), minutes)
        // Not in order, and one session can go past two stops.
        val arrivals = arrivals(listOf(session(5, 240), session(0, 20), session(2, 10)), ZoneOffset.UTC)
        assertEquals(mapOf(Stop.GATE to day.plusDays(2), Stop.BUS_STOP to day.plusDays(5), Stop.PARK to day.plusDays(5)), arrivals)
    }
}
