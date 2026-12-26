package com.mea.todoapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mea.todoapp.R
import com.mea.todoapp.domain.Frequency
import com.mea.todoapp.domain.MINUTES_PER_DAY
import com.mea.todoapp.domain.Recurrence
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.theme.card
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle as DayStyle
import java.time.temporal.TemporalAdjusters

data class Due(
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val recurrence: Recurrence? = null,
    val reminders: List<Int> = emptyList(),
)

data class QuickDate(val label: Int, val date: LocalDate?)

fun quickDates(today: LocalDate): List<QuickDate> = listOf(
    QuickDate(R.string.today, today),
    QuickDate(R.string.tomorrow, today.plusDays(1)),
    QuickDate(R.string.weekend, today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))),
    QuickDate(R.string.next_week, today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))),
)

private enum class DueDialog { TIME, REPEAT, REMINDER }

/** Date, time, repeat and reminders in one place. */
@Composable
fun DueSheet(initial: Due, onConfirm: (Due) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val today = LocalNow.current.toLocalDate()
    val defaultReminder = LocalSettings.current.defaultReminder
    var due by remember { mutableStateOf(initial) }
    var dialog by remember { mutableStateOf<DueDialog?>(null) }

    fun pickDate(date: LocalDate) {
        due = due.copy(date = date, recurrence = due.recurrence?.let { Recurrence.anchored(it, date) })
    }

    AppSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                Arrangement.spacedBy(8.dp),
            ) {
                quickDates(today).forEach { quick ->
                    AppChip(due.date == quick.date, { pickDate(quick.date!!) }, { Text(stringResource(quick.label)) })
                }
            }
            AppCard(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                MonthCalendar(due.date, ::pickDate, Modifier.padding(horizontal = 10.dp, vertical = 12.dp))
            }

            Group {
                SettingRow(
                    stringResource(R.string.time),
                    icon = Icons.Rounded.Schedule,
                    value = due.time?.let { DateFormats.time(context, it) } ?: stringResource(R.string.none),
                    onClick = { dialog = DueDialog.TIME },
                    trailing = due.time?.let {
                        { ClearButton { due = due.copy(time = null) } }
                    },
                )
                SettingRow(
                    stringResource(R.string.repeat),
                    icon = Icons.Rounded.Repeat,
                    value = due.recurrence?.let { DateFormats.recurrence(context, it) } ?: stringResource(R.string.none),
                    onClick = { dialog = DueDialog.REPEAT },
                    trailing = due.recurrence?.let {
                        { ClearButton { due = due.copy(recurrence = null) } }
                    },
                )
                SettingRow(
                    stringResource(R.string.reminder),
                    icon = Icons.Rounded.Notifications,
                    value = due.reminders.takeIf { it.isNotEmpty() }?.joinToString(", ") { DateFormats.reminder(context, it) }
                        ?: stringResource(R.string.none),
                    onClick = { dialog = DueDialog.REMINDER },
                    trailing = due.reminders.takeIf { it.isNotEmpty() }?.let {
                        { ClearButton { due = due.copy(reminders = emptyList()) } }
                    },
                )
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton({
                    onConfirm(Due())
                    onDismiss()
                }) { Text(stringResource(R.string.no_date)) }
                Button({
                    onConfirm(due)
                    onDismiss()
                }, Modifier.height(52.dp)) { Text(stringResource(R.string.apply)) }
            }
        }
    }

    when (dialog) {
        DueDialog.TIME -> TimeDialog(
            initial = due.time ?: LocalTime.of(9, 0),
            onConfirm = { time ->
                val reminders = due.reminders.ifEmpty { if (due.time == null) listOfNotNull(defaultReminder) else emptyList() }
                due = due.copy(date = due.date ?: today, time = time, reminders = reminders)
            },
            onDismiss = { dialog = null },
        )
        DueDialog.REPEAT -> RepeatDialog(
            initial = due.recurrence,
            onConfirm = { rule ->
                val date = due.date ?: rule.weekdays.minOfOrNull { today.with(TemporalAdjusters.nextOrSame(it)) } ?: today
                due = due.copy(date = date, recurrence = Recurrence.anchored(rule, date))
            },
            onDismiss = { dialog = null },
        )
        DueDialog.REMINDER -> ReminderDialog(
            initial = due.reminders,
            onConfirm = { due = due.copy(date = if (it.isEmpty()) due.date else due.date ?: today, reminders = it) },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }
}

