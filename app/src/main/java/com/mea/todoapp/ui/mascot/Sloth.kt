package com.mea.todoapp.ui.mascot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.mea.todoapp.R
import com.mea.todoapp.domain.Outfit
import com.mea.todoapp.domain.Belongings
import com.mea.todoapp.ui.achievements.look
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

/** What a mood puts on its head, whatever it is wearing otherwise. */
internal enum class Hat { OWN, NIGHTCAP, PARTY, SHADES }

internal enum class Arms { BEHIND, IN_FRONT, RIGHT_ON_CHIN }

/** What the mascot is up to. The hanging ones hold on to the top edge, the others sit on the bottom one. */
enum class Mood(internal val pose: Pose, internal val hat: Hat, internal val arms: Arms, internal val hangs: Boolean, internal val isHappy: Boolean = false) {
    HANG(Poses.hang, Hat.OWN, Arms.BEHIND, true),
    HANG_ASLEEP(Poses.hangAsleep, Hat.NIGHTCAP, Arms.BEHIND, true),
    HANG_PARTY(Poses.oneHand.with(eye = 1f, mouth = 0.8f), Hat.PARTY, Arms.BEHIND, true, true),
    /** These three hold on with the left hand only. */
    HANG_WAVE(Poses.oneHand, Hat.OWN, Arms.BEHIND, true),
    HANG_COOL(Poses.oneHand, Hat.SHADES, Arms.BEHIND, true),
    HANG_NAP(Poses.oneHandAsleep, Hat.NIGHTCAP, Arms.BEHIND, true),
    SIT(Poses.sit, Hat.OWN, Arms.IN_FRONT, false),
    ASLEEP(Poses.sit.with(tilt = 12f, eye = 0f, mouth = 0.2f, look = 0f), Hat.NIGHTCAP, Arms.IN_FRONT, false),
    CHEER(Poses.cheer, Hat.PARTY, Arms.BEHIND, false, true),
    THINK(Poses.think, Hat.OWN, Arms.RIGHT_ON_CHIN, false),
    COOL(Poses.cool, Hat.SHADES, Arms.IN_FRONT, false),
    EAT(Poses.eat, Hat.OWN, Arms.RIGHT_ON_CHIN, false),
    ;

    internal val sleeps get() = hat == Hat.NIGHTCAP
    internal val waves get() = this == HANG_WAVE || this == HANG_PARTY || this == HANG_COOL || this == COOL
}

private fun Pose.with(tilt: Float = this.tilt, eye: Float = this.eye, look: Float = this.look, mouth: Float = this.mouth) =
    Pose(head, tilt, eye, look, mouth, body, hands, elbows, knees, feet)

private object Poses {
    private fun pair(x1: Float, y1: Float, x2: Float, y2: Float) = Offset(x1, y1) to Offset(x2, y2)

    val hang = Pose(
        Offset(100f, 94f), 0f, 0.6f, 0f, 0f, Offset(100f, 156f),
        pair(56f, 8f, 144f, 8f), pair(34f, 74f, 166f, 74f), pair(62f, 214f, 138f, 214f), pair(52f, 188f, 148f, 188f),
    )
    val hangAsleep = Pose(
        Offset(100f, 100f), 9f, 0f, 0f, 0f, Offset(100f, 156f),
        pair(56f, 8f, 144f, 8f), pair(34f, 74f, 166f, 74f), pair(70f, 200f, 130f, 200f), pair(66f, 214f, 134f, 214f),
    )
    val oneHand = Pose(
        Offset(96f, 96f), -8f, 0.62f, 0.8f, 0f, Offset(100f, 156f),
        pair(56f, 8f, 176f, 68f), pair(34f, 74f, 182f, 124f), pair(62f, 214f, 138f, 214f), pair(52f, 188f, 148f, 188f),
    )
    val oneHandAsleep = Pose(
        Offset(100f, 100f), 10f, 0f, 0f, 0f, Offset(100f, 156f),
        pair(56f, 8f, 166f, 184f), pair(34f, 74f, 172f, 140f), pair(70f, 200f, 130f, 200f), pair(66f, 214f, 134f, 214f),
    )
    val sit = Pose(
        Offset(100f, 92f), 0f, 0.6f, 0.4f, 0f, Offset(100f, 158f),
        pair(76f, 170f, 124f, 170f), pair(44f, 166f, 156f, 166f), pair(52f, 196f, 148f, 196f), pair(42f, 214f, 158f, 214f),
    )
    val cheer = Pose(
        Offset(100f, 94f), 0f, 1f, 0f, 1f, Offset(100f, 158f),
        pair(22f, 44f, 178f, 44f), pair(22f, 110f, 178f, 110f), pair(52f, 196f, 148f, 196f), pair(42f, 214f, 158f, 214f),
    )
    val think = Pose(
        Offset(100f, 92f), -6f, 0.75f, -1f, 0f, Offset(100f, 158f),
        pair(76f, 172f, 122f, 126f), pair(44f, 166f, 162f, 172f), pair(52f, 196f, 148f, 196f), pair(42f, 214f, 158f, 214f),
    )
    val eat = Pose(
        Offset(100f, 92f), 4f, 0.45f, 0.6f, 0f, Offset(100f, 158f),
        pair(76f, 172f, 130f, 128f), pair(44f, 166f, 164f, 172f), pair(52f, 196f, 148f, 196f), pair(42f, 214f, 158f, 214f),
    )
    val cool = Pose(
        Offset(100f, 92f), 0f, 0.6f, 0f, 0f, Offset(100f, 158f),
        pair(76f, 170f, 176f, 84f), pair(44f, 166f, 176f, 140f), pair(52f, 196f, 148f, 196f), pair(42f, 214f, 158f, 214f),
    )
}

