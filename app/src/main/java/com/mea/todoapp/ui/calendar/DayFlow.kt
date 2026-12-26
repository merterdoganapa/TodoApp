package com.mea.todoapp.ui.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.mea.todoapp.R
import com.mea.todoapp.domain.Block
import com.mea.todoapp.domain.Event
import com.mea.todoapp.domain.MINUTES_PER_DAY
import com.mea.todoapp.domain.STEP_MINUTES
import com.mea.todoapp.domain.Stretch
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.USUAL_MINUTES
import com.mea.todoapp.domain.fitIn
import com.mea.todoapp.domain.freeStretches
import com.mea.todoapp.domain.layOut
import com.mea.todoapp.domain.minuteOfDay
import com.mea.todoapp.domain.stretch
import com.mea.todoapp.domain.toMinuteOfDay
import com.mea.todoapp.domain.workingHours
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.LocalTaskActions
import com.mea.todoapp.ui.Message
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.TaskCheckbox
import com.mea.todoapp.ui.components.readable
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.Sloth
import com.mea.todoapp.ui.theme.LocalTaskColors
import com.mea.todoapp.ui.theme.card
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val HourHeight = 92.dp
private val LabelWidth = 58.dp
private val TopSpace = 10.dp

/** Shorter tasks are drawn this long, so that their name can be read. */
private const val LEAST_MINUTES = 18
private const val LONG_BREAK = 90

/** A task on its way to another time, or to another length. */
@Stable
private class Move(val task: Task, val origin: Stretch, val resizes: Boolean, private val pxPerMinute: Float) {
    var dragged by mutableFloatStateOf(0f)
    var isDropped by mutableStateOf(false)

    val stretch: Stretch
        get() {
            val minutes = dragged / pxPerMinute
            return when {
                minutes.absoluteValue < STEP_MINUTES / 2 -> origin
                resizes -> Stretch(origin.start, (origin.end + minutes).rounded().coerceIn(origin.start + STEP_MINUTES, MINUTES_PER_DAY))
                else -> (origin.start + minutes).rounded().coerceIn(0, MINUTES_PER_DAY - STEP_MINUTES).let { Stretch(it, it + origin.minutes) }
            }
        }

    private fun Float.rounded() = (this / STEP_MINUTES).roundToInt() * STEP_MINUTES
}

/** One day by the hour. Tasks can be moved and stretched, and those without a time wait on top for a place. */
@Composable
fun DayFlow(
    day: LocalDate,
    tasks: List<Task>,
    completed: List<Task>,
    /** Turns of repeating tasks that do not exist yet. */
    expected: List<Task>,
    events: List<Event>,
    contentPadding: PaddingValues,
    onOpen: (Long) -> Unit,
    onAdd: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) = key(day) {
    val now = LocalNow.current
    val actions = LocalTaskActions.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pxPerMinute = with(density) { HourHeight.toPx() } / 60
    val isToday = day == now.toLocalDate()
    val minuteNow = now.toLocalTime().toMinuteOfDay()

    val (timed, allDay) = events.partition { it.stretch(day) != null }
    val meetings = timed.map { it to it.stretch(day)!! }
    val busy = (tasks + expected).mapNotNull { it.stretch() } + meetings.filter { !it.first.isFree }.map { it.second }
    val untimed = tasks.filter { it.dueTime == null }
    val firstShown = if (isToday) minuteNow - 60 else (busy.minOfOrNull { it.start } ?: (9 * 60)) - 30
    val scroll = rememberScrollState((firstShown.coerceAtLeast(0) * pxPerMinute).roundToInt())
    var said by remember { mutableStateOf<Placed?>(null) }
    LaunchedEffect(said) {
        if (said == null) return@LaunchedEffect
        delay(REMARK_MILLIS)
        said = null
    }

    fun place(some: List<Task>): Map<Long, Int> {
        val places = fitIn(some, busy, workingHours(now.toLocalTime().takeIf { isToday }))
        if (places.isEmpty()) {
            actions.show(Message.Text(R.string.flow_full))
        } else {
            actions.setTimes(some.filter { it.id in places }, places)
            // The first of them comes into view.
            scope.launch { scroll.animateScrollTo(((places.values.min() - 45).coerceAtLeast(0) * pxPerMinute).roundToInt()) }
        }
        return places
    }

    Column(modifier) {
        Tray(untimed, said, onPlace = { place(listOf(it)) }) {
            val places = place(untimed)
            if (places.isNotEmpty()) said = Placed(places.size, untimed.size - places.size)
        }
        AllDayEvents(allDay)
        Load(busy, tasks, isToday, minuteNow)
        Hours(day, tasks, completed, expected, meetings, minuteNow.takeIf { isToday }, scroll, contentPadding, onOpen, onAdd, Modifier.weight(1f))
    }
}

