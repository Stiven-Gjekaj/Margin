package io.github.stivengjekaj.margin.core.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Pure color helpers. They work on ARGB integers, so tests can run on the JVM. */
object ColorMath {
    /** Parses "#RGB", "#RRGGBB", or "#AARRGGBB". Returns null for a bad value. */
    fun parseHex(value: String): Int? {
        val s = value.trim().removePrefix("#")
        if (s.isEmpty() || s.any { it.digitToIntOrNull(16) == null }) return null
        return when (s.length) {
            3 -> {
                val r = s[0].digitToInt(16) * 17
                val g = s[1].digitToInt(16) * 17
                val b = s[2].digitToInt(16) * 17
                argb(255, r, g, b)
            }

            6 -> (0xFF000000L or s.toLong(16)).toInt()

            8 -> s.toLong(16).toInt()

            else -> null
        }
    }

    /** Parses a hex color. A bad value gives magenta, so that the fault is easy to see. */
    fun parseOrFallback(value: String): Int = parseHex(value) ?: argb(255, 255, 0, 255)

    fun toHex(color: Int, withAlpha: Boolean = alpha(color) != 255): String = if (withAlpha) {
        "#%08X".format(color.toLong() and 0xFFFFFFFFL)
    } else {
        "#%06X".format(color and 0xFFFFFF)
    }

    fun argb(a: Int, r: Int, g: Int, b: Int): Int = (a shl 24) or (r shl 16) or (g shl 8) or b

    fun alpha(c: Int): Int = (c ushr 24) and 0xFF

    fun red(c: Int): Int = (c shr 16) and 0xFF

    fun green(c: Int): Int = (c shr 8) and 0xFF

    fun blue(c: Int): Int = c and 0xFF

    /** The relative luminance from WCAG 2.x. */
    fun luminance(c: Int): Double {
        fun channel(v: Int): Double {
            val x = v / 255.0
            return if (x <= 0.03928) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(red(c)) + 0.7152 * channel(green(c)) + 0.0722 * channel(blue(c))
    }

    /** The WCAG contrast ratio between two opaque colors, from 1 to 21. */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /** True when the pair meets WCAG AA for normal text (4.5:1). */
    fun meetsAa(foreground: Int, background: Int): Boolean = contrast(foreground, background) >= 4.5

    /** Puts [top] over [bottom] with the alpha of [top]. */
    fun composite(top: Int, bottom: Int): Int {
        val a = alpha(top) / 255.0
        fun mix(t: Int, b: Int) = (t * a + b * (1 - a)).roundToInt().coerceIn(0, 255)
        return argb(255, mix(red(top), red(bottom)), mix(green(top), green(bottom)), mix(blue(top), blue(bottom)))
    }

    /** Linear mix of two colors. [t] = 0 gives [a], [t] = 1 gives [b]. */
    fun lerp(a: Int, b: Int, t: Float): Int {
        fun mix(x: Int, y: Int) = (x + (y - x) * t).roundToInt().coerceIn(0, 255)
        return argb(mix(alpha(a), alpha(b)), mix(red(a), red(b)), mix(green(a), green(b)), mix(blue(a), blue(b)))
    }

    /** Converts to HSV. Hue is 0..360, saturation and value are 0..1. */
    fun toHsv(c: Int): FloatArray {
        val r = red(c) / 255f
        val g = green(c) / 255f
        val b = blue(c) / 255f
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val d = mx - mn
        val h = when {
            d == 0f -> 0f
            mx == r -> 60f * (((g - b) / d) % 6f)
            mx == g -> 60f * (((b - r) / d) + 2f)
            else -> 60f * (((r - g) / d) + 4f)
        }.let { if (it < 0) it + 360f else it }
        val s = if (mx == 0f) 0f else d / mx
        return floatArrayOf(h, s, mx)
    }

    fun fromHsv(h: Float, s: Float, v: Float, a: Int = 255): Int {
        val c = v * s
        val hh = ((h % 360f) + 360f) % 360f / 60f
        val x = c * (1 - abs(hh % 2f - 1))
        val (r1, g1, b1) = when (hh.toInt()) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = v - c
        fun ch(f: Float) = ((f + m) * 255f).roundToInt().coerceIn(0, 255)
        return argb(a, ch(r1), ch(g1), ch(b1))
    }

    /** Black or white, which one has more contrast on [background]. */
    fun readableOn(background: Int): Int {
        val black = argb(255, 0, 0, 0)
        val white = argb(255, 255, 255, 255)
        return if (contrast(black, background) >= contrast(white, background)) black else white
    }
}
