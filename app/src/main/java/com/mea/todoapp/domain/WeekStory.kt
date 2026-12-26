package com.mea.todoapp.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

/** What the mascot calls someone after such a week. */
enum class WeekTitle { STEADY, FOCUSED, HABITS, SPRINTER, NIGHT_OWL, EARLY_BIRD, RISING, CALM, RESTED }

/** One week, ready to be told. */
data class WeekStory(
    val first: LocalDate,
    /** Whether there is more to come. */
    val isOver: Boolean,
    /** Finished tasks, from the first day of the week on. */
    val perDay: List<Int>,
    val weekBefore: Int,
    val bestPart: PartOfDay?,
    /** The list with the most finished tasks. */
    val topList: TaskList?,
    val focusMinutes: Int,
    /** Habits that were done, each day on its own, and how many there could have been. */
    val habitsDone: Int,
    val habitsDue: Int,
) {
    val last: LocalDate get() = first.plusDays(6)
    val done: Int get() = perDay.sum()

    /** Null if nothing stands out. */
    val bestDay: DayOfWeek?
        get() = perDay.max().let { most -> perDay.indices.singleOrNull { most > 0 && perDay[it] == most } }?.let { first.plusDays(it.toLong()).dayOfWeek }

    val isEmpty: Boolean get() = done == 0 && focusMinutes == 0 && habitsDone == 0

    val title: WeekTitle
        get() = when {
            isEmpty -> WeekTitle.RESTED
            perDay.all { it > 0 } -> WeekTitle.STEADY
            focusMinutes >= MUCH_FOCUS -> WeekTitle.FOCUSED
            habitsDone >= MANY_HABITS && habitsDone * 10 >= habitsDue * 8 -> WeekTitle.HABITS
            done >= ENOUGH && perDay.max() * 2 >= done -> WeekTitle.SPRINTER
            done >= ENOUGH && bestPart == PartOfDay.NIGHT -> WeekTitle.NIGHT_OWL
            done >= ENOUGH && bestPart == PartOfDay.MORNING -> WeekTitle.EARLY_BIRD
            done > weekBefore && weekBefore > 0 -> WeekTitle.RISING
            else -> WeekTitle.CALM
        }

    companion object {
        private const val MUCH_FOCUS = 300
        private const val MANY_HABITS = 10
        private const val ENOUGH = 5

        /** The week before the one with [today], or, if nothing happened in it, this one so far. */
        fun of(finished: List<Pair<LocalDateTime, TaskList?>>, focus: List<Pair<LocalDate, Int>>, habits: List<Habit>, today: LocalDate, weekStart: DayOfWeek): WeekStory {
            val thisWeek = today.with(TemporalAdjusters.previousOrSame(weekStart))
            val before = week(finished, focus, habits, thisWeek.minusWeeks(1), today)
            return if (before.isEmpty) week(finished, focus, habits, thisWeek, today) else before
        }

        private fun week(finished: List<Pair<LocalDateTime, TaskList?>>, focus: List<Pair<LocalDate, Int>>, habits: List<Habit>, first: LocalDate, today: LocalDate): WeekStory {
            val days = List(7) { first.plusDays(it.toLong()) }
            val tasks = finished.filter { it.first.toLocalDate() in days }
            val past = days.filter { it <= today }
            return WeekStory(
                first = first,
                isOver = today > days.last(),
                perDay = days.map { day -> tasks.count { it.first.toLocalDate() == day } },
                weekBefore = finished.count { it.first.toLocalDate() in first.minusWeeks(1)..first.minusDays(1) },
                bestPart = tasks.groupingBy { PartOfDay.of(it.first.hour) }.eachCount().leader(),
                topList = tasks.mapNotNull { it.second }.groupingBy { it }.eachCount().leader(),
                focusMinutes = focus.filter { it.first in days }.sumOf { it.second },
                habitsDone = habits.sumOf { habit -> past.count { habit.isDone(it) } },
                habitsDue = habits.sumOf { habit -> past.count { habit.isDone(it) || habit.isScheduled(it) && it >= habit.startDate } },
            )
        }

        /** The one with the most, unless it has to share the place. */
        private fun <T> Map<T, Int>.leader(): T? = values.maxOrNull()?.let { most -> entries.singleOrNull { it.value == most }?.key }
    }
}
