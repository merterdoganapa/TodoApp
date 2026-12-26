package com.mea.todoapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mea.todoapp.R
import com.mea.todoapp.domain.Task
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.mascot.sparks
import com.mea.todoapp.ui.theme.LocalTaskColors
import com.mea.todoapp.ui.theme.card
import java.time.LocalDateTime
import kotlin.math.absoluteValue

@Composable
fun TaskRow(
    task: Task,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
    showList: Boolean = true,
    /** Off for lists that are all about one day, where the date would repeat on every row. */
    showDate: Boolean = true,
    trailing: @Composable (() -> Unit)? = null,
) {
    // Shows the new state at once; the repository catches up a moment later.
    var checked by remember(task.id, task.isCompleted) { mutableStateOf(task.isCompleted) }
    val haptics = LocalHapticFeedback.current
    val background by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.card, label = "selection",
    )
    Row(
        modifier
            .fillMaxWidth()
            .background(background)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .heightIn(min = 60.dp)
            .padding(start = 6.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TaskCheckbox(
            checked = checked,
            color = LocalTaskColors.current.of(task.priority),
            filled = task.priority.ordinal > 0,
            label = task.title,
            onToggle = {
                if (checked == task.isCompleted) {
                    checked = !checked
                    haptics.performHapticFeedback(if (checked) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    onToggle()
                }
            },
        )
        Column(Modifier.weight(1f).padding(vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                task.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (checked) TextDecoration.LineThrough else null,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            TaskMeta(task, showList, showDate)
        }
        if (task.isPinned) {
            Icon(
                Icons.Rounded.PushPin,
                stringResource(R.string.pinned),
                Modifier.padding(start = 8.dp).size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun TaskMeta(task: Task, showList: Boolean, showDate: Boolean) {
    val context = LocalContext.current
    val now = LocalNow.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val due = task.dueDate?.let { date ->
        if (showDate) DateFormats.dateTime(context, date, task.dueTime, now.toLocalDate())
        else task.dueTime?.let { time -> task.durationMinutes?.let { DateFormats.timeRange(context, time, it) } ?: DateFormats.time(context, time) }
    }
    // Where the time shows as a range, it says how long already.
    val duration = task.durationMinutes?.takeIf { showDate || task.dueTime == null }
    val hasMeta = due != null || task.recurrence != null || task.subtasks.isNotEmpty() || task.notes.isNotBlank() ||
        task.tags.isNotEmpty() || task.reminders.isNotEmpty() || duration != null || (showList && task.list != null)
    if (!hasMeta) return

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (due != null) {
            val color = if (task.isCompleted) muted else dueColor(task, now)
            MetaPill(due, color, if (task.dueTime != null) Icons.Rounded.Schedule else Icons.Rounded.CalendarToday)
        }
        if (duration != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                MetaIcon(Icons.Rounded.HourglassEmpty, stringResource(R.string.duration))
                MetaText(DateFormats.duration(context, duration), muted)
            }
        }
        if (task.recurrence != null) MetaIcon(Icons.Rounded.Repeat, stringResource(R.string.repeats))
        if (task.reminders.isNotEmpty() && !task.isCompleted) {
            MetaIcon(Icons.Rounded.Notifications, stringResource(R.string.has_reminder))
        }
        if (task.subtasks.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                MetaIcon(Icons.Rounded.Checklist, stringResource(R.string.subtasks))
                MetaText("${task.doneSubtasks}/${task.subtasks.size}", muted)
            }
        }
        if (task.notes.isNotBlank()) MetaIcon(Icons.AutoMirrored.Rounded.Notes, stringResource(R.string.has_notes))
        if (showList && task.list != null) MetaText("${task.list.emoji} ${task.list.name}", muted)
        task.tags.forEach { MetaText("#${it.name}", readable(Color(it.color))) }
    }
}

/** Red when late, green for today, and quiet for later. */
@Composable
fun dueColor(task: Task, now: LocalDateTime): Color = when {
    task.isOverdue(now) -> LocalTaskColors.current.overdue
    task.dueDate == now.toLocalDate() -> LocalTaskColors.current.today
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun MetaPill(text: String, color: Color, icon: ImageVector) = Row(
    Modifier.background(color.copy(alpha = 0.12f), CircleShape).padding(start = 7.dp, end = 9.dp, top = 2.dp, bottom = 2.dp),
    Arrangement.spacedBy(4.dp),
    Alignment.CenterVertically,
) {
    Icon(icon, null, Modifier.size(13.dp), tint = color)
    Text(text, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun MetaText(text: String, color: Color) = Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = color,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun MetaIcon(icon: ImageVector, description: String) = Icon(
    icon, description, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
fun TaskCheckbox(
    checked: Boolean,
    color: Color,
    filled: Boolean,
    label: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    square: Boolean = false,
) {
    // Overshoots a little, so that checking something off feels good.
    val progress by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "check")
    val mark = MaterialTheme.colorScheme.card
    val shape = if (square) RoundedCornerShape(8.dp) else CircleShape
    val haptics = LocalHapticFeedback.current
    Box(
        modifier
            .sparks(checked, color)
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(checked, role = Role.Checkbox, onValueChange = {
                if (it) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onToggle()
            })
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(24.dp).clip(shape).background(color.copy(alpha = if (filled) 0.16f else 0f)))
        Canvas(Modifier.size(24.dp).scale(1f + 0.2f * (progress - if (checked) 1f else 0f).absoluteValue.coerceAtMost(0.5f))) {
            val stroke = 2.2f.dp.toPx()
            val corner = if (square) 8.dp.toPx() else size.minDimension / 2
            val radius = CornerRadius(corner - stroke / 2)
            drawRoundRect(
                color, Offset(stroke / 2, stroke / 2),
                Size(size.width - stroke, size.height - stroke), radius, Stroke(stroke),
            )
            if (progress > 0f) {
                val half = size.width / 2 * progress
                drawRoundRect(
                    color, Offset(center.x - half, center.y - half),
                    Size(half * 2, half * 2),
                    CornerRadius(corner * progress),
                )
                val path = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.52f)
                    lineTo(size.width * 0.44f, size.height * 0.67f)
                    lineTo(size.width * 0.72f, size.height * 0.35f)
                }
                drawPath(path, mark.copy(alpha = progress.coerceIn(0f, 1f)), style = Stroke(stroke * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** User-picked colors are mid-tone; nudge them towards the text color so small text stays legible. */
@Composable
fun readable(color: Color): Color =
    lerp(color, MaterialTheme.colorScheme.onSurface, 0.3f)
