package io.github.stivengjekaj.margin.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.core.ui.MarginListItem
import io.github.stivengjekaj.margin.core.ui.MarginTopBar

@Composable
fun SettingsScreen(onOpenBattery: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(modifier = modifier, containerColor = Color.Transparent, topBar = { MarginTopBar(stringResource(R.string.set_title)) }) { padding ->
        Column(Modifier.padding(padding)) {
            MarginListItem(
                title = stringResource(R.string.bat_title),
                leading = { MarginIcon(AppIcon.Battery, null) },
                onClick = onOpenBattery
            )
        }
    }
}
