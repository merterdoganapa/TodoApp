package com.mea.todoapp.ui.mascot

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mea.todoapp.R
import com.mea.todoapp.data.FavorState
import com.mea.todoapp.domain.Belongings
import com.mea.todoapp.domain.Favor
import com.mea.todoapp.domain.Leaves
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.IconBadge
import com.mea.todoapp.ui.theme.card

private class FavorLook(@param:StringRes val title: Int, @param:StringRes val remark: Int, val icon: ImageVector, val color: Int)

private val Favor.look: FavorLook
    get() = when (this) {
        Favor.FINISH_3 -> FavorLook(R.string.favor_finish_3, R.string.favor_finish_3_remark, Icons.Rounded.TaskAlt, 0)
        Favor.BEFORE_NOON -> FavorLook(R.string.favor_before_noon, R.string.favor_before_noon_remark, Icons.Rounded.WbTwilight, 5)
        Favor.IMPORTANT -> FavorLook(R.string.favor_important, R.string.favor_important_remark, Icons.Rounded.Flag, 4)
        Favor.LATE -> FavorLook(R.string.favor_late, R.string.favor_late_remark, Icons.Rounded.HourglassBottom, 9)
        Favor.FOCUS -> FavorLook(R.string.favor_focus, R.string.favor_focus_remark, Icons.Rounded.Timer, 8)
        Favor.HABIT -> FavorLook(R.string.favor_habit, R.string.favor_habit_remark, Icons.Rounded.Repeat, 2)
        Favor.PLAN -> FavorLook(R.string.favor_plan, R.string.favor_plan_remark, Icons.Rounded.EditCalendar, 1)
        Favor.FEED -> FavorLook(R.string.favor_feed, R.string.favor_feed_remark, Icons.Rounded.Eco, 7)
    }

/** All that the mascot asks for today. */
@Composable
internal fun FavorCard(favors: List<FavorState>, onOpen: (Favor) -> Unit, modifier: Modifier = Modifier) = Column(
    modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.card).padding(vertical = 14.dp),
) {
    Row(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(stringResource(R.string.favors), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Pips(favors)
    }
    if (favors.isEmpty()) {
        Text(
            stringResource(R.string.favor_none), Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    favors.forEach { state ->
        val look = state.favor.look
        val progress = stringResource(R.string.badge_progress, state.reached, state.favor.target)
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = !state.isDone) { onOpen(state.favor) }
                .semantics(mergeDescendants = true) { stateDescription = progress }
                .padding(horizontal = 20.dp, vertical = 9.dp),
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
        ) {
            IconBadge(look.icon, Color(Palette.colors[look.color]))
            Column(Modifier.weight(1f)) {
                Text(stringResource(look.title), style = MaterialTheme.typography.bodyLarge)
                Text(
                    if (state.reached in 1..<state.favor.target) progress else stringResource(look.remark),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnimatedContent(state.isDone, label = "favor") { isDone -> if (isDone) Tick(28) else LeafPill(Leaves.FAVOR) }
        }
    }
}

/** The next favor in one line, for between other things. */
@Composable
fun FavorLine(favors: List<FavorState>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val next = favors.firstOrNull { !it.isDone } ?: return
    val look = next.favor.look
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.card).clickable(onClick = onClick)
            .padding(start = 14.dp, end = 16.dp, top = 11.dp, bottom = 11.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        IconBadge(look.icon, Color(Palette.colors[look.color]), size = 36.dp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.favors), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedContent(look.title, label = "favor") {
                Text(stringResource(it), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Pips(favors)
    }
}

/** One dot for each favor. */
@Composable
private fun Pips(favors: List<FavorState>) {
    if (favors.isEmpty()) return
    val label = stringResource(R.string.done_of_total, favors.count { it.isDone }, favors.size)
    Row(Modifier.semantics { contentDescription = label }, Arrangement.spacedBy(5.dp)) {
        favors.sortedByDescending { it.isDone }.forEach {
            Box(Modifier.size(10.dp).background(if (it.isDone) LeafColor else MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape))
        }
    }
}

@Composable
private fun Tick(size: Int) = Box(Modifier.size(size.dp).background(LeafColor, CircleShape), Alignment.Center) {
    Icon(Icons.Rounded.Check, null, Modifier.size((size * 0.65f).dp), tint = Color.White)
}

/** Days off, signed by an expert. */
@Composable
internal fun RestCard(state: Belongings, isOff: Boolean, onRest: () -> Unit, onCancel: () -> Unit, onBuy: () -> Unit, modifier: Modifier = Modifier) = Column(
    modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.card)
        .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp),
    Arrangement.spacedBy(8.dp),
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        IconBadge(Icons.Rounded.BeachAccess, Color(Palette.colors[8]))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.rest_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            Text(
                if (state.permits == 0) stringResource(R.string.rest_none) else pluralStringResource(R.plurals.rest_left, state.permits, state.permits),
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            )
        }
    }
    Text(stringResource(if (isOff) R.string.rest_today_on else R.string.rest_text), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    // They are also taken without asking, so say when.
    val last = state.rests.maxOrNull()
    if (last != null && !isOff) {
        Text(
            stringResource(R.string.rest_last, DateFormats.dayAndMonth(LocalContext.current, last)),
            style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant,
        )
    }
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        when {
            isOff -> TextButton(onCancel) { Text(stringResource(R.string.rest_cancel)) }
            state.permits > 0 -> FilledTonalButton(onRest) { Text(stringResource(R.string.rest_today)) }
        }
        if (state.permits < Belongings.MOST_PERMITS) {
            TextButton(onBuy, enabled = state.leaves >= Belongings.PERMIT) {
                Text(stringResource(R.string.rest_buy), Modifier.padding(end = 8.dp))
                LeafPill(Belongings.PERMIT)
            }
        }
    }
}
