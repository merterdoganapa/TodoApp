package com.mea.todoapp.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.mea.todoapp.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Dragging items of a LazyColumn by a handle. Items are identified by their lazy list key. */
@Stable
class ReorderState(
    private val list: LazyListState,
    private val scope: CoroutineScope,
    private val canMoveTo: (from: Any, to: Any) -> Boolean,
    private val onMove: (from: Any, to: Any) -> Unit,
    private val onDrop: () -> Unit,
) {
    var draggedKey by mutableStateOf<Any?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set

    fun start(key: Any) {
        draggedKey = key
        offset = 0f
    }

    fun drag(delta: Float) {
        offset += delta
        val visible = list.layoutInfo.visibleItemsInfo
        val dragged = visible.firstOrNull { it.key == draggedKey } ?: return
        val middle = dragged.offset + offset + dragged.size / 2
        val target = visible.firstOrNull { it.key != dragged.key && canMoveTo(dragged.key, it.key) && it.contains(middle) }
        if (target != null) {
            // The list anchors its scroll position to the first item; without this it would follow that item away.
            if (list.firstVisibleItemIndex in listOf(dragged.index, target.index)) {
                list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
            }
            onMove(dragged.key, target.key)
            val newOffset = if (target.offset > dragged.offset) target.offset + target.size - dragged.size else target.offset
            offset += dragged.offset - newOffset
        }
        val viewport = list.layoutInfo
        val top = dragged.offset + offset
        val overflow = when {
            top < viewport.viewportStartOffset -> top - viewport.viewportStartOffset
            top + dragged.size > viewport.viewportEndOffset -> top + dragged.size - viewport.viewportEndOffset
            else -> 0f
        }
        if (overflow != 0f) scope.launch { offset += list.scrollBy(overflow.coerceIn(-40f, 40f)) }
    }

    fun drop() {
        draggedKey = null
        offset = 0f
        onDrop()
    }

    private fun LazyListItemInfo.contains(y: Float) = y >= offset && y <= offset + size
}

@Composable
fun rememberReorderState(
    list: LazyListState,
    canMoveTo: (from: Any, to: Any) -> Boolean,
    onMove: (from: Any, to: Any) -> Unit,
    onDrop: () -> Unit,
): ReorderState {
    val scope = rememberCoroutineScope()
    val currentCanMove by rememberUpdatedState(canMoveTo)
    val currentMove by rememberUpdatedState(onMove)
    val currentDrop by rememberUpdatedState(onDrop)
    return remember(list) {
        ReorderState(list, scope, { from, to -> currentCanMove(from, to) }, { from, to -> currentMove(from, to) }, { currentDrop() })
    }
}

fun Modifier.reorderable(state: ReorderState, key: Any): Modifier =
    if (state.draggedKey != key) this else zIndex(1f).graphicsLayer {
        translationY = state.offset
        shadowElevation = 6.dp.toPx()
    }

@Composable
fun DragHandle(state: ReorderState, key: Any, modifier: Modifier = Modifier) = Icon(
    Icons.Rounded.DragHandle,
    stringResource(R.string.reorder),
    modifier
        .size(48.dp)
        .pointerInput(key) {
            detectDragGestures(
                onDragStart = { state.start(key) },
                onDragEnd = state::drop,
                onDragCancel = state::drop,
                onDrag = { change, amount ->
                    change.consume()
                    state.drag(amount.y)
                },
            )
        }
        .padding(12.dp),
    tint = MaterialTheme.colorScheme.outline,
)

fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    if (from < 0 || to < 0) this else toMutableList().apply { add(to, removeAt(from)) }