private data class Placed(val count: Int, val left: Int, val seed: Int = Random.nextInt(1_000))

private const val REMARK_MILLIS = 7_000L

/** The tasks that have a day but no time. */
@Composable
private fun Tray(tasks: List<Task>, said: Placed?, onPlace: (Task) -> Unit, onPlaceAll: () -> Unit) {
    val mascot = LocalSettings.current.mascot
    val remark = said?.takeIf { mascot }
    if (tasks.isEmpty() && remark == null) return
    Column(
        Modifier
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.card)
            .animateContentSize()
            .padding(vertical = 10.dp),
        Arrangement.spacedBy(6.dp),
    ) {
        if (remark != null) {
            Row(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Sloth(if (remark.left > 0) Mood.THINK else Mood.COOL, Modifier.size(52.dp, 60.dp))
                val lines = stringArrayResource(R.array.flow_placed)
                Text(
                    if (remark.left > 0) pluralStringResource(R.plurals.flow_left, remark.left, remark.left) else lines[remark.seed % lines.size],
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            Row(Modifier.padding(start = 16.dp, end = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Text(
                    pluralStringResource(R.plurals.flow_untimed, tasks.size, tasks.size), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                )
                FilledTonalButton(onPlaceAll, Modifier.heightIn(min = 40.dp), contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, null, Modifier.padding(end = 6.dp).size(18.dp))
                    Text(stringResource(if (mascot) R.string.flow_fit_mascot else R.string.flow_fit))
                }
            }
        }
        if (tasks.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp)) {
                tasks.forEach { task ->
                    val color = task.color()
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(color.copy(alpha = 0.14f))
                            .clickable(onClickLabel = stringResource(R.string.flow_fit)) { onPlace(task) }
                            .heightIn(min = 40.dp)
                            .padding(horizontal = 14.dp),
                        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
                    ) {
                        Text(
                            task.title, Modifier.widthIn(max = 180.dp),
                            style = MaterialTheme.typography.labelLarge, color = readable(color), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        task.durationMinutes?.let {
                            Text(DateFormats.duration(LocalContext.current, it), style = MaterialTheme.typography.labelSmall, color = readable(color).copy(alpha = 0.8f))
                        }
                    }
                }
            }
        }
    }
}

/** How full the day is. */
@Composable
private fun Load(busy: List<Stretch>, tasks: List<Task>, isToday: Boolean, now: Int) {
    val context = LocalContext.current
    val planned = tasks.sumOf { it.durationMinutes ?: USUAL_MINUTES }
    if (planned == 0) return
    val hours = Stretch(9 * 60, 21 * 60).let { if (isToday) it.copy(start = now.coerceIn(it.start, it.end)) else it }
    val free = freeStretches(busy, hours).sumOf { it.minutes }
    Text(
        stringResource(R.string.flow_load, DateFormats.duration(context, planned), DateFormats.duration(context, free)),
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
    )
}

