package com.mea.todoapp.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.BelongingsStore
import com.mea.todoapp.data.FocusRepository
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.domain.Insights
import com.mea.todoapp.domain.PartOfDay
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.domain.currentStreak
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.TimeSource
import com.mea.todoapp.ui.components.AppCard
import com.mea.todoapp.ui.components.AppChip
import com.mea.todoapp.ui.components.BackTopBar
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.EmojiBadge
import com.mea.todoapp.ui.components.HeroCard
import com.mea.todoapp.ui.components.IconBadge
import com.mea.todoapp.ui.components.StatTile
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.ResidentSloth
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlin.math.ceil
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class StatsState(
    val completedByDay: Map<LocalDate, Int> = emptyMap(),
    val focusByDay: Map<LocalDate, Int> = emptyMap(),
    /** Completed tasks of the last 30 days per list; null is the inbox. */
    val byList: List<Pair<TaskList?, Int>> = emptyList(),
    val insights: Insights = Insights(0, 0),
    /** Days off that do not break the streak. */
    val rests: Set<LocalDate> = emptySet(),
) {
    fun streak(today: LocalDate): Int = currentStreak(completedByDay.keys, rests, today)
}

@HiltViewModel
class StatsViewModel @Inject constructor(tasks: TaskRepository, focus: FocusRepository, belongings: BelongingsStore, time: TimeSource) : ViewModel() {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<StatsState?> = time.today.flatMapLatest { today ->
        val zone = ZoneId.systemDefault()
        val since = today.minusYears(1).atStartOfDay(zone).toInstant()
        combine(tasks.completedTasks(since, limit = 20_000), focus.sessionsSince(since), belongings.belongings) { completed, sessions, owned ->
            val moments = completed.map { it.completedAt!!.atZone(zone).toLocalDateTime() }
            val days = moments.groupingBy { it.toLocalDate() }.eachCount()
            val monthAgo = today.minusDays(29)
            StatsState(
                completedByDay = days,
                focusByDay = sessions.groupBy { it.startedAt.atZone(zone).toLocalDate() }.mapValues { (_, list) -> list.sumOf { it.minutes } },
                byList = completed.filter { it.completedAt!!.atZone(zone).toLocalDate() >= monthAgo }
                    .groupingBy { it.list }.eachCount().toList().sortedByDescending { it.second },
                insights = Insights.of(moments, today),
                rests = owned.rests,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun StatsScreen(contentPadding: PaddingValues, onBack: () -> Unit, onOpenStory: () -> Unit, viewModel: StatsViewModel = hiltViewModel()) {
    val loaded by viewModel.state.collectAsStateWithLifecycle()
    val today = LocalNow.current.toLocalDate()
    val goal = LocalSettings.current.dailyGoal
    val context = LocalContext.current
    var days by rememberSaveable { mutableIntStateOf(7) }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.stats), onBack) }) { padding ->
        val state = loaded ?: return@Scaffold
        Column(
            Modifier.padding(top = padding.calculateTopPadding()).verticalScroll(rememberScrollState()).padding(contentPadding),
            Arrangement.spacedBy(12.dp),
        ) {
            val doneToday = state.completedByDay[today] ?: 0
            HeroCard(
                title = pluralStringResource(R.plurals.done_today, doneToday, doneToday),
                text = pluralStringResource(R.plurals.daily_goal_text, goal, goal),
                progress = doneToday.toFloat() / goal,
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
                val colors = MaterialTheme.colorScheme
                StatTile(Icons.Rounded.LocalFireDepartment, colors.primary, state.streak(today).toString(), stringResource(R.string.day_streak), Modifier.weight(1f))
                StatTile(
                    Icons.Rounded.TaskAlt, colors.primary,
                    state.completedByDay.filterKeys { it > today.minusDays(7) }.values.sum().toString(), stringResource(R.string.this_week),
                    Modifier.weight(1f),
                )
                StatTile(
                    Icons.Rounded.Timer, colors.primary,
                    DateFormats.duration(context, state.focusByDay.filterKeys { it > today.minusDays(7) }.values.sum()),
                    stringResource(R.string.focus_this_week), Modifier.weight(1f),
                )
            }

            if (state.insights.thisWeek + state.insights.weekBefore > 0) Report(state.insights, onOpenStory)

            Row(Modifier.padding(start = 16.dp, top = 8.dp), Arrangement.spacedBy(8.dp)) {
                listOf(7, 30).forEach { option ->
                    AppChip(days == option, { days = option }, { Text(pluralStringResource(R.plurals.last_days, option, option)) })
                }
            }
            val range = remember(today, days) { List(days) { today.minusDays(days - 1L - it) } }
            ChartCard {
                BarChart(stringResource(R.string.completed_tasks), range, state.completedByDay) { pluralStringResource(R.plurals.tasks_count, it, it) }
            }
            ChartCard { BarChart(stringResource(R.string.focus_time), range, state.focusByDay) { DateFormats.duration(context, it) } }
            ChartCard { ActivityMap(state.completedByDay, goal, today) }
            if (state.byList.isNotEmpty()) ChartCard { ListBreakdown(state.byList) }
        }
    }
}

