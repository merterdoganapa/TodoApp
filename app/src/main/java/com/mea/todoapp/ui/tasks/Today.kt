package com.mea.todoapp.ui.tasks

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.BelongingsStore
import com.mea.todoapp.data.EventRepository
import com.mea.todoapp.data.FavorRepository
import com.mea.todoapp.data.FavorState
import com.mea.todoapp.data.HabitRepository
import com.mea.todoapp.data.OrganizeRepository
import com.mea.todoapp.data.PlanStore
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.domain.Event
import com.mea.todoapp.domain.Habit
import com.mea.todoapp.domain.SortBy
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.TaskFilter
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.domain.byDay
import com.mea.todoapp.domain.sortedBy
import com.mea.todoapp.domain.tasksToPlan
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.LocalTaskActions
import com.mea.todoapp.ui.TimeSource
import com.mea.todoapp.ui.calendar.EventStrip
import com.mea.todoapp.ui.components.AppChip
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.EmptyState
import com.mea.todoapp.ui.components.HeroCard
import com.mea.todoapp.ui.components.RoundAction
import com.mea.todoapp.ui.components.ScreenHeader
import com.mea.todoapp.ui.components.SelectionTopBar
import com.mea.todoapp.ui.components.TaskSection
import com.mea.todoapp.ui.components.TaskSections
import com.mea.todoapp.ui.components.rememberSelection
import com.mea.todoapp.ui.editor.QuickAddDefaults
import com.mea.todoapp.ui.editor.QuickAddHere
import com.mea.todoapp.ui.mascot.FavorLine
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.sparks
import com.mea.todoapp.ui.nav.PlanRoute
import com.mea.todoapp.ui.nav.RoomRoute
import com.mea.todoapp.ui.nav.SearchRoute
import com.mea.todoapp.ui.settings.ReminderHealthBanner
import com.mea.todoapp.ui.theme.card
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

