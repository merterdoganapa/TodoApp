package com.mea.todoapp.ui.journey

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mea.todoapp.R
import com.mea.todoapp.data.FocusRepository
import com.mea.todoapp.data.MascotStore
import com.mea.todoapp.domain.Journey
import com.mea.todoapp.domain.Stop
import com.mea.todoapp.domain.arrivals
import com.mea.todoapp.sound.Sound
import com.mea.todoapp.sound.Sounds
import com.mea.todoapp.ui.LocalNow
import com.mea.todoapp.ui.components.AppCard
import com.mea.todoapp.ui.components.BackTopBar
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.Sloth
import com.mea.todoapp.ui.theme.card
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.NumberFormat
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class JourneyState(val journey: Journey, val arrivals: Map<Stop, LocalDate>, val opened: Set<Stop>) {
    /** Cards that nobody has read yet. */
    val unread: Int get() = journey.reached.count { it !in opened }
}

@HiltViewModel
class JourneyViewModel @Inject constructor(focus: FocusRepository, private val store: MascotStore, private val sounds: Sounds, clock: Clock) : ViewModel() {
    val state: StateFlow<JourneyState?> = combine(focus.sessionsSince(Instant.EPOCH), store.opened) { sessions, opened ->
        JourneyState(Journey(sessions.sumOf { it.minutes }), arrivals(sessions, clock.zone), opened)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun open(stop: Stop) {
        sounds.play(Sound.DROP)
        viewModelScope.launch { store.open(stop) }
    }
}

/** "340 m", "1.2 km" */
@Composable
internal fun distance(meters: Int): String =
    if (meters < 1_000) stringResource(R.string.distance_m, meters) else stringResource(R.string.distance_km, NumberFormat.getInstance(LocalConfiguration.current.locales[0]).apply { maximumFractionDigits = 1 }.format(meters / 1_000.0))

/** How far the mascot got, and what it sent from there. */
@Composable
fun JourneyScreen(contentPadding: PaddingValues, onBack: () -> Unit, viewModel: JourneyViewModel = hiltViewModel()) {
    val loaded by viewModel.state.collectAsStateWithLifecycle()
    var showing by rememberSaveable { mutableStateOf<Stop?>(null) }
    val scroll = rememberScrollState()
    Scaffold(topBar = { BackTopBar(stringResource(R.string.journey), onBack) }) { padding ->
        val state = loaded ?: return@Scaffold
        val bend = rowHeight()
        Column(Modifier.padding(top = padding.calculateTopPadding()).verticalScroll(scroll).padding(contentPadding)) {
            Distance(state.journey)
            Trail(state, bend) { stop ->
                viewModel.open(stop)
                showing = stop
            }
        }
        // Starts where the mascot is.
        val density = LocalDensity.current
        val window = LocalWindowInfo.current.containerSize.height
        LaunchedEffect(Unit) {
            val there = with(density) { (bend * (state.journey.reached.size + state.journey.leg)).toPx() }
            if (there > window / 3) scroll.animateScrollTo(there.toInt())
        }
    }
    showing?.let { stop -> PostcardDialog(stop, loaded?.arrivals?.get(stop)) { showing = null } }
}

@Composable
private fun Distance(journey: Journey) = AppCard(Modifier.padding(horizontal = 16.dp)) {
    val colors = MaterialTheme.colorScheme
    val next = journey.next
    Column(Modifier.padding(20.dp), Arrangement.spacedBy(8.dp)) {
        Text(distance(journey.meters), style = MaterialTheme.typography.displaySmall, color = colors.primary)
        Text(stringResource(if (journey.minutes == 0) R.string.journey_none else if (next == null) R.string.journey_done else R.string.journey_text), style = MaterialTheme.typography.bodyLarge)
        if (next != null) {
            LegBar(journey, Modifier.padding(top = 4.dp).height(8.dp))
            Text(
                stringResource(R.string.journey_next, stringResource(next.title), distance(next.meters - journey.meters)) + " · " +
                    pluralStringResource(R.plurals.journey_focus, journey.minutesLeft, journey.minutesLeft),
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LegBar(journey: Journey, modifier: Modifier) {
    val progress by animateFloatAsState(journey.leg, MaterialTheme.motionScheme.slowSpatialSpec(), label = "leg")
    LinearProgressIndicator(
        { progress.coerceIn(0f, 1f) }, modifier.fillMaxWidth().clearAndSetSemantics {}, MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.surfaceContainerHighest, gapSize = 0.dp, drawStopIndicator = {},
    )
}

/** As high as a card with a name and a line below it. They count one by one, since Android enlarges small text more than large. */
@Composable
private fun rowHeight(): Dp = with(LocalDensity.current) { 128.dp + 20.sp.toDp() * (if (fontScale > 1.3f) 2 else 1) + 16.sp.toDp() }

/** A winding path from home at the top to the last stop at the bottom. A row is half a bend. */
@Composable
private fun Trail(state: JourneyState, bend: Dp, onOpen: (Stop) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 12.dp).height(bend * (Stop.entries.size + 1))) {
    val colors = MaterialTheme.colorScheme
    val swing = maxWidth * 0.11f
    // Counted in rows from the top.
    fun x(at: Float): Dp = maxWidth / 2 + swing * sin(PI.toFloat() * at)
    val position = state.journey.reached.size + state.journey.leg + 0.5f
    Spacer(
        Modifier.matchParentSize().drawBehind {
            fun way(from: Float, to: Float) = Path().apply {
                moveTo(x(from).toPx(), from * bend.toPx())
                var at = from
                while (at < to) {
                    at = minOf(at + 0.04f, to)
                    lineTo(x(at).toPx(), at * bend.toPx())
                }
            }
            drawPath(
                way(0.5f, Stop.entries.size + 0.5f), colors.outlineVariant,
                style = Stroke(6.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 16.dp.toPx()))),
            )
            if (position > 0.5f) drawPath(way(0.5f, position), colors.primary, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
        },
    )
    Marker(x(0.5f), bend * 0.5f, Icons.Rounded.Home, isReached = true)
    Text(
        stringResource(R.string.journey_home), Modifier.padding(start = 24.dp).width(x(0.5f) - 60.dp).offset(y = bend / 2 - 12.dp),
        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End,
    )
    Stop.entries.forEach { stop ->
        val row = stop.ordinal + 1
        val center = x(row + 0.5f)
        val isReached = stop in state.journey.reached
        // The card goes where the path leaves more room.
        val isRight = row % 2 == 1
        val room = (if (isRight) maxWidth - center else center) - 40.dp
        Marker(center, bend * (row + 0.5f), if (isReached) null else Icons.Rounded.Lock, isReached)
        val place = if (isRight) Modifier.offset(x = center + 28.dp) else Modifier.offset(x = 12.dp)
        Box(place.offset(y = bend * row).size(room, bend), if (isRight) Alignment.CenterEnd else Alignment.CenterStart) {
            StopCard(stop, isReached, stop in state.opened, state.arrivals[stop]) { onOpen(stop) }
        }
    }
    val isHome = state.journey.minutes == 0
    val far by animateFloatAsState(position, MaterialTheme.motionScheme.slowSpatialSpec(), label = "position")
    // Taking a break, naturally.
    Sloth(if (isHome) Mood.ASLEEP else Mood.SIT, Modifier.offset(x(far) - 30.dp, bend * far - 64.dp).size(60.dp, 72.dp)) {}
}

@Composable
private fun Marker(x: Dp, y: Dp, icon: ImageVector?, isReached: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.offset(x - 14.dp, y - 14.dp).size(28.dp)
            .background(if (isReached) colors.primary else colors.surfaceContainerHighest, CircleShape).border(3.dp, colors.background, CircleShape),
        Alignment.Center,
    ) { if (icon != null) Icon(icon, null, Modifier.size(14.dp), tint = if (isReached) colors.onPrimary else colors.onSurfaceVariant) }
}

@Composable
private fun StopCard(stop: Stop, isReached: Boolean, isOpened: Boolean, arrived: LocalDate?, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val today = LocalNow.current.toLocalDate()
    Column(
        Modifier.widthIn(max = 164.dp).then(if (isReached) Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onOpen) else Modifier).semantics(mergeDescendants = true) {}.padding(4.dp),
        Arrangement.spacedBy(4.dp),
    ) {
        when {
            isReached && isOpened -> PostcardFront(stop, Modifier.fillMaxWidth().graphicsLayer { rotationZ = if (stop.ordinal % 2 == 0) -2f else 2f }.border(1.dp, colors.outlineVariant, RoundedCornerShape(5.dp)).clearAndSetSemantics {})
            isReached -> Envelope()
        }
        Text(stringResource(stop.title), Modifier.padding(top = 2.dp), style = MaterialTheme.typography.titleSmall, color = if (isReached) colors.onSurface else colors.onSurfaceVariant)
        Text(
            if (isReached && !isOpened) stringResource(R.string.card_unread)
            else listOfNotNull(distance(stop.meters), arrived?.let { DateFormats.date(context, it, today) }).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall, color = if (isReached && !isOpened) colors.primary else colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun Envelope() = Box(
    Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFFE9B8)).drawBehind {
        val flap = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width / 2, size.height * 0.56f)
            lineTo(size.width, 0f)
            close()
        }
        drawPath(flap, Color(0xFFF7D68A))
        drawPath(flap, Color(0xFFE0B65C), style = Stroke(1.5.dp.toPx()))
        // Airmail, at walking pace.
        val step = size.width / 14
        repeat(14) { drawLine(if (it % 2 == 0) Color(0xFFE4573D) else Color(0xFF3A7BF0), Offset(it * step + 2f, size.height), Offset((it + 1) * step - 4f, size.height), 7.dp.toPx()) }
        drawCircle(Color(0xFFD9483B), 11.dp.toPx(), Offset(size.width / 2, size.height * 0.54f))
    },
    Alignment.Center,
) { Icon(Icons.Rounded.MailOutline, null, Modifier.padding(top = 5.dp).size(13.dp), tint = Color.White) }

/** The way in from the room and the focus screen. */
@Composable
fun JourneyTile(onClick: () -> Unit, modifier: Modifier = Modifier, viewModel: JourneyViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val journey = state?.journey ?: Journey(0)
    val newest = state?.opened?.maxOrNull()
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(colors.card).clickable(onClick = onClick).padding(16.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        PostcardFront(
            // What is still in its envelope stays a surprise.
            newest ?: Stop.GATE,
            Modifier.width(84.dp).graphicsLayer {
                rotationZ = -4f
                alpha = if (newest == null) 0.45f else 1f
            }.clearAndSetSemantics {},
        )
        Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.journey), Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium)
                val unread = state?.unread ?: 0
                if (unread > 0) {
                    Text(
                        pluralStringResource(R.plurals.cards_new, unread, unread), Modifier.background(colors.primary, CircleShape).padding(horizontal = 9.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall, color = colors.onPrimary,
                    )
                }
            }
            val next = journey.next
            Text(
                if (next == null) stringResource(R.string.journey_done)
                else stringResource(R.string.journey_next, stringResource(next.title), distance(next.meters - journey.meters)),
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            )
            if (next != null) LegBar(journey, Modifier.height(6.dp))
        }
    }
}