@Composable
private fun Hours(
    day: LocalDate,
    tasks: List<Task>,
    completed: List<Task>,
    expected: List<Task>,
    events: List<Pair<Event, Stretch>>,
    now: Int?,
    scroll: ScrollState,
    contentPadding: PaddingValues,
    onOpen: (Long) -> Unit,
    onAdd: (LocalTime) -> Unit,
    modifier: Modifier,
) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val context = LocalContext.current
    val actions = LocalTaskActions.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val pxPerMinute = with(density) { HourHeight.toPx() } / 60
    val viewport = constraints.maxHeight
    val room = maxWidth - LabelWidth - 16.dp
    fun y(minute: Int) = TopSpace + HourHeight * (minute / 60f)

    var move by remember { mutableStateOf<Move?>(null) }
    // What was dropped stays where it is until the new time comes back from the database.
    LaunchedEffect(tasks) { if (move?.isDropped == true) move = null }
    LaunchedEffect(move?.stretch) { if (move?.dragged?.let { it != 0f } == true) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    // Near an edge the page moves along.
    val edge = with(density) { 72.dp.toPx() }
    val bottomEdge = viewport - edge - with(density) { contentPadding.calculateBottomPadding().toPx() } / 2
    LaunchedEffect(move) {
        val moving = move ?: return@LaunchedEffect
        while (!moving.isDropped) {
            withFrameNanos {}
            val top = moving.stretch.start * pxPerMinute - scroll.value
            val bottom = moving.stretch.end * pxPerMinute - scroll.value
            val step = when {
                moving.dragged == 0f -> 0f
                moving.dragged < 0 && top < edge && !moving.resizes -> -(edge - top).coerceAtMost(edge) / 9
                moving.dragged > 0 && bottom > bottomEdge -> (bottom - bottomEdge).coerceAtMost(edge) / 9
                else -> 0f
            }
            if (step != 0f) moving.dragged += scroll.scrollBy(step)
        }
    }
    fun drop() {
        val moving = move ?: return
        if (moving.stretch == moving.origin) {
            move = null
            return
        }
        moving.isDropped = true
        if (moving.resizes) actions.setDuration(moving.task, moving.stretch.minutes)
        else actions.setTimes(listOf(moving.task), mapOf(moving.task.id to moving.stretch.start))
    }

    val shown = tasks.map { task ->
        val moving = move?.takeIf { it.task.id == task.id } ?: return@map task
        task.copy(dueTime = minuteOfDay(moving.stretch.start), durationMinutes = moving.stretch.minutes)
    }
    val items = (shown + completed + expected.map { it.copy(id = -it.id) }).mapNotNull { task -> task.stretch()?.let { task to it } }
    val blocks = layOut(events + items, LEAST_MINUTES)

    Box(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = contentPadding.calculateBottomPadding())) {
        val line = colors.outlineVariant.copy(alpha = 0.6f)
        Box(
            Modifier
                .fillMaxWidth()
                .height(y(MINUTES_PER_DAY) + 20.dp)
                .drawBehind {
                    repeat(25) { hour ->
                        val at = y(hour * 60).toPx()
                        drawLine(line, Offset(LabelWidth.toPx(), at), Offset(size.width - 16.dp.toPx(), at), 1.dp.toPx())
                        val half = at + HourHeight.toPx() / 2
                        if (hour < 24) drawLine(
                            line.copy(alpha = 0.35f), Offset(LabelWidth.toPx(), half), Offset(size.width - 16.dp.toPx(), half), 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx())),
                        )
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { at ->
                        val minute = ((at.y - TopSpace.toPx()) / pxPerMinute).toInt() / 30 * 30
                        if (at.x > LabelWidth.toPx()) onAdd(minuteOfDay(minute.coerceIn(0, MINUTES_PER_DAY - 30)))
                    }
                },
        ) {
            repeat(24) { hour ->
                Text(
                    DateFormats.time(context, LocalTime.of(hour, 0)),
                    Modifier.offset(y = y(hour * 60) - 9.dp).width(LabelWidth - 8.dp).padding(start = 8.dp).clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1,
                )
            }
            if (LocalSettings.current.mascot && move == null) Naps(blocks, now, Modifier.padding(start = LabelWidth, end = 16.dp)) { y(it) }

            blocks.forEach { block ->
                val width = room / block.columns
                val place = Modifier
                    .offset(LabelWidth + width * block.column, y(block.stretch.start))
                    .width(width)
                    .height(HourHeight * (maxOf(block.stretch.minutes, LEAST_MINUTES) / 60f))
                when (val task = block.item) {
                    is Event -> key("event", task.id, block.stretch.start) { EventBlock(task, day, block.stretch.minutes, place) }
                    is Task -> key(task.id) {
                        BlockCard(
                            task, block, move?.task?.id == task.id, now,
                            onOpen = { onOpen(task.id.absoluteValue) },
                            onToggle = { actions.toggle(task) },
                            onMoveBy = { minutes ->
                                val start = (block.stretch.start + minutes).coerceIn(0, MINUTES_PER_DAY - STEP_MINUTES)
                                actions.setTimes(listOf(task), mapOf(task.id to start))
                            },
                            onStart = { resizes ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                move = Move(task, block.stretch, resizes, pxPerMinute)
                            },
                            onDrag = { move?.let { moving -> moving.dragged += it } },
                            onDrop = ::drop,
                            onCancel = { move = null },
                            place,
                        )
                    }
                }
            }
            if (now != null) NowLine(Modifier.offset(y = y(now) - 5.dp))
        }
    }
}

@Composable
private fun NowLine(modifier: Modifier) {
    val color = MaterialTheme.colorScheme.error
    Row(modifier.zIndex(2f).fillMaxWidth().padding(start = LabelWidth - 5.dp, end = 16.dp).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Box(Modifier.weight(1f).height(2.dp).background(color))
    }
}

