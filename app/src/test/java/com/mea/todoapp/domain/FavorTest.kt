package com.mea.todoapp.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavorTest {
    private val day = LocalDate.of(2026, 7, 15)
    private val everything = DayChances(hour = 9, tasks = 5, important = 1, late = 1, habits = 2, toPlan = 3, leaves = 10)

    @Test
    fun `three a day, the same all day, but not every day`() {
        val days = List(60) { favorsFor(day.plusDays(it.toLong()), everything) }
        assertTrue(days.all { it.size == Favor.PER_DAY && it.toSet().size == Favor.PER_DAY })
        assertEquals(days.first(), favorsFor(day, everything))
        assertTrue(days.toSet().size > 15)
        assertEquals("Each gets its turn", Favor.entries.toSet(), days.flatten().toSet())
    }

    @Test
    fun `nothing is asked for that cannot be done`() {
        assertEquals(listOf(Favor.FOCUS), favorsFor(day, DayChances()))
        assertEquals(emptyList<Favor>(), favorsFor(day, DayChances(), DayFacts(focusMinutes = 30)))
        val evening = List(40) { favorsFor(day.plusDays(it.toLong()), everything.copy(hour = 18)) }
        assertFalse(evening.flatten().contains(Favor.BEFORE_NOON))
    }

    @Test
    fun `progress stops at the target`() {
        assertEquals(2, Favor.FINISH_3.reached(DayFacts(finished = 2)))
        assertFalse(Favor.FINISH_3.isReached(DayFacts(finished = 2)))
        assertEquals(3, Favor.FINISH_3.reached(DayFacts(finished = 8)))
        assertTrue(Favor.FINISH_3.isReached(DayFacts(finished = 8)))
    }
}
