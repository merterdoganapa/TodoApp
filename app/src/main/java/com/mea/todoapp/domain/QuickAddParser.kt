package com.mea.todoapp.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

enum class TokenType { DATE, TIME, DURATION, REPEAT, PRIORITY, TAG, LIST, REMINDER }

data class ParsedToken(val type: TokenType, val range: IntRange, val text: String)

data class ParsedInput(
    val title: String,
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val recurrence: Recurrence? = null,
    val priority: Priority? = null,
    val tags: List<String> = emptyList(),
    val listName: String? = null,
    val reminderOffset: Int? = null,
    val durationMinutes: Int? = null,
    val tokens: List<ParsedToken> = emptyList(),
    /** False when [date] is only a guess, because there was a time but no day. */
    val isDateTyped: Boolean = date != null,
) {
    /** The day that was typed, or else [chosen] some other way. A time on its own means today if nothing was chosen. */
    fun dateOr(chosen: LocalDate?): LocalDate? = if (isDateTyped) date else chosen ?: date
}

/**
 * Turns "yarın 15:00 toplantı #iş !1" or "pay rent every month @home" into structured fields.
 *
 * Several [languages] are understood at the same time, the first one goes first (see [Phrases]).
 * Matching runs on a folded copy of the text (lower case, accents removed) that keeps every character
 * position, so ranges found there are valid in the original and people who type without accents are
 * understood too.
 *
 * [monthFirst] is for places where 5/1 is the first of May.
 */
class QuickAddParser(val languages: List<String> = listOf("tr", "en"), val monthFirst: Boolean = false) {
    private val grammars = languages.mapNotNull(Phrases::of).ifEmpty { listOfNotNull(Phrases.of("en")) }
        // "Um 5 am Bahnhof" is German for five at the station.
        .let { all -> all.map { Grammar(it, spacedAmPm = all.none { phrases -> phrases.language == "de" }) } }

    private val priorities: Map<String, Priority> =
        grammars.flatMap { it.phrases.priorities.zip(PRIORITIES) }.toMap() + PRIORITIES.mapIndexed { i, it -> "${i + 1}" to it }
    private val priorityWord = Regex("(?<!\\S)!(${priorities.keys.joinToString("|")})(?!\\S)")
    private val on = grammars.map { it.phrases.on }.filter { it.isNotEmpty() }.joinToString("|").let { if (it.isEmpty()) "" else "(?:(?:$it) )?" }
    private val isoDate = word("$on(\\d{4})-(\\d{2})-(\\d{2})")

    // "1.5 kg" is an amount, so a dotted date needs a two-digit month or a year.
    private val dayFirstDate = word("$on$DAY(?:/(?=\\d{1,2})|\\.(?=\\d{2}(?!\\d)|\\d{1,2}\\.\\d{2}))$MONTH(?:[./](\\d{4}|\\d{2}))?\\.?")
    private val monthFirstDate = word("$on$MONTH/$DAY(?:/(\\d{4}|\\d{2}))?")

