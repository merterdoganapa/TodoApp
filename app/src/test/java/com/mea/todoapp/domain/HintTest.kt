package com.mea.todoapp.domain

import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The example in the quick add field has to work in the language it is written in. */
class HintTest {
    private val now = LocalDate.of(2026, 7, 15).atTime(10, 20)

    @Test
    fun `the example is understood in all ten languages`() {
        val folders = File("src/main/res").listFiles { file -> File(file, "strings.xml").exists() }.orEmpty()
        assertEquals(10, folders.size)
        for (folder in folders) {
            val language = folder.name.substringAfter("values-", "en").replace("in", "id")
            val hint = Regex("name=\"quick_add_hint\">([^<]*)<").find(File(folder, "strings.xml").readText())!!.groupValues[1]
            val result = QuickAddParser(listOf(language, "en").distinct()).parse(hint, now)
            assertEquals(hint, now.toLocalDate().plusDays(1), result.date)
            assertEquals(hint, LocalTime.of(9, 0), result.time)
            assertEquals(hint, Priority.HIGH, result.priority)
            assertEquals(hint, 1, result.tags.size + listOfNotNull(result.listName).size)
            assertTrue(hint, result.title.isNotBlank() && result.title in hint)
        }
    }
}
