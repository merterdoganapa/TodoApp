package com.mea.todoapp.ui.habits

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.HabitRepository
import com.mea.todoapp.domain.Habit
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.LocalTaskActions
import com.mea.todoapp.ui.components.AppCard
import com.mea.todoapp.ui.components.AppSheet
import com.mea.todoapp.ui.components.ColorPicker
import com.mea.todoapp.ui.components.ConfirmDialog
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.EmojiBadge
import com.mea.todoapp.ui.components.EmojiPicker
import com.mea.todoapp.ui.components.EmptyState
import com.mea.todoapp.ui.components.Group
import com.mea.todoapp.ui.components.GroupItem
import com.mea.todoapp.ui.components.HeroCard
import com.mea.todoapp.ui.components.NameField
import com.mea.todoapp.ui.components.ScreenHeader
import com.mea.todoapp.ui.components.SettingRow
import com.mea.todoapp.ui.components.SheetTitle
import com.mea.todoapp.ui.components.StatTile
import com.mea.todoapp.ui.components.Stepper
import com.mea.todoapp.ui.components.TimeDialog
import com.mea.todoapp.ui.components.ValuePill
import com.mea.todoapp.ui.components.WeekdayPicker
import com.mea.todoapp.ui.editor.AddHere
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.sparks
import com.mea.todoapp.ui.theme.card
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HabitsViewModel @Inject constructor(private val repository: HabitRepository) : ViewModel() {
    val habits: StateFlow<List<Habit>?> = repository.habits.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(habit: Habit) = viewModelScope.launch { repository.save(habit) }
    fun delete(habit: Habit) = viewModelScope.launch { repository.delete(habit.id) }
}

