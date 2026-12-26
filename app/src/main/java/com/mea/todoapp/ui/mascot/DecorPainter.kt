package com.mea.todoapp.ui.mascot

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.mea.todoapp.domain.Decor
import com.mea.todoapp.domain.Spot
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import kotlin.math.sin

/** How long everything takes to be back where it started. */
internal const val DECOR_SECONDS = 60

/** Whether it moves or shines. */
internal val Decor.isLively: Boolean
    get() = when (this) {
        Decor.CUSHION, Decor.BUNTING, Decor.CLOCK, Decor.STATUE -> false
        else -> true
    }

/** One thing for the mascot's place, on its own. */
@Composable
fun DecorPicture(decor: Decor, modifier: Modifier = Modifier) = Spacer(
    modifier.clipToBounds().drawBehind {
        val box = decor.box
        val scale = minOf(size.width / box.width, size.height / box.height)
        decor(decor, center - box.center * scale, scale, span = box.width)
    },
)

/** The room it takes around the point it stands on, hangs from or floats at. */
private val Decor.box: Rect
    get() = when (this) {
        Decor.CUSHION -> Rect(-64f, -48f, 64f, 22f)
        Decor.MUG -> Rect(-28f, -50f, 28f, 4f)
        Decor.PLANT -> Rect(-30f, -62f, 30f, 2f)
        Decor.BUNTING, Decor.LIGHTS -> Rect(16f, -20f, 96f, 52f)
        Decor.CLOCK -> Rect(-28f, -52f, 28f, 2f)
        Decor.LANTERN -> Rect(-28f, -56f, 28f, 3f)
        Decor.KITE -> Rect(-36f, -32f, 36f, 50f)
        Decor.RADIO -> Rect(-36f, -62f, 40f, 6f)
        Decor.BALLOON -> Rect(-32f, -34f, 32f, 34f)
        Decor.SNAIL -> Rect(-28f, -38f, 28f, 8f)
        Decor.STATUE -> Rect(-34f, -72f, 34f, 2f)
    }

/**
 * Draws [decor] at [at], with [scale] pixels to a unit. [seconds] runs up to [DECOR_SECONDS] and starts over.
 * What hangs from above goes from [at] to the right for [span] units.
 */
internal fun DrawScope.decor(decor: Decor, at: Offset, scale: Float, seconds: Float = 0f, isNight: Boolean = false, span: Float = 0f) =
    withTransform({
        translate(at.x, at.y)
        scale(scale, scale, Offset.Zero)
    }) {
        when (decor) {
            Decor.CUSHION -> cushion()
            Decor.MUG -> mug(seconds)
            Decor.PLANT -> plant(seconds)
            Decor.BUNTING -> bunting(span)
            Decor.CLOCK -> clock()
            Decor.LANTERN -> lantern(seconds, isNight)
            Decor.KITE -> kite(seconds)
            Decor.LIGHTS -> lights(span, seconds, isNight)
            Decor.RADIO -> radio(seconds, isNight)
            Decor.BALLOON -> balloon(seconds)
            Decor.SNAIL -> snail(seconds)
            Decor.STATUE -> statue()
        }
    }

/** Between -1 and 1 and back in [period] seconds, starting at rest. */
private fun swing(seconds: Float, period: Int, shift: Float = 0f) = sin(2 * PI.toFloat() * (seconds / period + shift))