    /** [ignored] holds texts the user has told us not to interpret. */
    fun parse(input: String, now: LocalDateTime, ignored: Set<String> = emptySet()): ParsedInput {
        val today = now.toLocalDate()
        // French keyboards put a no-break space before "!", so "!1" would stick to the word before it.
        val scan = Scan(input.replace('\u00A0', ' ').replace('\u202F', ' '), ignored)

        val tags = scan.findAll(TokenType.TAG, TAG).map { it.original(1) }.distinctBy { it.lowercase() }
        val list = scan.find(TokenType.LIST, LIST)?.original(1)
        val priority = scan.find(TokenType.PRIORITY, priorityWord)?.let { priorities[it[1]] }
        val reminder = scan.read(TokenType.REMINDER) { it.reminder }?.minutes?.coerceIn(0, MAX_REMINDER_MINUTES)

        val repeat = parseRepeat(scan)
        // Relative times first: "2 saat sonra" fixes both the day and the hour.
        val relative = scan.read(TokenType.TIME) { it.laterTime }
            ?.let { now.plusMinutes(it.minutes.toLong()).truncatedTo(ChronoUnit.MINUTES) }
        val range = if (relative == null) parseRange(scan) else null
        val isTimeOpen = relative == null && range == null
        val early = if (isTimeOpen) scan.read(TokenType.TIME) { it.clockFirst } else null
        // Before the other times, so that the "saat" of "1 saat 15:00" goes with the 1.
        val duration = range?.minutes ?: parseDuration(scan)
        val clock = repeat?.clock ?: early ?: if (isTimeOpen) scan.read(TokenType.TIME) { it.clock } else null

        val thisPart = if (isTimeOpen) scan.read(TokenType.TIME) { it.thisPart } else null
        var date = relative?.toLocalDate() ?: thisPart?.let { today } ?: parseDate(scan, today)
        val part = repeat?.part ?: thisPart?.let { it.part ?: DayPart.EVENING }
            ?: if (isTimeOpen) scan.readAfterDay()?.part else null
        val time = relative?.toLocalTime() ?: range?.let { minuteOfDay(it.start) } ?: clock?.time(part) ?: part?.let { LocalTime.of(it.hour, 0) }

        val recurrence = repeat?.rule
        if (date == null && recurrence != null) {
            date = if (recurrence.weekdays.isNotEmpty()) {
                recurrence.weekdays.minOf { today.with(TemporalAdjusters.nextOrSame(it)) }
            } else {
                today
            }
        }
        val isDateTyped = date != null
        if (date == null && time != null) date = today

        return ParsedInput(
            title = scan.remainingText(),
            date = date,
            time = time,
            recurrence = recurrence?.let { Recurrence.anchored(it, date!!) },
            priority = priority,
            tags = tags,
            listName = list,
            reminderOffset = reminder.takeIf { date != null },
            durationMinutes = duration,
            tokens = scan.tokens.sortedBy { it.range.first },
            isDateTyped = isDateTyped,
        )
    }

    /** A rule, and with "every evening at 7" also the time that goes with it. */
    private class Repeat(val rule: Recurrence, val part: DayPart? = null, val clock: Found? = null)

    private fun parseRepeat(scan: Scan): Repeat? {
        fun read(templates: (Grammar) -> List<Template>) = scan.read(TokenType.REPEAT, templates)

        if (read { it.everyWorkday } != null) return Repeat(Recurrence(Frequency.WEEKLY, weekdays = Recurrence.WORKDAYS))
        if (read { it.everyOtherDay } != null) return Repeat(Recurrence(Frequency.DAILY, interval = 2))
        read { it.everyAmount }?.let { return Repeat(Recurrence(it.unit, interval = it.amount.coerceIn(1, 365))) }
        read { it.everyPart }?.let { return Repeat(Recurrence(Frequency.DAILY), it.part, it.takeIf { found -> found['H'] != null }) }
        read { it.everyWeekday }?.let { return Repeat(Recurrence(Frequency.WEEKLY, weekdays = it.weekdays)) }
        read { it.everyUnit }?.let { return Repeat(Recurrence(it.unit)) }
        Frequency.entries.forEachIndexed { i, frequency ->
            if (read { it.adverbs.getOrNull(i).orEmpty() } != null) return Repeat(Recurrence(frequency))
        }
        return null
    }

    /** "14:00-15:30" */
    private fun parseRange(scan: Scan): Stretch? {
        val found = scan.read(TokenType.TIME) { it.ranges } ?: return null
        val start = found.number('H') * 60 + found.number('M')
        val end = found.number('I') * 60 + found.number('J')
        // "23:00-01:00" ends on the next day.
        return Stretch(start, if (end > start) end else end + MINUTES_PER_DAY)
    }

