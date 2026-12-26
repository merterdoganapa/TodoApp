package com.mea.todoapp.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mea.todoapp.data.BelongingsStore
import com.mea.todoapp.data.HabitRepository
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.di.AppScope
import com.mea.todoapp.focus.FocusTimer
import com.mea.todoapp.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Alarms, notification buttons, and the system events after which alarms have to be set again. */
@AndroidEntryPoint
class AlertReceiver : BroadcastReceiver() {
    @Inject lateinit var tasks: TaskRepository
    @Inject lateinit var habits: HabitRepository
    @Inject lateinit var scheduler: AlertScheduler
    @Inject lateinit var notifier: Notifier
    @Inject lateinit var focusTimer: FocusTimer
    @Inject lateinit var widgets: WidgetUpdater
    @Inject lateinit var belongings: BelongingsStore
    @Inject lateinit var clock: Clock

    @Inject
    @AppScope
    lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try {
                handle(intent)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun handle(intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, 0)
        when (intent.action) {
            ACTION_COMPLETE_TASK -> {
                notifier.cancelTask(id)
                tasks.complete(id)
            }
            ACTION_SNOOZE_TASK -> {
                notifier.cancelTask(id)
                val delay = Duration.ofMinutes(intent.getLongExtra(EXTRA_MINUTES, 10))
                tasks.snooze(id, clock.instant().plus(delay))
            }
            ACTION_ADVANCE_HABIT -> {
                notifier.cancelHabit(id)
                val today = LocalDate.now(clock)
                habits.habitsNow().firstOrNull { it.id == id && !it.isDone(today) }
                    ?.let { habits.advance(id, it.target, today) }
            }
            ACTION_REST -> {
                notifier.cancelStreak()
                belongings.rest(listOf(LocalDate.now(clock)))
            }
            ACTION_FOCUS_ENDED -> {
                focusTimer.settle()
                return
            }
            ACTION_FOCUS_PAUSE -> {
                focusTimer.toggle()
                return
            }
            // Alarms do not survive a reboot or an app update.
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> focusTimer.settle()
        }
        scheduler.sync()
        widgets.update()
    }

    companion object {
        const val ACTION_ALERT = "com.mea.todoapp.ALERT"
        const val ACTION_COMPLETE_TASK = "com.mea.todoapp.COMPLETE_TASK"
        const val ACTION_SNOOZE_TASK = "com.mea.todoapp.SNOOZE_TASK"
        const val ACTION_ADVANCE_HABIT = "com.mea.todoapp.ADVANCE_HABIT"
        const val ACTION_REST = "com.mea.todoapp.REST"
        const val ACTION_FOCUS_ENDED = "com.mea.todoapp.FOCUS_ENDED"
        const val ACTION_FOCUS_PAUSE = "com.mea.todoapp.FOCUS_PAUSE"
        const val EXTRA_ID = "id"
        const val EXTRA_MINUTES = "minutes"
    }
}
