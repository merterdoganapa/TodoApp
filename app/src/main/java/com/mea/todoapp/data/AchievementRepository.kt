package com.mea.todoapp.data

import com.mea.todoapp.data.db.TaskDao
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.domain.Achievement
import com.mea.todoapp.domain.FinishedTask
import com.mea.todoapp.domain.Progress
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Singleton
class AchievementRepository @Inject constructor(
    private val store: MascotStore,
    private val clock: Clock,
    belongings: BelongingsStore,
    plan: PlanStore,
    favors: FavorStore,
    taskDao: TaskDao,
    habits: HabitRepository,
    focus: FocusRepository,
    settings: SettingsRepository,
) {
    /** What the mascot itself knows about. */
    private val company = combine(store.memory, belongings.belongings, plan.plans, favors.count) { memory, belongings, plans, favors ->
        belongings.rests to Progress(
            pokes = memory.pokes, meals = belongings.fed, outfits = belongings.bought.size, furniture = belongings.furniture.size,
            plans = plans, favors = favors.favors, favorDays = favors.fullDays,
        )
    }.distinctUntilChanged()

    val progress: Flow<Progress> = combine(
        taskDao.observeFinished(),
        habits.habits,
        focus.sessionsSince(Instant.EPOCH),
        company,
        settings.settings.map { it.dailyGoal }.distinctUntilChanged(),
    ) { rows, allHabits, sessions, (rests, company), goal ->
        val tasks = rows.map { row ->
            FinishedTask(Instant.ofEpochMilli(row.completedAt).atZone(clock.zone).toLocalDateTime(), row.dueDay?.let(LocalDate::ofEpochDay))
        }
        Progress.of(tasks, allHabits, sessions, goal, rests).copy(
            pokes = company.pokes, meals = company.meals, outfits = company.outfits, furniture = company.furniture,
            plans = company.plans, favors = company.favors, favorDays = company.favorDays,
        )
    }.distinctUntilChanged()

    val unlocked: Flow<Map<Achievement, LocalDate>> = store.unlocked

    /** The achievements that [progress] has just reached for the first time. */
    suspend fun unlockNew(progress: Progress): List<Achievement> =
        store.unlock(Achievement.entries.filter { it.isReached(progress) }, LocalDate.now(clock))
}
