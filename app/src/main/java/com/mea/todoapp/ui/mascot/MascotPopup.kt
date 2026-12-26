package com.mea.todoapp.ui.mascot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mea.todoapp.R
import com.mea.todoapp.ui.components.label
import com.mea.todoapp.ui.theme.card
import com.mea.todoapp.ui.theme.isDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** The mascot as the screens see it. There is only one, so it leaves its place while it is speaking elsewhere. */
@Stable
class MascotStage(val onPoke: (asleep: Boolean) -> Unit) {
    var isAway by mutableStateOf(false)

    /** The middle of the mascot in its usual place, if the screen in front has one. */
    var perch by mutableStateOf<Offset?>(null)
        private set
    private var holder: Any? = null

    /** How many leaves it has caught so far. */
    var caught by mutableIntStateOf(0)

    fun settle(who: Any, at: Offset) {
        holder = who
        perch = at
    }

    /** During a change of screens the next one is there before the last one is gone. */
    fun leave(who: Any) {
        if (holder === who) perch = null
    }
}

val LocalMascotStage = staticCompositionLocalOf { MascotStage {} }

/** The mascot in its usual place on a screen. Climbs out of view while it is speaking at the top of the screen. */
@Composable
fun ResidentSloth(mood: Mood, modifier: Modifier = Modifier, onPoke: () -> Unit = {}) {
    val stage = LocalMascotStage.current
    val away by animateFloatAsState(if (stage.isAway) 1f else 0f, tween(700, easing = FastOutSlowInEasing), label = "away")
    val climb = Modifier.graphicsLayer {
        translationY = -away * size.height * 1.2f
        alpha = (1.6f * (1f - away)).coerceAtMost(1f)
    }
    val me = remember { Any() }
    DisposableEffect(stage) { onDispose { stage.leave(me) } }
    val place = Modifier.onGloballyPositioned { stage.settle(me, it.boundsInRoot().center) }
    Sloth(mood, modifier.then(place).then(climb), nudge = stage.caught) {
        stage.onPoke(mood.sleeps)
        onPoke()
    }
}

/** Comes down on a vine from the top of the screen, says one thing, and takes its time to climb back. */
@Composable
fun MascotPopup(speech: Speech?, onAction: (MascotAction) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val stage = LocalMascotStage.current
    var shown by remember { mutableStateOf<Speech?>(null) }
    var isTalking by remember { mutableStateOf(false) }
    val drop = remember { Animatable(0f) }
    val accessibility = LocalAccessibilityManager.current
    val text = shown?.words?.text().orEmpty()
    val finish by rememberUpdatedState(onDone)
    LaunchedEffect(speech) {
        if (speech != null) {
            isTalking = false
            if (shown != null) delay(180)
            shown = speech
            stage.isAway = true
            launch { drop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 110f)) }
            delay(430)
            isTalking = true
        } else if (shown != null) {
            isTalking = false
            delay(160)
            drop.animateTo(0f, keyframes {
                durationMillis = 1_500
                0.7f at 400
                0.74f at 580
                0.36f at 940
                0.4f at 1_110
            })
            shown = null
            stage.isAway = false
        }
    }
    LaunchedEffect(speech, text, isTalking) {
        if (speech == null || speech.stays || !isTalking) return@LaunchedEffect
        val reading = 3_200L + text.length * 55L + if (speech.action != null) 3_500L else 0L
        delay(accessibility?.calculateRecommendedTimeoutMillis(reading, containsText = true, containsControls = speech.action != null) ?: reading)
        finish()
    }

    val current = shown ?: return
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Row(
        modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .padding(start = 8.dp, end = 12.dp)
            .graphicsLayer { translationY = (drop.value - 1f) * (statusBar + VINE + SLOTH + 24.dp).toPx() }
            .padding(top = statusBar + VINE),
    ) {
        Sloth(
            current.mood,
            Modifier.size(SLOTH * (Pose.WIDTH / Pose.HEIGHT), SLOTH).drawBehind { vine(Offset(size.width * 56f / Pose.WIDTH, size.height * 0.07f), 400.dp.toPx()) },
        ) { stage.onPoke(current.mood.sleeps) }
        AnimatedVisibility(
            isTalking,
            Modifier.weight(1f).padding(top = 6.dp),
            enter = scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), 0.5f, TransformOrigin(0f, 0.25f)) + fadeIn(),
            exit = scaleOut(tween(150), 0.7f, TransformOrigin(0f, 0.25f)) + fadeOut(tween(150)),
        ) { Bubble(current, text, onAction, onDone) }
    }
}

