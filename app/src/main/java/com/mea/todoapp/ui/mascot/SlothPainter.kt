package com.mea.todoapp.ui.mascot

import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.util.lerp
import com.mea.todoapp.domain.Outfit
import com.mea.todoapp.domain.Slot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Where everything is, in a space that is [WIDTH] wide and [HEIGHT] high. The left side comes first in every pair. */
internal class Pose(
    val head: Offset,
    val tilt: Float,
    /** 0 is asleep, 1 is wide awake. A sloth rarely gets past a half. */
    val eye: Float,
    val look: Float,
    val mouth: Float,
    val body: Offset,
    val hands: Pair<Offset, Offset>,
    val elbows: Pair<Offset, Offset>,
    val knees: Pair<Offset, Offset>,
    val feet: Pair<Offset, Offset>,
) {
    fun towards(other: Pose, by: Float) = Pose(
        lerp(head, other.head, by), lerp(tilt, other.tilt, by), lerp(eye, other.eye, by), lerp(look, other.look, by), lerp(mouth, other.mouth, by),
        lerp(body, other.body, by), hands.towards(other.hands, by), elbows.towards(other.elbows, by),
        knees.towards(other.knees, by), feet.towards(other.feet, by),
    )

    private fun Pair<Offset, Offset>.towards(other: Pair<Offset, Offset>, by: Float) =
        lerp(first, other.first, by) to lerp(second, other.second, by)

    companion object {
        const val WIDTH = 200f
        const val HEIGHT = 240f
    }
}

/** What moves on top of a pose. All of it is zero or one at rest. */
internal class Motion(
    /** From -1 to 1. */
    val breath: Float = 0f,
    val sway: Float = 0f,
    val wave: Float = 0f,
    val hop: Float = 0f,
    val blink: Float = 0f,
    val yawn: Float = 0f,
    val glance: Float = 0f,
    /** How far the letters of its snoring have risen, 0 for none. */
    val snore: Float = 0f,
    val chew: Float = 0f,
    /** How much of the leaf in its hand is gone. */
    val eaten: Float = 0f,
)

/** Draws the sloth. Holds on to its path, since it draws many times a second. */
internal class SlothPainter {
    private val path = Path()

    fun DrawScope.draw(mood: Mood, pose: Pose, motion: Motion, outfits: Set<Outfit>) {
        val unit = min(size.width / Pose.WIDTH, size.height / Pose.HEIGHT)
        val left = (size.width - Pose.WIDTH * unit) / 2
        // Hangs from the top edge or sits on the bottom one.
        val top = if (mood.hangs) 0f else size.height - Pose.HEIGHT * unit
        withTransform({
            translate(left, top)
            scale(unit, unit, Offset.Zero)
            if (mood.hangs) rotate(motion.sway * 3.5f, Offset(100f, 0f)) else translate(0f, -motion.hop * 12f)
        }) { sloth(mood, pose, motion, outfits) }
    }

