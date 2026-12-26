package com.mea.todoapp.ui.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarViewMonth
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.EventRepository
import com.mea.todoapp.data.OrganizeRepository
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.data.settings.SettingsRepository
import com.mea.todoapp.domain.Event
import com.mea.todoapp.domain.SortBy
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.domain.byDay
import com.mea.todoapp.domain.sortedBy
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.components.AppCard
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.EmptyRow
import com.mea.todoapp.ui.components.Group
import com.mea.todoapp.ui.components.MonthCalendar
import com.mea.todoapp.ui.components.RoundAction
import com.mea.todoapp.ui.components.ScreenHeader
import com.mea.todoapp.ui.components.SectionHeader
import com.mea.todoapp.ui.components.SelectionTopBar
import com.mea.todoapp.ui.components.SettingRow
import com.mea.todoapp.ui.components.TaskSection
import com.mea.todoapp.ui.components.TaskSections
import com.mea.todoapp.ui.components.WeekCalendar
import com.mea.todoapp.ui.components.rememberSelection
import com.mea.todoapp.ui.editor.LocalQuickAdd
import com.mea.todoapp.ui.editor.QuickAddDefaults
import com.mea.todoapp.ui.editor.QuickAddHere
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlin.math.absoluteValue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CalendarState(
    val tasks: List<Task> = emptyList(),
    val completed: List<Task> = emptyList(),
    val lists: List<TaskList> = emptyList(),
    val events: Map<LocalDate, List<Event>> = emptyMap(),
    val isLoaded: Boolean = false,
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    tasks: TaskRepository,
    organize: OrganizeRepository,
    private val phone: EventRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val range = MutableStateFlow<ClosedRange<LocalDate>?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val events = range.filterNotNull().flatMapLatest { range ->
        phone.events(range.start, range.endInclusive).map { it.byDay(range.start, range.endInclusive) }
    }.onStart { emit(emptyMap()) }

    val state: StateFlow<CalendarState> = combine(
        tasks.openTasks, tasks.completedTasks(), organize.lists, events,
    ) { open, completed, lists, events ->
        CalendarState(open.filter { it.dueDate != null }, completed.filter { it.dueDate != null }, lists, events, isLoaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarState())

    /** Says for which days events are needed. */
    fun show(days: ClosedRange<LocalDate>) {
        range.value = days
    }

    fun connectEvents() = viewModelScope.launch { phone.connect() }

    fun declineEvents() = viewModelScope.launch { settings.update { it.copy(offersEvents = false) } }
}

/** Lets other screens open the calendar on a day by the hour. */
@Stable
class FlowRequest {
    var day by mutableStateOf<LocalDate?>(null)
}

/** Future dates of repeating tasks up to [end], which exist only once the current one is completed. */
internal fun upcomingRepeats(tasks: List<Task>, end: LocalDate): Map<LocalDate, List<Task>> = tasks
    .flatMap { task ->
        val due = task.dueDate ?: return@flatMap emptyList()
        task.recurrence?.occurrencesAfter(due, end)?.map { it to task }?.toList().orEmpty()
    }
    .groupBy({ it.first }, { it.second })

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    contentPadding: PaddingValues,
    onOpenTask: (Long) -> Unit,
    request: FlowRequest,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val today = LocalNow.current.toLocalDate()
    var selectedDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var byHour by rememberSaveable { mutableStateOf(false) }
    var weekOnly by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(request.day) {
        val day = request.day ?: return@LaunchedEffect
        selectedDay = day.toEpochDay()
        byHour = true
        weekOnly = true
        request.day = null
    }
    var shownMonth by remember { mutableStateOf(YearMonth.from(today)) }
    val selected = LocalDate.ofEpochDay(selectedDay)
    val selection = rememberSelection()
    QuickAddHere(QuickAddDefaults(date = selected))

    val byDay = remember(state.tasks) { state.tasks.groupBy { it.dueDate!! } }
    // Up to a week past the shown month, because the grid shows a few days of the next one.
    val end = maxOf(shownMonth.atEndOfMonth().plusDays(14), selected)
    val repeats = remember(state.tasks, end) { upcomingRepeats(state.tasks, end) }
    LaunchedEffect(shownMonth, selected) {
        viewModel.show(minOf(shownMonth.atDay(1).minusDays(7), selected)..maxOf(shownMonth.atEndOfMonth().plusDays(14), selected))
    }
    val events = state.events[selected].orEmpty()
    val offersEvents = LocalSettings.current.let { it.offersEvents && !it.events }
    val connectEvents = rememberCalendarAccess { viewModel.connectEvents() }
    val primary = MaterialTheme.colorScheme.primary
    val marks = remember(byDay, repeats, state.events, primary) {
        fun color(task: Task) = task.list?.let { Color(it.color) } ?: primary
        (byDay.keys + repeats.keys + state.events.keys).associateWith { day ->
            val colors = byDay[day].orEmpty().map(::color) + repeats[day].orEmpty().map { color(it).copy(alpha = 0.45f) }
            (colors + state.events[day].orEmpty().map { Color(it.color).copy(alpha = 0.45f) }).take(3)
        }
    }

    Scaffold(
        topBar = {
            if (selection.isActive) {
                SelectionTopBar(selection, state.tasks, state.lists)
            } else {
                ScreenHeader(stringResource(R.string.calendar)) {
                    if (selected != today) TextButton({ selectedDay = today.toEpochDay() }) { Text(stringResource(R.string.today)) }
                    RoundAction(
                        if (weekOnly) Icons.Rounded.CalendarViewMonth else Icons.Rounded.CalendarViewWeek,
                        stringResource(if (weekOnly) R.string.show_month else R.string.show_week),
                        { weekOnly = !weekOnly },
                    )
                }
            }
        },
    ) { padding ->
        val expected = repeats[selected].orEmpty()
        val select: (LocalDate) -> Unit = { selectedDay = it.toEpochDay() }
        val card: @Composable () -> Unit = {
            AppCard(Modifier.padding(horizontal = 16.dp)) {
                AnimatedContent(
                    weekOnly,
                    transitionSpec = { (fadeIn(tween(220, 60)) togetherWith fadeOut(tween(120))).using(SizeTransform { _, _ -> tween(300) }) },
                    contentAlignment = Alignment.TopCenter,
                    label = "calendar",
                ) { week ->
                    val inside = Modifier.padding(start = 10.dp, end = 10.dp, top = 12.dp)
                    if (week) WeekCalendar(selected, select, inside, marks) { shownMonth = it }
                    else MonthCalendar(selected, select, inside, marks) { shownMonth = it }
                }
                FoldHandle(weekOnly) { weekOnly = !weekOnly }
            }
        }
        // On a low screen the month would leave no room for the tasks, so there it scrolls along with them.
        val pinned = byHour || LocalConfiguration.current.screenHeightDp >= 600
        val folding = remember { Folding({ weekOnly }) { weekOnly = it } }
        Column(Modifier.padding(top = padding.calculateTopPadding()).then(if (pinned) Modifier.nestedScroll(folding) else Modifier)) {
            if (pinned) card()
            val dateHeader: @Composable () -> Unit = {
                SectionHeader(DateFormats.full(context, selected), count = byDay[selected].orEmpty().size) {
                    TextButton({
                        byHour = !byHour
                        // The hours need the room.
                        weekOnly = byHour
                        selection.ids.clear()
                    }) {
                        Icon(if (byHour) Icons.Rounded.ViewAgenda else Icons.Rounded.Schedule, null, Modifier.padding(end = 6.dp).size(18.dp))
                        Text(stringResource(if (byHour) R.string.flow_list else R.string.flow))
                    }
                }
            }
            if (byHour) {
                dateHeader()
                val quickAdd = LocalQuickAdd.current
                if (state.isLoaded) DayFlow(
                    selected, byDay[selected].orEmpty(), state.completed.filter { it.dueDate == selected }, expected, events, contentPadding,
                    onOpenTask, { quickAdd.open(time = it) }, Modifier.weight(1f),
                )
                return@Column
            }
            TaskSections(
                sections = listOf(
                    TaskSection("day", null, byDay[selected].orEmpty().sortedBy(SortBy.DUE), showDate = false),
                    TaskSection(
                        "completed", R.string.completed, state.completed.filter { it.dueDate == selected },
                        showDate = false, startCollapsed = true,
                    ),
                ),
                selection = selection,
                onOpen = onOpenTask,
                modifier = Modifier.weight(1f),
                contentPadding = contentPadding,
                empty = {
                    if (state.isLoaded && expected.isEmpty() && events.isEmpty()) {
                        EmptyRow(Icons.Rounded.EventAvailable, stringResource(R.string.day_empty_title), stringResource(R.string.day_empty_text))
                    }
                },
                footer = {
                    if (expected.isNotEmpty()) {
                        item(key = "repeats") {
                            SectionHeader(stringResource(R.string.upcoming_repeats))
                            Group {
                                expected.forEach { task ->
                                    val color = task.list?.let { Color(it.color) } ?: primary
                                    SettingRow(task.title, icon = Icons.Rounded.Repeat, color = color, onClick = { onOpenTask(task.id) })
                                }
                            }
                        }
                    }
                    if (offersEvents) {
                        item(key = "offer") { EventsOffer(connectEvents, { viewModel.declineEvents() }, Modifier.padding(top = 20.dp)) }
                    }
                },
            ) {
                if (!pinned) item(key = "month") { card() }
                item(key = "date") { dateHeader() }
                if (events.isNotEmpty()) item(key = "events") { EventRows(events, selected, Modifier.animateItem().padding(bottom = 12.dp)) }
            }
        }
    }
}

/** Scrolling the tasks up folds the month into a week. Pulling them down from the top unfolds it. */
private class Folding(private val isFolded: () -> Boolean, private val fold: (Boolean) -> Unit) : NestedScrollConnection {
    private var pulled = 0f

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || isFolded() || available.y >= 0) return Offset.Zero
        pull(available.y)
        return Offset(0f, available.y)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || !isFolded() || available.y <= 0) return Offset.Zero
        pull(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        pulled = 0f
        return Velocity.Zero
    }

    private fun pull(amount: Float) {
        pulled = if (pulled * amount < 0) amount else pulled + amount
        if (pulled.absoluteValue < DISTANCE) return
        fold(pulled < 0)
        pulled = 0f
    }

    private companion object {
        const val DISTANCE = 70f
    }
}

@Composable
private fun FoldHandle(folded: Boolean, onClick: () -> Unit) = Box(
    Modifier
        .fillMaxWidth()
        .height(24.dp)
        .clickable(onClickLabel = stringResource(if (folded) R.string.show_month else R.string.show_week), onClick = onClick),
    Alignment.Center,
) { Box(Modifier.size(32.dp, 4.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape)) }
