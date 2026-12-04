package io.github.stivengjekaj.margin.core.ui

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.theme.BackgroundKind
import io.github.stivengjekaj.margin.core.theme.BackgroundSpec
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.theme.hex
import java.io.File
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The folder that holds the background images of the user. */
val LocalBackgroundDir = compositionLocalOf<File?> { null }

/** The scroll offset in pixels, for the parallax effect. */
val LocalParallaxOffset = compositionLocalOf { 0f }

enum class BackgroundMode { NOTES, CALENDAR, DASHBOARD }

/** Draws the background of [mode] from the theme, then the content on top. */
@Composable
fun MarginBackground(mode: BackgroundMode, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val spec = when (mode) {
        BackgroundMode.NOTES -> Margin.spec.backgrounds.notes
        BackgroundMode.CALENDAR -> Margin.spec.backgrounds.calendar
        BackgroundMode.DASHBOARD -> Margin.spec.backgrounds.dashboard
    }
    Box(modifier.fillMaxSize()) {
        BackgroundLayer(spec)
        content()
    }
}

@Composable
fun BackgroundLayer(spec: BackgroundSpec, modifier: Modifier = Modifier) {
    val base = Margin.colors.background
    Box(modifier.fillMaxSize().background(base)) {
        when (spec.kind) {
            BackgroundKind.SOLID -> {
                val color = spec.colors.firstOrNull()?.let(::hex) ?: base
                Box(Modifier.fillMaxSize().background(color))
            }

            BackgroundKind.GRADIENT -> {
                val colors = spec.colors.map(::hex).ifEmpty { listOf(base, Margin.colors.surfaceHigh) }
                val brush = if (colors.size ==
                    1
                ) {
                    Brush.linearGradient(listOf(colors[0], colors[0]))
                } else {
                    angledGradient(colors, spec.gradientAngle)
                }
                Box(Modifier.fillMaxSize().background(brush))
            }

            BackgroundKind.IMAGE -> ImageLayer(spec)
        }
        val tint = spec.tint
        if (tint != null && spec.tintStrength > 0f) {
            Box(Modifier.fillMaxSize().background(hex(tint).copy(alpha = spec.tintStrength.coerceIn(0f, 1f))))
        }
        if (spec.dim > 0f) {
            // Dim always means black, so this color is not a theme token.
            val dim = Color.Black.copy(alpha = spec.dim.coerceIn(0f, 0.95f)) // theme-guard: allow
            Box(Modifier.fillMaxSize().background(dim))
        }
    }
}

private fun angledGradient(colors: List<Color>, angle: Float): Brush {
    val rad = Math.toRadians(angle.toDouble())
    val dx = cos(rad).toFloat()
    val dy = sin(rad).toFloat()
    // A large, fixed length keeps the angle. The brush clamps at the edges.
    val len = 2000f
    return Brush.linearGradient(
        colors = colors,
        start = Offset(len / 2 - dx * len / 2, len / 2 - dy * len / 2),
        end = Offset(len / 2 + dx * len / 2, len / 2 + dy * len / 2)
    )
}

@Composable
private fun ImageLayer(spec: BackgroundSpec) {
    val dir = LocalBackgroundDir.current
    val file = spec.imageFile?.let { name -> dir?.let { File(it, name) } }
    val bitmap by produceState<ImageBitmap?>(null, file) {
        value = if (file != null && file.isFile) {
            withContext(Dispatchers.IO) { runCatching { decodeScaled(file) }.getOrNull() }
        } else {
            null
        }
    }
    val parallax = if (spec.parallax) LocalParallaxOffset.current * 0.15f else 0f
    bitmap?.let { img ->
        var m = Modifier.fillMaxSize().graphicsLayer {
            translationY = -parallax
            if (spec.parallax) {
                scaleX = 1.1f
                scaleY = 1.1f
            }
        }
        // Blur needs Android 12. Older devices show the image without blur.
        if (spec.blurDp > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) m = m.blur(spec.blurDp.coerceAtMost(40f).dp)
        Image(bitmap = img, contentDescription = null, modifier = m, contentScale = ContentScale.Crop)
    }
}

/** Decodes the image at no more than about 2048 px on the long side, to save memory. */
private fun decodeScaled(file: File): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(file.path, opts)?.asImageBitmap()
}