    private fun DrawScope.sloth(mood: Mood, pose: Pose, motion: Motion, outfits: Set<Outfit>) {
        val body = pose.body
        val shoulders = body + Offset(-31f, -34f) to body + Offset(31f, -34f)
        val hips = body + Offset(-25f, 34f) to body + Offset(25f, 34f)
        val lift = Offset(0f, -motion.hop * 10f)
        val waving = Offset(motion.wave * 13f, motion.wave * motion.wave * 3f)
        val hands = pose.hands.first + (if (mood.hangs) Offset.Zero else lift) to pose.hands.second + waving + (if (mood.hangs) Offset.Zero else lift)

        fun arm(right: Boolean) =
            if (right) limb(shoulders.second, pose.elbows.second + waving * 0.3f, hands.second, 23f)
            else limb(shoulders.first, pose.elbows.first, hands.first, 23f)

        if (mood.arms == Arms.BEHIND) {
            arm(right = false)
            arm(right = true)
        }
        val swell = 1f + motion.breath * 0.025f
        oval(body, 46f * swell, 54f * swell, color = FUR)
        oval(body + Offset(0f, 8f), 30f * swell, 38f * swell, color = BELLY)
        limb(hips.first, pose.knees.first, pose.feet.first, 25f)
        limb(hips.second, pose.knees.second, pose.feet.second, 25f)
        // Whatever rattles comes off for the night.
        for (outfit in outfits) if (!mood.sleeps || outfit == Outfit.SCARF) wearAroundNeck(outfit, body)
        if (mood.arms != Arms.BEHIND) {
            arm(right = false)
            if (mood.arms == Arms.IN_FRONT) arm(right = true)
        }

        val head = pose.head + Offset(0f, -motion.breath * 1.6f)
        withTransform({
            translate(head.x, head.y)
            rotate(pose.tilt + motion.sway * 1.5f, Offset.Zero)
        }) { head(mood, pose, motion, outfits) }
        if (mood == Mood.EAT) leaf(hands.second, motion.eaten)
        if (mood.arms == Arms.RIGHT_ON_CHIN) arm(right = true)
        if (motion.snore > 0f) snoring(head + Offset(46f, -44f), motion.snore)
    }

    private fun DrawScope.head(mood: Mood, pose: Pose, motion: Motion, outfits: Set<Outfit>) {
        // A mood can bring its own hat or its own glasses.
        val onHead = outfits.firstOrNull { it.slot == Slot.HEAD && (mood.hat == Hat.OWN || mood.hat == Hat.SHADES) }
        val onFace = outfits.firstOrNull { it.slot == Slot.FACE && !mood.sleeps && mood.hat != Hat.SHADES }
        if (mood.hat != Hat.NIGHTCAP && mood.hat != Hat.PARTY && (onHead == null || onHead in OVER_HAIR)) {
            for ((x, y) in TUFT) {
                path.rewind()
                path.moveTo(x * 0.4f, -34f)
                path.quadraticTo(x * 0.6f, -46f, x, y)
                drawPath(path, ARM, style = Stroke(7f, cap = StrokeCap.Round))
            }
        }
        oval(Offset.Zero, 50f, 42f, color = FUR)
        oval(Offset(-15f, 4f), 24f, 26f, color = FACE)
        oval(Offset(15f, 4f), 24f, 26f, color = FACE)
        oval(Offset(0f, 12f), 33f, 23f, color = FACE)
        oval(Offset(-22f, 2f), 17f, 9.5f, -28f, PATCH)
        oval(Offset(22f, 2f), 17f, 9.5f, 28f, PATCH)
        oval(Offset(-31f, 17f), 7f, 5f, color = CHEEK)
        oval(Offset(31f, 17f), 7f, 5f, color = CHEEK)

        val open = pose.eye * (1f - motion.blink) * (1f - motion.yawn)
        if (mood.hat != Hat.SHADES && onFace != Outfit.HEART_GLASSES) {
            eye(-18f, open, pose.look + motion.glance, mood.isHappy)
            eye(18f, open, pose.look + motion.glance, mood.isHappy)
        }

        path.rewind()
        path.moveTo(-7f, 9f)
        path.quadraticTo(0f, 5.5f, 7f, 9f)
        path.quadraticTo(7f, 16f, 0f, 17f)
        path.quadraticTo(-7f, 16f, -7f, 9f)
        drawPath(path, DARK)
        oval(Offset(-2.5f, 10f), 2f, 1.1f, -15f, Color.White.copy(alpha = 0.5f))
        mouth(max(pose.mouth, max(motion.yawn, motion.chew * 0.45f)))

        onFace?.let { wear(it) }
        onHead?.let { wear(it) }
        when (mood.hat) {
            Hat.OWN -> Unit
            Hat.NIGHTCAP -> nightcap()
            Hat.PARTY -> partyHat()
            Hat.SHADES -> shades()
        }
    }

