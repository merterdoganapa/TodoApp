package com.mea.todoapp.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mea.todoapp.R
import com.mea.todoapp.domain.Priority
import com.mea.todoapp.domain.SortBy
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.domain.sortedBy
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalTaskActions
import com.mea.todoapp.ui.theme.LocalTaskColors
import com.mea.todoapp.ui.theme.card
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Stable
class Selection {
    val ids = mutableStateSetOf<Long>()
    val isActive: Boolean get() = ids.isNotEmpty()

    fun toggle(id: Long) {
        if (!ids.remove(id)) ids.add(id)
    }
}

@Composable
fun rememberSelection(): Selection {
    val selection = remember { Selection() }
    BackHandler(selection.isActive) { selection.ids.clear() }
    return selection
}

data class TaskSection(
    val key: String,
    val title: Int? = null,
    val tasks: List<Task>,
    val showDate: Boolean = true,
    val startCollapsed: Boolean = false,
    /** Used instead of [title] for a name that was typed. */
    val name: String? = null,
    /** Keeps its heading even without tasks. */
    val showEmpty: Boolean = false,
    val canReorder: Boolean = false,
    val action: @Composable (() -> Unit)? = null,
)

/**
 * The task list used everywhere: sections, swiping, selecting, and dragging within the sections that allow it,
 * after which [onReorder] gets the new order of that section.
 */
