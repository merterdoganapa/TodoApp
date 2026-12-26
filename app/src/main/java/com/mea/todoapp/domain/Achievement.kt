package com.mea.todoapp.domain

import java.time.LocalDate
import java.time.LocalDateTime

/** Everything that achievements are measured by. */
data class Progress(
    val completed: Int = 0,
    val bestStreak: Int = 0,
    val busiestDay: Int = 0,
    val goalDays: Int = 0,
    val early: Int = 0,
    val late: Int = 0,
    val overdue: Int = 0,
    val focusRounds: Int = 0,
    val focusMinutes: Int = 0,
    val habitStreak: Int = 0,
    val habitDays: Int = 0,
    val pokes: Int = 0,
    val meals: Int = 0,
    val outfits: Int = 0,
    val plans: Int = 0,
    val furniture: Int = 0,
    val favors: Int = 0,
    /** Days on which every favor was done. */
    val favorDays: Int = 0,
    val rests: Int = 0,
) {
    /** Places the mascot has come past. */
    val stops: Int get() = Journey(focusMinutes).reached.size

    companion object {
        fun of(tasks: List<FinishedTask>, habits: List<Habit>, focus: List<FocusSession>, dailyGoal: Int, rests: Set<LocalDate> = emptySet()): Progress {
            val perDay = tasks.groupingBy { it.finished.toLocalDate() }.eachCount()
            return Progress(
                completed = tasks.size,
                bestStreak = longestStreak(perDay.keys, rests),
                busiestDay = perDay.values.maxOrNull() ?: 0,
                goalDays = perDay.values.count { it >= dailyGoal },
                early = tasks.count { it.finished.hour in EARLY_HOURS },
                late = tasks.count { it.finished.hour in LATE_HOURS },
                overdue = tasks.count { it.due != null && it.finished.toLocalDate() > it.due },
                focusRounds = focus.size,
                focusMinutes = focus.sumOf { it.minutes },
                habitStreak = habits.maxOfOrNull { it.bestStreak() } ?: 0,
                habitDays = habits.sumOf { habit -> habit.log.count { it.value >= habit.target } },
                rests = rests.size,
            )
        }

        private val EARLY_HOURS = 5..7
        private val LATE_HOURS = setOf(23, 0, 1, 2, 3)
    }
}

data class FinishedTask(val finished: LocalDateTime, val due: LocalDate?)

/** Names are stored, so they must not change. */
enum class Achievement(val target: Int, private val measure: (Progress) -> Int) {
    FIRST_TASK(1, Progress::completed),
    TASKS_10(10, Progress::completed),
    TASKS_50(50, Progress::completed),
    TASKS_100(100, Progress::completed),
    TASKS_500(500, Progress::completed),
    STREAK_3(3, Progress::bestStreak),
    STREAK_7(7, Progress::bestStreak),
    STREAK_30(30, Progress::bestStreak),
    BUSY_DAY(10, Progress::busiestDay),
    GOAL_DAYS_10(10, Progress::goalDays),
    EARLY_5(5, Progress::early),
    LATE_5(5, Progress::late),
    OVERDUE_10(10, Progress::overdue),
    FOCUS_1(1, Progress::focusRounds),
    FOCUS_10_HOURS(600, Progress::focusMinutes),
    HABIT_7(7, Progress::habitStreak),
    HABIT_30(30, Progress::habitStreak),
    POKES_20(20, Progress::pokes),
    PLANS_5(5, Progress::plans),
    MEALS_10(10, Progress::meals),
    OUTFITS_5(5, Progress::outfits),
    DECOR_5(5, Progress::furniture),
    FAVORS_10(10, Progress::favors),
    FAVOR_DAYS_7(7, Progress::favorDays),
    REST_1(1, Progress::rests),
    STOPS_5(5, Progress::stops),
    STOPS_ALL(Stop.entries.size, Progress::stops),
    ;

    fun reached(progress: Progress): Int = measure(progress).coerceAtMost(target)
    fun isReached(progress: Progress): Boolean = measure(progress) >= target
}
