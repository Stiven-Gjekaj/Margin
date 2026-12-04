package io.github.stivengjekaj.margin.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.theme.ColorMath
import io.github.stivengjekaj.margin.core.theme.Margin
import kotlin.math.roundToInt

/** A color picker with hue, saturation, brightness and opacity sliders, and a hex field. */
@Composable
internal fun ColorPickerDialog(
    title: String,
    initialHex: String,
    contrastAgainst: String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val start = ColorMath.parseOrFallback(initialHex)
    val hsv0 = ColorMath.toHsv(start)
    var h by remember { mutableFloatStateOf(hsv0[0]) }
    var s by remember { mutableFloatStateOf(hsv0[1]) }
    var v by remember { mutableFloatStateOf(hsv0[2]) }
    var a by remember { mutableFloatStateOf(ColorMath.alpha(start) / 255f) }
    val argb = ColorMath.fromHsv(h, s, v, (a * 255).roundToInt())
    var hexText by remember { mutableStateOf(ColorMath.toHex(start)) }
    var hexError by remember { mutableStateOf(false) }
    val current = ColorMath.toHex(argb)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Margin.colors.surface,
        title = { Text(title, style = Margin.type.title, color = Margin.colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Margin.spacing.xs)) {
                // The color that the user picks, not a theme token.
                Box(Modifier.fillMaxWidth().height(48.dp).clip(Margin.shapes.medium).background(Color(argb)))
                Box(
                    Modifier.fillMaxWidth().height(10.dp).clip(Margin.shapes.pill).background(
                        Brush.horizontalGradient((0..6).map { Color(ColorMath.fromHsv(it * 60f, 1f, 1f)) }) // theme-guard: allow (hue scale)
                    )
                )
                SliderRow(stringResource(R.string.cp_hue), h, 0f..360f, "${h.roundToInt()}°", {
                    h = it
                    hexText =
                        ColorMath.toHex(ColorMath.fromHsv(it, s, v, (a * 255).roundToInt()))
                })
                SliderRow(stringResource(R.string.cp_saturation), s, 0f..1f, "${(s * 100).roundToInt()}%", {
                    s = it
                    hexText =
                        ColorMath.toHex(ColorMath.fromHsv(h, it, v, (a * 255).roundToInt()))
                })
                SliderRow(stringResource(R.string.cp_value), v, 0f..1f, "${(v * 100).roundToInt()}%", {
                    v = it
                    hexText =
                        ColorMath.toHex(ColorMath.fromHsv(h, s, it, (a * 255).roundToInt()))
                })
                SliderRow(stringResource(R.string.cp_alpha), a, 0f..1f, "${(a * 100).roundToInt()}%", {
                    a = it
                    hexText =
                        ColorMath.toHex(ColorMath.fromHsv(h, s, v, (it * 255).roundToInt()))
                })
                OutlinedTextField(
                    value = hexText,
                    onValueChange = { t ->
                        hexText = t
                        val parsed = ColorMath.parseHex(t)
                        hexError = parsed == null
                        if (parsed != null) {
                            val hsv = ColorMath.toHsv(parsed)
                            h = hsv[0]
                            s = hsv[1]
                            v = hsv[2]
                            a = ColorMath.alpha(parsed) / 255f
                        }
                    },
                    label = { Text(stringResource(R.string.cp_hex)) },
                    isError = hexError,
                    supportingText = { if (hexError) Text(stringResource(R.string.cp_bad_hex)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (contrastAgainst != null) {
                    val bg = ColorMath.parseOrFallback(contrastAgainst)
                    val ratio = ColorMath.contrast(ColorMath.composite(argb, bg), bg)
                    val ok = ratio >= 4.5
                    Row {
                        Text(
                            stringResource(R.string.th_contrast) + ": " + "%.1f:1".format(ratio),
                            style = Margin.type.label,
                            color = if (ok) Margin.colors.primary else Margin.colors.error,
                            modifier = Modifier.padding(top = Margin.spacing.xs)
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(current) }, enabled = !hexError) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
