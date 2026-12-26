package com.mea.todoapp.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.FocusRepository
import com.mea.todoapp.data.TaskRepository
import com.mea.todoapp.domain.FocusSession
import com.mea.todoapp.domain.SortBy
import com.mea.todoapp.domain.Task
import com.mea.todoapp.domain.sortedBy
import com.mea.todoapp.focus.FocusPhase
import com.mea.todoapp.focus.FocusState
import com.mea.todoapp.focus.FocusTimer
import com.mea.todoapp.sound.Ambience
import com.mea.todoapp.sound.Sound
import com.mea.todoapp.sound.Sounds
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.TimeSource
import com.mea.todoapp.ui.components.AppChip
import com.mea.todoapp.ui.components.AppSheet
import com.mea.todoapp.ui.components.ChoiceRow
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.Group
import com.mea.todoapp.ui.components.ScreenHeader
import com.mea.todoapp.ui.components.SettingRow
import com.mea.todoapp.ui.components.SheetTitle
import com.mea.todoapp.ui.components.StatTile
import com.mea.todoapp.ui.components.ValuePill
import com.mea.todoapp.ui.journey.JourneyTile
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.ResidentSloth
import com.mea.todoapp.ui.theme.card
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val timer: FocusTimer,
    repository: FocusRepository,
    tasks: TaskRepository,
    time: TimeSource,
    private val sounds: Sounds,
) : ViewModel() {
    val state: StateFlow<FocusState?> = timer.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val todaySessions: StateFlow<List<FocusSession>> = time.today
        .flatMapLatest { repository.sessionsSince(it.atStartOfDay(ZoneId.systemDefault()).toInstant()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tasks: StateFlow<List<Task>> = tasks.openTasks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggle() = viewModelScope.launch {
        val before = timer.state.first()
        // Someone goes to sleep as soon as the work begins.
        if (before.phase == FocusPhase.FOCUS && !before.isRunning) sounds.play(Sound.YAWN)
        timer.toggle()
    }
    fun reset() = viewModelScope.launch { timer.reset() }
    fun skip() = viewModelScope.launch { timer.skip() }
    fun settle() = viewModelScope.launch { timer.settle() }
    fun listen(ambience: Ambience?) = viewModelScope.launch { timer.setAmbience(ambience) }
    fun choose(task: Task?) = viewModelScope.launch { timer.setTask(task?.id, task?.title) }
}

@Composable
fun FocusScreen(contentPadding: PaddingValues, onOpenJourney: () -> Unit, onReminderSet: () -> Unit, viewModel: FocusViewModel = hiltViewModel()) {
    val stored by viewModel.state.collectAsStateWithLifecycle()
    val sessions by viewModel.todaySessions.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Scaffold(topBar = { ScreenHeader(stringResource(R.string.focus)) }) { padding ->
        val state = stored ?: return@Scaffold
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(state) {
            while (state.isRunning) {
                now = System.currentTimeMillis()
                if (state.left(now) == 0L) {
                    // The alarm does this too; whoever comes first wins.
                    viewModel.settle()
                    break
                }
                delay(200)
            }
        }
        val left = state.left(now)
        Column(
            Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).verticalScroll(rememberScrollState()).padding(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Group {
                SettingRow(
                    state.taskTitle ?: stringResource(R.string.focus_choose_task),
                    value = tasks.firstOrNull { it.id == state.taskId }?.durationMinutes?.let { roundsFor(it) },
                    icon = if (state.taskTitle == null) Icons.Rounded.Add else Icons.Rounded.TaskAlt,
                    onClick = { choosing = true },
                    trailing = {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                )
            }

            val color = if (state.phase == FocusPhase.FOCUS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
            Box(Modifier.widthIn(max = 340.dp).fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp).aspectRatio(1f), Alignment.Center) {
                val stroke = with(LocalDensity.current) { Stroke(14.dp.toPx(), cap = StrokeCap.Round) }
                CircularWavyProgressIndicator(
                    { left.toFloat() / state.totalMillis }, Modifier.fillMaxSize(), color, color.copy(alpha = 0.16f), stroke, stroke,
                    gapSize = 10.dp,
                    // The wave says that time is passing; it rests with the timer.
                    amplitude = { if (state.isRunning) 1f else 0f }, wavelength = 52.dp, waveSpeed = 10.dp,
                )
                if (LocalSettings.current.mascot) {
                    ResidentSloth(state.mood, Modifier.align(Alignment.TopCenter).padding(top = 11.dp).size(74.dp, 89.dp))
                }
                Column(
                    Modifier.padding(top = if (LocalSettings.current.mascot) 64.dp else 0.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ValuePill(stringResource(state.phase.label), color)
                    val seconds = (left + 999) / 1000
                    Text(
                        String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60),
                        style = MaterialTheme.typography.displayLarge,
                    )
                    Rounds(state.rounds, LocalSettings.current.roundsBeforeLongBreak)
                }
            }
            if (LocalSettings.current.mascot) Caption(state)

            Row(Modifier.padding(bottom = 28.dp), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
                SideButton(Icons.Rounded.Replay, R.string.focus_reset, state.isStarted || state.rounds > 0) { viewModel.reset() }
                val corner by animateDpAsState(if (state.isRunning) 30.dp else 48.dp, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "play")
                FilledIconButton(
                    {
                        if (!state.isStarted) onReminderSet()
                        viewModel.toggle()
                    },
                    Modifier.size(96.dp),
                    shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = color),
                ) {
                    Icon(
                        if (state.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        stringResource(if (state.isRunning) R.string.focus_pause else R.string.focus_start),
                        Modifier.size(46.dp),
                    )
                }
                SideButton(Icons.Rounded.SkipNext, R.string.focus_skip, true) { viewModel.skip() }
            }

            AmbienceChips(LocalSettings.current.ambience, viewModel::listen)

            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp)) {
                StatTile(
                    Icons.Rounded.Timer, MaterialTheme.colorScheme.primary,
                    DateFormats.duration(context, sessions.sumOf { it.minutes }), stringResource(R.string.focused_today), Modifier.weight(1f),
                )
                StatTile(
                    Icons.Rounded.CheckCircle, MaterialTheme.colorScheme.tertiary,
                    sessions.size.toString(), stringResource(R.string.rounds_today), Modifier.weight(1f),
                )
            }
            if (LocalSettings.current.mascot) JourneyTile(onOpenJourney, Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp))
        }
    }

    if (choosing) {
        AppSheet({ choosing = false }) {
            fun choose(task: Task?) {
                viewModel.choose(task)
                choosing = false
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                item { SheetTitle(stringResource(R.string.focus_choose_task)) }
                item { ChoiceRow(stringResource(R.string.focus_no_task), stored?.taskId == null, { choose(null) }) }
                items(tasks.sortedBy(SortBy.DUE), key = { it.id }) { task ->
                    ChoiceRow(task.title, stored?.taskId == task.id, { choose(task) })
                }
            }
        }
    }
}

