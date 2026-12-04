package io.github.stivengjekaj.margin.feature.settings

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.SectionHeader

private val sections = listOf(
    R.string.tips_notes to R.array.tips_notes_items,
    R.string.tips_dates to R.array.tips_dates_items,
    R.string.tips_home to R.array.tips_home_items,
    R.string.tips_look to R.array.tips_look_items
)

/** Gestures and functions that the screens do not show at once. */
@Composable
internal fun TipsPage() {
    sections.forEach { (title, items) -> TipSection(title, items) }
}

@Composable
private fun TipSection(@StringRes title: Int, @ArrayRes items: Int) {
    SectionHeader(stringResource(title))
    Column(Modifier.padding(horizontal = Margin.spacing.lg), verticalArrangement = Arrangement.spacedBy(Margin.spacing.sm)) {
        stringArrayResource(items).forEach { tip ->
            Row(horizontalArrangement = Arrangement.spacedBy(Margin.spacing.sm)) {
                Text("•", style = Margin.type.body, color = Margin.colors.primary)
                Text(tip, style = Margin.type.body, color = Margin.colors.textPrimary)
            }
        }
    }
}
