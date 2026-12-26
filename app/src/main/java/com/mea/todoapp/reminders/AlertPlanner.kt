package com.mea.todoapp.reminders

import com.mea.todoapp.data.settings.Settings
import com.mea.todoapp.domain.Habit
import com.mea.todoapp.domain.Task
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

sealed interface Alert {
    val at: LocalDateTime

    data class TaskDue(override val at: LocalDateTime, val task: Task) : Alert
    data class HabitDue(override val at: LocalDateTime, val habit: Habit) : Alert
    /** Nothing was finished today, and that would end a streak of [days]. */
    data class StreakAtRisk(override val at: LocalDateTime, val days: Int) : Alert
    data class Digest(override val at: LocalDateTime, val today: Int, val overdue: Int) : Alert
}

/** Works out which alerts are due when. Holds no state and touches no Android APIs. */
class AlertPlanner(
    private val tasks: List<Task>,
    private val snoozes: Map<Long, LocalDateTime>,
    private val habits: List<Habit>,
    private val settings: Settings,
    /** The streak that would end if nothing is finished on a day, or 0 if that day is safe. */
    private val streakAtRisk: (LocalDate) -> Int = { 0 },
) {
    /** Alerts later than [after], up to and including [until]. One per task: the latest. */
    fun between(after: LocalDateTime, until: LocalDateTime): List<Alert> {
        fun inRange(at: LocalDateTime) = at > after && at <= until
        val days = generateSequence(after.toLocalDate()) { it.plusDays(1) }.takeWhile { it <= until.toLocalDate() }

        val taskAlerts = tasks.mapNotNull { task ->
            momentsFor(task).filter(::inRange).maxOrNull()?.let { Alert.TaskDue(it, task) }
        }
        val dailyAlerts = days.flatMap { day ->
            habitMoments(day).filterNot { it.habit.isDone(day) } +
                listOfNotNull(digest(day), streak(day)?.takeIf { day == until.toLocalDate() })
        }.filter { inRange(it.at) }
        return (taskAlerts + dailyAlerts).sortedBy { it.at }
    }

    /** The first moment later than [after] that needs an alarm. */
    fun next(after: LocalDateTime): LocalDateTime? {
        val taskMoments = tasks.asSequence().flatMap(::momentsFor)
        // Every habit is scheduled at least once a week, so eight days always reach the next one.
        val dailyMoments = (0L..7L).asSequence()
            .map { after.toLocalDate().plusDays(it) }
            .flatMap { day -> habitMoments(day).map { it.at } + listOfNotNull(digestMoment(day), streak(day)?.at) }
        return (taskMoments + dailyMoments).filter { it > after }.minOrNull()
    }

    private fun momentsFor(task: Task): List<LocalDateTime> {
        val due = task.dueDate?.atTime(task.dueTime ?: settings.allDayTime)
        val reminders = if (due == null) emptyList() else task.reminders.map { due.minusMinutes(it.toLong()) }
        return reminders + listOfNotNull(snoozes[task.id])
    }

    private fun habitMoments(day: LocalDate): List<Alert.HabitDue> = habits
        .filter { it.isScheduled(day) }
        .mapNotNull { habit -> habit.reminder?.let { Alert.HabitDue(day.atTime(it), habit) } }

    private fun streak(day: LocalDate): Alert.StreakAtRisk? =
        if (!settings.streakAlert) null
        else streakAtRisk(day).takeIf { it >= STREAK_WORTH_SAVING }?.let { Alert.StreakAtRisk(day.atTime(STREAK_TIME), it) }

    private fun digestMoment(day: LocalDate): LocalDateTime? =
        if (settings.digestEnabled) day.atTime(settings.digestTime) else null

    private fun digest(day: LocalDate): Alert.Digest? {
        val at = digestMoment(day) ?: return null
        val today = tasks.count { it.dueDate == day }
        val overdue = tasks.count { it.dueDate != null && it.dueDate < day }
        return if (today + overdue == 0) null else Alert.Digest(at, today, overdue)
    }

    companion object {
        const val STREAK_WORTH_SAVING = 3
        val STREAK_TIME: LocalTime = LocalTime.of(20, 30)
    }
}