/** Long breaks between tasks do not stay unnoticed. */
@Composable
private fun Naps(blocks: List<Block>, now: Int?, modifier: Modifier, y: (Int) -> androidx.compose.ui.unit.Dp) {
    if (blocks.size < 2) return
    val stretches = blocks.map { it.stretch }
    val within = Stretch(maxOf(stretches.minOf { it.start }, now ?: 0), stretches.maxOf { it.end })
    if (within.minutes <= 0) return
    val longest = freeStretches(stretches, within, LONG_BREAK).sortedByDescending { it.minutes }.take(2)
    val lines = stringArrayResource(R.array.flow_nap)
    longest.forEachIndexed { index, free ->
        key(free) {
            Row(
                modifier.offset(y = y(free.start)).height(y(free.end) - y(free.start)).fillMaxWidth().padding(horizontal = 12.dp),
                Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
            ) {
                Sloth(Mood.ASLEEP, Modifier.size(70.dp, 80.dp))
                Text(
                    lines[(free.start / STEP_MINUTES + index) % lines.size].format(DateFormats.duration(LocalContext.current, free.minutes)),
                    Modifier.widthIn(max = 190.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BlockCard(
    task: Task,
    block: Block,
    isMoving: Boolean,
    now: Int?,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onMoveBy: (Int) -> Unit,
    onStart: (resizes: Boolean) -> Unit,
    onDrag: (Float) -> Unit,
    onDrop: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val color = task.color()
    val isExpected = task.id < 0
    val canMove = !isExpected && !task.isCompleted
    val start by rememberUpdatedState(onStart)
    val drag by rememberUpdatedState(onDrag)
    val drop by rememberUpdatedState(onDrop)
    val cancel by rememberUpdatedState(onCancel)
    val elevation by animateDpAsState(if (isMoving) 10.dp else 0.dp, label = "lift")
    val strength by animateColorAsState(color.copy(alpha = if (isMoving) 0.34f else 0.18f), if (isMoving) snap() else spring(), label = "strength")
    val time = DateFormats.timeRange(context, minuteOfDay(block.stretch.start), block.stretch.minutes)
    val height = block.stretch.minutes
    val shape = RoundedCornerShape(12.dp)
    val earlier = stringResource(R.string.flow_earlier)
    val later = stringResource(R.string.flow_later)

    Box(
        modifier
            .zIndex(if (isMoving) 3f else 1f)
            .padding(end = 3.dp, bottom = 2.dp)
            .shadow(elevation, shape)
            .clip(shape)
            .background((if (isExpected || task.isCompleted) strength.copy(alpha = 0.09f) else strength).compositeOver(MaterialTheme.colorScheme.card))
            .clickable(onClick = onOpen)
            .semantics {
                stateDescription = time
                if (canMove) customActions = listOf(
                    CustomAccessibilityAction(earlier) { onMoveBy(-STEP_MINUTES); true },
                    CustomAccessibilityAction(later) { onMoveBy(STEP_MINUTES); true },
                )
            }
            .then(
                if (!canMove) Modifier else Modifier.pointerInput(task.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { start(false) },
                        onDragEnd = { drop() },
                        onDragCancel = { cancel() },
                    ) { change, amount ->
                        change.consume()
                        drag(amount.y)
                    }
                },
            ),
    ) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(color.copy(alpha = if (isExpected || task.isCompleted) 0.4f else 1f)))
            val hasCheckbox = !isExpected && height >= USUAL_MINUTES && block.columns <= 2
            if (hasCheckbox) {
                Box(Modifier.height(44.dp), Alignment.Center) {
                    TaskCheckbox(task.isCompleted, LocalTaskColors.current.of(task.priority), task.priority.ordinal > 0, task.title, onToggle, Modifier.width(42.dp))
                }
            }
            Column(
                Modifier.weight(1f).padding(start = if (hasCheckbox) 0.dp else 10.dp, end = 8.dp, top = if (height < USUAL_MINUTES) 2.dp else 6.dp),
                if (height < USUAL_MINUTES) Arrangement.Center else Arrangement.Top,
            ) {
                val quiet = isExpected || task.isCompleted
                Text(
                    task.title,
                    style = if (height < USUAL_MINUTES) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (quiet) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                    maxLines = if (height >= 60) 2 else 1, overflow = TextOverflow.Ellipsis,
                )
                if (height >= USUAL_MINUTES) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isExpected) Icon(Icons.Rounded.Repeat, null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        val isLate = now != null && !quiet && block.stretch.start < now
                        Text(
                            time, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                            color = if (isLate) LocalTaskColors.current.overdue else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        // Dragging the lower edge makes the task longer or shorter.
        if (canMove && height >= USUAL_MINUTES) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .size(56.dp, 16.dp)
                    .pointerInput(task.id) {
                        detectDragGestures(
                            onDragStart = { start(true) },
                            onDragEnd = { drop() },
                            onDragCancel = { cancel() },
                        ) { change, amount ->
                            change.consume()
                            drag(amount.y)
                        }
                    }
                    .padding(bottom = 4.dp),
                Alignment.BottomCenter,
            ) { Box(Modifier.size(24.dp, 3.dp).background(color.copy(alpha = 0.55f), CircleShape)) }
        }
        AnimatedVisibility(isMoving, Modifier.align(Alignment.TopEnd)) {
            Text(
                if (height >= USUAL_MINUTES) DateFormats.duration(context, block.stretch.minutes) else time,
                Modifier.padding(6.dp).background(color, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall, color = Color.White,
            )
        }
    }
}

@Composable
private fun Task.color(): Color = list?.let { Color(it.color) } ?: MaterialTheme.colorScheme.primary
