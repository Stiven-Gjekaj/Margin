package io.github.stivengjekaj.margin.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.theme.Margin

@Composable
internal fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, subtitle: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Margin.type.body, color = Margin.colors.textPrimary)
            if (subtitle != null) Text(subtitle, style = Margin.type.caption, color = Margin.colors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = Margin.colors.primary, checkedThumbColor = Margin.colors.onPrimary)
        )
    }
}

@Composable
internal fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    label: String,
    onChange: (Float) -> Unit,
    steps: Int = 0
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.xs)) {
        Row {
            Text(title, style = Margin.type.body, color = Margin.colors.textPrimary, modifier = Modifier.weight(1f))
            Text(label, style = Margin.type.label, color = Margin.colors.textSecondary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(thumbColor = Margin.colors.primary, activeTrackColor = Margin.colors.primary),
            modifier = Modifier.semantics { contentDescription = "$title, $label" }
        )
    }
}

@Composable
internal fun <T> ChoiceRows(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column {
        options.forEach { (value, label) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(selected = value == selected, role = Role.RadioButton) { onSelect(value) }
                    .padding(horizontal = Margin.spacing.lg),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = value == selected, onClick = null)
                Text(label, style = Margin.type.body, color = Margin.colors.textPrimary, modifier = Modifier.padding(start = Margin.spacing.md))
            }
        }
    }
}

/** A row of choices as chips, for short labels. */
@Composable
internal fun <T> ChipChoice(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Margin.spacing.sm)
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            Text(
                label,
                style = Margin.type.label,
                color = if (on) Margin.colors.onPrimary else Margin.colors.textPrimary,
                modifier = Modifier
                    .clip(Margin.shapes.pill)
                    .background(if (on) Margin.colors.primary else Margin.colors.surfaceHigh)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(value) }
                    .padding(horizontal = Margin.spacing.md, vertical = Margin.spacing.sm)
            )
        }
    }
}

/** A round color swatch. */
@Composable
internal fun Swatch(color: Color, size: Int = 28, onClick: (() -> Unit)? = null) {
    Box(
        Modifier
            .size(size.dp)
            .clip(Margin.shapes.pill)
            .background(color)
            .border(1.dp, Margin.colors.border, Margin.shapes.pill)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    )
}