private fun line(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun path(vararg points: Float, close: Boolean = true) = Path().apply {
    moveTo(points[0], points[1])
    for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
    if (close) close()
}

private fun DrawScope.box(color: Color, left: Float, top: Float, width: Float, height: Float, corner: Float = 0f) =
    drawRoundRect(color, Offset(left, top), Size(width, height), CornerRadius(corner))

private fun DrawScope.oval(color: Color, x: Float, y: Float, width: Float, height: Float) =
    drawOval(color, Offset(x - width / 2, y - height / 2), Size(width, height))

private fun DrawScope.cushion() {
    listOf(-58f, 58f).forEach { x -> listOf(-24f, -4f).forEach { drawCircle(Color(0xFFFFC93C), 5f, Offset(x, it)) } }
    box(Color(0xFFA83B56), -58f, -27f, 116f, 29f, 13f)
    box(Color(0xFFCE4F6D), -58f, -29f, 116f, 27f, 12f)
    drawLine(Color(0x66FFFFFF), Offset(-42f, -23f), Offset(30f, -23f), 2.5f, StrokeCap.Round)
}

private fun DrawScope.mug(seconds: Float) {
    for (i in 0..1) {
        val steam = Path().apply {
            moveTo(-7f + i * 8f, -29f)
            for (step in 1..7) lineTo(-7f + i * 8f + sin(step * 0.9f + 2 * PI.toFloat() * seconds / 3) * 0.35f * step, -29f - step * 2.4f)
        }
        drawPath(steam, Color.White.copy(alpha = 0.75f), style = line(2f))
    }
    drawArc(Color(0xFFC24A33), -90f, 180f, false, Offset(5f, -20f), Size(14f, 14f), style = line(4f))
    box(Color(0xFFE4573D), -16f, -26f, 27f, 26f, 6f)
    oval(Color(0xFFF08A73), -2.5f, -25f, 27f, 6f)
    oval(Color(0xFF4B2E20), -2.5f, -24.5f, 22f, 4f)
    // A closed eye. The mug is not awake either.
    drawArc(Color.White, 20f, 140f, false, Offset(-8.5f, -17f), Size(12f, 8f), style = line(2f))
}

private fun DrawScope.plant(seconds: Float) {
    val sway = swing(seconds, 6) * 2.5f
    LEAF_TURNS.forEachIndexed { i, (turn, length) ->
        rotate(turn + sway * (if (i % 2 == 0) 1f else 0.6f), Offset(0f, -22f)) {
            val leaf = Path().apply {
                moveTo(0f, -20f)
                quadraticTo(-9f, -22f - length * 0.6f, 0f, -22f - length)
                quadraticTo(9f, -22f - length * 0.6f, 0f, -20f)
            }
            drawPath(leaf, if (i % 2 == 0) Color(0xFF3F9A5B) else Color(0xFF66BF74))
            drawLine(Color(0x55184D2B), Offset(0f, -22f), Offset(0f, -18f - length * 0.7f), 1.2f)
        }
    }
    drawPath(path(-13f, -20f, 13f, -20f, 9.5f, 0f, -9.5f, 0f), Color(0xFFC96F4A))
    box(Color(0xFFDD8760), -15.5f, -25f, 31f, 7f, 2.5f)
}

private val LEAF_TURNS = listOf(-62f to 24f, 58f to 25f, -32f to 33f, 30f to 32f, 0f to 38f)

/** Hangs down in arcs between its nails. */
private class Rope(private val span: Float, private val sag: Float) {
    private val arcs = (span / 112f).roundToInt().coerceAtLeast(1)
    fun at(part: Float) = Offset(part * span, 3f + sag * sin(PI.toFloat() * part * arcs).absoluteValue)
    fun path() = Path().apply {
        moveTo(0f, 3f)
        val steps = arcs * 16
        for (i in 1..steps) at(i.toFloat() / steps).let { lineTo(it.x, it.y) }
    }
}

private fun DrawScope.bunting(span: Float) {
    val rope = Rope(span, 11f)
    val flags = (span / 22f).roundToInt()
    for (i in 0 until flags) {
        val from = rope.at((i + 0.14f) / flags)
        val to = rope.at((i + 0.86f) / flags)
        drawPath(path(from.x, from.y, to.x, to.y, (from.x + to.x) / 2, (from.y + to.y) / 2 + 17f), FLAGS[i % FLAGS.size])
    }
    drawPath(rope.path(), Color(0xFFFFF8EA), style = line(2f))
}

private val FLAGS = listOf(Color(0xFFE4573D), Color(0xFFFFC93C), Color(0xFF2FA98C), Color(0xFF5B8DEF), Color(0xFFB667D9))

private fun DrawScope.lights(span: Float, seconds: Float, isNight: Boolean) {
    val rope = Rope(span, 13f)
    drawPath(rope.path(), Color(0xFF3B4A3F), style = line(1.6f))
    val bulbs = (span / 19f).roundToInt()
    for (i in 0 until bulbs) {
        val at = rope.at((i + 0.5f) / bulbs) + Offset(0f, 6f)
        val color = BULBS[i % BULBS.size]
        val shine = 0.72f + 0.28f * swing(seconds, 4, shift = i * 0.37f)
        if (isNight) drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.55f * shine), Color.Transparent), at, 17f), 17f, at)
        box(Color(0xFF3B4A3F), at.x - 1.8f, at.y - 6.5f, 3.6f, 3.6f, 1f)
        oval(color.copy(alpha = if (isNight) shine else 0.95f), at.x, at.y + 1f, 7.5f, 10f)
        oval(Color.White.copy(alpha = 0.6f * shine), at.x - 1.2f, at.y - 1f, 2f, 3.4f)
    }
}

