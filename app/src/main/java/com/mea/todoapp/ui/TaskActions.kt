package com.mea.todoapp.ui

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.mea.todoapp.R
import com.mea.todoapp.data.HabitRepository
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.di.AppScope
import com.mea.todoapp.domain.Habit
import com.mea.todoapp.domain.Priority
import com.mea.todoapp.domain.Task
import com.mea.todoapp.sound.Sound
import com.mea.todoapp.sound.Sounds
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

sealed interface Message {
    val undo: (suspend () -> Unit)?

    class Text(@param:StringRes val text: Int, override val undo: (suspend () -> Unit)? = null) : Message
    class Count(@param:PluralsRes val text: Int, val count: Int, override val undo: (suspend () -> Unit)? = null) : Message
}

/** What just happened, for whoever has something to say about it. */
enum class TaskEvent { COMPLETED, HABIT_DONE, POSTPONED, TRASHED }

/** What can be done to tasks and habits from any screen. Runs outside the screen's scope and offers undo in a snackbar. */
@Singleton
class TaskActions @Inject constructor(
    private val repository: TaskRepository,
    private val habits: HabitRepository,
    private val sounds: Sounds,
    private val settings: SettingsRepository,
    @param:AppScope private val scope: CoroutineScope,
) {
    private val _messages = MutableSharedFlow<Message>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val messages: SharedFlow<Message> = _messages.asSharedFlow()

    private val _events = MutableSharedFlow<TaskEvent>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<TaskEvent> = _events.asSharedFlow()

    fun show(message: Message) {
        _messages.tryEmit(message)
    }

    fun toggle(task: Task) = launch {
        if (!task.isCompleted) sounds.play(Sound.TASK_DONE)
        // Leave the check mark on screen for a moment before the row goes away.
        delay(CHECK_ANIMATION_MILLIS)
        repository.setCompleted(task.id, !task.isCompleted)
        if (task.isCompleted) return@launch
        show(Message.Text(R.string.message_completed) { repository.reopen(task.id) })
        _events.tryEmit(TaskEvent.COMPLETED)
    }

    fun complete(tasks: List<Task>) = launch {
        sounds.play(Sound.TASK_DONE)
        tasks.forEach { repository.complete(it.id) }
        _events.tryEmit(TaskEvent.COMPLETED)
        show(Message.Count(R.plurals.message_completed, tasks.size) { tasks.forEach { repository.reopen(it.id) } })
    }

    fun toggleSubtask(id: Long, done: Boolean) = launch { repository.setSubtaskDone(id, done) }

    fun trash(tasks: List<Task>) = launch {
        val ids = tasks.map { it.id }
        repository.moveToTrash(ids)
        _events.tryEmit(TaskEvent.TRASHED)
        show(Message.Count(R.plurals.message_deleted, ids.size) { repository.restore(ids) })
    }

    fun reschedule(tasks: List<Task>, date: LocalDate?) = launch {
        repository.reschedule(tasks.map { it.id }, date)
        if (tasks.any { it.dueDate != null && (date == null || date > it.dueDate) } && date != LocalDate.now()) _events.tryEmit(TaskEvent.POSTPONED)
        show(Message.Count(R.plurals.message_rescheduled, tasks.size) { putBack(tasks) })
    }

    /** Puts [tasks] at the given minutes of their day. */
    fun setTimes(tasks: List<Task>, minutes: Map<Long, Int>) = launch {
        sounds.play(Sound.HABIT_TICK)
        repository.setTimes(minutes, settings.current().defaultReminder)
        show(Message.Count(R.plurals.message_timed, tasks.size) { putBack(tasks) })
    }

    fun setDuration(task: Task, minutes: Int?) = launch {
        repository.setDuration(task.id, minutes)
        show(Message.Text(R.string.message_duration) { putBack(listOf(task)) })
    }

    fun move(tasks: List<Task>, listId: Long?) = launch {
        repository.moveToList(tasks.map { it.id }, listId)
        show(Message.Count(R.plurals.message_moved, tasks.size) { putBack(tasks) })
    }

    fun setPriority(tasks: List<Task>, priority: Priority) = launch { repository.setPriority(tasks.map { it.id }, priority) }

    fun setPinned(tasks: List<Task>, pinned: Boolean) = launch { repository.setPinned(tasks.map { it.id }, pinned) }

    /** Puts a task into a section, which looks like [orderedIds] afterwards. */
    fun place(task: Task, sectionId: Long?, orderedIds: List<Long>) = launch {
        sounds.play(Sound.HABIT_TICK)
        if (task.isCompleted) repository.reopen(task.id)
        repository.place(task.id, sectionId, orderedIds)
    }

    fun reorder(ids: List<Long>) = launch { repository.reorder(ids) }

    /** One more time today, or a fresh start if the day was complete. */
    fun advance(habit: Habit, day: LocalDate) = launch {
        val count = habit.log[day] ?: 0
        if (count < habit.target) sounds.play(if (count + 1 == habit.target) Sound.TASK_DONE else Sound.HABIT_TICK)
        habits.advance(habit.id, habit.target, day)
        if (count + 1 == habit.target) _events.tryEmit(TaskEvent.HABIT_DONE)
    }

    private suspend fun putBack(tasks: List<Task>) = tasks.forEach { repository.save(it) }

    private fun launch(block: suspend () -> Unit) {
        scope.launch { block() }
    }

    private companion object {
        const val CHECK_ANIMATION_MILLIS = 260L
    }
}
