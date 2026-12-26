package com.mea.todoapp.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class Frequency { DAILY, WEEKLY, MONTHLY, YEARLY }

/**
 * A repeat rule, stored on the task as an RRULE-like string (see [encode] / [decode]).
 *
 * [monthDay] remembers the day the user originally picked, so a task repeating on the 31st lands on
 * 28 February and then goes back to 31 March instead of drifting to the 28th for good.
 */
data class Recurrence(
    val frequency: Frequency,
    val interval: Int = 1,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val monthDay: Int? = null,
    val until: LocalDate? = null,
    /** Occurrences left, including the current one. */
    val remaining: Int? = null,
    /** Count the interval from the completion day rather than from the due date. */
    val fromCompletion: Boolean = false,
) {
    init {
        require(interval >= 1) { "interval must be positive" }
    }

    /** The due date after [due] once the task is completed on [completedOn], or null if the series is over. */
    fun nextDate(due: LocalDate, completedOn: LocalDate): LocalDate? {
        if (remaining != null && remaining <= 1) return null
        val next = if (fromCompletion) {
            step(completedOn)
        } else {
            // Skip missed occurrences, but keep today's: finishing yesterday's task late
            // should not swallow the one that is due today.
            var candidate = step(due)
            if (frequency == Frequency.DAILY && candidate < completedOn) {
                val missed = ChronoUnit.DAYS.between(due, completedOn)
                val steps = (missed + interval - 1) / interval
                candidate = due.plusDays(steps * interval)
            }
            while (candidate < completedOn) candidate = step(candidate)
            candidate
        }
        return next.takeIf { until == null || it <= until }
    }

    /** Rule to store on the next occurrence. */
    fun advanced(): Recurrence = if (remaining == null) this else copy(remaining = remaining - 1)

    /** Dates this rule produces after [due], up to and including [end]. Used to preview repeats in the calendar. */
    fun occurrencesAfter(due: LocalDate, end: LocalDate): Sequence<LocalDate> {
        val limit = if (until != null && until < end) until else end
        val dates = generateSequence(step(due)) { step(it) }.takeWhile { it <= limit }
        return if (remaining != null) dates.take((remaining - 1).coerceAtLeast(0)) else dates
    }

    private fun step(from: LocalDate): LocalDate = when (frequency) {
        Frequency.DAILY -> from.plusDays(interval.toLong())
        Frequency.WEEKLY -> stepWeek(from)
        Frequency.MONTHLY -> from.plusMonths(interval.toLong()).withClampedDay(monthDay ?: from.dayOfMonth)
        Frequency.YEARLY -> from.plusYears(interval.toLong()).withClampedDay(monthDay ?: from.dayOfMonth)
    }

    private fun stepWeek(from: LocalDate): LocalDate {
        if (weekdays.isEmpty()) return from.plusWeeks(interval.toLong())
        val laterThisWeek = weekdays.filter { it > from.dayOfWeek }.minOrNull()
        if (laterThisWeek != null) return from.with(TemporalAdjusters.next(laterThisWeek))
        val monday = from.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return monday.plusWeeks(interval.toLong()).with(TemporalAdjusters.nextOrSame(weekdays.min()))
    }

    private fun LocalDate.withClampedDay(day: Int): LocalDate = withDayOfMonth(minOf(day, lengthOfMonth()))

    fun encode(): String = buildList {
        add("FREQ=$frequency")
        if (interval != 1) add("INTERVAL=$interval")
        if (weekdays.isNotEmpty()) add("BYDAY=" + weekdays.sorted().joinToString(",") { it.name.take(2) })
        monthDay?.let { add("BYMONTHDAY=$it") }
        until?.let { add("UNTIL=$it") }
        remaining?.let { add("COUNT=$it") }
        if (fromCompletion) add("FROM=COMPLETION")
    }.joinToString(";")

    companion object {
        val WORKDAYS: Set<DayOfWeek> = DayOfWeek.entries.filter { it < DayOfWeek.SATURDAY }.toSet()

        /** Returns null for anything unreadable, so a damaged backup degrades to a one-off task. */
        fun decode(value: String?): Recurrence? {
            if (value.isNullOrBlank()) return null
            return runCatching {
                val parts = value.split(";").associate { it.substringBefore("=") to it.substringAfter("=") }
                Recurrence(
                    frequency = Frequency.valueOf(parts.getValue("FREQ")),
                    interval = parts["INTERVAL"]?.toInt() ?: 1,
                    weekdays = parts["BYDAY"]?.split(",")
                        ?.map { code -> DayOfWeek.entries.first { it.name.startsWith(code) } }
                        ?.toSet().orEmpty(),
                    monthDay = parts["BYMONTHDAY"]?.toInt(),
                    until = parts["UNTIL"]?.let(LocalDate::parse),
                    remaining = parts["COUNT"]?.toInt(),
                    fromCompletion = parts["FROM"] == "COMPLETION",
                )
            }.getOrNull()
        }

        /** Fills in the details a rule needs from the first due date. */
        fun anchored(rule: Recurrence, due: LocalDate): Recurrence = when (rule.frequency) {
            Frequency.MONTHLY, Frequency.YEARLY -> rule.copy(monthDay = due.dayOfMonth)
            else -> rule.copy(monthDay = null)
        }
    }
}
