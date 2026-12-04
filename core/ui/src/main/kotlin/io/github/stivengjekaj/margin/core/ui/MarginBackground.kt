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
import androidx.compose.runtime.setValue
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

/** A background picture: a still image, or an animated GIF or WebP on Android 9 and newer. */
private sealed interface Picture {
    data class Still(val bitmap: ImageBitmap) : Picture

    data class Moving(val painter: DrawablePainter) : Picture
}

@Composable
private fun ImageLayer(spec: BackgroundSpec) {
    val dir = LocalBackgroundDir.current
    val file = spec.imageFile?.let { name -> dir?.let { File(it, name) } }
    val picture by produceState<Picture?>(null, file) {
        value = if (file != null && file.isFile) {
            withContext(Dispatchers.IO) { runCatching { decodePicture(file) }.getOrNull() }
        } else {
            null
        }
    }
    val tilt = if (spec.parallax) rememberTilt() else Offset.Zero
    val canAnimate = rememberCanAnimate()
    val p = picture ?: return
    var m = Modifier.fillMaxSize().graphicsLayer {
        // The image moves a little against the tilt of the phone, like a launcher wallpaper.
        translationX = -tilt.x * size.width * 0.04f
        translationY = -tilt.y * size.height * 0.04f
        if (spec.parallax) {
            scaleX = 1.1f
            scaleY = 1.1f
        }
    }
    // Blur needs Android 12. Older devices show the image without blur.
    if (spec.blurDp > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) m = m.blur(spec.blurDp.coerceAtMost(40f).dp)
    when (p) {
        is Picture.Still -> Image(bitmap = p.bitmap, contentDescription = null, modifier = m, contentScale = ContentScale.Crop)

        is Picture.Moving -> {
            androidx.compose.runtime.DisposableEffect(p, canAnimate) {
                val d = p.painter.drawable as? android.graphics.drawable.Animatable
                if (canAnimate) d?.start() else d?.stop()
                onDispose { d?.stop() }
            }
            Image(painter = p.painter, contentDescription = null, modifier = m, contentScale = ContentScale.Crop)
        }
    }
}

/** Decodes the file. An animated file gives a moving picture on Android 9 and newer, and its first frame on older versions. */
private fun decodePicture(file: File): Picture? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = android.graphics.ImageDecoder.createSource(file)
        val drawable = android.graphics.ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
            // The same size limit as a still image: the long side is 2048 pixels or less.
            var w = info.size.width
            var h = info.size.height
            while (maxOf(w, h) > 2048) {
                w /= 2
                h /= 2
            }
            decoder.setTargetSize(w, h)
        }
        if (drawable is android.graphics.drawable.AnimatedImageDrawable) return Picture.Moving(DrawablePainter(drawable))
    }
    return decodeScaled(file)?.let { Picture.Still(it) }
}

/** The tilt of the phone, from -1 to 1 on each axis, from the gravity sensor. */
@Composable
private fun rememberTilt(): Offset {
    val context = androidx.compose.ui.platform.LocalContext.current
    var tilt by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(Offset.Zero) }
    androidx.compose.runtime.DisposableEffect(context) {
        val sm = context.getSystemService(android.hardware.SensorManager::class.java)
        val sensor = sm?.getDefaultSensor(android.hardware.Sensor.TYPE_GRAVITY)
        val listener = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(e: android.hardware.SensorEvent) {
                val g = android.hardware.SensorManager.GRAVITY_EARTH
                val next = Offset((e.values[0] / g).coerceIn(-1f, 1f), ((e.values[1] / g) - 0.7f).coerceIn(-1f, 1f))
                // A simple low-pass filter keeps the motion calm.
                tilt = Offset(tilt.x + (next.x - tilt.x) * 0.1f, tilt.y + (next.y - tilt.y) * 0.1f)
            }

            override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) = Unit
        }
        if (sensor != null) sm.registerListener(listener, sensor, android.hardware.SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(listener) }
    }
    return tilt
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