private val BULBS = listOf(Color(0xFFFFD257), Color(0xFFFF8A70), Color(0xFF7FE0B4), Color(0xFF8FC2FF))

private fun DrawScope.clock() {
    val metal = Color(0xFF3C7F8C)
    listOf(-1f, 1f).forEach { side ->
        drawLine(metal, Offset(side * 9f, -8f), Offset(side * 13f, -1.5f), 4f, StrokeCap.Round)
        rotate(side * 34f, Offset(0f, -22f)) { drawArc(Color(0xFFFFC93C), 180f, 180f, true, Offset(-8f, -49f), Size(16f, 14f)) }
    }
    drawLine(metal, Offset(0f, -44f), Offset(0f, -40f), 3f, StrokeCap.Round)
    drawCircle(metal, 19.5f, Offset(0f, -22f))
    drawCircle(Color(0xFFFFFBF0), 15f, Offset(0f, -22f))
    for (i in 0..3) rotate(i * 90f, Offset(0f, -22f)) { drawLine(Color(0xFFB9AE9A), Offset(0f, -34.5f), Offset(0f, -32f), 2f, StrokeCap.Round) }
    // Ten past ten since anyone can remember.
    drawLine(Color(0xFF3A2A20), Offset(0f, -22f), Offset(-6f, -26f), 2.6f, StrokeCap.Round)
    drawLine(Color(0xFF3A2A20), Offset(0f, -22f), Offset(8.5f, -27f), 2.2f, StrokeCap.Round)
    drawCircle(Color(0xFFE4573D), 2f, Offset(0f, -22f))
}

private fun DrawScope.lantern(seconds: Float, isNight: Boolean) {
    val flicker = 1f + 0.08f * swing(seconds, 2) + 0.05f * swing(seconds, 3)
    val flame = Offset(0f, -19f)
    if (isNight) drawCircle(Brush.radialGradient(listOf(Color(0x99FFD98A), Color(0x33FFC45E), Color.Transparent), flame, 62f * flicker), 62f * flicker, flame)
    val iron = Color(0xFF3D4650)
    drawArc(iron, 180f, 180f, false, Offset(-10f, -53f), Size(20f, 26f), style = line(2.4f))
    box(if (isNight) Color(0xFFFFE6A8) else Color(0xCCEAF6F4), -11f, -34f, 22f, 28f, 4f)
    val fire = Path().apply {
        moveTo(0f, flame.y - 9f * flicker)
        quadraticTo(8f, flame.y + 2f, 0f, flame.y + 8f)
        quadraticTo(-8f, flame.y + 2f, 0f, flame.y - 9f * flicker)
    }
    drawPath(fire, Color(0xFFF7933C))
    oval(Color(0xFFFFE27A), 0f, flame.y + 3.5f, 5f, 8f)
    listOf(-11f, 11f).forEach { drawLine(iron, Offset(it, -33f), Offset(it, -6f), 2.6f) }
    drawPath(path(-13f, -33f, 13f, -33f, 7f, -41f, -7f, -41f), iron)
    box(iron, -14.5f, -7f, 29f, 7f, 2.5f)
}