    private fun parseDuration(scan: Scan): Int? {
        fun read(regexes: (Grammar) -> List<Regex>) =
            grammars.firstNotNullOfOrNull { regexes(it).firstNotNullOfOrNull { regex -> scan.find(TokenType.DURATION, regex) } }
        if (read { it.halfHour } != null) return 30
        read { it.hoursAndMinutes }?.let { return (it[1].toInt() * 60 + it[2].toInt()).coerceIn(1, MAX_DURATION) }
        read { it.hours }?.let { return (it[1].replace(',', '.').toFloat() * 60).roundToInt().coerceIn(1, MAX_DURATION) }
        read { it.minutes }?.let { return it[1].toInt().coerceIn(1, MAX_DURATION) }
        return if (read { it.oneHour } != null) 60 else null
    }

    private fun parseDate(scan: Scan, today: LocalDate): LocalDate? {
        fun read(templates: (Grammar) -> List<Template>) = scan.read(TokenType.DATE, templates)
        fun find(regex: Regex) = scan.find(TokenType.DATE, regex)
        fun upcoming(month: Int, day: Int, year: Int?): LocalDate? = runCatching {
            if (year != null) {
                LocalDate.of(if (year < 100) 2000 + year else year, month, day)
            } else {
                LocalDate.of(today.year, month, day).let { if (it < today) it.plusYears(1) else it }
            }
        }.getOrNull()

        if (read { it.today } != null) return today
        if (read { it.dayAfterTomorrow } != null) return today.plusDays(2)
        if (read { it.tomorrow } != null) return today.plusDays(1)
        read { it.laterDate }?.let {
            val n = it.amount.toLong().coerceAtMost(3650)
            return when (it.unit) {
                Frequency.DAILY -> today.plusDays(n)
                Frequency.WEEKLY -> today.plusWeeks(n)
                Frequency.MONTHLY -> today.plusMonths(n)
                Frequency.YEARLY -> today.plusYears(n)
            }
        }
        read { it.nextWeekday }?.let {
            // "Haftaya salı" is the Tuesday of next week, not simply the next Tuesday to come.
            val monday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
            return monday.with(TemporalAdjusters.nextOrSame(it.weekday))
        }
        read { it.dayAndMonth }?.let { found ->
            upcoming(found.month, found.number('D'), found['Y']?.toInt())?.let { return it }
        }
        find(isoDate)?.let { m -> upcoming(m[2].toInt(), m[3].toInt(), m[1].toInt())?.let { return it } }
        fun dayFirst() = find(dayFirstDate)?.let { m -> upcoming(m[2].toInt(), m[1].toInt(), m[3].toIntOrNull()) }
        fun monthFirst() = find(monthFirstDate)?.let { m -> upcoming(m[1].toInt(), m[2].toInt(), m[3].toIntOrNull()) }
        // "20/8" can only be meant one way, wherever it is typed.
        (if (monthFirst) monthFirst() ?: dayFirst() else dayFirst() ?: monthFirst())?.let { return it }
        read { it.dayOfMonth }?.let { found ->
            val day = found.number('D')
            generateSequence(YearMonth.from(today)) { it.plusMonths(1) }.take(12)
                .firstOrNull { it.isValidDay(day) && it.atDay(day) >= today }?.let { return it.atDay(day) }
        }
        if (read { it.weekend } != null) return today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
        if (read { it.endOfMonth } != null) return today.with(TemporalAdjusters.lastDayOfMonth())
        if (read { it.nextMonth } != null) return today.plusMonths(1)
        if (read { it.nextWeek } != null) return today.plusWeeks(1)
        read { it.weekday }?.let { return today.with(TemporalAdjusters.next(it.weekday)) }
        return null
    }

