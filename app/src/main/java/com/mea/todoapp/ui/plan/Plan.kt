package com.mea.todoapp.ui.plan

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mea.todoapp.R
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.domain.Priority
import com.mea.todoapp.domain.Task
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.components.BackTopBar
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.EmptyState
import com.mea.todoapp.ui.components.RescheduleSheet
import com.mea.todoapp.ui.components.RoundAction
import com.mea.todoapp.ui.components.ValuePill
import com.mea.todoapp.ui.components.label
import com.mea.todoapp.ui.mascot.Confetti
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.Sloth
import com.mea.todoapp.ui.mascot.SpeechBubble
import com.mea.todoapp.ui.theme.LocalTaskColors
import com.mea.todoapp.ui.theme.card
import java.time.LocalDate
import kotlin.math.absoluteValue
import kotlin.random.Random
import kotlinx.coroutines.launch

@Composable
fun PlanScreen(onBack: () -> Unit, onOpenFlow: () -> Unit, viewModel: PlanViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            BackTopBar(stringResource(R.string.plan_day), onBack) {
                if (state.decisions.isNotEmpty()) RoundAction(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.undo), viewModel::undo)
            }
        },
    ) { padding ->
        if (!state.isLoaded) return@Scaffold
        Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).navigationBarsPadding(), Alignment.TopCenter) {
            when {
                state.queue.isEmpty() -> EmptyState(
                    Icons.Rounded.EventAvailable, stringResource(R.string.plan_empty_title), stringResource(R.string.plan_empty_text), mascot = Mood.COOL,
                )
                state.isFinished -> Planned(state, onBack, onOpenFlow)
                else -> Deciding(state, viewModel::decide)
            }
        }
        if (state.isFinished && state.queue.isNotEmpty()) Confetti(1)
    }
}

@Composable
private fun Deciding(state: PlanState, onDecide: (Decision) -> Unit) = Column(Modifier.widthIn(max = 560.dp).fillMaxSize()) {
    val task = state.current ?: return@Column
    val today = LocalNow.current.toLocalDate()
    val haptics = LocalHapticFeedback.current
    var showDates by remember { mutableStateOf(false) }
    val decide = { decision: Decision ->
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        onDecide(decision)
    }

    val progress by animateFloatAsState(state.decisions.size.toFloat() / state.queue.size, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "plan")
    Row(
        Modifier.padding(horizontal = 24.dp, vertical = 8.dp).clearAndSetSemantics {},
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        LinearProgressIndicator({ progress.coerceIn(0f, 1f) }, Modifier.weight(1f), gapSize = 4.dp, drawStopIndicator = {})
        Text(
            "${state.decisions.size + 1} / ${state.queue.size}",
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.Center) {
        if (LocalSettings.current.mascot) Host(state)
        AnimatedContent(
            state.decisions.size to task,
            contentKey = { it.first },
            transitionSpec = {
                val back = targetState.first < initialState.first
                val exit = when (state.decisions.lastOrNull()) {
                    null -> fadeOut(tween(120))
                    is Decision.On -> if ((state.decisions.last() as Decision.On).date == today) slideOutHorizontally(tween(260)) { it } else slideOutHorizontally(tween(260)) { -it }
                    Decision.Done -> slideOutVertically(tween(260)) { -it / 2 }
                    else -> slideOutVertically(tween(260)) { it / 2 }
                }
                (fadeIn(tween(200, 80)) + scaleIn(tween(260, 60), 0.92f)) togetherWith
                    if (back) fadeOut(tween(100)) + scaleOut(tween(160), 0.92f) else exit + fadeOut(tween(240))
            },
            label = "task",
        ) { (_, shown) -> TaskCard(shown, today) { decide(Decision.On(if (it) today else today.plusDays(1))) } }
    }

    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // The same way round as the card can be thrown.
            FilledTonalButton({ decide(Decision.On(today.plusDays(1))) }, Modifier.weight(1f).heightIn(min = 60.dp), shape = MaterialTheme.shapes.large) {
                Text(stringResource(R.string.tomorrow), style = MaterialTheme.typography.titleMedium)
            }
            Button({ decide(Decision.On(today)) }, Modifier.weight(1f).heightIn(min = 60.dp), shape = MaterialTheme.shapes.large) {
                Text(stringResource(R.string.today), style = MaterialTheme.typography.titleMedium)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuietButton(stringResource(R.string.plan_other_day), Icons.Rounded.CalendarMonth, Modifier.weight(1f)) { showDates = true }
            // Without a day a repeating task would stop repeating, so that one moves on to its next turn.
            val next = task.dueDate?.let { task.recurrence?.nextDate(it, today) }
            val label = next?.let { stringResource(R.string.plan_next_turn, DateFormats.date(LocalContext.current, it, today)) } ?: stringResource(R.string.plan_someday)
            QuietButton(label, null, Modifier.weight(1f)) { decide(next?.let(Decision::On) ?: Decision.Someday) }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            TextButton({ decide(Decision.Done) }) {
                Icon(Icons.Rounded.Check, null, Modifier.size(20.dp))
                Text(stringResource(R.string.plan_already_done), Modifier.padding(start = 6.dp))
            }
            TextButton({ decide(Decision.Trash) }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Icon(Icons.Rounded.Delete, null, Modifier.size(20.dp))
                Text(stringResource(R.string.delete), Modifier.padding(start = 6.dp))
            }
        }
    }

    if (showDates) RescheduleSheet(task.dueDate, { decide(if (it == null) Decision.Someday else Decision.On(it)) }, { showDates = false })
}

