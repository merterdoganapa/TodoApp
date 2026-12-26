package com.mea.todoapp.ui.journey

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.mea.todoapp.domain.Outfit
import com.mea.todoapp.domain.Stop
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.Motion
import com.mea.todoapp.ui.mascot.SlothPainter

/** The picture on a postcard, drawn in a space that is 300 wide and 200 high. The mascot is always in it: it sent the card, after all. */
internal fun DrawScope.scenery(stop: Stop, outfits: Set<Outfit>, painter: SlothPainter) {
    // Fills the card, whatever is left over is cut off by the caller.
    val scale = maxOf(size.width / 300f, size.height / 200f)
    withTransform({
        translate((size.width - 300f * scale) / 2, (size.height - 200f * scale) / 2)
        scale(scale, scale, Offset.Zero)
    }) {
        fun mascot(mood: Mood, x: Float, y: Float, height: Float) {
            val width = height * 200f / 240f
            inset(x, y, size.width - x - width, size.height - y - height) { with(painter) { draw(mood, mood.pose, Motion(), outfits) } }
        }
        when (stop) {
            Stop.GATE -> gate { mascot(Mood.ASLEEP, 176f, 82f, 104f) }
            Stop.BUS_STOP -> busStop { mascot(Mood.THINK, 96f, 54f, 104f) }
            Stop.PARK -> park { mascot(Mood.EAT, 104f, 50f, 104f) }
            Stop.POND -> pond { mascot(Mood.SIT, 16f, 72f, 112f) }
            Stop.COAST -> coast { mascot(Mood.COOL, 26f, 72f, 112f) }
            Stop.BRIDGE -> bridge { mascot(Mood.THINK, 100f, 42f, 98f) }
            Stop.BALLOONS -> balloons { mascot(Mood.HANG_WAVE, 118f, 82f, 100f) }
            Stop.MOUNTAIN -> mountain { mascot(Mood.CHEER, 98f, 46f, 104f) }
            Stop.CAMP -> camp { mascot(Mood.ASLEEP, 148f, 84f, 104f) }
            Stop.ISLAND -> island { mascot(Mood.COOL, 152f, 62f, 112f) }
        }
    }
}

private fun DrawScope.sky(top: Color, middle: Color, bottom: Color? = null) =
    drawRect(Brush.verticalGradient(listOfNotNull(top, middle, bottom), 0f, 160f), Offset.Zero, Size(300f, 200f))

private fun DrawScope.box(color: Color, left: Float, top: Float, width: Float, height: Float, corner: Float = 0f) =
    drawRoundRect(color, Offset(left, top), Size(width, height), CornerRadius(corner))

private fun DrawScope.oval(color: Color, x: Float, y: Float, width: Float, height: Float) =
    drawOval(color, Offset(x - width / 2, y - height / 2), Size(width, height))

private fun DrawScope.shape(color: Color, vararg points: Float) = drawPath(outline(*points).apply { close() }, color)

