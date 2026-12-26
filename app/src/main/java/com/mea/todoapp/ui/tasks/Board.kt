package com.mea.todoapp.ui.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.mea.todoapp.R
import com.mea.todoapp.domain.ListSection
import com.mea.todoapp.domain.Task
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.LocalTaskActions
import com.mea.todoapp.ui.components.CountPill
import com.mea.todoapp.ui.components.TaskRow
import com.mea.todoapp.ui.theme.card
import com.mea.todoapp.ui.theme.tray
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException

private val HeaderHeight = 52.dp
private val Inset = 8.dp
private const val DONE = "done"
private const val NEW = "new"

private data class BoardColumn(val key: String, val name: String, val tasks: List<Task>, val section: ListSection? = null)

/** A card on its way to another place. */
@Stable
private class CardDrag(val task: Task, val from: String, val size: IntSize, val grab: Offset, val start: Offset, index: Int) {
    var finger by mutableStateOf(start)
    var column by mutableStateOf(from)
    var index by mutableIntStateOf(index)
}

/** Where a card was dropped, until the database says the same. */
private class Dropped(val task: Task, val column: String, val tasks: List<Task>)

/** The place that is kept free for the card. */
private object Gap

/** A list as columns next to each other: one per section and one for what is done. Cards are dragged after a long press. */
@Composable
fun Board(
    sections: List<ListSection>,
    tasks: List<Task>,
    completed: List<Task>,
    row: LazyListState,
    contentPadding: PaddingValues,
    onOpen: (Long) -> Unit,
    onAdd: (ListSection?) -> Unit,
    onAddSection: () -> Unit,
    onAddUsualSections: () -> Unit,
    modifier: Modifier = Modifier,
    menu: @Composable (ListSection) -> Unit,
) = BoxWithConstraints(modifier.fillMaxSize()) {
    val actions = LocalTaskActions.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val width = minOf(maxWidth * 0.8f, 330.dp)
    val nowhere = stringResource(R.string.no_section)
    val done = stringResource(R.string.completed)
    val columns = remember(sections, tasks, completed, nowhere, done) {
        val known = sections.map { it.id }.toSet()
        val loose = tasks.filter { it.sectionId !in known }
        buildList {
            if (loose.isNotEmpty() || sections.isEmpty()) add(BoardColumn("0", nowhere, loose))
            sections.forEach { section -> add(BoardColumn("${section.id}", section.name, tasks.filter { it.sectionId == section.id }, section)) }
            add(BoardColumn(DONE, done, completed))
        }
    }
    val lists = remember { mutableMapOf<String, LazyListState>() }
    var drag by remember { mutableStateOf<CardDrag?>(null) }
    var dropped by remember { mutableStateOf<Dropped?>(null) }
    LaunchedEffect(columns) { dropped = null }

    val top = with(density) { HeaderHeight.toPx() }
    val inset = with(density) { Inset.toPx() }

    fun tasksIn(column: BoardColumn): List<Task> {
        val last = dropped ?: return column.tasks
        return if (last.column == column.key) last.tasks else column.tasks.filter { it.id != last.task.id }
    }

    fun columnAt(x: Float) = row.layoutInfo.let { info -> info.visibleItemsInfo.firstOrNull { x >= it.offset - info.viewportStartOffset && x < it.offset - info.viewportStartOffset + it.size } }

    fun pickUp(at: Offset): Boolean {
        val place = columnAt(at.x) ?: return false
        val column = columns.firstOrNull { it.key == place.key } ?: return false
        val info = lists[column.key]?.layoutInfo ?: return false
        val y = at.y - top + info.viewportStartOffset
        val card = info.visibleItemsInfo.firstOrNull { it.key is Long && y >= it.offset && y <= it.offset + it.size } ?: return false
        val shown = tasksIn(column)
        val index = shown.indexOfFirst { it.id == card.key }
        if (index < 0) return false
        val left = place.offset - row.layoutInfo.viewportStartOffset + inset
        drag = CardDrag(
            shown[index], column.key, IntSize((place.size - 2 * inset).roundToInt(), card.size), Offset(at.x - left, y - card.offset), at, index,
        )
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        return true
    }

    /** Finds the place under the card. */
    fun aim() {
        val moving = drag ?: return
        val column = columns.firstOrNull { it.key == columnAt(moving.finger.x)?.key } ?: return
        val others = tasksIn(column).filter { it.id != moving.task.id }
        val info = lists[column.key]?.layoutInfo ?: return
        val middle = moving.finger.y - moving.grab.y + moving.size.height / 2f - top + info.viewportStartOffset
        val cards = info.visibleItemsInfo.filter { it.key is Long }
        val above = cards.lastOrNull { it.offset + it.size / 2 < middle }
        val index = when {
            column.key == DONE || others.isEmpty() -> 0
            above != null -> others.indexOfFirst { it.id == above.key } + 1
            else -> others.indexOfFirst { it.id == cards.firstOrNull()?.key }.coerceAtLeast(0)
        }
        if (column.key != moving.column || index != moving.index) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        moving.column = column.key
        moving.index = index
    }

    fun put(task: Task, from: String, to: BoardColumn, index: Int) {
        if (to.key == DONE) {
            if (!task.isCompleted) actions.complete(listOf(task))
            return
        }
        val before = tasksIn(to)
        val after = before.filter { it.id != task.id }.toMutableList().apply { add(index.coerceIn(0, size), task) }
        if (from == to.key && after.map { it.id } == before.map { it.id }) return
        dropped = Dropped(task, to.key, after)
        actions.place(task, to.section?.id, after.map { it.id })
    }

    fun drop(isPlaced: Boolean) {
        val moving = drag ?: return
        drag = null
        if (isPlaced) columns.firstOrNull { it.key == moving.column }?.let { put(moving.task, moving.from, it, moving.index) }
    }

    // Near an edge the board moves along, but only in the direction in which the card is going.
    val height = constraints.maxHeight
    val boardWidth = constraints.maxWidth
    val edge = with(density) { 56.dp.toPx() }
    val bottom = height - with(density) { contentPadding.calculateBottomPadding().toPx() }
    LaunchedEffect(drag) {
        val moving = drag ?: return@LaunchedEffect
        while (true) {
            withFrameNanos {}
            val at = moving.finger
            val sideways = when {
                at.x < edge && at.x < moving.start.x -> at.x - edge
                at.x > boardWidth - edge && at.x > moving.start.x -> at.x - boardWidth + edge
                else -> 0f
            }
            if (sideways != 0f) row.scrollBy(sideways / 5)
            val upright = when {
                at.y < top + edge && at.y < moving.start.y -> at.y - top - edge
                at.y > bottom - edge && at.y > moving.start.y -> at.y - bottom + edge
                else -> 0f
            }
            if (upright != 0f) lists[moving.column]?.scrollBy(upright / 6)
            if (sideways != 0f || upright != 0f) aim()
        }
    }

    val pick by rememberUpdatedState(::pickUp)
    val follow by rememberUpdatedState(::aim)
    val release by rememberUpdatedState(::drop)
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectCardDrag({ pick(it) }, { amount ->
                drag?.let { it.finger += amount }
                follow()
            }, { release(it) })
        },
    ) {
        LazyRow(
            Modifier.fillMaxSize(), row, PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            flingBehavior = rememberSnapFlingBehavior(row, SnapPosition.Start),
        ) {
            items(columns, { it.key }, { "column" }) { column ->
                val list = lists.getOrPut(column.key) { LazyListState() }
                val moving = drag
                val cards = tasksIn(column).filter { it.id != moving?.task?.id }
                val content: List<Any> = if (moving?.column != column.key) cards else cards.toMutableList<Any>().apply { add(moving.index.coerceIn(0, size), Gap) }
                ColumnFrame(
                    column, cards.size, isTarget = moving?.column == column.key,
                    Modifier.width(width).padding(bottom = contentPadding.calculateBottomPadding()),
                    menu = { column.section?.let { menu(it) } },
                ) {
                    LazyColumn(
                        Modifier.weight(1f, fill = false).fillMaxWidth(), list, PaddingValues(start = Inset, end = Inset, bottom = Inset),
                        verticalArrangement = Arrangement.spacedBy(Inset),
                    ) {
                        items(content, { if (it is Task) it.id else "gap" }, { if (it is Task) "card" else "gap" }) { item ->
                            if (item !is Task) {
                                GapCard(with(density) { (moving?.size?.height ?: 0).toDp() })
                                return@items
                            }
                            val others = columns.filter { it.key != column.key }.map { target ->
                                CustomAccessibilityAction(stringResource(R.string.move_to_section, target.name)) {
                                    put(item, column.key, target, 0)
                                    true
                                }
                            }
                            TaskRow(
                                item, { actions.toggle(item) }, { if (drag == null) onOpen(item.id) },
                                Modifier.animateItem().clip(MaterialTheme.shapes.medium).semantics { customActions = others },
                                showList = false,
                            )
                        }
                        if (content.isEmpty()) item(key = "empty") { EmptyColumn(column.key == DONE) }
                        if (column.key != DONE) item(key = "add") { AddCard { onAdd(column.section) } }
                    }
                }
            }
            item(NEW) { NewColumn(sections.isEmpty(), Modifier.width(width), onAddSection, onAddUsualSections) }
        }
        drag?.let { moving ->
            Box(
                Modifier
                    .zIndex(2f)
                    .offset { (moving.finger - moving.grab).let { IntOffset(it.x.roundToInt(), it.y.roundToInt()) } }
                    .width(with(density) { moving.size.width.toDp() })
                    .graphicsLayer {
                        rotationZ = 2.5f
                        scaleX = 1.03f
                        scaleY = 1.03f
                        shadowElevation = 12.dp.toPx()
                        shape = CardShape
                        clip = true
                    },
            ) { TaskRow(moving.task, {}, {}, showList = false) }
        }
    }
}