@Composable
private fun QuietButton(text: String, icon: ImageVector?, modifier: Modifier, onClick: () -> Unit) = Button(
    onClick, modifier.heightIn(min = 52.dp),
    shape = MaterialTheme.shapes.large,
    colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.card, MaterialTheme.colorScheme.onSurface),
    contentPadding = PaddingValues(horizontal = 12.dp),
) {
    if (icon != null) Icon(icon, null, Modifier.padding(end = 8.dp).size(20.dp), tint = MaterialTheme.colorScheme.primary)
    Text(text, textAlign = TextAlign.Center)
}

/** The mascot leads through the plan, in its own way. */
@Composable
private fun Host(state: PlanState) {
    val seed = remember { Random.nextInt(1_000) }
    val lines = stringArrayResource(
        when (val last = state.decisions.lastOrNull()) {
            null -> R.array.plan_start
            is Decision.On -> if (last.date == LocalNow.current.toLocalDate()) R.array.plan_said_today else R.array.plan_said_later
            Decision.Someday -> R.array.plan_said_someday
            Decision.Done -> R.array.plan_said_done
            Decision.Trash -> R.array.plan_said_trash
        },
    )
    val mood = when (state.decisions.lastOrNull()) {
        null -> Mood.SIT
        Decision.Done -> Mood.CHEER
        Decision.Someday -> Mood.ASLEEP
        Decision.Trash -> Mood.COOL
        is Decision.On -> if (state.decisions.last() == Decision.On(LocalNow.current.toLocalDate())) Mood.THINK else Mood.COOL
    }
    Row(Modifier.padding(start = 24.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        // Its feet rest on the card below.
        Sloth(mood, Modifier.size(100.dp, 112.dp))
        SpeechBubble(Modifier.weight(1f)) {
            AnimatedContent(lines[(seed + state.decisions.size) % lines.size], transitionSpec = { fadeIn(tween(200, 80)) togetherWith fadeOut(tween(80)) }, label = "line") {
                Text(
                    it, Modifier.padding(start = 28.dp, end = 18.dp, top = 14.dp, bottom = 14.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

/** The task to decide about. It can also be thrown: to the right for today, to the left for tomorrow. */
@Composable
private fun TaskCard(task: Task, today: LocalDate, onThrow: (today: Boolean) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var thrown by remember { mutableIntStateOf(0) }
    val far = with(LocalDensity.current) { 96.dp.toPx() }
    val pull = (offset.value / far).coerceIn(-1f, 1f)
    val hint by animateColorAsState(
        when {
            pull > 0.9f -> colors.primaryContainer
            pull < -0.9f -> colors.secondaryContainer
            else -> colors.card
        },
        label = "hint",
    )
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .graphicsLayer {
                translationX = offset.value
                rotationZ = pull * 3f
            }
            .draggable(
                rememberDraggableState { delta -> scope.launch { offset.snapTo(offset.value + delta) } },
                Orientation.Horizontal,
                enabled = thrown == 0,
                onDragStopped = {
                    if (offset.value.absoluteValue > far) {
                        thrown = 1
                        onThrow(offset.value > 0)
                    } else {
                        offset.animateTo(0f, spring(dampingRatio = 0.6f))
                    }
                },
            )
            .clip(MaterialTheme.shapes.extraLarge)
            .background(hint)
            .padding(24.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val late = task.dueDate
            ValuePill(
                late?.let { DateFormats.dateTime(context, it, task.dueTime, today) } ?: stringResource(R.string.no_date),
                if (late != null) colors.error else colors.onSurfaceVariant,
            )
            if (task.priority != Priority.NONE) ValuePill(stringResource(task.priority.label), LocalTaskColors.current.of(task.priority))
            task.recurrence?.let { ValuePill(DateFormats.recurrence(context, it), colors.primary) }
        }
        Text(task.title, style = MaterialTheme.typography.headlineSmall, maxLines = 5, overflow = TextOverflow.Ellipsis)
        if (task.notes.isNotBlank()) {
            Text(task.notes, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        task.list?.let { ValuePill("${it.emoji} ${it.name}", Color(it.color)) }
    }
}

@Composable
private fun Planned(state: PlanState, onDone: () -> Unit, onOpenFlow: () -> Unit) = Column(
    Modifier.widthIn(max = 480.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
    Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
) {
    val count = state.forToday
    if (LocalSettings.current.mascot) {
        Sloth(if (count == 0) Mood.ASLEEP else Mood.CHEER, Modifier.size(170.dp, 204.dp)) {}
    }
    Text(stringResource(R.string.plan_done_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    Text(
        if (count == 0) stringResource(R.string.plan_done_none) else pluralStringResource(R.plurals.plan_done_text, count, count),
        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center,
    )
    if (LocalSettings.current.mascot) {
        val lines = stringArrayResource(
            when {
                count == 0 -> R.array.plan_comment_none
                count > state.dailyGoal * 3 / 2 -> R.array.plan_comment_many
                else -> R.array.plan_comment_fine
            },
        )
        val line = remember(count) { Random.nextInt(1_000) }
        Text(
            lines[line % lines.size],
            Modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.card).padding(horizontal = 20.dp, vertical = 14.dp),
            style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
        )
    }
    Button(onDone, Modifier.padding(top = 12.dp).widthIn(min = 200.dp).heightIn(min = 56.dp), shape = MaterialTheme.shapes.large) {
        Text(stringResource(R.string.plan_start_day), style = MaterialTheme.typography.titleMedium)
    }
    if (count > 0) {
        TextButton(onOpenFlow) {
            Icon(Icons.Rounded.Schedule, null, Modifier.padding(end = 6.dp).size(20.dp))
            Text(stringResource(R.string.plan_to_flow))
        }
    }
}