private fun DrawScope.kite(seconds: Float) = rotate(14f + swing(seconds, 5) * 7f, Offset.Zero) {
    translate(top = swing(seconds, 6) * 3f) {
        val tail = Path().apply {
            moveTo(0f, 24f)
            for (step in 1..12) lineTo(sin(step * 0.75f + 2 * PI.toFloat() * seconds / 3) * step * 0.45f, 24f + step * 1.9f)
        }
        drawPath(tail, Color(0xFFFFF8EA), style = line(1.8f))
        listOf(5, 10).forEach { step ->
            val x = sin(step * 0.75f + 2 * PI.toFloat() * seconds / 3) * step * 0.45f
            val y = 24f + step * 1.9f
            drawPath(path(x, y, x - 5f, y - 3f, x - 5f, y + 3f), Color(0xFFFFC93C))
            drawPath(path(x, y, x + 5f, y - 3f, x + 5f, y + 3f), Color(0xFFFFC93C))
        }
        drawPath(path(0f, -28f, 0f, -5f, -19f, -5f), Color(0xFFE4573D))
        drawPath(path(0f, -28f, 19f, -5f, 0f, -5f), Color(0xFFFFC93C))
        drawPath(path(-19f, -5f, 0f, -5f, 0f, 24f), Color(0xFF5B8DEF))
        drawPath(path(0f, -5f, 19f, -5f, 0f, 24f), Color(0xFF2FA98C))
    }
}

private fun DrawScope.radio(seconds: Float, isNight: Boolean) {
    drawLine(Color(0xFF8C8C8C), Offset(16f, -32f), Offset(27f, -56f), 2f, StrokeCap.Round)
    drawCircle(Color(0xFF8C8C8C), 2.4f, Offset(27f, -56f))
    box(Color(0xFF1F6F63), -29f, -34f, 58f, 34f, 8f)
    box(Color(0xFF2FA98C), -29f, -35f, 58f, 32f, 8f)
    drawCircle(Color(0xFFFFF4DC), 12f, Offset(-13f, -19f))
    drawCircle(Color(0xFFCDB88D), 8.5f, Offset(-13f, -19f))
    drawCircle(Color(0xFF6B5636), 3f, Offset(-13f, -19f))
    box(Color(0xFFFFF4DC), 4f, -29f, 20f, 8f, 2f)
    drawLine(Color(0xFFE4573D), Offset(11f, -28f), Offset(11f, -22f), 1.6f)
    listOf(8f, 19f).forEach { drawCircle(Color(0xFFFFC93C), 3.6f, Offset(it, -12f)) }
    for (i in 0..1) {
        val rise = (seconds / 5 + i * 0.5f) % 1f
        val note = Offset(-18f + i * 12f + sin(rise * 6f) * 3f, -40f - rise * 17f)
        val ink = (if (isNight) Color(0xFFFFE6A8) else Color(0xFF3A2A20)).copy(alpha = sin(PI.toFloat() * rise).coerceIn(0f, 1f))
        oval(ink, note.x, note.y, 6f, 4.6f)
        drawLine(ink, Offset(note.x + 2.4f, note.y), Offset(note.x + 2.4f, note.y - 10f), 1.6f)
        drawLine(ink, Offset(note.x + 2.4f, note.y - 10f), Offset(note.x + 6f, note.y - 7.5f), 1.8f, StrokeCap.Round)
    }
}

