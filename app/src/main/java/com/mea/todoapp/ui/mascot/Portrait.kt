package com.mea.todoapp.ui.mascot

import android.graphics.Bitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.mea.todoapp.domain.Outfit

/** The mascot as a picture, for places outside the app that cannot draw it themselves. */
object Portrait {
    /** Just the mascot, [height] pixels tall. */
    fun full(mood: Mood, outfits: Set<Outfit>, height: Int): Bitmap =
        picture((height * Pose.WIDTH / Pose.HEIGHT).toInt(), height) { mascot(mood, outfits) }

    /** Head and shoulders in a frame, for notifications. */
    fun framed(mood: Mood, outfits: Set<Outfit>, side: Int = 192): Bitmap = picture(side, side) {
        val frame = Path().apply { addRoundRect(RoundRect(size.toRect(), CornerRadius(size.width * 0.28f))) }
        clipPath(frame) {
            drawRect(Color(0xFFBFE8D2))
            // As wide as it gets with both arms up.
            inset(0f, size.height * 0.05f, 0f, size.height * -0.25f) { mascot(mood, outfits) }
        }
    }

    private fun DrawScope.mascot(mood: Mood, outfits: Set<Outfit>) = with(SlothPainter()) { draw(mood, mood.pose, Motion(), outfits) }

    private fun picture(width: Int, height: Int, content: DrawScope.() -> Unit): Bitmap {
        val image = ImageBitmap(width, height)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), height.toFloat()), content)
        return image.asAndroidBitmap()
    }
}
