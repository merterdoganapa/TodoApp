package com.mea.todoapp.domain

import java.time.LocalDate
import kotlin.random.Random

/** What the mascot asks for: three small things a day. Names are stored, so they must not change. */
enum class Favor(val target: Int, private val measure: (DayFacts) -> Int) {
    FINISH_3(3, DayFacts::finished),
    BEFORE_NOON(1, DayFacts::beforeNoon),
    IMPORTANT(1, DayFacts::important),
    LATE(1, DayFacts::late),
    FOCUS(25, DayFacts::focusMinutes),
    HABIT(1, DayFacts::habits),
    PLAN(1, DayFacts::plans),
    FEED(1, DayFacts::meals),
    ;

    fun reached(facts: DayFacts): Int = measure(facts).coerceAtMost(target)
    fun isReached(facts: DayFacts): Boolean = measure(facts) >= target

    companion object {
        const val PER_DAY = 3
    }
}

/** What has been done today. */
data class DayFacts(
    val finished: Int = 0,
    val beforeNoon: Int = 0,
    val important: Int = 0,
    /** Finished after their day. */
    val late: Int = 0,
    val focusMinutes: Int = 0,
    val habits: Int = 0,
    val plans: Int = 0,
    val meals: Int = 0,
)

/** What can still be done today, so that nothing impossible is asked for. */
data class DayChances(
    val hour: Int = 9,
    val tasks: Int = 0,
    val important: Int = 0,
    val late: Int = 0,
    val habits: Int = 0,
    val toPlan: Int = 0,
    val leaves: Int = 0,
)

/** The favors for [day], without those that [already] took care of. The same day always gives the same answer. */
fun favorsFor(day: LocalDate, chances: DayChances, already: DayFacts = DayFacts()): List<Favor> = Favor.entries
    .filter { !it.isReached(already) }
    .filter {
        when (it) {
            Favor.FINISH_3 -> chances.tasks >= 3
            Favor.BEFORE_NOON -> chances.tasks >= 1 && chances.hour < 11
            Favor.IMPORTANT -> chances.important >= 1
            Favor.LATE -> chances.late >= 1
            Favor.FOCUS -> true
            Favor.HABIT -> chances.habits >= 1
            Favor.PLAN -> chances.toPlan >= 1
            Favor.FEED -> chances.leaves >= 1
        }
    }
    .shuffled(Random(day.toEpochDay()))
    .take(Favor.PER_DAY)
    .sorted()