private fun DrawScope.stroke(color: Color, width: Float, vararg points: Float) =
    drawPath(outline(*points), color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

private fun outline(vararg points: Float) = Path().apply {
    moveTo(points[0], points[1])
    for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
}

private fun DrawScope.arc(color: Color, width: Float, left: Float, top: Float, w: Float, h: Float, from: Float, sweep: Float) =
    drawArc(color, from, sweep, false, Offset(left, top), Size(w, h), style = Stroke(width, cap = StrokeCap.Round))

private fun DrawScope.cloud(x: Float, y: Float, scale: Float = 1f, color: Color = Color(0xE6FFFFFF)) {
    oval(color, x, y, 44f * scale, 16f * scale)
    oval(color, x - 8f * scale, y - 6f * scale, 22f * scale, 18f * scale)
    oval(color, x + 9f * scale, y - 4f * scale, 18f * scale, 14f * scale)
}

private fun DrawScope.tree(x: Float, y: Float, scale: Float, color: Color) {
    box(Color(0xFF7A563F), x - 3f * scale, y - 26f * scale, 6f * scale, 26f * scale, 2f * scale)
    drawCircle(color, 18f * scale, Offset(x, y - 40f * scale))
    drawCircle(color, 13f * scale, Offset(x - 13f * scale, y - 30f * scale))
    drawCircle(color, 13f * scale, Offset(x + 13f * scale, y - 30f * scale))
    drawCircle(Color(0x33FFFFFF), 8f * scale, Offset(x - 5f * scale, y - 46f * scale))
}

/** The house is still in sight. */
private fun DrawScope.gate(mascot: () -> Unit) {
    sky(Color(0xFFA9DCF2), Color(0xFFEFFAE6))
    drawCircle(Color(0xFFFFDC73), 15f, Offset(258f, 34f))
    cloud(120f, 34f)
    cloud(206f, 56f, 0.7f)
    oval(Color(0xFFA9D79B), 60f, 170f, 300f, 130f)
    oval(Color(0xFF8CCB85), 260f, 186f, 330f, 110f)
    // Home, with smoke from the chimney.
    box(Color(0xFFB5563F), 76f, 60f, 9f, 20f)
    drawCircle(Color(0x99FFFFFF), 5f, Offset(82f, 50f))
    drawCircle(Color(0x77FFFFFF), 7f, Offset(90f, 38f))
    box(Color(0xFFFFF3DC), 34f, 86f, 60f, 44f, 2f)
    shape(Color(0xFFD9644A), 26f, 90f, 64f, 56f, 102f, 90f)
    box(Color(0xFF8A5A3C), 56f, 104f, 16f, 26f, 3f)
    box(Color(0xFF8FD0E8), 40f, 98f, 11f, 11f, 2f)
    box(Color(0xFF8FD0E8), 78f, 98f, 11f, 11f, 2f)
    // Not a long way.
    drawPath(
        Path().apply {
            moveTo(58f, 130f)
            cubicTo(66f, 160f, 110f, 150f, 118f, 200f)
            lineTo(196f, 200f)
            cubicTo(170f, 150f, 82f, 152f, 72f, 130f)
            close()
        },
        Color(0xFFF1DDB4),
    )
    listOf(0f, 18f, 36f, 54f, 72f, 90f).forEach { x ->
        box(Color.White, x - 4f, 150f, 9f, 42f, 3f)
        box(Color.White, 202f + x, 150f, 9f, 42f, 3f)
    }
    listOf(160f, 176f).forEach { y ->
        box(Color(0xFFF1F1EA), -4f, y, 100f, 5f, 2f)
        box(Color(0xFFF1F1EA), 198f, y, 110f, 5f, 2f)
    }
    mascot()
    listOf(20f to 192f, 74f to 196f, 214f to 196f, 284f to 192f).forEachIndexed { i, (x, y) -> flower(x, y, if (i % 2 == 0) Color(0xFFE86A92) else Color(0xFFFFC93C)) }
}

private fun DrawScope.flower(x: Float, y: Float, color: Color) {
    stroke(Color(0xFF4E9A58), 2f, x, y, x, y - 12f)
    for (i in 0..4) rotate(i * 72f, Offset(x, y - 14f)) { drawCircle(color, 3f, Offset(x, y - 18f)) }
    drawCircle(Color(0xFFFFF3CF), 2.4f, Offset(x, y - 14f))
}

/** The bus came. That was too fast. */
private fun DrawScope.busStop(mascot: () -> Unit) {
    sky(Color(0xFFFFD9A8), Color(0xFFFFF4DF))
    listOf(4f to 60f, 34f to 84f, 62f to 48f, 98f to 76f, 206f to 72f, 236f to 50f, 268f to 80f).forEachIndexed { i, (x, y) ->
        box(if (i % 2 == 0) Color(0xFFF0B98C) else Color(0xFFE8A97C), x, y, 32f, 100f, 2f)
        for (row in 0..3) for (column in 0..1) box(Color(0x88FFF3CF), x + 7f + column * 11f, y + 8f + row * 14f, 6f, 8f, 1f)
    }
    box(Color(0xFFD9CDBE), 0f, 146f, 300f, 54f)
    box(Color(0xFF6D6A72), 0f, 172f, 300f, 28f)
    for (x in 0..5) box(Color(0xFFF7E3A1), 8f + x * 56f, 184f, 30f, 4f, 2f)
    // The back of the bus.
    box(Color(0xFF2F7CC0), 246f, 122f, 78f, 46f, 7f)
    box(Color(0xFFBFE6F5), 254f, 129f, 20f, 15f, 3f)
    box(Color(0xFFBFE6F5), 280f, 129f, 26f, 15f, 3f)
    box(Color(0xFFE4573D), 247f, 152f, 6f, 7f, 2f)
    drawCircle(Color(0xFF33313A), 9f, Offset(272f, 168f))
    drawCircle(Color(0xFFB9B6C0), 3.5f, Offset(272f, 168f))
    listOf(140f, 152f, 162f).forEachIndexed { i, y -> stroke(Color(0x99FFFFFF), 3f, 212f + i * 6f, y, 236f, y) }
    // The shelter.
    box(Color(0x55BFE6F5), 72f, 62f, 144f, 92f, 3f)
    box(Color(0xFF3E5C6E), 66f, 54f, 156f, 9f, 4f)
    box(Color(0xFF3E5C6E), 72f, 60f, 5f, 98f)
    box(Color(0xFF3E5C6E), 211f, 60f, 5f, 98f)
    box(Color(0xFF9A6B4A), 84f, 146f, 120f, 8f, 3f)
    box(Color(0xFF7A523A), 92f, 152f, 6f, 14f)
    box(Color(0xFF7A523A), 190f, 152f, 6f, 14f)
    mascot()
    // The sign.
    box(Color(0xFF3E5C6E), 40f, 70f, 4f, 98f)
    drawCircle(Color(0xFF2F7CC0), 15f, Offset(42f, 66f))
    box(Color.White, 34f, 58f, 16f, 12f, 3f)
    box(Color(0xFF2F7CC0), 36f, 60f, 12f, 5f, 1f)
    drawCircle(Color.White, 2f, Offset(37.5f, 72f))
    drawCircle(Color.White, 2f, Offset(46.5f, 72f))
}

private fun DrawScope.park(mascot: () -> Unit) {
    sky(Color(0xFFB9E4F2), Color(0xFFF4FBE4))
    cloud(70f, 32f)
    cloud(238f, 44f, 0.8f)
    oval(Color(0xFFB7DDA0), 150f, 172f, 420f, 110f)
    tree(38f, 142f, 1.25f, Color(0xFF6DB56A))
    tree(262f, 140f, 1.35f, Color(0xFF58A45E))
    tree(216f, 128f, 0.8f, Color(0xFF86C57B))
    tree(86f, 126f, 0.75f, Color(0xFF86C57B))
    box(Color(0xFF9ACB82), 0f, 146f, 300f, 54f)
    oval(Color(0xFFEBD9AE), 150f, 192f, 380f, 34f)
    // The bench.
    box(Color(0xFFA9714A), 74f, 98f, 146f, 9f, 4f)
    box(Color(0xFFA9714A), 74f, 112f, 146f, 9f, 4f)
    box(Color(0xFF4A4650), 86f, 94f, 5f, 78f, 2f)
    box(Color(0xFF4A4650), 203f, 94f, 5f, 78f, 2f)
    box(Color(0xFFBF8458), 68f, 142f, 158f, 10f, 4f)
    mascot()
    // Pigeons that hope for a leaf.
    listOf(60f to 176f, 236f to 180f, 256f to 172f).forEachIndexed { i, (x, y) -> pigeon(x, y, facesRight = i == 0) }
}

private fun DrawScope.pigeon(x: Float, y: Float, facesRight: Boolean) {
    val side = if (facesRight) 1f else -1f
    oval(Color(0xFF8C93A6), x, y, 18f, 11f)
    shape(Color(0xFF6E7588), x - side * 6f, y - 3f, x - side * 16f, y + 1f, x - side * 6f, y + 4f)
    drawCircle(Color(0xFF6E7588), 4.4f, Offset(x + side * 8f, y - 7f))
    drawCircle(Color.White, 1.1f, Offset(x + side * 9.5f, y - 8f))
    shape(Color(0xFFF2B544), x + side * 12f, y - 8f, x + side * 16f, y - 6f, x + side * 12f, y - 5f)
    stroke(Color(0xFFD9775F), 1.5f, x - 2f, y + 5f, x - 2f, y + 10f)
    stroke(Color(0xFFD9775F), 1.5f, x + 3f, y + 5f, x + 3f, y + 10f)
}

private fun DrawScope.pond(mascot: () -> Unit) {
    sky(Color(0xFF9ED9E8), Color(0xFFE7F7EC))
    cloud(208f, 34f)
    oval(Color(0xFF8CC78A), 80f, 118f, 300f, 70f)
    oval(Color(0xFF76B87A), 250f, 116f, 220f, 60f)
    box(Color(0xFF8ECF8A), 0f, 112f, 300f, 90f)
    oval(Color(0xFF5DB3CF), 212f, 152f, 230f, 66f)
    oval(Color(0xFF7CC7DD), 214f, 148f, 210f, 52f)
    listOf(130f to 160f, 190f to 136f, 236f to 168f).forEach { (x, y) -> stroke(Color(0x99FFFFFF), 2f, x, y, x + 24f, y) }
    duck(182f, 150f, 1f)
    duck(218f, 156f, 0.62f)
    duck(240f, 153f, 0.62f)
    duck(262f, 157f, 0.62f)
    // Reeds.
    listOf(284f to 60f, 292f to 74f, 276f to 78f).forEach { (x, y) ->
        stroke(Color(0xFF4E8F54), 3f, x, 142f, x, y)
        box(Color(0xFF8A5A3C), x - 3.5f, y - 4f, 7f, 22f, 3.5f)
    }
    mascot()
}

private fun DrawScope.duck(x: Float, y: Float, scale: Float) {
    val body = if (scale == 1f) Color(0xFFFFFDF4) else Color(0xFFFFD85A)
    oval(body, x, y, 34f * scale, 18f * scale)
    shape(body, x + 12f * scale, y - 4f * scale, x + 24f * scale, y - 12f * scale, x + 16f * scale, y + 4f * scale)
    drawCircle(body, 8.5f * scale, Offset(x - 13f * scale, y - 13f * scale))
    drawCircle(Color(0xFF33313A), 1.5f * scale, Offset(x - 15.5f * scale, y - 15f * scale))
    shape(Color(0xFFF2923C), x - 20f * scale, y - 14f * scale, x - 30f * scale, y - 10f * scale, x - 20f * scale, y - 8.5f * scale)
    arc(Color(0x88FFFFFF), 2f * scale, x - 24f * scale, y + 2f * scale, 48f * scale, 14f * scale, 20f, 140f)
}

private fun DrawScope.coast(mascot: () -> Unit) {
    sky(Color(0xFF8FD3F0), Color(0xFFE2F6F5))
    drawCircle(Color(0xFFFFE07A), 17f, Offset(60f, 36f))
    cloud(150f, 40f, 0.9f)
    box(Color(0xFF3E9CC4), 0f, 96f, 300f, 70f)
    box(Color(0xFF63B7D6), 0f, 122f, 300f, 40f)
    listOf(116f to 106f, 160f to 116f, 90f to 118f).forEach { (x, y) -> stroke(Color(0x99FFFFFF), 2f, x, y, x + 20f, y) }
    // A sail that is faster than it looks.
    shape(Color.White, 150f, 66f, 150f, 98f, 128f, 98f)
    shape(Color(0xFFE4573D), 154f, 74f, 154f, 98f, 168f, 98f)
    shape(Color(0xFF8A5A3C), 124f, 101f, 174f, 101f, 166f, 109f, 132f, 109f)
    // The lighthouse on its rock.
    shape(Color(0xFF7C7884), 206f, 150f, 222f, 112f, 280f, 108f, 304f, 150f)
    shape(Color.White, 236f, 114f, 241f, 50f, 263f, 50f, 268f, 114f)
    shape(Color(0xFFE4573D), 238.4f, 84f, 239.7f, 67f, 264.3f, 67f, 265.6f, 84f)
    shape(Color(0xFFE4573D), 236f, 114f, 237f, 101f, 267f, 101f, 268f, 114f)
    box(Color(0xFF33414E), 236f, 46f, 32f, 5f, 2f)
    box(Color(0xFFFFE07A), 244f, 34f, 16f, 12f)
    shape(Color(0xFFE4573D), 240f, 34f, 252f, 23f, 264f, 34f)
    // Foam and sand.
    drawPath(
        Path().apply {
            moveTo(0f, 156f)
            quadraticTo(40f, 146f, 80f, 154f)
            quadraticTo(130f, 164f, 180f, 152f)
            quadraticTo(240f, 140f, 300f, 156f)
            lineTo(300f, 200f)
            lineTo(0f, 200f)
            close()
        },
        Color(0xFFFBEBC2),
    )
    stroke(Color.White, 4f, 0f, 156f, 24f, 151f, 48f, 150f, 80f, 154f, 128f, 158f, 180f, 152f, 236f, 146f, 300f, 156f)
    // An umbrella that nobody put up in time.
    stroke(Color(0xFF8A5A3C), 3f, 176f, 194f, 196f, 140f)
    rotate(20f, Offset(196f, 140f)) {
        drawArc(Color(0xFFE86A92), 180f, 180f, true, Offset(160f, 116f), Size(72f, 48f))
        drawArc(Color.White, 220f, 40f, true, Offset(160f, 116f), Size(72f, 48f))
        drawArc(Color.White, 300f, 32f, true, Offset(160f, 116f), Size(72f, 48f))
    }
    starfish(256f, 184f)
    mascot()
}

private fun DrawScope.starfish(x: Float, y: Float) {
    for (i in 0..4) rotate(i * 72f, Offset(x, y)) { drawLine(Color(0xFFF08A5D), Offset(x, y), Offset(x, y - 9f), 5f, StrokeCap.Round) }
}

private fun DrawScope.bridge(mascot: () -> Unit) {
    sky(Color(0xFF7D5BA6), Color(0xFFF08A73), Color(0xFFFFD99A))
    drawCircle(Color(0xFFFFE9A8), 24f, Offset(150f, 112f))
    shape(Color(0xFF6B4C86), 0f, 132f, 0f, 104f, 40f, 92f, 76f, 108f, 108f, 132f)
    shape(Color(0xFF6B4C86), 190f, 132f, 224f, 106f, 262f, 94f, 300f, 108f, 300f, 132f)
    // Domes and minarets far away.
    drawCircle(Color(0xFF59407A), 9f, Offset(40f, 94f))
    box(Color(0xFF59407A), 24f, 70f, 3f, 34f)
    box(Color(0xFF59407A), 54f, 70f, 3f, 34f)
    box(Color(0xFF5A6FA8), 0f, 130f, 300f, 70f)
    listOf(130f to 160f, 118f to 170f, 138f to 180f, 124f to 190f).forEach { (x, y) -> box(Color(0x99FFE9A8), x, y - 6f, 46f - (y - 160f) * 0.4f, 3f, 1.5f) }
    // Both towers and what hangs between them.
    val steel = Color(0xFF33365C)
    listOf(52f, 240f).forEach { x ->
        box(steel, x - 5f, 28f, 4f, 128f)
        box(steel, x + 5f, 28f, 4f, 128f)
        listOf(34f, 60f, 90f).forEach { box(steel, x - 5f, it, 14f, 4f) }
    }
    drawPath(
        Path().apply {
            moveTo(-20f, 100f)
            quadraticTo(20f, 80f, 54f, 30f)
            quadraticTo(146f, 190f, 242f, 30f)
            quadraticTo(280f, 80f, 320f, 100f)
        },
        steel, style = Stroke(3.5f),
    )
    for (x in 66..230 step 12) {
        val t = (x - 54f) / 188f
        val y = 30f * (1 - t) * (1 - t) + 2 * 190f * t * (1 - t) + 30f * t * t
        if (y < 134f) stroke(steel, 1.4f, x.toFloat(), y, x.toFloat(), 136f)
    }
    box(steel, 0f, 134f, 300f, 8f)
    box(Color(0xFFE4573D), 0f, 134f, 300f, 2f)
    mascot()
    // A snail in the fast lane.
    stroke(Color(0xFFE9C79B), 6f, 212f, 131f, 234f, 131f)
    stroke(Color(0xFFE9C79B), 4f, 234f, 131f, 237f, 122f)
    drawCircle(Color(0xFFC9764F), 8f, Offset(221f, 122f))
    arc(Color(0xFF8F4B32), 2f, 217f, 118f, 8f, 8f, 0f, 270f)
}

private fun DrawScope.balloons(mascot: () -> Unit) {
    sky(Color(0xFFF6A7B8), Color(0xFFFFD9B8), Color(0xFFFFF3DC))
    balloon(46f, 48f, 0.8f, Color(0xFF3A7BF0), Color(0xFFBFD6FF))
    balloon(258f, 40f, 0.95f, Color(0xFF1E9E77), Color(0xFFC6F0DD))
    balloon(226f, 104f, 0.45f, Color(0xFF8257E5), Color(0xFFE0D3FF))
    balloon(92f, 100f, 0.4f, Color(0xFFEB8A1E), Color(0xFFFFE3BF))
    oval(Color(0xFFE9BE95), 150f, 200f, 420f, 60f)
    // Chimneys that fairies are said to live in.
    listOf(floatArrayOf(24f, 1.1f), floatArrayOf(60f, 0.8f), floatArrayOf(272f, 1.2f), floatArrayOf(238f, 0.75f)).forEach { (x, scale) ->
        shape(Color(0xFFDFA878), x - 17f * scale, 200f, x - 8f * scale, 200f - 62f * scale, x + 8f * scale, 200f - 62f * scale, x + 17f * scale, 200f)
        shape(Color(0xFF9C6B52), x - 15f * scale, 200f - 58f * scale, x, 200f - 88f * scale, x + 15f * scale, 200f - 58f * scale)
        oval(Color(0xFF7A4E3C), x, 200f - 26f * scale, 7f * scale, 11f * scale)
    }
    // The one that gave a lift. The basket was too far to climb.
    balloon(159f, 40f, 1.15f, Color(0xFFE4573D), Color(0xFFFFE7A6))
    mascot()
}

private fun DrawScope.balloon(x: Float, y: Float, scale: Float, color: Color, stripe: Color) {
    stroke(Color(0xFF7A563F), 1.2f, x - 12f * scale, y + 24f * scale, x - 6f * scale, y + 46f * scale)
    stroke(Color(0xFF7A563F), 1.2f, x + 12f * scale, y + 24f * scale, x + 6f * scale, y + 46f * scale)
    shape(color, x - 26f * scale, y + 12f * scale, x + 26f * scale, y + 12f * scale, x + 8f * scale, y + 34f * scale, x - 8f * scale, y + 34f * scale)
    drawCircle(color, 30f * scale, Offset(x, y - 4f * scale))
    oval(stripe, x, y - 1f * scale, 24f * scale, 64f * scale)
    oval(color, x, y - 1f * scale, 9f * scale, 64f * scale)
    box(Color(0xFF9A6B4A), x - 8f * scale, y + 44f * scale, 16f * scale, 11f * scale, 2f * scale)
}

private fun DrawScope.mountain(mascot: () -> Unit) {
    sky(Color(0xFF6FB3E0), Color(0xFFDDF0FA))
    shape(Color(0xFF8FA9C4), -20f, 170f, 60f, 54f, 130f, 170f)
    shape(Color.White, 34f, 91f, 60f, 54f, 84f, 94f, 70f, 88f, 58f, 98f, 46f, 87f)
    shape(Color(0xFF7E99B8), 170f, 170f, 246f, 38f, 330f, 170f)
    shape(Color.White, 218f, 87f, 246f, 38f, 275f, 84f, 262f, 80f, 248f, 94f, 234f, 80f)
    // As far as it got, which counts as a summit.
    shape(Color(0xFFF7FBFF), -10f, 200f, 60f, 158f, 110f, 142f, 190f, 142f, 246f, 162f, 310f, 200f)
    shape(Color(0xFFDCE9F5), 190f, 142f, 246f, 162f, 310f, 200f, 220f, 200f)
    listOf(26f to 176f, 282f to 180f, 50f to 190f).forEach { (x, y) -> fir(x, y) }
    stroke(Color(0xFF7A563F), 3f, 206f, 152f, 206f, 92f)
    drawPath(
        Path().apply {
            moveTo(207f, 93f)
            quadraticTo(220f, 88f, 230f, 95f)
            quadraticTo(238f, 100f, 246f, 95f)
            lineTo(246f, 114f)
            quadraticTo(238f, 119f, 230f, 113f)
            quadraticTo(220f, 107f, 207f, 112f)
            close()
        },
        Color(0xFF1E9E77),
    )
    // A pillow for a coat of arms.
    box(Color.White, 218f, 97f, 16f, 10f, 4f)
    mascot()
    listOf(20f to 30f, 84f to 20f, 132f to 40f, 178f to 22f, 214f to 60f, 276f to 26f, 100f to 74f, 12f to 96f, 288f to 100f, 190f to 100f)
        .forEach { (x, y) -> drawCircle(Color.White, 2.2f, Offset(x, y)) }
}

private fun DrawScope.fir(x: Float, y: Float) {
    box(Color(0xFF7A563F), x - 2.5f, y - 4f, 5f, 10f)
    for (i in 0..2) shape(Color(0xFF3F7F68), x - 15f + i * 3f, y - i * 11f, x, y - 20f - i * 11f, x + 15f - i * 3f, y - i * 11f)
    shape(Color.White, x - 5f, y - 34f, x, y - 42f, x + 5f, y - 34f)
}

private fun DrawScope.camp(mascot: () -> Unit) {
    sky(Color(0xFF121A3A), Color(0xFF2B3A70), Color(0xFF4C5A94))
    for (i in 0..38) drawCircle(Color.White.copy(alpha = if (i % 3 == 0) 0.95f else 0.55f), if (i % 5 == 0) 1.7f else 1f, Offset((i * 73 % 300).toFloat(), (i * 41 % 112).toFloat()))
    stroke(Color(0xCCFFF3CF), 2f, 196f, 26f, 226f, 14f)
    drawCircle(Color(0xFFFFF3CF), 14f, Offset(262f, 36f))
    drawCircle(Color(0xFF1B2650), 12.5f, Offset(268f, 32f))
    shape(Color(0xFF222D58), 0f, 150f, 0f, 118f, 46f, 100f, 96f, 126f, 150f, 104f, 210f, 128f, 262f, 106f, 300f, 124f, 300f, 150f)
    box(Color(0xFF2F4A4A), 0f, 144f, 300f, 60f)
    oval(Color(0x33FFB45A), 124f, 180f, 230f, 60f)
    // Nobody has been inside yet.
    shape(Color(0xFFEB8A1E), 12f, 172f, 58f, 92f, 104f, 172f)
    shape(Color(0xFFC46E12), 58f, 92f, 104f, 172f, 84f, 172f)
    shape(Color(0xFF3A2A1C), 46f, 172f, 58f, 116f, 70f, 172f)
    // The fire.
    shape(Color(0xFFFF8A3C), 112f, 184f, 116f, 158f, 122f, 166f, 126f, 142f, 134f, 164f, 139f, 156f, 142f, 184f)
    shape(Color(0xFFFFD85A), 118f, 184f, 121f, 170f, 127f, 158f, 132f, 172f, 136f, 184f)
    stroke(Color(0xFF7A523A), 6f, 108f, 188f, 146f, 182f)
    stroke(Color(0xFF8F6245), 6f, 108f, 182f, 146f, 188f)
    listOf(120f to 134f, 134f to 126f, 128f to 114f).forEach { (x, y) -> drawCircle(Color(0xFFFFB45A), 1.5f, Offset(x, y)) }
    mascot()
}

private fun DrawScope.island(mascot: () -> Unit) {
    sky(Color(0xFFFF9E7A), Color(0xFFFFC98F), Color(0xFFFFEBC2))
    drawCircle(Color(0xFFFFF3CF), 26f, Offset(74f, 108f))
    box(Color(0xFF2FA3A8), 0f, 112f, 300f, 90f)
    listOf(48f to 122f, 58f to 132f, 52f to 142f).forEach { (x, y) -> box(Color(0xAAFFF3CF), x, y, 50f, 3f, 1.5f) }
    oval(Color(0xFF7BD0C6), 190f, 190f, 290f, 64f)
    oval(Color(0xFFFBE6B4), 194f, 192f, 250f, 52f)
    palm(136f, 178f, 1f)
    palm(268f, 176f, 0.86f)
    // The hammock is why it came.
    stroke(Color(0xFFF7EBD0), 2f, 142f, 124f, 162f, 146f)
    stroke(Color(0xFFF7EBD0), 2f, 262f, 126f, 244f, 146f)
    mascot()
    drawPath(
        Path().apply {
            moveTo(154f, 140f)
            quadraticTo(200f, 196f, 250f, 140f)
            quadraticTo(202f, 164f, 154f, 140f)
            close()
        },
        Color(0xFFD9468F),
    )
    listOf(172f, 188f, 204f, 220f, 234f).forEach { x -> stroke(Color(0xFFFFC2DC), 3f, x, 153f, x, 161f) }
    // Something cold.
    box(Color(0xFFE4573D), 100f, 172f, 12f, 16f, 3f)
    stroke(Color.White, 1.6f, 108f, 173f, 113f, 162f)
    drawCircle(Color(0xFFFFC93C), 4f, Offset(101f, 172f))
}

private fun DrawScope.palm(x: Float, y: Float, scale: Float) {
    val top = Offset(x + 8f * scale, y - 104f * scale)
    drawPath(
        Path().apply {
            moveTo(x - 5f * scale, y)
            quadraticTo(x - 6f * scale, y - 60f * scale, top.x - 3f * scale, top.y)
            lineTo(top.x + 3f * scale, top.y)
            quadraticTo(x + 4f * scale, y - 60f * scale, x + 6f * scale, y)
            close()
        },
        Color(0xFF9A6B4A),
    )
    listOf(-172f, -140f, -96f, -48f, -8f, 24f, 158f).forEachIndexed { i, turn ->
        rotate(turn, top) {
            val leaf = Path().apply {
                moveTo(top.x, top.y)
                quadraticTo(top.x + 24f * scale, top.y - 15f * scale, top.x + 46f * scale, top.y + 4f * scale)
                quadraticTo(top.x + 24f * scale, top.y - 3f * scale, top.x, top.y)
            }
            drawPath(leaf, if (i % 2 == 0) Color(0xFF2F8F5B) else Color(0xFF4DB06F))
        }
    }
    drawCircle(Color(0xFF7A4E3C), 4f * scale, top + Offset(-3f, 4f) * scale)
    drawCircle(Color(0xFF7A4E3C), 4f * scale, top + Offset(4f, 5f) * scale)
}