    /** A phrase from the text together with the values that stood in it. */
    private class Found(private val grammar: Grammar, private val template: Template, private val match: Match) {
        /** What stands for the capital letter [slot] of the template, or null if it was left out. */
        operator fun get(slot: Char): String? =
            template.slots.indexOf(slot).takeIf { it >= 0 }?.let { match[it + 1] }?.takeIf { it.isNotEmpty() }

        fun number(slot: Char): Int = get(slot)?.toInt() ?: 0

        val amount: Int get() = get('E')?.toInt() ?: get('N')?.toIntOrNull() ?: 1
        val unit: Frequency get() = Frequency.entries[grammar.indexOf(get('X')!!, grammar.dateUnits)]
        val minutes: Int get() = amount * UNIT_MINUTES[grammar.indexOf(get('X')!!, grammar.timeUnits)]
        val month: Int get() = grammar.indexOf(get('O')!!, grammar.months) + 1
        val weekday: DayOfWeek get() = DayOfWeek.of(grammar.indexOf(get('W')!!, grammar.weekdays) + 1)
        val weekdays: Set<DayOfWeek>
            get() = grammar.eachWeekday.findAll(get('L')!!).map { DayOfWeek.of(grammar.indexOf(it.value, grammar.weekdays) + 1) }.toSet()
        val part: DayPart? get() = get('P')?.let { DayPart.entries[grammar.indexOf(it, grammar.parts)] }

        /** [near] is a part of the day that was named somewhere else, as in "tomorrow evening at 7". */
        fun time(near: DayPart?): LocalTime {
            val part = part
            val spoken = get('H')?.toInt() ?: return LocalTime.of((part ?: DayPart.NOON).hour, 0)
            val amPm = get('A')
            val hour = when {
                amPm != null -> if (spoken > 12) spoken else spoken % 12 + if (amPm.startsWith("p")) 12 else 0
                part != null -> part.hourOf(spoken)
                near != null && spoken <= 12 -> near.hourOf(spoken)
                else -> spoken
            }
            val time = LocalTime.of(hour, if (get('Z') != null) 30 else number('M'))
            return if (get('V') != null) time.minusMinutes(30) else time
        }
    }

    private class Match(private val match: MatchResult, private val source: String) {
        operator fun get(group: Int): String = match.groupValues[group]
        fun original(group: Int): String = source.substring(match.groups[group]!!.range)
    }

    /** Tracks which parts of the input have already been claimed by a token. */
    private inner class Scan(private val source: String, private val ignored: Set<String>) {
        // Only here "à" stays as it is, see Phrases.
        private var folded = buildString(source.length) { for (c in source) append(if (c == 'à' || c == 'À') 'à' else fold(c)) }
        val tokens = mutableListOf<ParsedToken>()

        fun find(type: TokenType, regex: Regex): Match? =
            regex.findAll(folded).firstOrNull { !isIgnored(it) }?.let { claim(type, it) }

        fun findAll(type: TokenType, regex: Regex): List<Match> =
            regex.findAll(folded).filterNot(::isIgnored).toList().map { claim(type, it) }

        /** The first of the phrases that is in the text, in the order of the languages. */
        fun read(type: TokenType, templates: (Grammar) -> List<Template>): Found? = grammars.firstNotNullOfOrNull { grammar ->
            templates(grammar).firstNotNullOfOrNull { template -> find(type, template.regex)?.let { Found(grammar, template, it) } }
        }

        /** The "evening" of "tomorrow evening" or "every Friday evening". */
        fun readAfterDay(): Found? {
            val day = tokens.lastOrNull { it.type == TokenType.DATE } ?: tokens.lastOrNull { it.type == TokenType.REPEAT } ?: return null
            val start = day.range.last + 2
            return grammars.firstNotNullOfOrNull { grammar ->
                grammar.partAfterDay.firstNotNullOfOrNull { template ->
                    template.regex.findAll(folded).firstOrNull { it.range.first == start && !isIgnored(it) }
                        ?.let { Found(grammar, template, claim(TokenType.TIME, it)) }
                }
            }
        }

        private fun isIgnored(match: MatchResult) = source.substring(match.range).trim() in ignored

        private fun claim(type: TokenType, match: MatchResult): Match {
            tokens += ParsedToken(type, match.range, source.substring(match.range).trim())
            folded = folded.replaceRange(match.range, CLAIMED.toString().repeat(match.value.length))
            return Match(match, source)
        }

        fun remainingText(): String = buildString {
            source.forEachIndexed { i, c -> append(if (folded[i] == CLAIMED) ' ' else c) }
        }.replace(SPACES, " ").trim().trim(',', ';').trim()
    }