@Composable
fun HabitsScreen(contentPadding: PaddingValues, onReminderSet: () -> Unit, viewModel: HabitsViewModel = hiltViewModel()) {
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val today = LocalNow.current.toLocalDate()
    val actions = LocalTaskActions.current
    var editing by remember { mutableStateOf<Habit?>(null) }
    var showing by remember { mutableStateOf<Long?>(null) }
    val new = {
        // Each new one looks different from the last.
        val count = habits.orEmpty().size
        editing = Habit(
            name = "", emoji = Palette.habitEmojis[count % Palette.habitEmojis.size], color = Palette.colors[count % Palette.colors.size],
            startDate = today,
        )
    }

    // The empty screen has a button of its own.
    if (!habits.isNullOrEmpty()) AddHere(R.string.new_habit, new)

    Scaffold(topBar = { ScreenHeader(stringResource(R.string.habits)) }) { padding ->
        val list = habits ?: return@Scaffold
        LazyColumn(
            Modifier.padding(top = padding.calculateTopPadding()),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (list.isEmpty()) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        EmptyState(Icons.Rounded.Spa, stringResource(R.string.habits_empty_title), stringResource(R.string.habits_empty_text))
                        Button(new, Modifier.height(52.dp)) { Text(stringResource(R.string.new_habit)) }
                    }
                }
            }
            val due = list.filter { it.isScheduled(today) }
            if (due.isNotEmpty()) {
                item(key = "progress") {
                    val done = due.count { it.isDone(today) }
                    HeroCard(
                        title = if (done == due.size) stringResource(R.string.all_done) else stringResource(R.string.today),
                        text = stringResource(R.string.done_of_total, done, due.size),
                        progress = done.toFloat() / due.size,
                        mascot = { if (done == due.size) Mood.HANG_PARTY else if (done == 0) Mood.HANG_ASLEEP else Mood.HANG },
                    )
                }
            }
            items(list, key = { it.id }) { habit ->
                HabitCard(habit, today, { actions.advance(habit, it) }, { showing = habit.id }, Modifier.animateItem().padding(horizontal = 16.dp))
            }
        }
    }

    habits?.firstOrNull { it.id == showing }?.let { habit ->
        HabitDetails(habit, today, { showing = null }) {
            showing = null
            editing = habit
        }
    }
    editing?.let { habit ->
        HabitSheet(
            initial = habit,
            onSave = {
                viewModel.save(it)
                if (it.reminder != null) onReminderSet()
            },
            onDelete = { viewModel.delete(habit) },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun HabitCard(habit: Habit, today: LocalDate, onAdvance: (LocalDate) -> Unit, onOpen: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val streak = habit.currentStreak(today)
    val weekStart = today.with(TemporalAdjusters.previousOrSame(LocalSettings.current.weekStart))
    Column(
        modifier.clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.card).clickable(onClick = onOpen).padding(16.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            EmojiBadge(habit.emoji, habit.color, size = 52.dp)
            Column(Modifier.weight(1f)) {
                Text(habit.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val count = if (habit.target > 1) "${habit.log[today] ?: 0}/${habit.target}" else null
                val days = habit.weekdays.takeIf { it.size < 7 }?.sorted()
                    ?.joinToString(", ") { DateFormats.weekday(context, it, TextStyle.SHORT_STANDALONE) }
                listOfNotNull(count, days).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (streak > 0) {
                val label = pluralStringResource(R.plurals.streak_days, streak, streak)
                ValuePill(
                    streak.toString(), Color(habit.color), Modifier.clearAndSetSemantics { contentDescription = label },
                    Icons.Rounded.LocalFireDepartment,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            repeat(7) { offset ->
                val day = weekStart.plusDays(offset.toLong())
                DayDot(habit, day, isToday = day == today, enabled = day <= today) { onAdvance(day) }
            }
        }
    }
}

@Composable
private fun DayDot(habit: Habit, day: LocalDate, isToday: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val color = Color(habit.color)
    val done = habit.isDone(day)
    val progress = (habit.log[day] ?: 0).toFloat() / habit.target
    val description = DateFormats.full(context, day)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            DateFormats.weekday(context, day.dayOfWeek, TextStyle.SHORT_STANDALONE),
            style = MaterialTheme.typography.labelSmall,
            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            Modifier.sparks(done, color).size(44.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick).semantics { contentDescription = description },
            Alignment.Center,
        ) {
            val fill by animateColorAsState(
                when {
                    done -> color
                    !enabled || !habit.isScheduled(day) -> color.copy(alpha = 0f)
                    else -> color.copy(alpha = 0.16f)
                },
                label = "day",
            )
            Box(
                Modifier
                    .size(38.dp)
                    .background(fill, CircleShape)
                    .then(if (isToday && !done) Modifier.border(2.dp, color, CircleShape) else Modifier),
                Alignment.Center,
            ) {
                when {
                    done -> Icon(Icons.Rounded.Check, stringResource(R.string.completed), Modifier.size(20.dp), tint = Color.White)
                    progress > 0f -> CircularProgressIndicator({ progress }, Modifier.size(38.dp), color, 4.dp, Color.Transparent)
                    !habit.isScheduled(day) || !enabled ->
                        Box(Modifier.size(5.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun HabitDetails(habit: Habit, today: LocalDate, onDismiss: () -> Unit, onEdit: () -> Unit) = AppSheet(onDismiss) {
    val context = LocalContext.current
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SheetTitle("${habit.emoji} ${habit.name}") }
            TextButton(onEdit, Modifier.padding(end = 16.dp)) { Text(stringResource(R.string.edit)) }
        }
        val color = Color(habit.color)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
            StatTile(Icons.Rounded.LocalFireDepartment, color, habit.currentStreak(today).toString(), stringResource(R.string.current_streak), Modifier.weight(1f))
            StatTile(Icons.Rounded.EmojiEvents, color, habit.bestStreak().toString(), stringResource(R.string.best_streak), Modifier.weight(1f))
            StatTile(
                Icons.Rounded.DateRange, color,
                stringResource(R.string.percent, (habit.completionRate(today) * 100).roundToInt()), stringResource(R.string.last_30_days),
                Modifier.weight(1f),
            )
        }

        // Fifteen weeks, one column each. Darker means closer to that day's target.
        val weekStart = LocalSettings.current.weekStart
        val first = today.with(TemporalAdjusters.previousOrSame(weekStart)).minusWeeks(HEATMAP_WEEKS - 1L)
        val summary = stringResource(R.string.heatmap_description, habit.log.count { habit.isDone(it.key) && it.key >= first })
        AppCard(Modifier.padding(horizontal = 16.dp)) {
            Text(
                DateFormats.date(context, first, today) + " – " + stringResource(R.string.today),
                Modifier.padding(start = 18.dp, top = 16.dp, bottom = 10.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 18.dp).clearAndSetSemantics { contentDescription = summary },
                Arrangement.spacedBy(3.dp),
            ) {
                repeat(HEATMAP_WEEKS) { week ->
                    Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                        repeat(7) { offset ->
                            val day = first.plusDays(week * 7L + offset)
                            val share = ((habit.log[day] ?: 0).toFloat() / habit.target).coerceIn(0f, 1f)
                            val fill = when {
                                day > today -> Color.Transparent
                                share > 0f -> color.copy(alpha = 0.25f + 0.75f * share)
                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(fill, RoundedCornerShape(5.dp)))
                        }
                    }
                }
            }
        }
    }
}

private const val HEATMAP_WEEKS = 15

@Composable
private fun HabitSheet(initial: Habit, onSave: (Habit) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var habit by remember { mutableStateOf(initial) }
    var pickingTime by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val isNew = initial.id == 0L
    val context = LocalContext.current
    AppSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            SheetTitle(stringResource(if (isNew) R.string.new_habit else R.string.edit_habit))
            Column(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(14.dp)) {
                Box(Modifier.fillMaxWidth(), Alignment.Center) { EmojiBadge(habit.emoji, habit.color, size = 84.dp) }
                NameField(habit.name, { habit = habit.copy(name = it) }, R.string.habit_name)
                EmojiPicker(Palette.habitEmojis, habit.emoji, { habit = habit.copy(emoji = it) })
                ColorPicker(habit.color, { habit = habit.copy(color = it) })
                Text(stringResource(R.string.habit_days), style = MaterialTheme.typography.titleSmall)
                WeekdayPicker(habit.weekdays, { days: Set<DayOfWeek> -> if (days.isNotEmpty()) habit = habit.copy(weekdays = days) })
            }
            Group(Modifier.padding(top = 14.dp)) {
                GroupItem {
                    Stepper(
                        stringResource(R.string.habit_target), habit.target, 1..50,
                        Modifier.heightIn(min = 60.dp).padding(start = 16.dp, end = 4.dp),
                    ) { habit = habit.copy(target = it) }
                }
                SettingRow(
                    stringResource(R.string.reminder), value = habit.reminder?.let { DateFormats.time(context, it) },
                    onClick = { pickingTime = true },
                    trailing = { Switch(habit.reminder != null, { on -> if (on) pickingTime = true else habit = habit.copy(reminder = null) }) },
                )
            }
            Row(Modifier.fillMaxWidth().padding(24.dp)) {
                if (!isNew) TextButton({ deleting = true }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.weight(1f))
                Button({
                    onSave(habit.copy(name = habit.name.trim()))
                    onDismiss()
                }, Modifier.height(52.dp), enabled = habit.name.isNotBlank()) { Text(stringResource(R.string.save)) }
            }
        }
    }
    if (pickingTime) {
        TimeDialog(habit.reminder ?: LocalTime.of(20, 0), { habit = habit.copy(reminder = it) }, { pickingTime = false })
    }
    if (deleting) {
        ConfirmDialog(
            stringResource(R.string.delete_habit_title, initial.name), stringResource(R.string.delete_habit_text),
            stringResource(R.string.delete),
            {
                onDelete()
                onDismiss()
            },
            { deleting = false },
        )
    }
}