    private fun DrawScope.eye(x: Float, open: Float, look: Float, happy: Boolean) {
        when {
            happy -> drawArc(Color.White, 198f, 144f, false, Offset(x - 6f, -3f), Size(12f, 12f), style = Stroke(3f, cap = StrokeCap.Round))
            open <= 0.08f -> drawArc(FACE, 22f, 136f, false, Offset(x - 6f, -8f), Size(12f, 12f), style = Stroke(2.6f, cap = StrokeCap.Round))
            else -> {
                path.rewind()
                path.addOval(Rect(Offset(x, 0f), 7.6f))
                clipPath(path) {
                    oval(Offset(x, 0f), 7.6f, 7.6f, color = Color.White)
                    val pupil = Offset(x + look.coerceIn(-1f, 1f) * 2.2f, 1f)
                    oval(pupil, 5f, 5f, color = DARK)
                    oval(pupil + Offset(1.8f, -2f), 1.7f, 1.7f, color = Color.White)
                    // The lid. It is what makes a sloth look like one.
                    drawRect(PATCH, Offset(x - 9f, -9f), Size(18f, 18f * (1f - open)))
                }
            }
        }
    }

    private fun DrawScope.mouth(open: Float) {
        path.rewind()
        if (open <= 0.05f) {
            path.moveTo(-17f, 18f)
            path.quadraticTo(-9f, 26f, 0f, 23f)
            path.quadraticTo(9f, 26f, 17f, 18f)
            drawPath(path, DARK, style = Stroke(2.6f, cap = StrokeCap.Round))
            return
        }
        val half = 12f * (0.6f + 0.4f * open)
        val bottom = 20f + 17f * open
        path.moveTo(-half, 20f)
        path.quadraticTo(0f, 18f, half, 20f)
        path.quadraticTo(9f, bottom, 0f, bottom)
        path.quadraticTo(-9f, bottom, -half, 20f)
        drawPath(path, DARK)
        if (open > 0.4f) oval(Offset(0f, 18f + 15f * open), 5f, 3f, color = TONGUE)
    }

    private fun DrawScope.wear(outfit: Outfit) {
        when (outfit) {
            Outfit.HEADBAND -> headband()
            Outfit.FLOWER -> flower()
            Outfit.CAP -> cap()
            Outfit.BEANIE -> beanie()
            Outfit.HEADPHONES -> headphones()
            Outfit.TOP_HAT -> topHat()
            Outfit.CROWN -> crown()
            Outfit.GLASSES -> glasses()
            Outfit.HEART_GLASSES -> heartGlasses()
            Outfit.MONOCLE -> monocle()
            // These belong around the neck.
            Outfit.WHISTLE, Outfit.SCARF, Outfit.BOW_TIE, Outfit.MEDAL -> Unit
        }
    }

    private fun DrawScope.wearAroundNeck(outfit: Outfit, body: Offset) {
        when (outfit) {
            Outfit.WHISTLE -> whistle(body)
            Outfit.SCARF -> scarf(body)
            Outfit.BOW_TIE -> bowTie(body)
            Outfit.MEDAL -> medal(body)
            else -> Unit
        }
    }

    private fun DrawScope.flower() {
        val at = Offset(27f, -31f)
        repeat(5) { petal ->
            val angle = 2 * PI.toFloat() * petal / 5
            oval(at + Offset(sin(angle), -cos(angle)) * 8.5f, 6.5f, 6.5f, color = PINK)
        }
        oval(at, 5.5f, 5.5f, color = GOLD)
    }

    /** The upper half of whatever covers the top of the head. */
    private fun DrawScope.dome(height: Float, color: Color) {
        path.rewind()
        path.moveTo(-45f, -17f)
        path.cubicTo(-46f, -height, -24f, -height - 6f, 0f, -height - 6f)
        path.cubicTo(24f, -height - 6f, 46f, -height, 45f, -17f)
        path.quadraticTo(0f, -34f, -45f, -17f)
        drawPath(path, color)
    }