    /** One of the [Phrases], ready to be looked for. [slots] are its capital letters in their order. */
    private class Template(val slots: String, val regex: Regex)

    /** The [Phrases] of a language, compiled when they are first needed. */
    private class Grammar(val phrases: Phrases, private val spacedAmPm: Boolean) {
        val weekdays = phrases.weekdays.map(::Regex)
        val months = phrases.months.map(::Regex)
        val parts = phrases.parts.map(::Regex)
        val dateUnits = listOf(phrases.day, phrases.week, phrases.month, phrases.year).map(::Regex)
        val timeUnits = listOf(phrases.minute, phrases.hour, phrases.day).map(::Regex)
        val eachWeekday = word(any(phrases.weekdays))

        fun indexOf(text: String, words: List<Regex>): Int = words.indexOfFirst { it.matches(text) }

        val today by dates { listOf(it.today) }
        val tomorrow by dates { listOf(it.tomorrow) }
        val dayAfterTomorrow by dates { listOf(it.dayAfterTomorrow) }
        val laterDate by dates { it.later }
        val weekday by dates { it.weekday }
        val nextWeekday by dates { it.nextWeekday }
        val dayAndMonth by dates { it.dayAndMonth }
        val dayOfMonth by dates { it.dayOfMonth }
        val weekend by dates { listOf(it.weekend) }
        val endOfMonth by dates { listOf(it.endOfMonth) }
        val nextWeek by dates { listOf(it.nextWeek) }
        val nextMonth by dates { listOf(it.nextMonth) }

        val everyWorkday by templates { listOf(it.everyWorkday) }
        val everyOtherDay by templates { listOf(it.everyOtherDay) }
        val everyAmount by templates { it.everyAmount }
        val everyWeekday by templates { it.everyWeekday }
        val everyUnit by templates { it.everyUnit }
        val everyPart by templates { it.everyPart }
        val adverbs by lazy { phrases.adverbs.map { listOf(template(it, DATE_UNITS)) } }

        val reminder by templates(REMINDER_UNITS) { it.reminder }
        val laterTime by templates(TIME_UNITS) { it.later }
        val thisPart by templates { it.thisPart }
        val partAfterDay by templates { it.partAfterDay }
        val clockFirst by templates { it.clockFirst }
        val clock by templates { it.clock }
        val ranges by templates {
            val end = if (it.rangeEnd.isEmpty()) "" else "(?: (?:${it.rangeEnd}))?"
            it.ranges + "(?:(?:${it.from}) )?H:M ?(?:-|–|${it.to}) ?I:J$end"
        }

        private val during = if (phrases.during.isEmpty()) "" else "(?:(?:${phrases.during}) )?"
        private val ends = "\\.?${phrases.lasts}"
        val halfHour by lazy { listOf(word("$during(?:${phrases.halfHour})${phrases.lasts}")) }
        val hoursAndMinutes by lazy {
            listOf(
                word("$during(\\d{1,2}) ?(?:${phrases.hour}) ?(?:(?:${phrases.and}) )?(\\d{1,2}) ?(?:${phrases.minute}|m)$ends"),
                word("$during(\\d{1,2})h([0-5]\\d)$ends"),
            )
        }
        val hours by lazy { listOf(word("$during(?<!\\d[.,:])(\\d{1,2}(?:[.,]\\d)?) ?(?:${phrases.hour})$ends")) }
        val minutes by lazy { listOf(word("$during(?<!\\d[.,:])(\\d{1,3}) ?(?:${phrases.minute})$ends")) }

