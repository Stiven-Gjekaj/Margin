package io.github.stivengjekaj.margin.core.ui

import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import kotlin.math.roundToInt

/**
 * Draws an Android [Drawable], such as an animated GIF, in Compose.
 * Each new frame of the drawable causes a new draw. The image fills the area and keeps its aspect ratio, like ContentScale.Crop.
 */
class DrawablePainter(val drawable: Drawable) : Painter() {
    private var frame by mutableIntStateOf(0)
    private val main = Handler(Looper.getMainLooper())

    private val callback = object : Drawable.Callback {
        override fun invalidateDrawable(d: Drawable) {
            frame++
        }

        override fun scheduleDrawable(d: Drawable, what: Runnable, `when`: Long) {
            main.postAtTime(what, `when`)
        }

        override fun unscheduleDrawable(d: Drawable, what: Runnable) {
            main.removeCallbacks(what)
        }
    }

    init {
        drawable.callback = callback
    }

    override val intrinsicSize: Size
        get() = if (drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0) {
            Size(drawable.intrinsicWidth.toFloat(), drawable.intrinsicHeight.toFloat())
        } else {
            Size.Unspecified
        }

    override fun DrawScope.onDraw() {
        // A read of the frame counter makes Compose draw again when the drawable changes.
        frame
        val w = drawable.intrinsicWidth.toFloat().takeIf { it > 0 } ?: size.width
        val h = drawable.intrinsicHeight.toFloat().takeIf { it > 0 } ?: size.height
        val scale = maxOf(size.width / w, size.height / h)
        val dw = w * scale
        val dh = h * scale
        val left = ((size.width - dw) / 2).roundToInt()
        val top = ((size.height - dh) / 2).roundToInt()
        drawable.setBounds(left, top, left + dw.roundToInt(), top + dh.roundToInt())
        drawIntoCanvas { drawable.draw(it.nativeCanvas) }
    }
}