@Composable
private fun ClearButton(onClick: () -> Unit) =
    IconButton(onClick) { Icon(Icons.Rounded.Close, stringResource(R.string.clear)) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initial: LocalTime, onConfirm: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(
        initial.hour, initial.minute, android.text.format.DateFormat.is24HourFormat(LocalContext.current),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { TimePicker(state) } },
        confirmButton = {
            TextButton({
                onConfirm(LocalTime.of(state.hour, state.minute))
                onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun ReminderDialog(initial: List<Int>, onConfirm: (List<Int>) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(initial.toSet()) }
    val options = (REMINDER_OPTIONS + initial).distinct().sorted()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reminder)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    val toggle = { selected = if (option in selected) selected - option else selected + option }
                    Row(
                        Modifier.fillMaxWidth().toggleable(option in selected, role = Role.Checkbox) { toggle() },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(option in selected, null, Modifier.padding(12.dp))
                        Text(DateFormats.reminder(context, option), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton({
                onConfirm(selected.sorted())
                onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private val REMINDER_OPTIONS = listOf(0, 5, 10, 30, 60, 120, MINUTES_PER_DAY, 2 * MINUTES_PER_DAY, 7 * MINUTES_PER_DAY)

private enum class RepeatEnd { NEVER, DATE, COUNT }

@Composable
fun RepeatDialog(initial: Recurrence?, onConfirm: (Recurrence) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val today = LocalNow.current.toLocalDate()
    var frequency by remember { mutableStateOf(initial?.frequency ?: Frequency.DAILY) }
    var interval by remember { mutableIntStateOf(initial?.interval ?: 1) }
    var weekdays by remember { mutableStateOf(initial?.weekdays.orEmpty()) }
    var fromCompletion by remember { mutableStateOf(initial?.fromCompletion ?: false) }
    var end by remember {
        mutableStateOf(
            when {
                initial?.until != null -> RepeatEnd.DATE
                initial?.remaining != null -> RepeatEnd.COUNT
                else -> RepeatEnd.NEVER
            },
        )
    }
    var until by remember { mutableStateOf(initial?.until ?: today.plusMonths(1)) }
    var count by remember { mutableIntStateOf(initial?.remaining ?: 10) }
    var pickingUntil by remember { mutableStateOf(false) }

    val rule = Recurrence(
        frequency = frequency,
        interval = interval,
        weekdays = if (frequency == Frequency.WEEKLY) weekdays else emptySet(),
        until = until.takeIf { end == RepeatEnd.DATE },
        remaining = count.takeIf { end == RepeatEnd.COUNT },
        fromCompletion = fromCompletion,
    )

    if (pickingUntil) {
        AppSheet({ pickingUntil = false }) {
            AppCard(Modifier.padding(16.dp)) {
                MonthCalendar(until, {
                    until = it
                    pickingUntil = false
                }, Modifier.padding(12.dp))
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.repeat)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Frequency.entries.forEach { option ->
                        AppChip(frequency == option, { frequency = option }, { Text(stringResource(option.label)) })
                    }
                }
                Stepper(stringResource(R.string.repeat_interval), interval, 1..99) { interval = it }
                if (frequency == Frequency.WEEKLY) WeekdayPicker(weekdays, { weekdays = it })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.repeat_from_completion), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(fromCompletion, { fromCompletion = it })
                }
                Text(stringResource(R.string.repeat_ends), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppChip(end == RepeatEnd.NEVER, { end = RepeatEnd.NEVER }, { Text(stringResource(R.string.repeat_never)) })
                    AppChip(end == RepeatEnd.DATE, {
                        end = RepeatEnd.DATE
                        pickingUntil = true
                    }, {
                        Text(
                            if (end == RepeatEnd.DATE) DateFormats.date(context, until, today)
                            else stringResource(R.string.repeat_on_date),
                        )
                    })
                    AppChip(end == RepeatEnd.COUNT, { end = RepeatEnd.COUNT }, { Text(stringResource(R.string.repeat_after_count)) })
                }
                if (end == RepeatEnd.COUNT) Stepper(stringResource(R.string.repeat_count), count, 1..365) { count = it }
                Text(
                    DateFormats.recurrence(context, rule),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        confirmButton = {
            TextButton({
                onConfirm(rule)
                onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private val Frequency.label: Int
    get() = when (this) {
        Frequency.DAILY -> R.string.daily
        Frequency.WEEKLY -> R.string.weekly
        Frequency.MONTHLY -> R.string.monthly
        Frequency.YEARLY -> R.string.yearly
    }

@Composable
fun Stepper(label: String, value: Int, range: IntRange, modifier: Modifier = Modifier, step: Int = 1, onChange: (Int) -> Unit) = Row(
    modifier, verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    StepButton(Icons.Rounded.Remove, R.string.decrease, value > range.first) { onChange((value - step).coerceIn(range)) }
    Text(
        value.toString(), Modifier.widthIn(min = 32.dp),
        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
    )
    StepButton(Icons.Rounded.Add, R.string.increase, value < range.last) { onChange((value + step).coerceIn(range)) }
}

@Composable
private fun StepButton(icon: ImageVector, label: Int, enabled: Boolean, onClick: () -> Unit) = FilledTonalIconButton(
    onClick, Modifier.size(48.dp).padding(5.dp), enabled,
) { Icon(icon, stringResource(label), Modifier.size(20.dp)) }

@Composable
fun WeekdayPicker(selected: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val weekStart = LocalSettings.current.weekStart
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
        repeat(7) { offset ->
            val day = weekStart.plus(offset.toLong())
            val chosen = day in selected
            val fill by animateColorAsState(if (chosen) colors.primary else colors.card, label = "weekday")
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(fill)
                    .toggleable(chosen, role = Role.Checkbox) { onChange(if (chosen) selected - day else selected + day) },
                Alignment.Center,
            ) {
                Text(
                    DateFormats.weekday(context, day, DayStyle.SHORT_STANDALONE),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (chosen) colors.onPrimary else colors.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}