data class TodayState(
    val overdue: List<Task> = emptyList(),
    val today: List<Task> = emptyList(),
    val completed: List<Task> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val lists: List<TaskList> = emptyList(),
    val hasReminders: Boolean = false,
    /** Whether tasks are waiting for a day and nobody has looked at them today. */
    val needsPlan: Boolean = false,
    val favors: List<FavorState> = emptyList(),
    val isDayOff: Boolean = false,
    val events: List<Event> = emptyList(),
    val isLoaded: Boolean = false,
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    tasks: TaskRepository,
    organize: OrganizeRepository,
    settings: SettingsRepository,
    time: TimeSource,
    habits: HabitRepository,
    plan: PlanStore,
    favors: FavorRepository,
    belongings: BelongingsStore,
    events: EventRepository,
) : ViewModel() {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<TodayState> = time.today.flatMapLatest { today ->
        val startOfDay = today.atStartOfDay(ZoneId.systemDefault()).toInstant()
        val planning = combine(tasks.openTasks, plan.plannedOn, plan.someday) { open, plannedOn, someday ->
            plannedOn != today && tasksToPlan(open, today, someday).isNotEmpty()
        }
        val day = combine(
            tasks.openTasks, tasks.completedTasks(since = startOfDay), habits.habits, organize.lists,
            settings.sort(SORT_KEY, SortBy.DUE),
        ) { open, completed, habits, lists, sort ->
            TodayState(
                overdue = open.filter { it.dueDate != null && it.dueDate < today }.sortedBy(SortBy.DUE),
                today = open.filter { it.dueDate == today }.sortedBy(sort),
                completed = completed,
                habits = habits.filter { it.isScheduled(today) },
                lists = lists,
                hasReminders = open.any { it.reminders.isNotEmpty() } || habits.any { it.reminder != null },
                isLoaded = true,
            )
        }
        // Tasks do not wait for the answer of another app.
        val phone = events.events(today, today).map { it.byDay(today, today)[today].orEmpty() }.onStart { emit(emptyList()) }
        combine(day, planning, favors.favors(today), belongings.belongings, phone) { state, needsPlan, asked, owned, events ->
            state.copy(needsPlan = needsPlan, favors = asked, isDayOff = today in owned.rests, events = events)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState())

    private companion object {
        const val SORT_KEY = "today"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    contentPadding: PaddingValues,
    onOpenTask: (Long) -> Unit,
    onNavigate: (Any) -> Unit,
    onOpenFlow: () -> Unit,
    onLoaded: () -> Unit,
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isLoaded) { if (state.isLoaded) onLoaded() }
    val today = LocalNow.current.toLocalDate()
    val hasMascot = LocalSettings.current.mascot
    val actions = LocalTaskActions.current
    val selection = rememberSelection()
    val now = LocalNow.current
    // What is over is out of the way.
    val events = state.events.filter { it.isAllDay || it.end > now }
    QuickAddHere(QuickAddDefaults(date = today))

    val everything = state.overdue + state.today + state.completed
    val listIds = (state.overdue + state.today).map { it.list?.id ?: TaskFilter.INBOX }.toSet()
    var chosenList by rememberSaveable { mutableStateOf<Long?>(null) }
    val shownList = chosenList.takeIf { it in listIds && state.overdue.size + state.today.size >= MANY_TASKS }
    fun List<Task>.shown() = if (shownList == null) this else filter { (it.list?.id ?: TaskFilter.INBOX) == shownList }

    Scaffold(
        topBar = {
            if (selection.isActive) {
                SelectionTopBar(selection, state.overdue + state.today, state.lists)
            } else {
                val context = LocalContext.current
                ScreenHeader(DateFormats.weekday(context, today.dayOfWeek), DateFormats.dayAndMonth(context, today)) {
                    Box {
                        RoundAction(Icons.Rounded.EditCalendar, stringResource(R.string.plan_day), { onNavigate(PlanRoute) })
                        if (state.needsPlan) {
                            Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(10.dp).background(MaterialTheme.colorScheme.error, CircleShape))
                        }
                    }
                    RoundAction(Icons.Rounded.Search, stringResource(R.string.search), { onNavigate(SearchRoute) })
                }
            }
        },
    ) { padding ->
        if (!state.isLoaded) return@Scaffold
        val moveAll: @Composable () -> Unit = {
            TextButton({ actions.reschedule(state.overdue.shown(), today) }) { Text(stringResource(R.string.move_to_today)) }
        }
        TaskSections(
            sections = listOfNotNull(
                TaskSection("overdue", R.string.overdue, state.overdue.shown(), action = moveAll),
                TaskSection("today", R.string.tasks, state.today.shown(), showDate = false) {
                    TextButton(onOpenFlow) { Text(stringResource(R.string.flow)) }
                },
                TaskSection("completed", R.string.completed, state.completed.shown(), showDate = false, startCollapsed = true)
                    .takeIf { LocalSettings.current.showCompletedToday },
            ),
            selection = selection,
            onOpen = onOpenTask,
            modifier = Modifier.padding(top = padding.calculateTopPadding()),
            contentPadding = contentPadding,
            empty = {
                EmptyState(Icons.Rounded.WbSunny, stringResource(R.string.today_empty_title), stringResource(R.string.today_empty_text))
            },
        ) {
            if (everything.isNotEmpty()) {
                item(key = "progress") {
                    val done = state.completed.size
                    val left = everything.size - done
                    HeroCard(
                        title = if (left == 0) stringResource(R.string.all_done) else pluralStringResource(R.plurals.tasks_left, left, left),
                        text = if (state.isDayOff && left > 0) stringResource(R.string.today_day_off) else stringResource(R.string.done_of_total, done, everything.size),
                        progress = done.toFloat() / everything.size,
                        mascot = { if (left == 0) Mood.HANG_PARTY else if (done == 0) Mood.HANG_ASLEEP else Mood.HANG },
                    )
                }
            }
            if (hasMascot && !state.isDayOff && state.favors.any { !it.isDone }) {
                item(key = "favors") { FavorLine(state.favors, { onNavigate(RoomRoute) }, Modifier.animateItem().padding(start = 16.dp, end = 16.dp, top = 12.dp)) }
            }
            if (state.hasReminders) item(key = "health") { ReminderHealthBanner(Modifier.padding(top = 12.dp)) }
            if (state.habits.isNotEmpty()) {
                item(key = "habits") { HabitStrip(state.habits, today) { actions.advance(it, today) } }
            }
            if (events.isNotEmpty()) {
                item(key = "events") { EventStrip(events, today, Modifier.padding(top = 12.dp)) }
            }
            // Worth its place only when there is something to narrow down.
            if (listIds.size > 1 && state.overdue.size + state.today.size >= MANY_TASKS) {
                item(key = "lists") {
                    ListChips(state.lists.filter { it.id in listIds }, TaskFilter.INBOX in listIds, shownList) { chosenList = it }
                }
            }
        }
    }
}

