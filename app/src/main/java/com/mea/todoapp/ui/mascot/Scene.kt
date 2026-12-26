package com.mea.todoapp.ui.mascot

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mea.todoapp.domain.Decor
import com.mea.todoapp.domain.Outfit
import com.mea.todoapp.domain.Spot

/** Hours at which the mascot is asleep. */
internal val NIGHT = setOf(23, 0, 1, 2, 3, 4)

/** The mascot at home, with something to say. */
@Composable
internal fun Scene(hour: Int, words: Words, mood: Mood, outfits: Set<Outfit>, decor: Set<Decor>, onPoke: () -> Unit) {
    val isNight = hour in NIGHT || hour in 21..22
    // Like the mascot, the things around it come to rest after a while.
    val seconds = remember { Animatable(0f) }
    val isLively = decor.any { it.isLively }
    LaunchedEffect(isLively) {
        if (isLively) repeat(2) {
            seconds.snapTo(0f)
            seconds.animateTo(DECOR_SECONDS.toFloat(), tween(DECOR_SECONDS * 1_000, easing = LinearEasing))
        }
    }
    val lift by animateDpAsState(if (Decor.CUSHION in decor) 14.dp else 0.dp, label = "cushion")
    Box(
        Modifier.fillMaxWidth().height(292.dp).clip(MaterialTheme.shapes.extraLarge).drawBehind {
            scenery(hour, isNight)
            decor.sortedBy { it.spot }.forEach { decor(it, place(it.spot), if (it.spot == Spot.SKY) density * 0.86f else density, seconds.value, isNight, size.width / density) }
        },
    ) {
        Sloth(
            mood, Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 32.dp + lift).size(156.dp, 187.dp), outfits,
            onPoke = onPoke,
        )
        SpeechBubble(Modifier.align(Alignment.TopStart).padding(start = 154.dp, top = 76.dp, end = 14.dp)) {
            AnimatedContent(words.text(), transitionSpec = { fadeIn(tween(200, 80)) togetherWith fadeOut(tween(80)) }, label = "words") {
                Text(
                    it, Modifier.padding(start = 26.dp, end = 16.dp, top = 12.dp, bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium, maxLines = 5, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun DrawScope.place(spot: Spot): Offset = when (spot) {
    Spot.SEAT -> onBranch(84.dp.toPx(), sink = 3f)
    Spot.MIDDLE -> onBranch(size.width * 0.55f)
    Spot.END -> onBranch(size.width * 0.73f)
    Spot.VISITOR -> onBranch(size.width * 0.89f)
    Spot.TOP -> Offset.Zero
    Spot.SKY -> Offset(size.width * 0.61f, 42.dp.toPx())
}

private fun DrawScope.branch(): List<Offset> {
    val y = size.height - 34.dp.toPx()
    return listOf(
        Offset(-20f, y + 6.dp.toPx()), Offset(size.width * 0.3f, y - 4.dp.toPx()),
        Offset(size.width * 0.6f, y + 8.dp.toPx()), Offset(size.width * 0.93f, y - 12.dp.toPx()),
    )
}

/** The top of the branch at [x]. */
private fun DrawScope.onBranch(x: Float, sink: Float = 2f): Offset {
    val (a, b, c, d) = branch()
    fun at(t: Float) = a * ((1 - t) * (1 - t) * (1 - t)) + b * (3 * t * (1 - t) * (1 - t)) + c * (3 * t * t * (1 - t)) + d * (t * t * t)
    var low = 0f
    var high = 1f
    repeat(12) {
        val middle = (low + high) / 2
        if (at(middle).x < x) low = middle else high = middle
    }
    return Offset(x, at(low).y - (12 - sink).dp.toPx())
}

/** A branch with a view. The sky follows the time of day. */
private fun DrawScope.scenery(hour: Int, isNight: Boolean) {
    val (top, bottom) = when {
        isNight -> Color(0xFF1A2348) to Color(0xFF46569A)
        hour in 17..20 || hour in 5..6 -> Color(0xFFF7A072) to Color(0xFFFFE3C2)
        else -> Color(0xFF9FD8EC) to Color(0xFFE4F6E4)
    }
    drawRect(Brush.verticalGradient(listOf(top, bottom)))
    val sun = Offset(size.width - 46.dp.toPx(), 48.dp.toPx())
    if (isNight) {
        drawCircle(Color(0xFFFFF3CF), 17.dp.toPx(), sun)
        drawCircle(top, 15.dp.toPx(), sun + Offset(8.dp.toPx(), -5.dp.toPx()))
        STARS.forEach { (x, y) -> drawCircle(Color.White.copy(alpha = 0.8f), 1.5.dp.toPx(), Offset(x * size.width, y * size.height)) }
    } else {
        drawCircle(Color(0x55FFFFFF), 30.dp.toPx(), sun)
        drawCircle(Color(0xFFFFDC73), 18.dp.toPx(), sun)
    }
    // Hills far away, then the branch.
    val far = if (isNight) Color(0xFF2E3C70) else Color(0xFF9CCF9A)
    drawOval(far, Offset(-size.width * 0.2f, size.height * 0.74f), Size(size.width * 0.9f, size.height * 0.6f))
    drawOval(far.copy(alpha = 0.75f), Offset(size.width * 0.35f, size.height * 0.68f), Size(size.width, size.height * 0.7f))
    val (a, b, c, d) = branch()
    val branch = Path().apply {
        moveTo(a.x, a.y)
        cubicTo(b.x, b.y, c.x, c.y, d.x, d.y)
    }
    drawPath(branch, Color(0xFF5B4030), style = Stroke(24.dp.toPx(), cap = StrokeCap.Round))
    drawPath(branch, Color(0xFF765541), style = Stroke(13.dp.toPx(), cap = StrokeCap.Round))
    LEAVES.forEach { (x, lift, turn) ->
        val root = Offset(x * size.width, size.height - (34 + lift).dp.toPx())
        rotate(turn, root) {
            drawOval(if (turn > 0) Color(0xFF5AA152) else Color(0xFF7CC173), Offset(root.x, root.y - 7.dp.toPx()), Size(30.dp.toPx(), 14.dp.toPx()))
        }
    }
}

private val STARS = listOf(0.08f to 0.1f, 0.2f to 0.24f, 0.33f to 0.08f, 0.47f to 0.17f, 0.6f to 0.06f, 0.7f to 0.2f, 0.93f to 0.3f)
private val LEAVES = listOf(
    Triple(0.6f, 8f, -58f), Triple(0.72f, 14f, -120f), Triple(0.76f, 14f, -42f), Triple(0.8f, -4f, 48f), Triple(0.9f, 14f, -76f), Triple(0.93f, 12f, -12f), Triple(0.91f, 6f, 40f),
)