private fun DrawScope.balloon(seconds: Float) = translate(swing(seconds, 20) * 5f, swing(seconds, 10) * 3f) {
    listOf(-1f, 1f).forEach { drawLine(Color(0xFF7A5A3C), Offset(it * 11f, 8f), Offset(it * 5f, 23f), 1.2f) }
    val skin = Path().apply {
        moveTo(0f, -32f)
        cubicTo(32f, -32f, 28f, 2f, 7f, 14f)
        lineTo(-7f, 14f)
        cubicTo(-28f, 2f, -32f, -32f, 0f, -32f)
    }
    drawPath(skin, Color(0xFFE4573D))
    listOf(34f to Color(0xFFFFE3B0), 19f to Color(0xFFE4573D), 7f to Color(0xFFFFE3B0)).forEach { (width, color) ->
        val stripe = Path().apply {
            moveTo(0f, -32f)
            cubicTo(width * 0.66f, -30f, width * 0.6f, 2f, width * 0.14f, 14f)
            lineTo(-width * 0.14f, 14f)
            cubicTo(-width * 0.6f, 2f, -width * 0.66f, -30f, 0f, -32f)
        }
        drawPath(stripe, color)
    }
    box(Color(0xFF8B5E3C), -6.5f, 22f, 13f, 10f, 2.5f)
    box(Color(0xFFB07B4F), -7.5f, 21f, 15f, 3.6f, 1.5f)
}

/** It does get somewhere, in its own time. */
private fun DrawScope.snail(seconds: Float) = translate(swing(seconds, DECOR_SECONDS) * 7f) {
    val skin = Color(0xFFE8C48F)
    listOf(-17f to -26f, -21f to -23f).forEach { (x, y) ->
        drawLine(skin, Offset(-15f, -10f), Offset(x, y), 2.4f, StrokeCap.Round)
        drawCircle(Color(0xFF3A2A20), 2.2f, Offset(x, y))
    }
    val body = Path().apply {
        moveTo(24f, 0f)
        lineTo(-17f, 0f)
        cubicTo(-26f, 0f, -24f, -15f, -15f, -14f)
        cubicTo(-9f, -13f, -10f, -7f, -4f, -7f)
        lineTo(8f, -7f)
        quadraticTo(16f, -6f, 24f, 0f)
    }
    drawPath(body, skin)
    drawCircle(Color(0xFFB9673E), 12f, Offset(3f, -15f))
    drawArc(Color(0xFFF0B07C), 20f, 300f, false, Offset(-4.5f, -22.5f), Size(15f, 15f), style = line(2.4f))
    drawArc(Color(0xFFF0B07C), 200f, 250f, false, Offset(-0.5f, -18.5f), Size(7f, 7f), style = line(2.2f))
    drawArc(Color(0xFF3A2A20), 30f, 110f, false, Offset(-22f, -10f), Size(6f, 5f), style = line(1.4f))
}

private fun DrawScope.statue() {
    val stone = Color(0xFFB9BDC2)
    val shade = Color(0xFF969BA2)
    val light = Color(0xFFD6D9DC)
    box(shade, -24f, -8f, 48f, 8f, 2f)
    box(stone, -20f, -20f, 40f, 13f, 1.5f)
    box(Color(0xFFD9B65A), -9f, -16.5f, 18f, 6f, 1.5f)
    // The same as the model, only a little livelier.
    oval(stone, 0f, -33f, 32f, 30f)
    oval(light, 0f, -31f, 19f, 20f)
    listOf(-1f, 1f).forEach { side ->
        drawLine(shade, Offset(side * 14f, -40f), Offset(side * 7f, -26f), 7f, StrokeCap.Round)
        oval(shade, side * 10f, -20f, 13f, 7f)
    }
    drawCircle(stone, 15f, Offset(0f, -54f))
    oval(light, 0f, -52.5f, 23f, 19f)
    listOf(-1f, 1f).forEach { side ->
        rotate(side * 24f, Offset(side * 5.5f, -54f)) { oval(shade, side * 5.5f, -54f, 8f, 5.5f) }
        drawLine(Color(0xFF5D6268), Offset(side * 7.5f, -54f), Offset(side * 4f, -54f), 1.6f, StrokeCap.Round)
    }
    oval(Color(0xFF6E747B), 0f, -50f, 5f, 3.6f)
    drawArc(Color(0xFF6E747B), 30f, 120f, false, Offset(-4f, -50.5f), Size(8f, 5f), style = line(1.4f))
}

/** Across how much of the place something reaches. */
internal val Decor.spans: Boolean get() = spot == Spot.TOP