private const val MANY_TASKS = 6

/** Narrows the day down to one list. */
@Composable
private fun ListChips(lists: List<TaskList>, hasInbox: Boolean, chosen: Long?, onChoose: (Long?) -> Unit) = Row(
    Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp),
    Arrangement.spacedBy(8.dp),
) {
    AppChip(chosen == null, { onChoose(null) }, { Text(stringResource(R.string.all)) })
    lists.forEach { list ->
        AppChip(chosen == list.id, { onChoose(list.id) }, { Text(list.name) }, leadingIcon = { Text(list.emoji) })
    }
    if (hasInbox) {
        AppChip(chosen == TaskFilter.INBOX, { onChoose(TaskFilter.INBOX) }, { Text(stringResource(R.string.inbox)) })
    }
}

@Composable
private fun HabitStrip(habits: List<Habit>, today: LocalDate, onAdvance: (Habit) -> Unit) = Row(
    Modifier.horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, top = 16.dp),
) {
    habits.sortedBy { it.isDone(today) }.forEach { HabitBubble(it, today) { onAdvance(it) } }
}

/** A habit as a circle that fills up around its edge. */
@Composable
private fun HabitBubble(habit: Habit, today: LocalDate, onAdvance: () -> Unit) {
    val done = habit.isDone(today)
    val count = habit.log[today] ?: 0
    val color = Color(habit.color)
    val progress by animateFloatAsState((count.toFloat() / habit.target).coerceIn(0f, 1f), label = "habit")
    val fill by animateColorAsState(if (done) color else MaterialTheme.colorScheme.card, label = "habit fill")
    // Swells for a moment with every tap.
    val swell = remember { Animatable(0f) }
    var before by remember { mutableIntStateOf(count) }
    LaunchedEffect(count) {
        if (count > before) {
            swell.snapTo(1f)
            swell.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 320f))
        }
        before = count
    }
    val pop = 1f + swell.value * 0.14f
    Column(
        Modifier
            .width(76.dp)
            .clip(MaterialTheme.shapes.medium)
            .toggleable(done, role = Role.Checkbox) { onAdvance() }
            .padding(vertical = 4.dp),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterHorizontally,
    ) {
        Box(Modifier.sparks(done, color).scale(pop).size(60.dp), Alignment.Center) {
            CircularProgressIndicator(
                { progress }, Modifier.fillMaxSize(), color, 3.dp, color.copy(alpha = 0.22f), gapSize = 0.dp,
            )
            Box(Modifier.size(48.dp).background(fill, CircleShape), Alignment.Center) {
                if (done) Icon(Icons.Rounded.Check, null, tint = Color.White) else Text(habit.emoji, fontSize = 22.sp)
            }
        }
        Text(
            if (habit.target > 1 && !done) "${habit.name} $count/${habit.target}" else habit.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