/** The week in words, from someone who knows all about rest. */
@Composable
private fun Report(insights: Insights, onOpenStory: () -> Unit) = AppCard(Modifier.padding(horizontal = 16.dp)) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val change = insights.thisWeek - insights.weekBefore
    val hasMascot = LocalSettings.current.mascot
    Row(Modifier.padding(start = if (hasMascot) 12.dp else 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        if (hasMascot) ResidentSloth(if (change > 0) Mood.COOL else Mood.THINK, Modifier.size(90.dp, 108.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.stats_report), style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant)
            Text(
                when {
                    change > 0 -> pluralStringResource(R.plurals.week_more, change, change)
                    change < 0 -> pluralStringResource(R.plurals.week_less, -change, -change)
                    else -> stringResource(R.string.week_same)
                },
                style = MaterialTheme.typography.titleMedium,
            )
            if (hasMascot) {
                val lines = stringArrayResource(if (change > 0) R.array.report_more else if (change < 0) R.array.report_less else R.array.report_same)
                val pick = rememberSaveable { Random.nextInt(1_000) }
                Text(lines[pick % lines.size], style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
    }
    val facts = listOfNotNull(
        insights.bestDay?.let { Triple(Icons.Rounded.CalendarToday, R.string.best_day, DateFormats.weekday(context, it)) },
        insights.bestPart?.let {
            val part = when (it) {
                PartOfDay.MORNING -> R.string.part_morning
                PartOfDay.AFTERNOON -> R.string.part_afternoon
                PartOfDay.EVENING -> R.string.part_evening
                PartOfDay.NIGHT -> R.string.part_night
            }
            Triple(Icons.Rounded.Schedule, R.string.best_time, stringResource(part))
        },
    )
    if (facts.isNotEmpty()) {
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = colors.outlineVariant)
        facts.forEach { (icon, label, value) ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(20.dp), tint = colors.primary)
                Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(value, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
    FilledTonalButton(onOpenStory, Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp).height(50.dp)) {
        Icon(Icons.Rounded.AutoStories, null, Modifier.size(20.dp))
        Text(stringResource(R.string.story), Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun ChartCard(content: @Composable () -> Unit) = AppCard(Modifier.padding(horizontal = 16.dp)) {
    Box(Modifier.padding(20.dp)) { content() }
}

/** What a chart is about, and under it its total or the value that was tapped. */
@Composable
private fun ChartTitle(title: String, value: String, detail: String?) = Column {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        if (detail != null) {
            Text(detail, Modifier.padding(bottom = 3.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Half a year, one column per week. A full color means that the daily goal was reached. */
@Composable
private fun ActivityMap(values: Map<LocalDate, Int>, goal: Int, today: LocalDate) {
    val context = LocalContext.current
    val weekStart = LocalSettings.current.weekStart
    val first = today.with(TemporalAdjusters.previousOrSame(weekStart)).minusWeeks(MAP_WEEKS - 1L)
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    val active = values.keys.count { it >= first }
    val total = pluralStringResource(R.plurals.active_days, active, active)
    val shown = selected
    Column {
        ChartTitle(
            stringResource(R.string.activity),
            if (shown == null) total else (values[shown] ?: 0).let { pluralStringResource(R.plurals.tasks_count, it, it) },
            shown?.let { DateFormats.date(context, it, today) },
        )
        val colors = MaterialTheme.colorScheme
        fun shade(count: Int) = when {
            count == 0 -> colors.surfaceContainerHighest
            else -> colors.primary.copy(alpha = ceil(4f * count / goal).coerceIn(1f, 4f) / 4f * 0.8f + 0.2f)
        }
        fun dayAt(x: Int, y: Int) = first.plusDays(x * 7L + y).takeIf { x in 0 until MAP_WEEKS && y in 0 until 7 && it <= today }
        Canvas(
            Modifier
                .padding(top = 14.dp)
                .fillMaxWidth()
                .aspectRatio(MAP_WEEKS / 7f)
                .pointerInput(first, today) {
                    detectTapGestures { tap ->
                        val step = size.width.toFloat() / MAP_WEEKS
                        selected = dayAt((tap.x / step).toInt(), (tap.y / step).toInt()).takeIf { it != selected }
                    }
                }
                .semantics { contentDescription = total },
        ) {
            val step = size.width / MAP_WEEKS
            val gap = 2.dp.toPx()
            val cell = Size(step - gap, step - gap)
            repeat(MAP_WEEKS) { x ->
                repeat(7) { y ->
                    val day = dayAt(x, y) ?: return@repeat
                    val corner = CornerRadius(3.dp.toPx())
                    drawRoundRect(shade(values[day] ?: 0), Offset(x * step, y * step), cell, corner)
                    if (day == selected) drawRoundRect(colors.onSurface, Offset(x * step, y * step), cell, corner, Stroke(2.dp.toPx()))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).clearAndSetSemantics {}, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            val style = MaterialTheme.typography.labelSmall
            Text(DateFormats.date(context, first, today), Modifier.weight(1f), style = style, color = colors.onSurfaceVariant)
            Text(stringResource(R.string.less), style = style, color = colors.onSurfaceVariant)
            (0..4).forEach { Box(Modifier.size(11.dp).background(shade(if (it == 0) 0 else ceil(goal * it / 4f).toInt()), RoundedCornerShape(3.dp))) }
            Text(stringResource(R.string.more_activity), style = style, color = colors.onSurfaceVariant)
        }
    }
}

private const val MAP_WEEKS = 26

/** One value per day. Tapping a day shows its exact value; until then the total stands there. */
@Composable
private fun BarChart(title: String, days: List<LocalDate>, values: Map<LocalDate, Int>, format: @Composable (Int) -> String) {
    val context = LocalContext.current
    var selected by remember(days) { mutableStateOf<LocalDate?>(null) }
    val max = days.maxOf { values[it] ?: 0 }.coerceAtLeast(1)
    val total = days.sumOf { values[it] ?: 0 }
    Column {
        val shown = selected
        ChartTitle(title, format(if (shown == null) total else values[shown] ?: 0), shown?.let { DateFormats.date(context, it, days.last()) })
        // Nothing to compare yet.
        if (total == 0) return
        Row(Modifier.fillMaxWidth().height(140.dp).padding(top = 16.dp), Arrangement.spacedBy(2.dp), Alignment.Bottom) {
            days.forEach { day ->
                val value = values[day] ?: 0
                val label = DateFormats.full(context, day) + ": " + format(value)
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(selected == day, interactionSource = null, indication = null) { selected = day.takeIf { it != selected } }
                        .clearAndSetSemantics { contentDescription = label },
                    Alignment.BottomCenter,
                ) {
                    if (value > 0) {
                        val color = MaterialTheme.colorScheme.primary
                        Box(
                            Modifier
                                .widthIn(max = 24.dp)
                                .fillMaxWidth()
                                .fillMaxHeight((value.toFloat() / max).coerceAtLeast(0.03f))
                                .background(
                                    if (selected == null || selected == day) color else color.copy(alpha = 0.4f),
                                    RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                                ),
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp).clearAndSetSemantics {}, Arrangement.SpaceBetween) {
            val style = MaterialTheme.typography.labelSmall
            val color = MaterialTheme.colorScheme.onSurfaceVariant
            if (days.size <= 7) {
                days.forEach { day ->
                    Box(Modifier.weight(1f), Alignment.Center) {
                        Text(DateFormats.weekday(context, day.dayOfWeek, TextStyle.SHORT_STANDALONE), style = style, color = color)
                    }
                }
            } else {
                Text(DateFormats.date(context, days.first(), days.last()), style = style, color = color)
                Text(DateFormats.date(context, days.last(), days.last()), style = style, color = color)
            }
        }
    }
}

@Composable
private fun ListBreakdown(rows: List<Pair<TaskList?, Int>>) = Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    val max = rows.maxOf { it.second }
    Text(stringResource(R.string.by_list), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    rows.take(8).forEach { (list, count) ->
        val color = list?.let { Color(it.color) } ?: MaterialTheme.colorScheme.primary
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            if (list != null) EmojiBadge(list.emoji, list.color, size = 38.dp) else IconBadge(Icons.Rounded.Inbox, color, size = 38.dp)
            Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                Row {
                    Text(
                        list?.name ?: stringResource(R.string.inbox), Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(count.toString(), style = MaterialTheme.typography.labelLarge)
                }
                Box(
                    Modifier.fillMaxWidth(count.toFloat() / max).height(8.dp)
                        .background(color, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)),
                )
            }
        }
    }
}
