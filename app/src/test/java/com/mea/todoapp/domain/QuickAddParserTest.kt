package com.mea.todoapp.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickAddParserTest {
    private val parser = QuickAddParser()

    /** A Wednesday. */
    private val today = LocalDate.of(2026, 7, 15)
    private val now = today.atTime(10, 20)

    private fun parse(text: String, ignored: Set<String> = emptySet()) = parser.parse(text, now, ignored)

    private fun check(text: String, title: String, date: LocalDate? = null, time: LocalTime? = null) {
        val result = parse(text)
        assertEquals("title of '$text'", title, result.title)
        assertEquals("date of '$text'", date, result.date)
        assertEquals("time of '$text'", time, result.time)
    }

    @Test
    fun `plain text is left alone`() {
        check("Süt al", "Süt al")
        check("1.5 kg domates al", "1.5 kg domates al")
        check("Arabayı sat", "Arabayı sat")
        check("Bugünkü toplantı notları", "Bugünkü toplantı notları")
        check("Email john@example.com", "Email john@example.com")
    }

    @Test
    fun `turkish dates`() {
        check("Süt al bugün", "Süt al", today)
        check("yarın faturayı öde", "faturayı öde", today.plusDays(1))
        check("YARIN toplantı", "toplantı", today.plusDays(1))
        check("raporu yarına bitir", "raporu bitir", today.plusDays(1))
        check("öbür gün dişçi", "dişçi", today.plusDays(2))
        check("3 gün sonra ara", "ara", today.plusDays(3))
        check("2 hafta sonra kontrol", "kontrol", today.plusWeeks(2))
        check("cuma günü sunum", "sunum", LocalDate.of(2026, 7, 17))
        check("Cumaya sunum hazırla", "sunum hazırla", LocalDate.of(2026, 7, 17))
        check("çarşamba spor", "spor", LocalDate.of(2026, 7, 22))
        check("carsamba spor", "spor", LocalDate.of(2026, 7, 22))
        check("haftaya salı doktor", "doktor", LocalDate.of(2026, 7, 21))
        check("haftaya doktor", "doktor", today.plusWeeks(1))
        check("hafta sonu temizlik", "temizlik", LocalDate.of(2026, 7, 18))
        check("ay sonu kira", "kira", LocalDate.of(2026, 7, 31))
        check("29 Ekim tören", "tören", LocalDate.of(2026, 10, 29))
        check("15 ocakta vize", "vize", LocalDate.of(2027, 1, 15))
        check("3 mart 2028 düğün", "düğün", LocalDate.of(2028, 3, 3))
        check("20.08 uçuş", "uçuş", LocalDate.of(2026, 8, 20))
        check("5/1/2027 vergi", "vergi", LocalDate.of(2027, 1, 5))
    }

    @Test
    fun `english dates`() {
        check("Buy milk today", "Buy milk", today)
        check("call mom tomorrow at 5pm", "call mom", today.plusDays(1), LocalTime.of(17, 0))
        check("Submit report on friday", "Submit report", LocalDate.of(2026, 7, 17))
        check("next monday standup", "standup", LocalDate.of(2026, 7, 20))
        check("in 3 days water plants", "water plants", today.plusDays(3))
        check("Dentist aug 3rd", "Dentist", LocalDate.of(2026, 8, 3))
        check("3 august dentist", "dentist", LocalDate.of(2026, 8, 3))
    }

    @Test
    fun `times`() {
        check("15:00'te toplantı", "toplantı", today, LocalTime.of(15, 0))
        check("yarın saat 9'da koşu", "koşu", today.plusDays(1), LocalTime.of(9, 0))
        check("yarın saat 9.30 koşu", "koşu", today.plusDays(1), LocalTime.of(9, 30))
        check("akşam 8 yemek", "yemek", today, LocalTime.of(20, 0))
        check("akşam 8'de yemek", "yemek", today, LocalTime.of(20, 0))
        check("yarın sabah 7:15 uçuş", "uçuş", today.plusDays(1), LocalTime.of(7, 15))
        check("gece 11 ilaç", "ilaç", today, LocalTime.of(23, 0))
        check("bu akşam film", "film", today, LocalTime.of(20, 0))
        check("2 saat sonra fırını kapat", "fırını kapat", today, LocalTime.of(12, 20))
        check("in 30 minutes check oven", "check oven", today, LocalTime.of(10, 50))
        check("12:30pm lunch", "lunch", today, LocalTime.of(12, 30))
    }

    @Test
    fun `relative time can cross midnight`() {
        val result = parser.parse("3 saat sonra ilaç", LocalDateTime.of(2026, 7, 15, 23, 0))
        assertEquals(LocalDate.of(2026, 7, 16), result.date)
        assertEquals(LocalTime.of(2, 0), result.time)
    }

    @Test
    fun `repeats`() {
        fun rule(text: String) = parse(text).recurrence
        assertEquals(Recurrence(Frequency.DAILY), rule("her gün su iç"))
        assertEquals(Recurrence(Frequency.DAILY), rule("stretch daily"))
        assertEquals(Recurrence(Frequency.DAILY, interval = 3), rule("3 günde bir çiçek sula"))
        assertEquals(Recurrence(Frequency.DAILY, interval = 2), rule("gün aşırı koş"))
        assertEquals(Recurrence(Frequency.WEEKLY, interval = 2), rule("every 2 weeks clean car"))
        assertEquals(Recurrence(Frequency.WEEKLY, weekdays = Recurrence.WORKDAYS), rule("hafta içi her gün 9:00 standup"))
        assertEquals(
            Recurrence(Frequency.WEEKLY, weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
            rule("her pazartesi ve perşembe spor"),
        )
        assertEquals(Recurrence(Frequency.MONTHLY, monthDay = 1), rule("1 ağustos her ay kira"))
    }

    @Test
    fun `repeat supplies a first date`() {
        assertEquals(today, parse("her gün su iç").date)
        assertEquals(LocalDate.of(2026, 7, 16), parse("her pazartesi ve perşembe spor").date)
        assertEquals("spor", parse("her pazartesi ve perşembe spor").title)
    }

    @Test
    fun `everything at once`() {
        val result = parse("Kirayı öde yarın 09:00 her ay #ev #fatura @Kişisel !1 10 dk önce hatırlat")
        assertEquals("Kirayı öde", result.title)
        assertEquals(today.plusDays(1), result.date)
        assertEquals(LocalTime.of(9, 0), result.time)
        assertEquals(Recurrence(Frequency.MONTHLY, monthDay = 16), result.recurrence)
        assertEquals(listOf("ev", "fatura"), result.tags)
        assertEquals("Kişisel", result.listName)
        assertEquals(Priority.HIGH, result.priority)
        assertEquals(10, result.reminderOffset)
    }

    @Test
    fun `token ranges point at the original text`() {
        val text = "Süt al YARIN !2"
        val result = parse(text)
        assertEquals(listOf("YARIN", "!2"), result.tokens.map { text.substring(it.range) })
    }

    @Test
    fun `dismissed tokens stay in the title`() {
        val result = parse("pazar alışverişi", ignored = setOf("pazar"))
        assertEquals("pazar alışverişi", result.title)
        assertNull(result.date)
    }

    @Test
    fun `impossible dates are not claimed as dates`() {
        assertNull(parse("31.02 notu").date)
    }

    @Test
    fun `a time on its own belongs to the chosen day`() {
        val chosen = LocalDate.of(2030, 5, 20)
        val timeOnly = parser.parse("toplantı 14:30", now)
        assertEquals(chosen, timeOnly.dateOr(chosen))
        assertEquals(now.toLocalDate(), timeOnly.dateOr(null))
        assertEquals(now.toLocalDate().plusDays(1), parser.parse("toplantı yarın 14:30", now).dateOr(chosen))
        assertEquals(chosen, parser.parse("toplantı", now).dateOr(chosen))
    }

    @Test
    fun durations() {
        fun check(text: String, title: String, minutes: Int?, time: LocalTime? = null) {
            val result = parse(text)
            assertEquals("title of '$text'", title, result.title)
            assertEquals("duration of '$text'", minutes, result.durationMinutes)
            assertEquals("time of '$text'", time, result.time)
        }
        check("rapor yaz 45 dk", "rapor yaz", 45)
        check("30dk yürüyüş", "yürüyüş", 30)
        check("yarım saat kitap oku", "kitap oku", 30)
        check("1 saatlik toplantı", "toplantı", 60)
        check("temizlik 1,5 saat sürer", "temizlik", 90)
        check("1 saat 20 dk ders", "ders", 80)
        check("run for 30 min", "run", 30)
        check("study 2h", "study", 120)
        check("read 1h 15m", "read", 75)
        check("yarın 15:00 toplantı 1 saat", "toplantı", 60, LocalTime.of(15, 0))
        check("1 saat 15:00 toplantı", "toplantı", 60, LocalTime.of(15, 0))
        check("14:00-15:30 toplantı", "toplantı", 90, LocalTime.of(14, 0))
        check("23:00 - 01:00 nöbet", "nöbet", 120, LocalTime.of(23, 0))
        // These say when, not how long.
        check("saat 15 toplantı", "toplantı", null, LocalTime.of(15, 0))
        check("2 saat sonra ara", "ara", null, LocalTime.of(12, 20))
        check("yarın 10:00 sınav 30 dk önce", "sınav", null, LocalTime.of(10, 0))
        check("5 saate bak", "5 saate bak", null)
    }
}
