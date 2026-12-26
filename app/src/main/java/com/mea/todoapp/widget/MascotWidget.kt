package com.mea.todoapp.widget

import android.content.Context
import androidx.annotation.ArrayRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.mea.todoapp.R
import com.mea.todoapp.domain.Outfit
import com.mea.todoapp.ui.MainActivity
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.Portrait
import java.time.LocalDateTime
import java.time.ZoneId

/** How the day looks to the mascot, what it does about it, and what it has to say. */
internal enum class Outlook(val mood: Mood, @param:ArrayRes val lines: Int) {
    NIGHT(Mood.ASLEEP, R.array.widget_night),
    DAY_OFF(Mood.ASLEEP, R.array.widget_day_off),
    DONE(Mood.CHEER, R.array.widget_done),
    FREE(Mood.COOL, R.array.widget_free),
    LATE(Mood.THINK, R.array.widget_late),
    IDLE(Mood.SIT, R.array.widget_idle),
    GOING(Mood.COOL, R.array.widget_going),
    ;

    companion object {
        /** [left] counts everything open that is due by today, [late] the part of it that should be done by now. */
        fun of(hour: Int, left: Int, late: Int, done: Int, isDayOff: Boolean): Outlook = when {
            hour >= 23 || hour < 6 -> NIGHT
            isDayOff -> DAY_OFF
            left == 0 -> if (done > 0) DONE else FREE
            late > 0 && late * 2 >= left -> LATE
            done == 0 -> IDLE
            else -> GOING
        }
    }
}

/** The mascot on the home screen, commenting on the day. A tap on it gets another comment. */
class MascotWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = entryPoint(context)
        val startOfDay = LocalDateTime.now().toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant()
        val initial = entryPoint.tasks().openTasksNow()
        val initialSettings = entryPoint.settings().current()
        provideContent {
            val open by entryPoint.tasks().openTasks.collectAsState(initial)
            val completed by remember { entryPoint.tasks().completedTasks(startOfDay) }.collectAsState(null)
            val belongings by entryPoint.belongings().belongings.collectAsState(null)
            val settings by entryPoint.settings().settings.collectAsState(initialSettings)
            val now = LocalDateTime.now()
            val today = now.toLocalDate()
            val due = open.count { it.dueDate != null && it.dueDate <= today }
            val outlook = Outlook.of(
                now.hour, due, open.count { it.dueDate != null && it.dueDate < today }, completed?.size ?: 0, today in belongings?.rests.orEmpty(),
            )
            val pokes = currentState<Preferences>()[POKES] ?: 0
            AppGlanceTheme(settings) {
                Content(ContextCompat.getContextForLanguage(context), outlook, due, today.dayOfYear + now.hour / 4 + pokes, belongings?.worn.orEmpty())
            }
        }
    }

    internal companion object {
        val SMALL = DpSize(110.dp, 110.dp)
        val WIDE = DpSize(230.dp, 90.dp)
        val POKES = intPreferencesKey("pokes")
    }
}

@Composable
private fun Content(context: Context, outlook: Outlook, left: Int, turn: Int, outfits: Set<Outfit>) {
    val colors = GlanceTheme.colors
    val openToday = actionStartActivity(MainActivity.intent(context, MainActivity.OPEN_TODAY))
    val portrait = remember(outlook, outfits) { ImageProvider(Portrait.full(outlook.mood, outfits, PORTRAIT_PIXELS)) }
    val lines = context.resources.getStringArray(outlook.lines)
    val count = if (left == 0) null else context.resources.getQuantityString(R.plurals.tasks_left, left, left)

    @Composable
    fun mascot(modifier: GlanceModifier) =
        Image(portrait, context.getString(R.string.mascot_poke), modifier.clickable(actionRunCallback<PokeMascot>()))

    @Composable
    fun words(size: Int, maxLines: Int) {
        Text(lines[turn % lines.size], style = TextStyle(colors.onPrimaryContainer, size.sp, FontWeight.Medium), maxLines = maxLines)
        if (count != null) Text(count, style = TextStyle(colors.primary, 12.sp, FontWeight.Bold), maxLines = 1)
    }

    Box(GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(28.dp).background(colors.primaryContainer).clickable(openToday)) {
        if (LocalSize.current.width >= MascotWidget.WIDE.width) {
            Row(GlanceModifier.fillMaxSize().padding(start = 14.dp, end = 18.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                mascot(GlanceModifier.fillMaxHeight().width(96.dp))
                Column(GlanceModifier.defaultWeight().padding(start = 14.dp, bottom = 8.dp)) { words(15, 4) }
            }
        } else {
            Column(GlanceModifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(GlanceModifier.fillMaxWidth()) { words(13, 3) }
                mascot(GlanceModifier.defaultWeight().fillMaxWidth().padding(top = 4.dp))
            }
        }
    }
}

private const val PORTRAIT_PIXELS = 360

class PokeMascot : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { it[MascotWidget.POKES] = (it[MascotWidget.POKES] ?: 0) + 1 }
        MascotWidget().update(context, glanceId)
    }
}

class MascotWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = MascotWidget()
}
