package com.mea.todoapp.domain

import java.time.LocalDate

/** Days in a row in [days] up to [today], which does not break it yet. Days in [rests] do not count, but do not break it either. */
fun currentStreak(days: Set<LocalDate>, rests: Set<LocalDate>, today: LocalDate): Int =
    streakBefore(if (today in days) today.plusDays(1) else today, days, rests)

fun longestStreak(days: Set<LocalDate>, rests: Set<LocalDate>): Int {
    var best = 0
    var streak = 0
    var previous: LocalDate? = null
    for (day in days.sorted()) {
        val isNext = previous != null && generateSequence(previous.plusDays(1)) { it.plusDays(1) }.takeWhile { it < day }.all { it in rests }
        streak = if (isNext) streak + 1 else 1
        best = maxOf(best, streak)
        previous = day
    }
    return best
}

/**
 * The days just before [today] on which nothing was done and nobody had leave, as far as there is a streak
 * worth saving behind them. [atMost] limits how far back it looks.
 */
fun missedDays(days: Set<LocalDate>, rests: Set<LocalDate>, today: LocalDate, atMost: Int): List<LocalDate> {
    val missed = generateSequence(today.minusDays(1)) { it.minusDays(1) }.takeWhile { it !in days && it !in rests }.take(atMost + 1).toList()
    return missed.takeIf { it.isNotEmpty() && it.size <= atMost && streakBefore(it.last(), days, rests) >= WORTH_SAVING }.orEmpty()
}

private fun streakBefore(end: LocalDate, days: Set<LocalDate>, rests: Set<LocalDate>): Int =
    generateSequence(end.minusDays(1)) { it.minusDays(1) }.takeWhile { it in days || it in rests }.count { it in days }

private const val WORTH_SAVING = 2