private val CardShape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)

/**
 * Long presses anywhere on the board. After that, moves are taken before anything on the board sees them,
 * or else the columns would scroll away under the card.
 */
private suspend fun PointerInputScope.detectCardDrag(onStart: (Offset) -> Boolean, onDrag: (Offset) -> Unit, onEnd: (isPlaced: Boolean) -> Unit) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
    if (!onStart(press.position)) return@awaitEachGesture
    try {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == press.id }
            if (change != null && change.pressed) onDrag(change.positionChange())
            event.changes.forEach { it.consume() }
            if (change == null || !change.pressed) {
                onEnd(change != null)
                break
            }
        }
    } catch (e: CancellationException) {
        onEnd(false)
        throw e
    }
}

@Composable
private fun ColumnFrame(
    column: BoardColumn,
    count: Int,
    isTarget: Boolean,
    modifier: Modifier,
    menu: @Composable () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(if (isTarget) colors.primaryContainer.copy(alpha = 0.6f) else colors.tray),
        ) {
            Row(Modifier.height(HeaderHeight).padding(start = 16.dp, end = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Text(
                        column.name, Modifier.weight(1f, fill = false).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    CountPill(count)
                }
                menu()
            }
            content()
        }
    }
}

@Composable
private fun GapCard(height: androidx.compose.ui.unit.Dp) = Box(
    Modifier
        .fillMaxWidth()
        .height(height)
        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f), CardShape)
        .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CardShape),
)

@Composable
private fun EmptyColumn(isDone: Boolean) {
    val lines = stringArrayResource(if (isDone) R.array.board_done_empty else R.array.board_empty)
    Text(
        // Without the mascot only the plain words are left.
        if (LocalSettings.current.mascot) lines[0] else lines[1],
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun AddCard(onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).heightIn(min = 46.dp).padding(horizontal = 12.dp),
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
) {
    Icon(Icons.Rounded.Add, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
    Text(stringResource(R.string.add_task), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

/** Ends the board with a way to make it wider. */
@Composable
private fun NewColumn(isFirst: Boolean, modifier: Modifier, onAdd: () -> Unit, onAddUsual: () -> Unit) = Column(
    modifier
        .clip(MaterialTheme.shapes.large)
        .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
        .padding(12.dp),
) {
    if (isFirst) {
        Text(
            stringResource(R.string.board_hint), Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onAddUsual) { Text(stringArrayResource(R.array.usual_sections).joinToString(" · ")) }
    }
    TextButton(onAdd) {
        Icon(Icons.Rounded.Add, null, Modifier.padding(end = 6.dp).size(20.dp))
        Text(stringResource(R.string.add_section))
    }
}