    private fun DrawScope.cap() {
        dome(48f, BLUE)
        path.rewind()
        path.moveTo(-34f, -25f)
        path.quadraticTo(0f, -44f, 34f, -25f)
        path.quadraticTo(0f, -8f, -34f, -25f)
        drawPath(path, NAVY)
        oval(Offset(0f, -54f), 4f, 3f, color = NAVY)
    }

    private fun DrawScope.beanie() {
        dome(52f, TEAL)
        oval(Offset(0f, -62f), 9f, 9f, color = Color.White)
        path.rewind()
        path.moveTo(-43f, -20f)
        path.quadraticTo(0f, -37f, 43f, -20f)
        drawPath(path, MINT, style = Stroke(13f, cap = StrokeCap.Round))
        for (x in -3..3) drawLine(TEAL, Offset(x * 11f, -33f + x * x * 1.1f), Offset(x * 11.4f, -24f + x * x * 1.1f), 2.4f, StrokeCap.Round)
    }

    private fun DrawScope.headphones() {
        path.rewind()
        path.moveTo(-50f, -2f)
        path.cubicTo(-52f, -72f, 52f, -72f, 50f, -2f)
        drawPath(path, DARK, style = Stroke(7f, cap = StrokeCap.Round))
        for (side in floatArrayOf(-1f, 1f)) {
            drawRoundRect(SALMON, Offset(side * 51f - 8f, -16f), Size(16f, 32f), CornerRadius(8f))
            drawRoundRect(DARK, Offset(side * 45f - 3f, -12f), Size(6f, 24f), CornerRadius(3f))
        }
    }

    private fun DrawScope.topHat() = rotate(-7f, Offset(0f, -30f)) {
        path.rewind()
        path.moveTo(-24f, -34f)
        path.lineTo(-28f, -78f)
        path.quadraticTo(0f, -86f, 28f, -78f)
        path.lineTo(24f, -34f)
        path.close()
        drawPath(path, DARK)
        path.rewind()
        path.moveTo(-24.5f, -41f)
        path.quadraticTo(0f, -35f, 24.5f, -41f)
        drawPath(path, RED, style = Stroke(9f))
        oval(Offset(0f, -33f), 43f, 7.5f, color = DARK)
        oval(Offset(0f, -34.5f), 34f, 3.5f, color = Color.White.copy(alpha = 0.13f))
    }

    private fun DrawScope.crown() {
        path.rewind()
        path.moveTo(-30f, -29f)
        path.lineTo(-36f, -60f)
        path.lineTo(-17f, -47f)
        path.lineTo(0f, -70f)
        path.lineTo(17f, -47f)
        path.lineTo(36f, -60f)
        path.lineTo(30f, -29f)
        path.quadraticTo(0f, -42f, -30f, -29f)
        path.close()
        drawPath(path, GOLD)
        drawPath(path, GOLD, style = Stroke(4f, join = StrokeJoin.Round))
        oval(Offset(-36f, -61f), 4.5f, 4.5f, color = SALMON)
        oval(Offset(0f, -71f), 5f, 5f, color = MINT)
        oval(Offset(36f, -61f), 4.5f, 4.5f, color = SALMON)
        oval(Offset(0f, -45f), 5.5f, 6.5f, color = PURPLE)
        oval(Offset(-19f, -40f), 3.4f, 3.4f, color = Color.White)
        oval(Offset(19f, -40f), 3.4f, 3.4f, color = Color.White)
    }

    private fun DrawScope.glasses() {
        for (side in floatArrayOf(-1f, 1f)) {
            drawCircle(Color.White.copy(alpha = 0.16f), 13f, Offset(side * 18f, 0f))
            drawCircle(DARK, 13f, Offset(side * 18f, 0f), style = Stroke(3.4f))
            drawLine(DARK, Offset(side * 31f, -2f), Offset(side * 47f, -6f), 3.4f, StrokeCap.Round)
        }
        drawLine(DARK, Offset(-6f, -2f), Offset(6f, -2f), 3.4f, StrokeCap.Round)
    }

