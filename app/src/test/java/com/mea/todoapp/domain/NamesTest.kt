package com.mea.todoapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NamesTest {
    private fun List<String>.find(name: String) = named(name) { it }

    @Test
    fun `names are found without Turkish letters`() {
        val lists = listOf("İş", "Alışveriş", "Ev")
        assertEquals("İş", lists.find("is"))
        assertEquals("Alışveriş", lists.find("ALISVERIS"))
        assertEquals("Ev", lists.find(" ev "))
        assertNull(lists.find("ofis"))
    }

    @Test
    fun `an exact match goes first`() {
        assertEquals("is", listOf("İş", "is").find("is"))
        assertEquals("İş", listOf("is", "İş").find("iş"))
    }
}
