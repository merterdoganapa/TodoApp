package com.mea.todoapp.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.mea.todoapp.R
import com.mea.todoapp.data.BelongingsStore
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.data.settings.Settings
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.data.settings.ThemeMode
import com.mea.todoapp.domain.SortBy
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.sortedBy
import com.mea.todoapp.ui.MainActivity
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.theme.appColorScheme
import com.mea.todoapp.ui.theme.card
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun tasks(): TaskRepository
    fun settings(): SettingsRepository
    fun belongings(): BelongingsStore
}

internal fun entryPoint(context: Context) =
    EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)

/** Overdue and today's tasks, which can be checked off right on the home screen. */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = entryPoint(context)
        val initialTasks = entryPoint.tasks().openTasksNow()
        val initialSettings = entryPoint.settings().current()
        provideContent {
            val tasks by entryPoint.tasks().openTasks.collectAsState(initialTasks)
            val settings by entryPoint.settings().settings.collectAsState(initialSettings)
            val now = LocalDateTime.now()
            val shown = tasks.filter { it.dueDate != null && it.dueDate <= now.toLocalDate() }.sortedBy(SortBy.DUE)
            AppGlanceTheme(settings) { card -> Content(ContextCompat.getContextForLanguage(context), shown, now, card) }
        }
    }
}

/** The colors of the app, including the one of its cards. */
@Composable
internal fun AppGlanceTheme(settings: Settings, content: @Composable (card: ColorProvider) -> Unit) {
    val light = appColorScheme(settings.accent, dark = settings.theme == ThemeMode.DARK)
    val dark = appColorScheme(settings.accent, dark = settings.theme != ThemeMode.LIGHT)
    GlanceTheme(ColorProviders(light, dark)) { content(ColorProvider(light.card, dark.card)) }
}

@Composable
private fun Content(context: Context, tasks: List<Task>, now: LocalDateTime, card: ColorProvider) {
    val today = now.toLocalDate()
    val openToday = actionStartActivity(MainActivity.intent(context, MainActivity.OPEN_TODAY))
    val addTask = actionStartActivity(MainActivity.intent(context, MainActivity.ACTION_ADD_TASK))
    val colors = GlanceTheme.colors
    Column(GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(28.dp).background(colors.surface).padding(12.dp)) {
        Row(GlanceModifier.fillMaxWidth().padding(start = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight().clickable(openToday)) {
                Text(
                    DateFormats.weekday(context, today.dayOfWeek),
                    style = TextStyle(colors.onSurface, 22.sp, FontWeight.Bold),
                )
                Text(
                    listOfNotNull(
                        DateFormats.dayAndMonth(context, today),
                        tasks.size.takeIf { it > 0 }?.let { context.resources.getQuantityString(R.plurals.tasks_left, it, it) },
                    ).joinToString(" · "),
                    style = TextStyle(colors.onSurfaceVariant, 13.sp, FontWeight.Medium),
                )
            }
            Box(
                GlanceModifier.size(48.dp).cornerRadius(18.dp).background(colors.primary).clickable(addTask),
                Alignment.Center,
            ) {
                Image(
                    ImageProvider(R.drawable.ic_add), context.getString(R.string.add_task),
                    GlanceModifier.size(26.dp), colorFilter = ColorFilter.tint(colors.onPrimary),
                )
            }
        }
        if (tasks.isEmpty()) {
            Box(GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(card).clickable(openToday), Alignment.Center) {
                Text(context.getString(R.string.today_empty_title), style = TextStyle(colors.onSurfaceVariant, 14.sp, FontWeight.Medium))
            }
        } else {
            LazyColumn(GlanceModifier.fillMaxSize().cornerRadius(20.dp)) {
                items(tasks, itemId = { it.id }) { task ->
                    // The gap between cards has to be part of the row.
                    Box(GlanceModifier.fillMaxWidth().padding(bottom = 4.dp)) { TaskItem(context, task, now, card) }
                }
            }
        }
    }
}

@Composable
private fun TaskItem(context: Context, task: Task, now: LocalDateTime, card: ColorProvider) = Row(
    GlanceModifier.fillMaxWidth().cornerRadius(16.dp).background(card).padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val colors = GlanceTheme.colors
    Box(
        GlanceModifier.size(48.dp).clickable(actionRunCallback<CompleteTask>(actionParametersOf(CompleteTask.TASK_ID to task.id))),
        Alignment.Center,
    ) {
        Image(
            ImageProvider(R.drawable.ic_circle), context.getString(R.string.complete_task, task.title),
            GlanceModifier.size(24.dp), colorFilter = ColorFilter.tint(if (task.isImportant) colors.error else colors.primary),
        )
    }
    Column(
        GlanceModifier.defaultWeight().padding(vertical = 8.dp).clickable(actionStartActivity(MainActivity.taskIntent(context, task.id))),
    ) {
        Text(task.title, style = TextStyle(colors.onSurface, 15.sp, FontWeight.Medium), maxLines = 2)
        val today = now.toLocalDate()
        val due = when {
            task.dueDate!! < today -> DateFormats.dateTime(context, task.dueDate, task.dueTime, today)
            else -> task.dueTime?.let { DateFormats.time(context, it) }
        }
        if (due != null) {
            Text(due, style = TextStyle(if (task.isOverdue(now)) colors.error else colors.primary, 12.sp, FontWeight.Medium))
        }
    }
}

class CompleteTask : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[TASK_ID] ?: return
        entryPoint(context).tasks().complete(id)
        TodayWidget().update(context, glanceId)
    }

    companion object {
        val TASK_ID = ActionParameters.Key<Long>("task_id")
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TodayWidget()
}

@Singleton
class WidgetUpdater @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun update() {
        update(TodayWidget(), TodayWidgetReceiver::class.java)
        update(MascotWidget(), MascotWidgetReceiver::class.java)
    }

    fun isOnHomeScreen(): Boolean = idsOf(TodayWidgetReceiver::class.java).isNotEmpty()

    private suspend fun update(widget: GlanceAppWidget, receiver: Class<out GlanceAppWidgetReceiver>) {
        val manager = GlanceAppWidgetManager(context)
        idsOf(receiver).forEach { widget.update(context, manager.getGlanceIdBy(it)) }
    }

    /**
     * Asks the system and not Glance, which finds widgets by a class name it has stored. R8 gives the class another
     * name in every release, so after an app update Glance may not find them and they would show nothing but a spinner.
     */
    private fun idsOf(receiver: Class<out GlanceAppWidgetReceiver>): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, receiver))

    /** Asks the launcher to offer the widget. Some launchers cannot do that, and then nothing happens. */
    suspend fun requestPin(): Boolean = GlanceAppWidgetManager(context).requestPinGlanceAppWidget(TodayWidgetReceiver::class.java)

    suspend fun requestMascotPin(): Boolean = GlanceAppWidgetManager(context).requestPinGlanceAppWidget(MascotWidgetReceiver::class.java)
}
