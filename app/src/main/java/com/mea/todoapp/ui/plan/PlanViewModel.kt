package com.mea.todoapp.ui.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.data.PlanStore
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.tasksToPlan
import com.mea.todoapp.sound.Sound
import com.mea.todoapp.sound.Sounds
import com.mea.todoapp.ui.TimeSource
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What was decided about a task. */
sealed interface Decision {
    data class On(val date: LocalDate) : Decision
    /** No day, and no reminder of it for a while. */
    data object Someday : Decision
    data object Done : Decision
    data object Trash : Decision
}

data class PlanState(
    val queue: List<Task> = emptyList(),
    val decisions: List<Decision> = emptyList(),
    /** How many tasks the day has by now. */
    val forToday: Int = 0,
    val dailyGoal: Int = 0,
    val isLoaded: Boolean = false,
) {
    val current: Task? get() = queue.getOrNull(decisions.size)
    val isFinished: Boolean get() = isLoaded && current == null
}

/** Goes through the tasks that need a day, one at a time. The queue is fixed when the screen opens. */
@HiltViewModel
class PlanViewModel @Inject constructor(
    private val tasks: TaskRepository,
    private val store: PlanStore,
    private val settings: SettingsRepository,
    private val sounds: Sounds,
    private val time: TimeSource,
) : ViewModel() {
    private val _state = MutableStateFlow(PlanState())
    val state: StateFlow<PlanState> = _state.asStateFlow()

    /** Quick taps are written one after the other. */
    private val writing = Mutex()
    private val today get() = time.current().toLocalDate()

    init {
        viewModelScope.launch {
            val open = tasks.openTasksNow()
            val queue = tasksToPlan(open, today, store.someday.first())
            _state.value = PlanState(queue, emptyList(), open.count { it.dueDate == today }, settings.current().dailyGoal, true)
            if (queue.isEmpty()) store.setPlanned(today, decided = false)
        }
    }

    fun decide(decision: Decision) {
        val task = _state.value.current ?: return
        _state.update { it.copy(decisions = it.decisions + decision, forToday = it.forToday + if (decision == Decision.On(today)) 1 else 0) }
        val isLast = _state.value.isFinished
        sounds.play(if (isLast) Sound.ALL_DONE else if (decision == Decision.Done) Sound.TASK_DONE else Sound.HABIT_TICK)
        write {
            when (decision) {
                is Decision.On -> tasks.reschedule(listOf(task.id), decision.date)
                Decision.Someday -> {
                    if (task.dueDate != null) tasks.reschedule(listOf(task.id), null)
                    store.putOff(task.id, today)
                }
                Decision.Done -> tasks.complete(task.id)
                Decision.Trash -> tasks.moveToTrash(listOf(task.id))
            }
            if (isLast) store.setPlanned(today, decided = true)
        }
    }

    /** Takes the last decision back. */
    fun undo() {
        val state = _state.value
        val decision = state.decisions.lastOrNull() ?: return
        val task = state.queue[state.decisions.lastIndex]
        _state.update { it.copy(decisions = it.decisions.dropLast(1), forToday = it.forToday - if (decision == Decision.On(today)) 1 else 0) }
        write {
            when (decision) {
                is Decision.On -> tasks.save(task)
                Decision.Someday -> {
                    tasks.save(task)
                    store.bringBack(task.id, today)
                }
                Decision.Done -> tasks.reopen(task.id)
                Decision.Trash -> tasks.restore(listOf(task.id))
            }
        }
    }

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { writing.withLock { block() } }
    }
}
