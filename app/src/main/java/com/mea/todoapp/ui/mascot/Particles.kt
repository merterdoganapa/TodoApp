package com.mea.todoapp.ui.mascot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.mea.todoapp.domain.Leaves
import com.mea.todoapp.ui.TaskEvent
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

private val CONFETTI = listOf(
    Color(0xFFFFC93C), Color(0xFFFF7A6B), Color(0xFF5BE0B0), Color(0xFF8257E5), Color(0xFF4C9AFF), Color(0xFFE4573D),
)

private class Scrap(random: Random) {
    /** From the left or the right corner, as if fired from two small cannons. */
    val left = random.nextBoolean()
    val speedX = random.nextFloat() * 1.05f + 0.1f
    val speedY = random.nextFloat() * 0.95f + 0.85f
    val delay = random.nextFloat() * 0.12f
    val spin = random.nextFloat() * 1_400f - 700f
    val flutter = random.nextFloat() * 6f + 5f
    val width = random.nextFloat() * 5f + 6f
    val height = random.nextFloat() * 7f + 6f
    val round = random.nextInt(4) == 0
    val color = CONFETTI.random(random)
}

/** One burst of confetti over everything for each new [round] above zero. Touches go through it. */
@Composable
fun Confetti(round: Int, modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    if (round == 0) return
    val scraps = remember(round) { List(110) { Scrap(Random(round * 1_000 + it)) } }
    val time = remember(round) { Animatable(0f) }
    LaunchedEffect(round) {
        time.animateTo(1f, tween(3_200, easing = LinearEasing))
        onDone()
    }
    if (time.value >= 1f) return
    Spacer(
        modifier.fillMaxSize().drawBehind {
            scraps.forEach { scrap ->
                val t = (time.value - scrap.delay) * 2.1f
                if (t <= 0f) return@forEach
                // Air slows a scrap down sideways, gravity takes over downwards.
                val reach = scrap.speedX * (1f - 1f / (1f + 2.2f * t)) * 0.95f
                val x = if (scrap.left) reach * size.width else size.width * (1f - reach)
                val y = size.height * (0.72f - scrap.speedY * t * 1.25f + 0.78f * t * t)
                if (y > size.height || y < -40f) return@forEach
                val center = Offset(x + sin(t * scrap.flutter) * 10.dp.toPx(), y)
                val turned = cos(t * scrap.flutter * 1.6f)
                val box = Size(scrap.width.dp.toPx(), scrap.height.dp.toPx() * turned.absoluteValue.coerceAtLeast(0.15f))
                val alpha = ((1f - time.value) * 4f).coerceAtMost(1f)
                rotate(scrap.spin * t, center) {
                    val corner = Offset(center.x - box.width / 2, center.y - box.height / 2)
                    if (scrap.round) drawOval(scrap.color, corner, box, alpha) else drawRect(scrap.color, corner, box, alpha)
                }
            }
        },
    )
}

private class Flight(val id: Int, val from: Offset, val to: Offset, val isCaught: Boolean, val index: Int)

/** Leaves that fly from whatever was just finished to the mascot, which catches them without having done anything for it. */
@Composable
fun LeafFlights(events: Flow<TaskEvent>, gifts: Flow<Int>, touch: () -> Offset, modifier: Modifier = Modifier) {
    val stage = LocalMascotStage.current
    val flights = remember { mutableStateListOf<Flight>() }
    val rise = with(LocalDensity.current) { 130.dp.toPx() }
    LaunchedEffect(events, gifts) {
        var count = 0
        val earned = events.map { event ->
            when (event) {
                TaskEvent.COMPLETED -> Leaves.TASK
                TaskEvent.HABIT_DONE -> Leaves.HABIT
                else -> 0
            }
        }
        merge(earned, gifts).collect { leaves ->
            val from = touch()
            val perch = stage.perch.takeUnless { stage.isAway }
            repeat(leaves) { flights += Flight(count++, from, perch ?: (from - Offset(0f, rise)), perch != null, it) }
        }
    }
    flights.forEach { flight ->
        key(flight.id) {
            FlyingLeaf(flight, modifier) {
                flights -= flight
                if (flight.isCaught) stage.caught++
            }
        }
    }
}

@Composable
private fun FlyingLeaf(flight: Flight, modifier: Modifier, onDone: () -> Unit) {
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(flight.index * 130L)
        time.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        onDone()
    }
    val path = remember { Path() }
    Spacer(
        modifier.fillMaxSize().drawBehind {
            val t = time.value
            if (t <= 0f || t >= 1f) return@drawBehind
            val side = if (flight.index % 2 == 0) 1f else -1f
            val bend = Offset(flight.from.x + side * 90.dp.toPx(), minOf(flight.from.y, flight.to.y) - 30.dp.toPx())
            val at = flight.from * ((1 - t) * (1 - t)) + bend * (2 * t * (1 - t)) + flight.to * (t * t)
            val half = 15.dp.toPx() * (if (t < 0.25f) 0.5f + 3f * t else 1.25f - 0.75f * (t - 0.25f) / 0.75f)
            rotate(side * (t * 420f - 40f), at) {
                path.rewind()
                path.moveTo(at.x - half, at.y)
                path.quadraticTo(at.x, at.y - half * 0.95f, at.x + half, at.y)
                path.quadraticTo(at.x, at.y + half * 0.95f, at.x - half, at.y)
                val alpha = ((1f - t) * 7f).coerceAtMost(1f)
                drawPath(path, LEAF, alpha)
                drawLine(LEAF_RIB, Offset(at.x - half * 1.3f, at.y), Offset(at.x + half * 0.7f, at.y), 2.dp.toPx(), StrokeCap.Round, alpha = alpha)
            }
        },
    )
}

private val LEAF = Color(0xFF6DB465)
private val LEAF_RIB = Color(0xFF3F7A3B)

/** A few sparks that fly off when [done] turns true, drawn around the content without taking room. */
@Composable
fun Modifier.sparks(done: Boolean, color: Color): Modifier {
    val time = remember { Animatable(1f) }
    var before by remember { mutableStateOf(done) }
    LaunchedEffect(done) {
        if (done && !before) {
            before = true
            time.snapTo(0f)
            time.animateTo(1f, tween(520, easing = LinearOutSlowInEasing))
        }
        before = done
    }
    return drawBehind {
        val t = time.value
        if (t >= 1f) return@drawBehind
        repeat(SPARKS) { index ->
            val angle = 2 * PI.toFloat() * index / SPARKS + 0.2f
            val distance = size.minDimension * (0.42f + 0.42f * t * if (index % 2 == 0) 1f else 0.75f)
            val at = center + Offset(cos(angle), sin(angle)) * distance
            val spark = if (index % 2 == 0) color else CONFETTI[index % CONFETTI.size]
            drawCircle(spark, (if (index % 2 == 0) 2.6f else 2f).dp.toPx() * (1f - t * 0.6f), at, alpha = 1f - t * t)
        }
    }
}

private const val SPARKS = 10
