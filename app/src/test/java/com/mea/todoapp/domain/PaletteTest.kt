package com.mea.todoapp.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PaletteTest {
    private val plain = Palette.listEmojis.first()

    @Test
    fun `finds an emoji in every language`() {
        val names = mapOf(
            "💼" to listOf("İş", "Work", "Arbeit", "Trabajo", "Travail", "Lavoro", "Trabalho", "Работа", "Praca", "Kerja"),
            "🏠" to listOf("Ev", "Home", "Zuhause", "Casa", "Maison", "Дом", "Dom", "Rumah"),
            "🛒" to listOf("Alışveriş", "Shopping", "Einkaufen", "Compras", "Courses", "Spesa", "Покупки", "Zakupy", "Belanja"),
            "🎓" to listOf("Okul", "School", "Schule", "Escuela", "École", "Scuola", "Escola", "Школа", "Szkoła", "Sekolah"),
            "💰" to listOf("Para", "Finance", "Finanzen", "Dinero", "Argent", "Soldi", "Dinheiro", "Деньги", "Pieniądze", "Uang"),
        )
        val wrong = names.flatMap { (emoji, all) -> all.filter { Palette.emojiFor(it) != emoji } }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun `is not fooled by names that only look like a known word`() {
        for (name in listOf("Marketing", "Mobile", "Event", "Para mamá", "Domino", "")) {
            assertEquals(name, plain, Palette.emojiFor(name))
        }
    }

    @Test
    fun `the same name keeps its color`() {
        assertEquals(Palette.colorFor("Work"), Palette.colorFor("work"))
    }
}
