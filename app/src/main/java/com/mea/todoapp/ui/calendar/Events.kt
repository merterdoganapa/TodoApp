package com.mea.todoapp.ui.calendar

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.mea.todoapp.R
import com.mea.todoapp.domain.Event
import com.mea.todoapp.domain.MINUTES_PER_DAY
import com.mea.todoapp.domain.minuteOfDay
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.LocalTaskActions
import com.mea.todoapp.ui.Message
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.Group
import com.mea.todoapp.ui.components.GroupItem
import com.mea.todoapp.ui.components.IconBadge
import com.mea.todoapp.ui.components.readable
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.Sloth
import com.mea.todoapp.ui.theme.card
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

fun canReadCalendar(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

/** What runs [onAllowed] once the calendar may be read, and asks for that first if it has to. */
@Composable
fun rememberCalendarAccess(onAllowed: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val actions = LocalTaskActions.current
    val allowed by rememberUpdatedState(onAllowed)
    val launcher = rememberLauncherForActivityResult(RequestPermission()) { isGranted ->
        if (isGranted) allowed() else actions.show(Message.Text(R.string.events_denied))
    }
    return { if (canReadCalendar(context)) allowed() else launcher.launch(Manifest.permission.READ_CALENDAR) }
}

/** Shows the event where it lives. */
fun openEvent(context: Context, event: Event) {
    // The calendar counts whole days in UTC.
    val zone = if (event.isAllDay) ZoneOffset.UTC else ZoneId.systemDefault()
    val intent = Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id))
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.start.atZone(zone).toInstant().toEpochMilli())
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end.atZone(zone).toInstant().toEpochMilli())
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Without a calendar app there is nothing more to see than what is shown already.
    }
}

@Composable
fun Event.name(): String = title.ifEmpty { stringResource(R.string.event_untitled) }

/** "10:00–11:00 · Room 3" */
@Composable
fun Event.describe(day: LocalDate): String {
    val context = LocalContext.current
    val stretch = stretch(day)
    val time = when {
        stretch == null -> stringResource(R.string.event_all_day)
        stretch.end == MINUTES_PER_DAY && end.toLocalDate() > day.plusDays(1) -> DateFormats.time(context, minuteOfDay(stretch.start))
        else -> DateFormats.timeRange(context, minuteOfDay(stretch.start), stretch.minutes)
    }
    return listOf(time, location.lines().first()).filter { it.isNotEmpty() }.joinToString(" · ")
}

@Composable
fun EventRows(events: List<Event>, day: LocalDate, modifier: Modifier = Modifier) = Group(modifier) {
    val context = LocalContext.current
    events.forEach { event ->
        GroupItem {
            EventLine(event, day, Modifier.fillMaxWidth().clickable { openEvent(context, event) }.heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 8.dp)) {
                Icon(Icons.Rounded.Event, stringResource(R.string.event), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The same side by side, for a place where the tasks matter more. What has an hour comes first. */
@Composable
fun EventStrip(events: List<Event>, day: LocalDate, modifier: Modifier = Modifier) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val context = LocalContext.current
    val width = if (events.size == 1) maxWidth - 32.dp else minOf(maxWidth * 0.62f, 280.dp)
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
        events.sortedBy { it.isAllDay }.forEach { event ->
            EventLine(
                event, day,
                Modifier
                    .width(width)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.card)
                    .clickable { openEvent(context, event) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun EventLine(event: Event, day: LocalDate, modifier: Modifier, trailing: @Composable () -> Unit = {}) = Row(
    modifier, Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Box(Modifier.width(5.dp).height(36.dp).background(Color(event.color), CircleShape))
    Column(Modifier.weight(1f)) {
        Text(event.name(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            event.describe(day),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
    trailing()
}

/** What takes the whole day has no place among the hours. */
@Composable
internal fun AllDayEvents(events: List<Event>) {
    if (events.isEmpty()) return
    val context = LocalContext.current
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
        events.forEach { event ->
            val color = Color(event.color)
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f))
                    .clickable { openEvent(context, event) }
                    .heightIn(min = 36.dp)
                    .padding(horizontal = 14.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Event, null, Modifier.size(16.dp), tint = readable(color))
                Text(
                    event.name(), Modifier.widthIn(max = 220.dp),
                    style = MaterialTheme.typography.labelLarge, color = readable(color), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** An event among the tasks of the day. The outline tells that it stands where it is. */
@Composable
internal fun EventBlock(event: Event, day: LocalDate, minutes: Int, modifier: Modifier) {
    val context = LocalContext.current
    val color = Color(event.color)
    val shape = RoundedCornerShape(12.dp)
    val isShort = minutes < 30
    Row(
        modifier
            .padding(end = 3.dp, bottom = 2.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.card)
            .background(color.copy(alpha = if (event.isFree) 0.04f else 0.08f))
            .border(1.5.dp, color.copy(alpha = 0.55f), shape)
            .clickable { openEvent(context, event) },
    ) {
        Column(
            Modifier.weight(1f).fillMaxHeight().padding(start = 12.dp, end = 8.dp, top = if (isShort) 2.dp else 6.dp),
            if (isShort) Arrangement.Center else Arrangement.Top,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Event, stringResource(R.string.event), Modifier.size(14.dp), tint = readable(color))
                Text(
                    event.name(),
                    style = if (isShort) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (!isShort) {
                Text(
                    event.describe(day), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (minutes >= 60) 2 else 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Offers once to show the phone's calendar. */
@Composable
internal fun EventsOffer(onAccept: () -> Unit, onDecline: () -> Unit, modifier: Modifier = Modifier) = Row(
    modifier
        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.large)
        .background(MaterialTheme.colorScheme.card)
        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    Arrangement.spacedBy(10.dp),
    Alignment.CenterVertically,
) {
    if (LocalSettings.current.mascot) Sloth(Mood.THINK, Modifier.size(52.dp, 60.dp)) else IconBadge(Icons.Rounded.Event, MaterialTheme.colorScheme.primary)
    Column(Modifier.weight(1f)) {
        Text(stringResource(if (LocalSettings.current.mascot) R.string.events_offer_mascot else R.string.events_offer), style = MaterialTheme.typography.bodyMedium)
        TextButton(onAccept, contentPadding = PaddingValues(horizontal = 0.dp)) { Text(stringResource(R.string.events_connect)) }
    }
    IconButton(onDecline) { Icon(Icons.Rounded.Close, stringResource(R.string.no_thanks), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
}