    private fun DrawScope.heartGlasses() {
        for (side in floatArrayOf(-1f, 1f)) {
            drawLine(PINK, Offset(side * 26f, -5f), Offset(side * 47f, -7f), 4f, StrokeCap.Round)
            val x = side * 18f
            path.rewind()
            path.moveTo(x, 14f)
            path.cubicTo(x - 24f, -1f, x - 13f, -18f, x, -7f)
            path.cubicTo(x + 13f, -18f, x + 24f, -1f, x, 14f)
            drawPath(path, PINK)
            drawPath(path, PINK, style = Stroke(3f, join = StrokeJoin.Round))
            drawLine(Color.White.copy(alpha = 0.55f), Offset(x - 8f, -5f), Offset(x - 5f, 1f), 3.2f, StrokeCap.Round)
        }
        drawLine(PINK, Offset(-6f, -3f), Offset(6f, -3f), 4f, StrokeCap.Round)
    }

    private fun DrawScope.monocle() {
        path.rewind()
        path.moveTo(30f, 6f)
        path.quadraticTo(45f, 22f, 36f, 44f)
        drawPath(path, GOLD, style = Stroke(2.2f, cap = StrokeCap.Round))
        drawCircle(Color.White.copy(alpha = 0.2f), 14f, Offset(18f, 0f))
        drawCircle(GOLD, 14f, Offset(18f, 0f), style = Stroke(4f))
        // One eyebrow goes up, as it should.
        drawArc(DARK, 205f, 120f, false, Offset(-30f, -19f), Size(22f, 14f), style = Stroke(3f, cap = StrokeCap.Round))
    }

    private fun DrawScope.scarf(body: Offset) {
        val end = body + Offset(20f, 16f)
        drawLine(TEAL, body + Offset(15f, -20f), end, 15f, StrokeCap.Butt)
        for (step in 0..2) {
            val at = body + Offset(16.6f + step * 1.8f, -8f + step * 9f)
            drawLine(Color.White, at + Offset(-7.4f, 1f), at + Offset(7.4f, -1f), 2.6f)
        }
        path.rewind()
        path.moveTo(body.x - 33f, body.y - 34f)
        path.quadraticTo(body.x, body.y + 2f, body.x + 33f, body.y - 34f)
        drawPath(path, TEAL, style = Stroke(16f, cap = StrokeCap.Round))
        drawPath(path, MINT, style = Stroke(3f, cap = StrokeCap.Round))
    }

    private fun DrawScope.bowTie(body: Offset) {
        val knot = body + Offset(0f, -13f)
        for (side in floatArrayOf(-1f, 1f)) {
            path.rewind()
            path.moveTo(knot.x, knot.y)
            path.lineTo(knot.x + side * 21f, knot.y - 11f)
            path.quadraticTo(knot.x + side * 25f, knot.y, knot.x + side * 21f, knot.y + 11f)
            path.close()
            drawPath(path, PURPLE)
            drawPath(path, PURPLE, style = Stroke(4f, join = StrokeJoin.Round))
            oval(knot + Offset(side * 14f, 0f), 2.4f, 2.4f, color = GOLD)
        }
        drawRoundRect(NAVY, knot - Offset(5.5f, 6.5f), Size(11f, 13f), CornerRadius(4f))
    }

