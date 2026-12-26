package com.mea.todoapp.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** What people type in the languages that are not covered by [QuickAddParserTest]. */
class PhrasesTest {
    /** A Wednesday. */
    private val today = LocalDate.of(2026, 7, 15)
    private val now = today.atTime(10, 20)
    private val tomorrow = today.plusDays(1)
    private val friday = LocalDate.of(2026, 7, 17)
    private val saturday = LocalDate.of(2026, 7, 18)
    private val daily = Recurrence(Frequency.DAILY)
    private val weekly = Recurrence(Frequency.WEEKLY)
    private val monthly = Recurrence(Frequency.MONTHLY, monthDay = 15)
    private val workdays = Recurrence(Frequency.WEEKLY, weekdays = Recurrence.WORKDAYS)

    private fun on(vararg days: DayOfWeek) = Recurrence(Frequency.WEEKLY, weekdays = days.toSet())
    private fun every(n: Int, frequency: Frequency) = Recurrence(frequency, interval = n)
    private fun at(hour: Int, minute: Int = 0) = LocalTime.of(hour, minute)

    private inner class Checks(language: String) {
        private val parser = QuickAddParser(listOf(language, "en").distinct())
        val wrong = mutableListOf<String>()

        fun check(
            text: String, title: String, date: LocalDate? = null, time: LocalTime? = null,
            repeat: Recurrence? = null, reminder: Int? = null, minutes: Int? = null, priority: Priority? = null,
        ) {
            val result = parser.parse(text, now)
            val expected = listOf(title, date, time, repeat, reminder, minutes, priority)
            val actual = with(result) { listOf(this.title, this.date, this.time, recurrence, reminderOffset, durationMinutes, this.priority) }
            if (actual != expected) wrong += "'$text'\n  expected $expected\n  actual   $actual"
        }
    }

    /** All at once, so that a change to a phrase shows everything it broke. */
    private fun checks(language: String, block: Checks.() -> Unit) =
        assertEquals("", Checks(language).apply(block).wrong.joinToString("\n"))