/** What the mascot is wearing at the moment. */
val LocalOutfits = compositionLocalOf { Belongings.DEFAULT }

/**
 * The mascot. It moves in short spells with rests in between, and after a while it stops altogether:
 * in character, and easy on the battery. A change of mood or a poke gets it going again.
 */
@Composable
fun Sloth(
    mood: Mood,
    modifier: Modifier = Modifier,
    outfits: Set<Outfit> = LocalOutfits.current,
    /** Whenever this changes, something has bumped into it. */
    nudge: Int = 0,
    onPoke: (() -> Unit)? = null,
) {
    val painter = remember { SlothPainter() }
    var from by remember { mutableStateOf(mood.pose) }
    var shown by remember { mutableStateOf(mood) }
    val shift = remember { Animatable(1f) }
    val beat = remember { Animatable(0f) }
    var act by remember { mutableStateOf(Act.BLINK) }
    var pokes by remember { mutableIntStateOf(0) }
    val squash = remember { Animatable(0f) }

    LaunchedEffect(mood) {
        if (mood == shown) return@LaunchedEffect
        from = from.towards(shown.pose, shift.value)
        shift.snapTo(0f)
        shown = mood
        shift.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(mood, pokes) {
        beat.snapTo(0f)
        repeat(BEATS) { count ->
            delay(if (count == 0) 400 else Random.nextLong(900, 3_200))
            act = if (count == 0) Act.BLINK else Act.entries.random()
            beat.animateTo(1f, tween(if (mood.sleeps) 3_400 else 2_600, easing = LinearEasing))
            beat.snapTo(0f)
        }
    }
    var nudged by remember { mutableIntStateOf(nudge) }
    LaunchedEffect(nudge) {
        if (nudge != nudged) pokes++
        nudged = nudge
    }
    LaunchedEffect(pokes) {
        if (pokes == 0) return@LaunchedEffect
        squash.snapTo(1f)
        squash.animateTo(0f, spring(dampingRatio = 0.28f, stiffness = 260f))
    }

    val poke = if (onPoke == null) {
        Modifier
    } else {
        Modifier.clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = stringResource(R.string.mascot_poke)) {
            pokes++
            onPoke()
        }
    }
    val name = stringResource(R.string.mascot_name)
    Spacer(
        modifier
            .then(poke)
            .semantics { contentDescription = name }
            .graphicsLayer {
                scaleY = 1f - squash.value * 0.09f
                scaleX = 1f + squash.value * 0.06f
                transformOrigin = TransformOrigin(0.5f, if (shown.hangs) 0f else 1f)
            }
            .drawBehind {
                val pose = if (shift.value >= 1f) shown.pose else from.towards(shown.pose, shift.value)
                val startled = squash.value.absoluteValue > 0.05f && !shown.isHappy
                with(painter) { draw(shown, if (startled) pose.with(eye = 1f) else pose, motion(shown, beat.value, act), outfits) }
            },
    )
}

/** One piece from the wardrobe on its owner, close up. */
@Composable
fun OutfitPicture(outfit: Outfit, modifier: Modifier = Modifier) {
    val painter = remember { SlothPainter() }
    Spacer(modifier.clipToBounds().drawBehind { with(painter) { closeUp(outfit) } })
}

/** Something small to do during a beat. */
private enum class Act { BLINK, GLANCE, YAWN }

private const val BEATS = 14

/** Everything starts and ends at rest, so that a pause between two beats does not show. */
private fun motion(mood: Mood, beat: Float, act: Act): Motion {
    if (beat <= 0f || beat >= 1f) return Motion()
    val turn = 2 * PI.toFloat() * beat
    val ends = sin(PI.toFloat() * beat)
    fun bump(from: Float, to: Float) = if (beat in from..to) sin(PI.toFloat() * (beat - from) / (to - from)) else 0f
    return Motion(
        breath = sin(turn),
        sway = if (mood.hangs) sin(turn) else 0f,
        wave = if (mood.waves) sin(turn * 3) * ends else 0f,
        hop = if (mood == Mood.CHEER) sin(turn * 1.5f).absoluteValue * ends else 0f,
        // Slowly, like everything it does.
        blink = if (!mood.sleeps && act == Act.BLINK) (bump(0.3f, 0.62f) * 1.6f).coerceAtMost(1f) else 0f,
        yawn = if (!mood.sleeps && !mood.isHappy && mood != Mood.EAT && act == Act.YAWN) (bump(0.15f, 0.85f) * 1.3f).coerceAtMost(1f) else 0f,
        glance = if (act == Act.GLANCE) sin(turn) * 1.4f else 0f,
        snore = if (mood.sleeps) beat else 0f,
        chew = if (mood == Mood.EAT) sin(turn * 3.5f).absoluteValue * ends else 0f,
        eaten = if (mood == Mood.EAT) beat else 0f,
    )
}
