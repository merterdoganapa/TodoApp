package com.mea.todoapp.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class OutlookTest {
    private fun outlook(hour: Int = 14, left: Int = 0, late: Int = 0, done: Int = 0, isDayOff: Boolean = false) =
        Outlook.of(hour, left, late, done, isDayOff)

    @Test
    fun `the mascot sees the day for what it is`() {
        assertEquals(Outlook.FREE, outlook())
        assertEquals(Outlook.DONE, outlook(done = 3))
        assertEquals(Outlook.IDLE, outlook(left = 5))
        assertEquals(Outlook.GOING, outlook(left = 5, done = 1))
        assertEquals(Outlook.LATE, outlook(left = 4, late = 2, done = 1))
        assertEquals(Outlook.GOING, outlook(left = 5, late = 1, done = 1))
        assertEquals(Outlook.DAY_OFF, outlook(left = 5, isDayOff = true))
        assertEquals(Outlook.NIGHT, outlook(hour = 23, left = 5, isDayOff = true))
        assertEquals(Outlook.NIGHT, outlook(hour = 3))
    }
}