    @Test
    fun english() = checks("en") {
        check("call mom tomorrow evening", "call mom", tomorrow, at(20))
        check("run tomorrow morning at 7", "run", tomorrow, at(7))
        check("dinner on friday at 7 in the evening", "dinner", friday, at(19))
        check("report by friday", "report", friday)
        check("lunch at noon", "lunch", today, at(12))
        check("movie tonight", "movie", today, at(20))
        check("call back in an hour", "call back", today, at(11, 20))
        check("stretch every morning", "stretch", today, at(9), daily)
        check("pills every evening at 7", "pills", today, at(19), daily)
        check("trash on mondays and thursdays", "trash", today.plusDays(1), null, on(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        check("rent on the 1st", "rent", LocalDate.of(2026, 8, 1))
        check("meeting tomorrow 5 pm an hour before", "meeting", tomorrow, at(17), reminder = 60)
        check("I may go", "I may go")
        check("buy a sundress", "buy a sundress")
        check("call the second bank", "call the second bank")
    }

    @Test
    fun german() = checks("de") {
        check("Milch kaufen heute", "Milch kaufen", today)
        check("morgen um 15 Uhr Zahnarzt", "Zahnarzt", tomorrow, at(15))
        check("Mama anrufen morgen früh", "Mama anrufen", tomorrow, at(9))
        check("Übermorgen Müll", "Müll", today.plusDays(2))
        check("Bericht bis Freitag !hoch", "Bericht", friday, priority = Priority.HIGH)
        check("Freitag Morgen joggen", "joggen", friday, at(9))
        check("in 3 Tagen Blumen gießen", "Blumen gießen", today.plusDays(3))
        check("in einer Stunde Ofen aus", "Ofen aus", today, at(11, 20))
        check("am 3. August Prüfung", "Prüfung", LocalDate.of(2026, 8, 3))
        check("Flug am 20.08. um 7:15", "Flug", LocalDate.of(2026, 8, 20), at(7, 15))
        check("Miete am 1. zahlen", "Miete zahlen", LocalDate.of(2026, 8, 1))
        check("nächsten Montag Termin", "Termin", LocalDate.of(2026, 7, 20))
        check("Kino heute Abend", "Kino", today, at(20))
        check("Essen heute Abend um halb acht", "Essen um halb acht", today, at(20))
        check("Essen um halb 8 abends", "Essen", today, at(19, 30))
        check("jeden Tag Wasser trinken", "Wasser trinken", today, null, daily)
        check("jeden Morgen joggen", "joggen", today, at(9), daily)
        check("jeden Abend um 7 lesen", "lesen", today, at(19), daily)
        check("alle 2 Wochen putzen", "putzen", today, null, every(2, Frequency.WEEKLY))
        check("jeden Montag und Donnerstag Sport", "Sport", tomorrow, null, on(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        check("montags Yoga", "Yoga", LocalDate.of(2026, 7, 20), null, on(DayOfWeek.MONDAY))
        check("werktags 9:00 Standup", "Standup", today, at(9), workdays)
        check("lernen 1 Stunde 30 Minuten", "lernen", minutes = 90)
        check("eine halbe Stunde lesen", "lesen", minutes = 30)
        check("Termin morgen 10:00 30 min vorher", "Termin", tomorrow, at(10), reminder = 30)
        check("Besprechung von 14 bis 16 Uhr", "Besprechung", today, at(14), minutes = 120)
        check("Treffen um 5 am Bahnhof", "Treffen am Bahnhof", today, at(5))
        check("Wochenende planen", "planen", saturday)
        check("Zimmer 5 am Gang", "Zimmer 5 am Gang")
        check("Tagebuch kaufen", "Tagebuch kaufen")
    }

    @Test
    fun spanish() = checks("es") {
        check("comprar leche hoy", "comprar leche", today)
        check("dentista mañana a las 9", "dentista", tomorrow, at(9))
        check("llamar a mamá mañana por la tarde", "llamar a mamá", tomorrow, at(15))
        check("pasado mañana limpieza", "limpieza", today.plusDays(2))
        check("cena el viernes a las 9 de la noche", "cena", friday, at(21))
        check("reunión a las 7 y media de la tarde", "reunión", today, at(19, 30))
        check("informe para el viernes !alta", "informe", friday, priority = Priority.HIGH)
        check("en 3 días regar las plantas", "regar las plantas", today.plusDays(3))
        check("dentro de una hora apagar el horno", "apagar el horno", today, at(11, 20))
        check("examen el 3 de agosto de 2027", "examen", LocalDate.of(2027, 8, 3))
        check("alquiler el día 1", "alquiler", LocalDate.of(2026, 8, 1))
        check("el lunes que viene cita", "cita", LocalDate.of(2026, 7, 20))
        check("cine esta noche", "cine", today, at(20))
        check("todos los días beber agua", "beber agua", today, null, daily)
        check("cada mañana correr", "correr", today, at(9), daily)
        check("los lunes y los jueves gimnasio", "gimnasio", tomorrow, null, on(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        check("cada 2 semanas limpiar", "limpiar", today, null, every(2, Frequency.WEEKLY))
        check("de lunes a viernes 9:00 reunión", "reunión", today, at(9), workdays)
        check("leer media hora", "leer", minutes = 30)
        check("estudiar 2 horas", "estudiar", minutes = 120)
        check("médico mañana 10:00 una hora antes", "médico", tomorrow, at(10), reminder = 60)
        check("clase de las 14:00 a las 15:30", "clase", today, at(14), minutes = 90)
        check("taller de 16:00 a 18:00", "taller", today, at(16), minutes = 120)
        check("fin de semana descansar", "descansar", saturday)
        check("comida a mediodía", "comida", today, at(12))
        check("Fotos del mar", "Fotos del mar")
    }

    @Test
    fun french() = checks("fr") {
        check("acheter du lait aujourd’hui", "acheter du lait", today)
        check("dentiste demain à 15h", "dentiste", tomorrow, at(15))
        check("dentiste demain 14h30", "dentiste", tomorrow, at(14, 30))
        check("appeler maman demain soir", "appeler maman", tomorrow, at(20))
        check("dîner demain soir à 7h", "dîner", tomorrow, at(19))
        check("après-demain ménage", "ménage", today.plusDays(2))
        check("rapport pour vendredi !haute", "rapport", friday, priority = Priority.HIGH)
        check("dans 3 jours arroser", "arroser", today.plusDays(3))
        check("dans une heure éteindre le four", "éteindre le four", today, at(11, 20))
        check("examen le 3 août", "examen", LocalDate.of(2026, 8, 3))
        check("loyer le 1er août", "loyer", LocalDate.of(2026, 8, 1))
        check("lundi prochain réunion", "réunion", LocalDate.of(2026, 7, 20))
        check("ciné ce soir", "ciné", today, at(20))
        check("tous les jours boire de l’eau", "boire de l’eau", today, null, daily)
        check("chaque matin courir", "courir", today, at(9), daily)
        check("tous les lundis et jeudis sport", "sport", tomorrow, null, on(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        check("toutes les 2 semaines nettoyer", "nettoyer", today, null, every(2, Frequency.WEEKLY))
        check("lire une demi-heure", "lire", minutes = 30)
        check("sport 2h", "sport", minutes = 120)
        check("étudier pendant 1h30", "étudier", minutes = 90)
        check("médecin demain à 10h 30 min avant", "médecin", tomorrow, at(10), reminder = 30)
        check("réunion de 14h à 15h30", "réunion", today, at(14), minutes = 90)
        check("week-end jardin", "jardin", saturday)
        check("déjeuner à midi", "déjeuner", today, at(12))
        check("à 15 heures réunion", "réunion", today, at(15))
        check("Livre pour les enfants", "Livre pour les enfants")
    }

    @Test
    fun italian() = checks("it") {
        check("comprare il latte oggi", "comprare il latte", today)
        check("dentista domani alle 15", "dentista", tomorrow, at(15))
        check("chiamare mamma domani sera", "chiamare mamma", tomorrow, at(20))
        check("cena venerdì alle 8 di sera", "cena", friday, at(20))
        check("riunione alle 7 e mezza di sera", "riunione", today, at(19, 30))
        check("dopodomani pulizie", "pulizie", today.plusDays(2))
        check("relazione entro venerdì !alta", "relazione", friday, priority = Priority.HIGH)
        check("tra 3 giorni annaffiare", "annaffiare", today.plusDays(3))
        check("tra un’ora spegnere il forno", "spegnere il forno", today, at(11, 20))
        check("esame il 3 agosto", "esame", LocalDate.of(2026, 8, 3))
        check("lunedì prossimo visita", "visita", LocalDate.of(2026, 7, 20))
        check("cinema stasera", "cinema", today, at(20))
        check("ogni giorno bere acqua", "bere acqua", today, null, daily)
        check("ogni mattina correre", "correre", today, at(9), daily)
        check("ogni lunedì e giovedì palestra", "palestra", tomorrow, null, on(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        check("ogni 2 settimane pulire", "pulire", today, null, every(2, Frequency.WEEKLY))
        check("leggere mezz’ora", "leggere", minutes = 30)
        check("studiare per 2 ore", "studiare", minutes = 120)
        check("medico domani 10:00 un’ora prima", "medico", tomorrow, at(10), reminder = 60)
        check("lezione dalle 14 alle 15:30", "lezione", today, at(14), minutes = 90)
        check("nel fine settimana riposare", "riposare", saturday)
        check("pranzo a mezzogiorno", "pranzo", today, at(12))
        check("Libro di cucina", "Libro di cucina")
    }

    @Test
    fun portuguese() = checks("pt") {
        check("comprar leite hoje", "comprar leite", today)
        check("dentista amanhã às 15h", "dentista", tomorrow, at(15))
        check("dentista amanhã às 9", "dentista", tomorrow, at(9))
        check("ligar para a mãe amanhã à noite", "ligar para a mãe", tomorrow, at(20))
        check("jantar sexta às 8 da noite", "jantar", friday, at(20))
        check("reunião às 7 e meia da noite", "reunião", today, at(19, 30))
        check("depois de amanhã faxina", "faxina", today.plusDays(2))
        check("relatório até sexta !alta", "relatório", friday, priority = Priority.HIGH)
        check("daqui a 3 dias regar", "regar", today.plusDays(3))
        check("em uma hora desligar o forno", "desligar o forno", today, at(11, 20))
        check("prova dia 3 de agosto", "prova", LocalDate.of(2026, 8, 3))
        check("aluguel dia 1", "aluguel", LocalDate.of(2026, 8, 1))
        check("segunda que vem consulta", "consulta", LocalDate.of(2026, 7, 20))
        check("cinema hoje à noite", "cinema", today, at(20))
        check("todo dia beber água", "beber água", today, null, daily)
        check("toda manhã correr", "correr", today, at(9), daily)
        check("toda segunda e quinta academia", "academia", tomorrow, null, on(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        check("às segundas-feiras ioga", "ioga", LocalDate.of(2026, 7, 20), null, on(DayOfWeek.MONDAY))
        check("a cada 2 semanas limpar", "limpar", today, null, every(2, Frequency.WEEKLY))
        check("dias úteis 9:00 reunião", "reunião", today, at(9), workdays)
        check("ler meia hora", "ler", minutes = 30)
        check("estudar 2 horas", "estudar", minutes = 120)
        check("médico amanhã 10:00 uma hora antes", "médico", tomorrow, at(10), reminder = 60)
        check("aula das 14h às 15h30", "aula", today, at(14), minutes = 90)
        check("no fim de semana descansar", "descansar", saturday)
        check("almoço ao meio-dia", "almoço", today, at(12))
        check("fazer as 3 tarefas", "fazer as 3 tarefas")
        check("segunda via do boleto", "segunda via do boleto")
    }

    @Test
    fun russian() = checks("ru") {
        check("купить молоко сегодня", "купить молоко", today)
        check("завтра в 15:00 стоматолог", "стоматолог", tomorrow, at(15))
        check("позвонить маме завтра вечером", "позвонить маме", tomorrow, at(20))
        check("ужин в пятницу в 7 вечера", "ужин", friday, at(19))
        check("созвон в 3 часа дня", "созвон", today, at(15))
        check("послезавтра уборка", "уборка", today.plusDays(2))
        check("отчёт до пятницы !высокий", "отчёт", friday, priority = Priority.HIGH)
        check("через 3 дня полить цветы", "полить цветы", today.plusDays(3))
        check("через неделю проверка", "проверка", today.plusWeeks(1))
        check("через час выключить духовку", "выключить духовку", today, at(11, 20))
        check("экзамен 3 августа", "экзамен", LocalDate.of(2026, 8, 3))
        check("аренда 1-го числа", "аренда", LocalDate.of(2026, 8, 1))
        check("в следующий понедельник приём", "приём", LocalDate.of(2026, 7, 20))
        check("кино сегодня вечером", "кино", today, at(20))
        check("каждый день пить воду", "пить воду", today, null, daily)
        check("каждое утро бегать", "бегать", today, at(9), daily)
        check("по понедельникам и четвергам спорт", "спорт", tomorrow, null, on(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        check("каждые 2 недели уборка", "уборка", today, null, every(2, Frequency.WEEKLY))
        check("по будням 9:00 планёрка", "планёрка", today, at(9), workdays)
        check("читать полчаса", "читать", minutes = 30)
        check("учиться 2 часа", "учиться", minutes = 120)
        check("врач завтра в 10:00 напомни за 30 минут", "врач", tomorrow, at(10), reminder = 30)
        check("врач завтра в 10:00 напомни за час", "врач", tomorrow, at(10), reminder = 60)
        check("встреча с 14:00 до 15:30", "встреча", today, at(14), minutes = 90)
        check("на выходных отдыхать", "отдыхать", saturday)
        check("обед в полдень", "обед", today, at(12))
        check("Среднее арифметическое", "Среднее арифметическое")
    }

    @Test
    fun polish() = checks("pl") {
        check("kupić mleko dziś", "kupić mleko", today)
        check("jutro o 15:00 dentysta", "dentysta", tomorrow, at(15))
        check("zadzwonić do mamy jutro wieczorem", "zadzwonić do mamy", tomorrow, at(20))
        check("kolacja w piątek o 7 wieczorem", "kolacja", friday, at(19))
        check("pojutrze sprzątanie", "sprzątanie", today.plusDays(2))
        check("raport do piątku !wysoki", "raport", friday, priority = Priority.HIGH)
        check("za 3 dni podlać kwiaty", "podlać kwiaty", today.plusDays(3))
        check("za tydzień kontrola", "kontrola", today.plusWeeks(1))
        check("za godzinę wyłączyć piekarnik", "wyłączyć piekarnik", today, at(11, 20))
        check("egzamin 3 sierpnia", "egzamin", LocalDate.of(2026, 8, 3))
        check("w następny poniedziałek wizyta", "wizyta", LocalDate.of(2026, 7, 20))
        check("kino dziś wieczorem", "kino", today, at(20))
        check("codziennie pić wodę", "pić wodę", today, null, daily)
        check("co rano biegać", "biegać", today, at(9), daily)
        check("w poniedziałki i czwartki siłownia", "siłownia", tomorrow, null, on(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        check("co 2 tygodnie sprzątać", "sprzątać", today, null, every(2, Frequency.WEEKLY))
        check("co miesiąc czynsz", "czynsz", today, null, monthly)
        check("czytać pół godziny", "czytać", minutes = 30)
        check("uczyć się 2 godziny", "uczyć się", minutes = 120)
        check("lekarz jutro o 10:00 godzinę wcześniej", "lekarz", tomorrow, at(10), reminder = 60)
        check("zajęcia od 14:00 do 15:30", "zajęcia", today, at(14), minutes = 90)
        check("w weekend odpocząć", "odpocząć", saturday)
        check("obiad w południe", "obiad", today, at(12))
        check("Na zdrowie", "Na zdrowie")
    }

    @Test
    fun indonesian() = checks("id") {
        check("beli susu hari ini", "beli susu", today)
        check("dokter gigi besok jam 3 sore", "dokter gigi", tomorrow, at(15))
        check("telepon ibu besok malam", "telepon ibu", tomorrow, at(20))
        check("rapat besok pukul 14.30", "rapat", tomorrow, at(14, 30))
        check("lusa bersih-bersih", "bersih-bersih", today.plusDays(2))
        check("laporan untuk hari Jumat !tinggi", "laporan", friday, priority = Priority.HIGH)
        check("3 hari lagi siram tanaman", "siram tanaman", today.plusDays(3))
        check("sejam lagi matikan oven", "matikan oven", today, at(11, 20))
        check("ujian tanggal 3 Agustus", "ujian", LocalDate.of(2026, 8, 3))
        check("bayar sewa tanggal 1", "bayar sewa", LocalDate.of(2026, 8, 1))
        check("Senin depan janji", "janji", LocalDate.of(2026, 7, 20))
        check("nonton nanti malam", "nonton", today, at(20))
        check("setiap hari minum air", "minum air", today, null, daily)
        check("setiap pagi lari", "lari", today, at(9), daily)
        check("setiap minggu bersih-bersih", "bersih-bersih", today, null, weekly.copy(weekdays = setOf()))
        check("setiap hari Minggu ibadah", "ibadah", LocalDate.of(2026, 7, 19), null, on(DayOfWeek.SUNDAY))
        check("setiap Senin dan Kamis olahraga", "olahraga", tomorrow, null, on(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        check("2 minggu sekali servis", "servis", today, null, every(2, Frequency.WEEKLY))
        check("baca setengah jam", "baca", minutes = 30)
        check("belajar 2 jam", "belajar", minutes = 120)
        check("dokter besok jam 10 30 menit sebelumnya", "dokter", tomorrow, at(10), reminder = 30)
        check("kelas jam 14.00 sampai 15.30", "kelas", today, at(14), minutes = 90)
        check("minggu depan kontrol", "kontrol", today.plusWeeks(1))
        check("akhir pekan istirahat", "istirahat", saturday)
        check("masak makan malam", "masak makan malam")
    }

    @Test
    fun turkish() = checks("tr") {
        check("her sabah koş", "koş", today, at(9), daily)
        check("her akşam 8'de ilaç", "ilaç", today, at(20), daily)
        check("yarın akşam faturayı öde", "faturayı öde", tomorrow, at(20))
        check("yarın akşam yemeği hazırla", "akşam yemeği hazırla", tomorrow)
        check("akşam 7 buçukta sinema", "sinema", today, at(19, 30))
        check("bir hafta sonra kontrol", "kontrol", today.plusWeeks(1))
        check("ayın 1'inde kira", "kira", LocalDate.of(2026, 8, 1))
        check("bu gece 11'de film", "film", today, at(23))
        check("on yumurta al", "on yumurta al")
    }

    @Test
    fun `the month can go first`() {
        val american = QuickAddParser(listOf("en"), monthFirst = true)
        assertEquals(LocalDate.of(2026, 8, 5), american.parse("tax 8/5", now).date)
        assertEquals(LocalDate.of(2026, 8, 20), american.parse("tax 8/20", now).date)
        assertEquals(LocalDate.of(2026, 8, 20), american.parse("tax 20/8", now).date)
        assertEquals(LocalDate.of(2027, 5, 8), QuickAddParser(listOf("en")).parse("tax 8/5", now).date)
    }
}
