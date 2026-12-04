package io.github.stivengjekaj.margin.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.MarginCard
import io.github.stivengjekaj.margin.core.ui.MarginTopBar

private data class Oem(val keys: List<String>, val name: String, val slug: String, @StringRes val steps: Int)

private val oems = listOf(
    Oem(listOf("samsung"), "Samsung", "samsung", R.string.bat_samsung),
    Oem(listOf("xiaomi", "redmi", "poco"), "Xiaomi", "xiaomi", R.string.bat_xiaomi),
    Oem(listOf("huawei", "honor"), "Huawei", "huawei", R.string.bat_huawei),
    Oem(listOf("oneplus"), "OnePlus", "oneplus", R.string.bat_oneplus),
    Oem(listOf("oppo", "realme"), "Oppo / Realme", "oppo", R.string.bat_oppo),
    Oem(listOf("vivo"), "Vivo", "vivo", R.string.bat_vivo),
    Oem(listOf("google"), "Google Pixel", "google", R.string.bat_google)
)

/**
 * Steps against aggressive battery savers. The app shows the steps and links to the public guide.
 * It does not read or scrape that site.
 */
@Composable
fun BatteryGuideScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var ignoring by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        ignoring = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
        onPauseOrDispose { }
    }
    val maker = Build.MANUFACTURER.lowercase()
    val mine = oems.firstOrNull { o -> o.keys.any { maker.contains(it) } }
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = { MarginTopBar(stringResource(R.string.bat_title), onBack = onBack, backDescription = stringResource(R.string.set_back)) }
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Margin.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Margin.spacing.md)
        ) {
            Text(stringResource(R.string.bat_intro), style = Margin.type.body, color = Margin.colors.textSecondary)
            Text(
                stringResource(if (ignoring) R.string.bat_status_ok else R.string.bat_status_limited),
                style = Margin.type.label,
                color = if (ignoring) Margin.colors.primary else Margin.colors.error
            )
            Button(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.bat_open_settings))
            }
            Text(stringResource(R.string.bat_your_phone, Build.MANUFACTURER), style = Margin.type.caption, color = Margin.colors.textTertiary)
            (listOfNotNull(mine) + oems.filter { it != mine }).forEach { o ->
                MarginCard {
                    Text(o.name, style = Margin.type.label, color = if (o == mine) Margin.colors.primary else Margin.colors.textPrimary)
                    Text(stringResource(o.steps), style = Margin.type.bodySmall, color = Margin.colors.textSecondary)
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://dontkillmyapp.com/${o.slug}"))) }
                    }) {
                        Text(stringResource(R.string.bat_more))
                    }
                }
            }
            MarginCard { Text(stringResource(R.string.bat_generic), style = Margin.type.bodySmall, color = Margin.colors.textSecondary) }
        }
    }
}
