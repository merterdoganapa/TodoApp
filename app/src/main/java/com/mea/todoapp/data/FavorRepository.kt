package com.mea.todoapp.data

import com.mea.todoapp.domain.DayChances
import com.mea.todoapp.domain.DayFacts
import com.mea.todoapp.domain.Favor
import com.mea.todoapp.domain.favorsFor
import com.mea.todoapp.domain.tasksToPlan
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** A favor and how far it has come. */
data class FavorState(val favor: Favor, val reached: Int, val isDone: Boolean)

/** Knows what the mascot asks for today and whether it got it. */
@Singleton
class FavorRepository @Inject constructor(
    private val store: FavorStore,
    private val tasks: TaskRepository,
    private val habits: HabitRepository,
    private val focus: FocusRepository,
    private val plan: PlanStore,
    private val belongings: BelongingsStore,
    private val clock: Clock,
) {
    /** The favors of [day]. Empty until they were chosen. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun favors(day: LocalDate): Flow<List<FavorState>> = store.latest.map { it?.day == day }.distinctUntilChanged().flatMapLatest { isToday ->
        if (!isToday) flowOf(emptyList())
        else combine(store.latest, facts(day)) { latest, facts ->
            latest?.takeIf { it.day == day }?.asked.orEmpty().sorted().map { favor ->
                val isDone = favor in latest!!.done
                FavorState(favor, if (isDone) favor.target else favor.reached(facts), isDone)
            }
        }
    }.distinctUntilChanged()

    /** Chooses the favors of [day] unless that has happened, then waits for them to be done and tells about each. */
    suspend fun follow(day: LocalDate, onDone: suspend (new: Set<Favor>, isAll: Boolean) -> Unit) {
        if (store.latest.first()?.day != day) store.ask(day, favorsFor(day, chances(day), facts(day).first()))
        facts(day).collect { facts ->
            val new = store.settle(day, facts)
            if (new.isNotEmpty()) onDone(new, store.latest.first()?.let { it.done == it.asked } == true)
        }
    }

    private suspend fun chances(day: LocalDate): DayChances {
        val open = tasks.openTasksNow()
        val due = open.filter { it.dueDate != null && it.dueDate <= day }
        return DayChances(
            hour = LocalDateTime.now(clock).hour,
            tasks = due.size,
            important = due.count { it.isImportant },
            late = due.count { it.dueDate!! < day },
            habits = habits.habitsNow().count { it.isScheduled(day) && !it.isDone(day) },
            toPlan = if (plan.plannedOn.first() == day) 0 else tasksToPlan(open, day, plan.someday.first()).size,
            leaves = belongings.belongings.first().leaves,
        )
    }

    private fun facts(day: LocalDate): Flow<DayFacts> {
        val start = day.atStartOfDay(clock.zone).toInstant()
        return combine(
            tasks.completedTasks(since = start), habits.habits, focus.sessionsSince(start), plan.plannedOn, belongings.belongings,
        ) { completed, habits, sessions, plannedOn, belongings ->
            DayFacts(
                finished = completed.size,
                beforeNoon = completed.count { it.completedAt!!.atZone(clock.zone).hour < 12 },
                important = completed.count { it.isImportant },
                late = completed.count { it.dueDate != null && it.dueDate < day },
                focusMinutes = sessions.sumOf { it.minutes },
                habits = habits.count { it.isDone(day) },
                plans = if (plannedOn == day) 1 else 0,
                meals = if (belongings.fedOn == day) 1 else 0,
            )
        }.distinctUntilChanged()
    }
}
