package com.mea.todoapp

import android.app.Application
import androidx.work.Configuration
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.data.backup.AutoBackups
import com.mea.todoapp.data.db.AppDatabase
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.di.AppScope
import com.mea.todoapp.reminders.AlertScheduler
import com.mea.todoapp.reminders.Notifier
import com.mea.todoapp.widget.WidgetUpdater
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

@HiltAndroidApp
class TodoApplication : Application(), Configuration.Provider {
    @Inject lateinit var database: AppDatabase
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var tasks: TaskRepository
    @Inject lateinit var scheduler: AlertScheduler
    @Inject lateinit var notifier: Notifier
    @Inject lateinit var widgets: WidgetUpdater
    @Inject lateinit var autoBackups: AutoBackups

    @Inject
    @AppScope
    lateinit var scope: CoroutineScope

    /** Starts WorkManager when the widget or a backup asks for it, instead of every time the app opens. */
    override fun getWorkManagerConfiguration(): Configuration = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
        scope.launch { tasks.purgeOldTrash() }
        scope.launch { followChanges() }
        // In case the phone never found the time for it. Whatever the user came for goes first.
        scope.launch {
            delay(15_000)
            autoBackups.run()
        }
    }

    /** Whatever changes the data, alarms and widgets follow. Nothing else has to remember to update them. */
    @OptIn(FlowPreview::class)
    private suspend fun followChanges() {
        val changes = database.invalidationTracker
            .createFlow("tasks", "subtasks", "reminders", "lists", "habits", "habit_logs")
        combine(changes, settings.settings) { _, _ -> }
            .debounce(400)
            .collect {
                scheduler.sync()
                widgets.update()
            }
    }
}
