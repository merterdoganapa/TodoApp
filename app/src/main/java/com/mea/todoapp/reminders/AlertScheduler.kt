package com.mea.todoapp.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.AlarmManagerCompat
import com.mea.todoapp.data.BelongingsStore
import com.mea.todoapp.data.HabitRepository
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.data.settings.AlertPlan
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.domain.currentStreak
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps exactly one system alarm set, for the earliest upcoming alert.
 *
 * [sync] is the only entry point and is safe to call at any time: after a data change, when the alarm
 * fires, after a reboot, or when the clock or time zone changes. If the planned moment has passed it
 * shows what became due, including anything missed while the phone was off.
 */
@Singleton
class AlertScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val taskRepository: TaskRepository,
    private val habitRepository: HabitRepository,
    private val settingsRepository: SettingsRepository,
    private val belongings: BelongingsStore,
    private val notifier: Notifier,
    private val clock: Clock,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    suspend fun sync() = mutex.withLock {
        val now = clock.instant()
        val plan = settingsRepository.alertPlan()
        val settings = settingsRepository.current()
        val owned = belongings.belongings.first()
        val activeDays = taskRepository.completedTasks(since = now.minus(STREAK_MEMORY)).first()
            .map { it.completedAt!!.toLocal().toLocalDate() }.toSet()
        val streakAtRisk = { day: LocalDate ->
            if (day in activeDays || day in owned.rests) 0 else currentStreak(activeDays, owned.rests, day)
        }
        if (streakAtRisk(now.toLocal().toLocalDate()) == 0) notifier.cancelStreak()
        val planner = AlertPlanner(
            tasks = taskRepository.openTasksNow(),
            snoozes = taskRepository.snoozes().mapValues { it.value.toLocal() },
            habits = habitRepository.habitsNow(),
            settings = settings,
            streakAtRisk = streakAtRisk,
        )

        // Only a passed alarm means something is due. Otherwise a task just created for this morning
        // would alert at once, although its moment was already over when it was written down.
        if (plan.next != null && plan.next <= now) {
            val from = maxOf(plan.shownUntil ?: plan.next.minusMillis(1), now.minus(MAX_CATCH_UP))
            planner.between(from.toLocal(), now.toLocal()).forEach { notifier.show(it, owned.permits > 0, owned.worn.takeIf { settings.mascotSpeaks }) }
        }

        val next = planner.next(now.toLocal())?.atZone(clock.zone)?.toInstant()
        settingsRepository.setAlertPlan(AlertPlan(shownUntil = now, next = next))
        setAlarm(next)
    }

    fun canBeExact(): Boolean = AlarmManagerCompat.canScheduleExactAlarms(alarms)

    private fun setAlarm(at: Instant?) {
        val intent = Intent(context, AlertReceiver::class.java).setAction(AlertReceiver.ACTION_ALERT)
        val pending = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (at == null) alarms.cancel(pending) else alarms.setAt(at, pending)
    }

    private fun Instant.toLocal(): LocalDateTime = LocalDateTime.ofInstant(this, clock.zone)

    private companion object {
        val MAX_CATCH_UP: Duration = Duration.ofDays(1)
        val STREAK_MEMORY: Duration = Duration.ofDays(120)
    }
}

/** To the minute if the user allows it, otherwise as close as the system gets. */
fun AlarmManager.setAt(at: Instant, intent: PendingIntent) {
    val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || canScheduleExactAlarms()
    if (exact) {
        setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), intent)
    } else {
        setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), intent)
    }
}
