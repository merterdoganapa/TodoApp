package com.mea.todoapp.focus

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.mea.todoapp.R
import com.mea.todoapp.data.BelongingsStore
import com.mea.todoapp.data.FocusRepository
import com.mea.todoapp.data.settings.Settings
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.reminders.AlertReceiver
import com.mea.todoapp.reminders.Notifier
import com.mea.todoapp.reminders.setAt
import com.mea.todoapp.sound.Ambience
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class FocusPhase(val label: Int) {
    FOCUS(R.string.phase_focus),
    SHORT_BREAK(R.string.phase_short_break),
    LONG_BREAK(R.string.phase_long_break),
}

@Serializable
data class FocusState(
    val phase: FocusPhase = FocusPhase.FOCUS,
    /** When the running phase ends, in epoch milliseconds. Null while paused or not started. */
    val endsAt: Long? = null,
    val totalMillis: Long,
    /** Time left, for while the timer is not running. */
    val leftMillis: Long = totalMillis,
    val startedAt: Long? = null,
    /** Focus rounds finished since the last long break. */
    val rounds: Int = 0,
    val taskId: Long? = null,
    val taskTitle: String? = null,
) {
    val isRunning: Boolean get() = endsAt != null
    val isStarted: Boolean get() = startedAt != null
    fun left(now: Long): Long = if (endsAt != null) (endsAt - now).coerceAtLeast(0) else leftMillis
}

/**
 * The Pomodoro timer. It stores when a phase ends instead of counting down, and an alarm marks the
 * end, so it stays correct without a running service even if the system stops the app.
 */
@Singleton
class FocusTimer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val repository: FocusRepository,
    private val notifier: Notifier,
    private val ambience: FocusAmbience,
    private val belongings: BelongingsStore,
    private val clock: Clock,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    val state: Flow<FocusState> =
        combine(settingsRepository.focusState, settingsRepository.settings) { stored, settings ->
            val state = stored?.let { runCatching { json.decodeFromString<FocusState>(it) }.getOrNull() }
            when {
                state == null -> idle(FocusPhase.FOCUS, settings)
                // A length changed in settings applies to any phase that has not begun.
                !state.isStarted -> idle(state.phase, settings, state)
                else -> state
            }
        }

    suspend fun start() = change { state, _ -> state.running() }

    suspend fun startFor(taskId: Long, title: String) = change { state, settings ->
        recordElapsed(state)
        idle(FocusPhase.FOCUS, settings, state).copy(taskId = taskId, taskTitle = title).running()
    }

    suspend fun toggle() = change { state, _ ->
        if (state.isRunning) state.copy(endsAt = null, leftMillis = state.left(clock.millis())) else state.running()
    }

    suspend fun setTask(taskId: Long?, title: String?) = change { state, _ -> state.copy(taskId = taskId, taskTitle = title) }

    /** Plays from now on while focusing, and for a moment right away. */
    suspend fun setAmbience(chosen: Ambience?) {
        settingsRepository.update { it.copy(ambience = chosen) }
        change { state, _ -> state }
        ambience.preview(chosen)
    }

    /** Gives up on the phase. Focused time so far still counts. */
    suspend fun reset() = change { state, settings ->
        recordElapsed(state)
        idle(FocusPhase.FOCUS, settings, state)
    }

    suspend fun skip() = change { state, settings ->
        recordElapsed(state)
        following(state, settings)
    }

    /** Moves on if the current phase is over. Also puts the alarm and notification back in place. */
    suspend fun settle() = change { state, settings ->
        val endsAt = state.endsAt
        if (endsAt == null || endsAt > clock.millis()) return@change state
        if (state.phase == FocusPhase.FOCUS) {
            repository.record(state.taskId, startOf(state), (state.totalMillis / MINUTE).toInt())
        }
        notifier.showFocusEnded(state.phase, belongings.belongings.first().worn.takeIf { settings.mascotSpeaks })
        val next = following(state, settings)
        if (settings.autoStartNext) next.running() else next
    }

    private suspend fun change(transform: suspend (FocusState, Settings) -> FocusState) = mutex.withLock {
        val settings = settingsRepository.current()
        val next = transform(state.first(), settings)
        settingsRepository.setFocusState(json.encodeToString(FocusState.serializer(), next))
        val alarm = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, AlertReceiver::class.java).setAction(AlertReceiver.ACTION_FOCUS_ENDED),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (next.endsAt != null) {
            alarms.setAt(Instant.ofEpochMilli(next.endsAt), alarm)
            notifier.showFocusRunning(next)
        } else {
            alarms.cancel(alarm)
            notifier.hideFocusRunning()
        }
        ambience.follow(next, settings.ambience)
    }

    private suspend fun recordElapsed(state: FocusState) {
        if (state.phase != FocusPhase.FOCUS || !state.isStarted) return
        val minutes = ((state.totalMillis - state.left(clock.millis())) / MINUTE).toInt()
        if (minutes >= 1) repository.record(state.taskId, startOf(state), minutes)
    }

    private fun startOf(state: FocusState) = Instant.ofEpochMilli(state.startedAt ?: clock.millis())

    private fun FocusState.running(): FocusState {
        val now = clock.millis()
        return copy(endsAt = now + leftMillis, startedAt = startedAt ?: now)
    }

    private fun following(state: FocusState, settings: Settings): FocusState {
        if (state.phase != FocusPhase.FOCUS) {
            val rounds = if (state.phase == FocusPhase.LONG_BREAK) 0 else state.rounds
            return idle(FocusPhase.FOCUS, settings, state).copy(rounds = rounds)
        }
        val rounds = state.rounds + 1
        val phase = if (rounds >= settings.roundsBeforeLongBreak) FocusPhase.LONG_BREAK else FocusPhase.SHORT_BREAK
        return idle(phase, settings, state).copy(rounds = rounds)
    }

    private fun idle(phase: FocusPhase, settings: Settings, from: FocusState? = null): FocusState {
        val minutes = when (phase) {
            FocusPhase.FOCUS -> settings.focusMinutes
            FocusPhase.SHORT_BREAK -> settings.shortBreakMinutes
            FocusPhase.LONG_BREAK -> settings.longBreakMinutes
        }
        return FocusState(
            phase = phase,
            totalMillis = minutes * MINUTE,
            rounds = from?.rounds ?: 0,
            taskId = from?.taskId,
            taskTitle = from?.taskTitle,
        )
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}