@Composable
fun TaskSections(
    sections: List<TaskSection>,
    selection: Selection,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    listState: LazyListState = rememberLazyListState(),
    showList: Boolean = true,
    onReorder: ((List<Long>) -> Unit)? = null,
    empty: @Composable () -> Unit = {},
    footer: LazyListScope.() -> Unit = {},
    header: LazyListScope.() -> Unit = {},
) {
    val actions = LocalTaskActions.current
    var collapsed by rememberSaveable { mutableStateOf(sections.filter { it.startCollapsed }.map { it.key }.toSet()) }
    var knownSections by rememberSaveable { mutableStateOf(sections.map { it.key }.toSet()) }
    LaunchedEffect(sections) {
        val new = sections.filter { it.key !in knownSections }
        knownSections = knownSections + new.map { it.key }
        collapsed = collapsed + new.filter { it.startCollapsed }.map { it.key }
    }
    var reschedule by remember { mutableStateOf<Task?>(null) }

    val stored = sections.map { it.tasks }
    // The section that is being rearranged, and how it looks by now.
    var order by remember { mutableStateOf<Pair<String, List<Task>>?>(null) }
    LaunchedEffect(stored) { order = null }
    fun tasksIn(section: TaskSection) = order?.takeIf { it.first == section.key }?.second ?: section.tasks
    fun sectionOf(task: Any) = sections.firstOrNull { section -> section.canReorder && section.tasks.any { it.id == task } }
    val reorder = rememberReorderState(
        list = listState,
        canMoveTo = { from, to -> sectionOf(from).let { it != null && it.key == sectionOf(to)?.key } },
        onMove = { from, to ->
            sectionOf(from)?.let { section ->
                val tasks = tasksIn(section)
                order = section.key to tasks.moved(tasks.indexOfFirst { it.id == from }, tasks.indexOfFirst { it.id == to })
            }
        },
        onDrop = { order?.let { (_, tasks) -> onReorder?.invoke(tasks.map { it.id }) } },
    )

    LazyColumn(modifier.fillMaxSize(), listState, contentPadding) {
        header()
        val shown = sections.filter { it.tasks.isNotEmpty() || it.showEmpty }
        if (shown.isEmpty()) item(key = "empty") { empty() }
        shown.forEach { section ->
            val isOpen = section.key !in collapsed
            if (section.title != null || section.name != null) {
                item(key = "header:${section.key}") {
                    SectionHeader(
                        section.name ?: stringResource(section.title!!),
                        Modifier.animateItem().clickable(interactionSource = null, indication = null) {
                            collapsed = if (isOpen) collapsed + section.key else collapsed - section.key
                        },
                        section.tasks.size,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            section.action?.invoke()
                            val turn by animateFloatAsState(if (isOpen) 180f else 0f, label = "turn")
                            Icon(
                                Icons.Rounded.ExpandMore,
                                stringResource(if (isOpen) R.string.collapse else R.string.expand),
                                Modifier.padding(12.dp).rotate(turn),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (isOpen) {
                val canReorder = onReorder != null && section.canReorder && !selection.isActive
                val tasks = tasksIn(section)
                itemsIndexed(tasks, key = { _, task -> task.id }, contentType = { _, _ -> "task" }) { position, task ->
                    val dragging = reorder.draggedKey == task.id
                    SwipeableTask(
                        enabled = !selection.isActive && !dragging,
                        isCompleted = task.isCompleted,
                        onComplete = { actions.toggle(task) },
                        onReschedule = { reschedule = task },
                        shape = groupShape(dragging || position == 0, dragging || position == tasks.lastIndex),
                        modifier = Modifier.reorderable(reorder, task.id).then(if (dragging) Modifier else Modifier.animateItem()),
                    ) {
                        TaskRow(
                            task = task,
                            onToggle = { if (selection.isActive) selection.toggle(task.id) else actions.toggle(task) },
                            onClick = { if (selection.isActive) selection.toggle(task.id) else onOpen(task.id) },
                            onLongClick = { selection.toggle(task.id) },
                            selected = task.id in selection.ids,
                            showList = showList,
                            showDate = section.showDate,
                            trailing = if (canReorder) {
                                { DragHandle(reorder, task.id) }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }
        footer()
    }

    reschedule?.let { task ->
        RescheduleSheet(task.dueDate, { actions.reschedule(listOf(task), it) }, { reschedule = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTask(
    enabled: Boolean,
    isCompleted: Boolean,
    onComplete: () -> Unit,
    onReschedule: () -> Unit,
    shape: Shape,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val state = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = state,
        modifier = modifier.padding(horizontal = 16.dp).padding(bottom = GroupGap).clip(shape),
        gesturesEnabled = enabled,
        enableDismissFromEndToStart = !isCompleted,
        onDismiss = { direction ->
            if (direction == SwipeToDismissBoxValue.StartToEnd) onComplete() else onReschedule()
            // The row itself leaves when the data changes; until then it belongs back in place.
            scope.launch { state.reset() }
        },
        backgroundContent = {
            val completing = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            if (state.dismissDirection != SwipeToDismissBoxValue.Settled) {
                val colors = MaterialTheme.colorScheme
                Row(
                    Modifier.fillMaxSize().background(if (completing) colors.primary else colors.tertiary, shape).padding(horizontal = 24.dp),
                    if (completing) Arrangement.Start else Arrangement.End,
                    Alignment.CenterVertically,
                ) {
                    Icon(
                        when {
                            !completing -> Icons.Rounded.CalendarMonth
                            isCompleted -> Icons.Rounded.Refresh
                            else -> Icons.Rounded.Check
                        },
                        null,
                        tint = if (completing) colors.onPrimary else colors.onTertiary,
                    )
                }
            }
        },
    ) {
        Box(Modifier.clip(shape)) { content() }
    }
}

/** Moves tasks to another day without opening them. */
@Composable
fun RescheduleSheet(current: LocalDate?, onPick: (LocalDate?) -> Unit, onDismiss: () -> Unit) {
    val today = LocalNow.current.toLocalDate()
    val context = androidx.compose.ui.platform.LocalContext.current
    fun pick(date: LocalDate?) {
        onPick(date)
        onDismiss()
    }
    AppSheet(onDismiss) {
        LazyColumn {
            item { SheetTitle(stringResource(R.string.reschedule)) }
            items(quickDates(today) + QuickDate(R.string.no_date, null)) { quick ->
                ChoiceRow(stringResource(quick.label), quick.date == current, { pick(quick.date) }, leading = {
                    Text(
                        quick.date?.let { DateFormats.weekday(context, it.dayOfWeek, java.time.format.TextStyle.SHORT_STANDALONE) } ?: "–",
                        Modifier.background(MaterialTheme.colorScheme.card, MaterialTheme.shapes.small).width(52.dp).padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                    )
                })
            }
            item { AppCard(Modifier.padding(16.dp)) { MonthCalendar(current, ::pick, Modifier.padding(12.dp)) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(selection: Selection, tasks: List<Task>, lists: List<TaskList>) {
    val actions = LocalTaskActions.current
    val chosen = tasks.filter { it.id in selection.ids }
    var rescheduling by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var choosingPriority by remember { mutableStateOf(false) }
    fun run(action: (List<Task>) -> Unit) {
        action(chosen)
        selection.ids.clear()
    }

    TopAppBar(
        title = { Text(chosen.size.toString(), style = MaterialTheme.typography.headlineSmall) },
        navigationIcon = {
            RoundAction(Icons.Rounded.Close, stringResource(R.string.cancel), { selection.ids.clear() }, Modifier.padding(start = 8.dp))
        },
        actions = {
            IconButton({ run { actions.complete(it) } }) { Icon(Icons.Rounded.Check, stringResource(R.string.complete)) }
            IconButton({ rescheduling = true }) { Icon(Icons.Rounded.CalendarMonth, stringResource(R.string.reschedule)) }
            IconButton({ moving = true }) { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, stringResource(R.string.move_to_list)) }
            Box {
                IconButton({ choosingPriority = true }) { Icon(Icons.Rounded.Flag, stringResource(R.string.priority)) }
                PriorityMenu(choosingPriority, { choosingPriority = false }) { priority ->
                    run { actions.setPriority(it, priority) }
                }
            }
            IconButton({ run { actions.trash(it) } }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete)) }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    )
    if (rescheduling) RescheduleSheet(null, { date -> run { actions.reschedule(it, date) } }, { rescheduling = false })
    if (moving) ListPickerSheet(lists, -1, { list -> run { actions.move(it, list?.id) } }, { moving = false })
}

@Composable
fun PriorityMenu(expanded: Boolean, onDismiss: () -> Unit, onSelect: (Priority) -> Unit) = AppMenu(expanded, onDismiss) {
    Priority.entries.reversed().forEach { priority ->
        DropdownMenuItem(
            text = { Text(stringResource(priority.label)) },
            leadingIcon = { Icon(Icons.Rounded.Flag, null, tint = LocalTaskColors.current.of(priority)) },
            onClick = {
                onSelect(priority)
                onDismiss()
            },
        )
    }
}

val Priority.label: Int
    get() = when (this) {
        Priority.NONE -> R.string.priority_none
        Priority.LOW -> R.string.priority_low
        Priority.MEDIUM -> R.string.priority_medium
        Priority.HIGH -> R.string.priority_high
    }

val SortBy.label: Int
    get() = when (this) {
        SortBy.MANUAL -> R.string.sort_manual
        SortBy.DUE -> R.string.sort_due
        SortBy.PRIORITY -> R.string.sort_priority
        SortBy.TITLE -> R.string.sort_title
        SortBy.CREATED -> R.string.sort_created
    }

/** Splits already sorted tasks under headings that fit the sort order. */
fun List<Task>.toSections(sort: SortBy, now: LocalDateTime): List<TaskSection> {
    val today = now.toLocalDate()
    return when (sort) {
        SortBy.DUE -> groupBy { task ->
            val due = task.dueDate
            when {
                due == null -> R.string.no_date
                due < today -> R.string.overdue
                due == today -> R.string.today
                due == today.plusDays(1) -> R.string.tomorrow
                due < today.plusDays(7) -> R.string.next_seven_days
                else -> R.string.later
            }
        }.toList().sortedBy { DUE_ORDER.indexOf(it.first) }
        SortBy.PRIORITY -> groupBy { it.priority }.toList().sortedByDescending { it.first }.map { it.first.label to it.second }
        else -> listOf(null to this)
    }.map { (title, tasks) -> TaskSection(key = title?.toString() ?: "all", title = title, tasks = tasks, canReorder = sort == SortBy.MANUAL) }
}

private val DUE_ORDER = listOf(
    R.string.overdue, R.string.today, R.string.tomorrow, R.string.next_seven_days, R.string.later, R.string.no_date,
)

@Composable
fun RowScope.SortMenu(current: SortBy, onSelect: (SortBy) -> Unit, icon: @Composable () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilledIconButton({ open = true }, Modifier.size(48.dp).padding(2.dp), colors = IconButtonDefaults.filledIconButtonColors(MaterialTheme.colorScheme.card, MaterialTheme.colorScheme.onSurface)) { icon() }
        AppMenu(open, { open = false }) {
            SortBy.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.label)) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Check, null, tint = if (option == current) MaterialTheme.colorScheme.primary else Color.Transparent)
                    },
                    onClick = {
                        onSelect(option)
                        open = false
                    },
                )
            }
        }
    }
}