@Composable
private fun Bubble(speech: Speech, text: String, onAction: (MascotAction) -> Unit, onDone: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onDone,
        modifier = Modifier.pointerInput(Unit) {
            detectVerticalDragGestures { _, amount -> if (amount < -8f) onDone() }
        },
        shape = BubbleShape,
        color = if (colors.isDark) colors.surfaceContainerHighest else colors.card,
        shadowElevation = 12.dp,
    ) {
        Column(Modifier.padding(start = 28.dp, end = 18.dp, top = 14.dp, bottom = if (speech.action == null) 16.dp else 8.dp)) {
            Text(stringResource(R.string.mascot_name), style = MaterialTheme.typography.labelLarge, color = colors.primary)
            Text(text, Modifier.padding(top = 2.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyLarge)
            speech.action?.let { action ->
                FilledTonalButton({ onAction(action) }, Modifier.align(Alignment.End).padding(top = 8.dp)) { Text(stringResource(action.label)) }
            }
        }
    }
}

/** What the mascot says while it sits on a screen, to the right of it. */
@Composable
fun SpeechBubble(modifier: Modifier = Modifier, content: @Composable () -> Unit) = Surface(
    modifier, shape = BubbleShape,
    color = if (MaterialTheme.colorScheme.isDark) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.card,
    content = content,
)

/** A rounded box with a tail on its left that points at whoever is speaking. */
private object BubbleShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val tail = 12.dp.toPx()
        val at = 38.dp.toPx()
        val box = Path().apply { addRoundRect(RoundRect(tail, 0f, size.width, size.height, CornerRadius(22.dp.toPx()))) }
        val point = Path().apply {
            moveTo(tail + 1f, at - 11.dp.toPx())
            quadraticTo(tail * 0.7f, at, 0f, at + 5.dp.toPx())
            quadraticTo(tail * 0.8f, at + 9.dp.toPx(), tail + 1f, at + 9.dp.toPx())
            close()
        }
        Outline.Generic(Path.combine(PathOperation.Union, box, point))
    }
}

private fun DrawScope.vine(end: Offset, length: Float) {
    val width = 5.dp.toPx()
    val wave = 3.dp.toPx()
    val step = 34.dp.toPx()
    val path = Path().apply {
        moveTo(end.x, end.y + 10.dp.toPx())
        var y = end.y
        var side = 1f
        lineTo(end.x, y)
        while (y > end.y - length) {
            quadraticTo(end.x + wave * side, y - step / 2, end.x, y - step)
            y -= step
            side = -side
        }
    }
    drawPath(path, VINE_COLOR, style = Stroke(width, cap = StrokeCap.Round))
    var y = end.y - step * 0.55f
    var side = 1f
    while (y > end.y - length) {
        val root = Offset(end.x + side * width / 2, y)
        rotate(if (side > 0) -28f else 208f, root) {
            drawOval(LEAF_COLOR, Offset(root.x, root.y - 4.dp.toPx()), Size(15.dp.toPx(), 8.dp.toPx()))
        }
        y -= step * 0.8f
        side = -side
    }
}

private val VINE = 26.dp
private val SLOTH = 132.dp
private val VINE_COLOR = Color(0xFF4F8A4B)
private val LEAF_COLOR = Color(0xFF6DB465)