        /** "For an hour" */
        val oneHour by lazy {
            if (phrases.during.isEmpty()) emptyList()
            else listOf(word("(?:${phrases.during}) (?:${phrases.one}) ?(?:${phrases.hour})${phrases.lasts}"))
        }

        private fun templates(units: IntRange = DATE_UNITS, phrases: (Phrases) -> List<String>) =
            lazy { phrases(this.phrases).map { template(it, units) } }

        private fun dates(phrases: (Phrases) -> List<String>) = lazy {
            val on = this.phrases.on.let { if (it.isEmpty()) "" else "(?:(?:$it) )?" }
            phrases(this.phrases).map { template("$on(?:$it)", DATE_UNITS) }
        }

        private fun template(text: String, units: IntRange): Template {
            val slots = StringBuilder()
            val pattern = buildString {
                for (c in text) if (c in 'A'..'Z') append(slot(c, units)).also { slots.append(c) } else append(c)
            }
            return Template(slots.toString(), word("(?:$pattern)"))
        }

        private fun slot(letter: Char, units: IntRange): String = when (letter) {
            // Not the "00" of "10:00".
            'N' -> "((?<![:.,])\\d{1,3}|${phrases.one})"
            'E' -> "(\\d{1,3})"
            'X' -> listOf(phrases.minute, phrases.hour, phrases.day, phrases.week, phrases.month, phrases.year).slice(units).let(::group)
            'W' -> group(phrases.weekdays)
            'L' -> any(phrases.weekdays).let { "($it(?:(?: ?, ?| (?:${phrases.and}) | )$it)*)" }
            'D' -> "(\\d{1,2})"
            'O' -> group(phrases.months)
            'Y' -> "(\\d{4})"
            'H', 'I' -> "([01]?\\d|2[0-3])"
            'M', 'J' -> "([0-5]\\d)"
            'P' -> group(phrases.parts)
            'A' -> (if (spacedAmPm) " ?" else "") + "([ap]\\.?m)\\.?"
            'Z', 'V' -> "(${phrases.half})"
            else -> error("Unknown letter $letter")
        }

        // An empty alternative would match everywhere.
        private fun any(words: List<String>) = words.filter { it.isNotEmpty() }.joinToString("|", "(?:", ")")
        private fun group(words: List<String>) = words.filter { it.isNotEmpty() }.joinToString("|", "(", ")")
    }

    companion object {
        const val MAX_REMINDER_MINUTES = 30 * 24 * 60
        const val MAX_DURATION = 12 * 60

        private const val CLAIMED = '\u0000'
        private val SPACES = Regex("\\s+")

        /** Among minute, hour, day, week, month and year. */
        private val REMINDER_UNITS = 0..2
        private val TIME_UNITS = 0..1
        private val DATE_UNITS = 2..5
        private val UNIT_MINUTES = listOf(1, 60, MINUTES_PER_DAY)

        private val PRIORITIES = listOf(Priority.HIGH, Priority.MEDIUM, Priority.LOW)

        // \b is not reliable for these alphabets on every regex engine, so the edges are spelled out.
        private const val START = "(?<![\\p{L}\\p{N}])"
        private const val END = "(?![\\p{L}\\p{N}])"
        private fun word(pattern: String) = Regex("$START(?:$pattern)$END")

        private const val DAY = "(0?[1-9]|[12]\\d|3[01])"
        private const val MONTH = "(0?[1-9]|1[0-2])"

        private val TAG = Regex("(?<!\\S)#([\\p{L}\\p{N}_-]+)")
        private val LIST = Regex("(?<!\\S)@([\\p{L}\\p{N}_-]+)")
    }
}