/** How long the task takes, and how often the timer has to go round for it. */
@Composable
private fun roundsFor(minutes: Int): String {
    val rounds = (minutes + LocalSettings.current.focusMinutes - 1) / LocalSettings.current.focusMinutes
    return "${DateFormats.duration(LocalContext.current, minutes)} · ${pluralStringResource(R.plurals.focus_rounds, rounds, rounds)}"
}

@Composable
private fun AmbienceChips(chosen: Ambience?, onChoose: (Ambience?) -> Unit) = Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
    val hasMascot = LocalSettings.current.mascot
    Text(
        stringResource(R.string.ambience), Modifier.padding(start = 24.dp, bottom = 6.dp).semantics { heading() },
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
        @Composable
        fun chip(ambience: Ambience?, label: Int, icon: ImageVector) = AppChip(
            chosen == ambience, { onChoose(ambience) }, { Text(stringResource(label)) }, leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) },
        )
        chip(null, R.string.ambience_none, Icons.AutoMirrored.Rounded.VolumeOff)
        Ambience.entries.forEach {
            when (it) {
                Ambience.RAIN -> chip(it, R.string.ambience_rain, Icons.Rounded.WaterDrop)
                Ambience.FOREST -> chip(it, R.string.ambience_forest, Icons.Rounded.Forest)
                Ambience.WAVES -> chip(it, R.string.ambience_waves, Icons.Rounded.Waves)
                Ambience.FIRE -> chip(it, R.string.ambience_fire, Icons.Rounded.LocalFireDepartment)
                Ambience.SNORE -> if (hasMascot) chip(it, R.string.ambience_snore, Icons.Rounded.Bedtime)
            }
        }
    }
}

/** Works the other way round: it sleeps while you focus, and is all there for the break. */
private val FocusState.mood
    get() = when {
        phase != FocusPhase.FOCUS -> Mood.HANG_PARTY
        isRunning -> Mood.HANG_ASLEEP
        else -> Mood.HANG
    }

@Composable
private fun Caption(state: FocusState) {
    val lines = stringArrayResource(
        when {
            state.phase != FocusPhase.FOCUS -> R.array.mascot_during_break
            state.isRunning -> R.array.mascot_during_focus
            state.isStarted -> R.array.mascot_paused
            else -> R.array.mascot_before_focus
        },
    )
    AnimatedContent(
        lines[state.rounds % lines.size], Modifier.padding(start = 32.dp, end = 32.dp, bottom = 20.dp),
        transitionSpec = { fadeIn(tween(220, 90)) togetherWith fadeOut(tween(90)) }, label = "caption",
    ) {
        Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SideButton(icon: ImageVector, label: Int, enabled: Boolean, onClick: () -> Unit) = FilledIconButton(
    onClick, Modifier.size(64.dp), enabled,
    colors = IconButtonDefaults.filledIconButtonColors(
        MaterialTheme.colorScheme.card, MaterialTheme.colorScheme.onSurface,
        disabledContainerColor = MaterialTheme.colorScheme.card.copy(alpha = 0.5f),
    ),
) { Icon(icon, stringResource(label), Modifier.size(28.dp)) }

@Composable
private fun Rounds(done: Int, total: Int) = Row(
    Modifier.padding(top = 8.dp).clearAndSetSemantics {}, Arrangement.spacedBy(6.dp),
) {
    repeat(total) { index ->
        val color = if (index < done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest
        Box(Modifier.size(width = if (index == done) 20.dp else 9.dp, height = 9.dp).background(color, CircleShape))
    }
}