    private fun DrawScope.medal(body: Offset) {
        val disc = body + Offset(0f, 7f)
        drawLine(BLUE, body + Offset(-24f, -36f), disc, 9f, StrokeCap.Round)
        drawLine(RED, body + Offset(24f, -36f), disc, 9f, StrokeCap.Round)
        drawCircle(GOLD, 13f, disc)
        drawCircle(Color(0xFFE0A21E), 9.5f, disc, style = Stroke(2f))
        // First in the one discipline it knows.
        path.rewind()
        path.moveTo(disc.x - 3.5f, disc.y - 4f)
        path.lineTo(disc.x + 3.5f, disc.y - 4f)
        path.lineTo(disc.x - 3.5f, disc.y + 4f)
        path.lineTo(disc.x + 3.5f, disc.y + 4f)
        drawPath(path, DARK, style = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    /** What is left of a leaf held at [hand]. */
    private fun DrawScope.leaf(hand: Offset, eaten: Float) {
        val left = 1f - eaten * 0.95f
        rotate(-52f, hand) {
            drawLine(LEAF_DARK, hand, hand + Offset(12f, 0f), 3f, StrokeCap.Round)
            clipRect(right = hand.x + 8f + 36f * left) {
                path.rewind()
                path.moveTo(hand.x + 8f, hand.y)
                path.quadraticTo(hand.x + 22f, hand.y - 17f, hand.x + 44f, hand.y)
                path.quadraticTo(hand.x + 22f, hand.y + 17f, hand.x + 8f, hand.y)
                drawPath(path, LEAF)
                drawLine(LEAF_DARK, hand + Offset(8f, 0f), hand + Offset(38f, 0f), 2f, StrokeCap.Round)
            }
        }
    }

    private fun DrawScope.headband() {
        path.rewind()
        path.moveTo(-45f, -19f)
        path.quadraticTo(0f, -34f, 45f, -19f)
        drawPath(path, RED, style = Stroke(10f))
        drawPath(path, Color.White, style = Stroke(2f))
    }

    private fun DrawScope.nightcap() {
        path.rewind()
        path.moveTo(-44f, -20f)
        path.quadraticTo(-30f, -66f, 10f, -62f)
        path.quadraticTo(48f, -62f, 62f, -22f)
        path.quadraticTo(50f, -38f, 44f, -20f)
        path.quadraticTo(0f, -36f, -44f, -20f)
        drawPath(path, CAP)
        path.rewind()
        path.moveTo(-45f, -18f)
        path.quadraticTo(0f, -35f, 45f, -18f)
        drawPath(path, Color.White, style = Stroke(11f, cap = StrokeCap.Round))
        oval(Offset(62f, -18f), 8f, 8f, color = Color.White)
    }

    private fun DrawScope.partyHat() {
        path.rewind()
        path.moveTo(-20f, -34f)
        path.lineTo(4f, -82f)
        path.lineTo(24f, -33f)
        path.quadraticTo(2f, -42f, -20f, -34f)
        drawPath(path, PURPLE)
        oval(Offset(4f, -82f), 7f, 7f, color = GOLD)
        oval(Offset(-4f, -46f), 3.4f, 3.4f, color = GOLD)
        oval(Offset(9f, -54f), 3.4f, 3.4f, color = MINT)
        oval(Offset(12f, -40f), 3.4f, 3.4f, color = SALMON)
    }

    private fun DrawScope.shades() {
        drawLine(DARK, Offset(-46f, -6f), Offset(46f, -6f), 4f, StrokeCap.Round)
        for (x in floatArrayOf(-18f, 18f)) {
            drawRoundRect(DARK, Offset(x - 14f, -9f), Size(28f, 19f), CornerRadius(8f))
            drawLine(Color.White.copy(alpha = 0.35f), Offset(x - 6f, -4f), Offset(x - 1f, 3f), 3f, StrokeCap.Round)
        }
    }

    /** A coach needs one. It has never been heard. */
    private fun DrawScope.whistle(body: Offset) {
        path.rewind()
        path.moveTo(body.x - 24f, body.y - 36f)
        path.quadraticTo(body.x, body.y + 8f, body.x + 24f, body.y - 36f)
        drawPath(path, RED, style = Stroke(3f, cap = StrokeCap.Round))
        oval(body + Offset(1f, -8f), 7f, 7f, color = GOLD)
        drawRect(GOLD, body + Offset(1f, -15f), Size(13f, 6f))
        oval(body + Offset(1f, -8f), 2.6f, 2.6f, color = DARK)
    }

    private fun DrawScope.snoring(from: Offset, risen: Float) {
        repeat(3) { index ->
            val progress = risen * 1.9f - index * 0.45f
            if (progress <= 0f || progress >= 1f) return@repeat
            val side = 8f + 7f * progress
            val at = from + Offset(16f * progress + 5f * sin(progress * 6f), -34f * progress)
            path.rewind()
            path.moveTo(at.x, at.y)
            path.lineTo(at.x + side, at.y)
            path.lineTo(at.x, at.y + side)
            path.lineTo(at.x + side, at.y + side)
            // Edged in white, to be seen on a dark card as well as on a light page.
            val alpha = sin(progress * PI.toFloat())
            drawPath(path, Color.White, alpha, Stroke(7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, CAP, alpha, Stroke(3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    private fun DrawScope.limb(from: Offset, bend: Offset, to: Offset, width: Float) {
        val direction = (to - bend).let { it / it.getDistance().coerceAtLeast(1f) }
        val across = Offset(-direction.y, direction.x)
        for (claw in -1..1) {
            val root = to + across * (claw * width * 0.3f)
            drawLine(CLAW, root, root + direction * (width * 0.78f) + across * (claw * 1.2f), width * 0.25f, StrokeCap.Round)
        }
        path.rewind()
        path.moveTo(from.x, from.y)
        path.quadraticTo(bend.x, bend.y, to.x, to.y)
        drawPath(path, ARM, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    private fun DrawScope.oval(center: Offset, x: Float, y: Float, degrees: Float = 0f, color: Color) = rotate(degrees, center) {
        drawOval(color, Offset(center.x - x, center.y - y), Size(x * 2, y * 2))
    }

    /** The part of the mascot where [outfit] goes, as large as it gets. */
    fun DrawScope.closeUp(outfit: Outfit) {
        val aroundNeck = outfit.slot == Slot.NECK
        val part = if (aroundNeck) Rect(48f, 88f, 152f, 192f) else Rect(33f, 6f, 167f, 140f)
        val unit = min(size.width / part.width, size.height / part.height)
        withTransform({
            translate(size.width / 2 - part.center.x * unit, size.height / 2 - part.center.y * unit)
            scale(unit, unit, Offset.Zero)
        }) { sloth(Mood.SIT, Mood.SIT.pose, Motion(), setOf(outfit)) }
    }

    private companion object {
        val BLUE = Color(0xFF3B82F6)
        val NAVY = Color(0xFF27447F)
        val TEAL = Color(0xFF1F9D8B)
        val PINK = Color(0xFFF26D9B)
        val LEAF = Color(0xFF6DB465)
        val LEAF_DARK = Color(0xFF3F7A3B)
        val FUR = Color(0xFFA17B5B)
        val ARM = Color(0xFF8E6A4C)
        val BELLY = Color(0xFFC6A686)
        val FACE = Color(0xFFF6E6CC)
        val PATCH = Color(0xFF6A4B36)
        val DARK = Color(0xFF33231A)
        val CLAW = Color(0xFFE6CB9E)
        val CHEEK = Color(0x99F2A08A)
        val TONGUE = Color(0xFFE8705F)
        val RED = Color(0xFFE4573D)
        val CAP = Color(0xFF5C78D6)
        val PURPLE = Color(0xFF8257E5)
        val GOLD = Color(0xFFFFC93C)
        val MINT = Color(0xFF5BE0B0)
        val SALMON = Color(0xFFFF7A6B)
        /** What leaves the hair on top in sight. */
        val OVER_HAIR = setOf(Outfit.HEADBAND, Outfit.FLOWER, Outfit.HEADPHONES)
        val TUFT = arrayOf(-9f to -50f, 2f to -54f, 12f to -48f)
    }
}
