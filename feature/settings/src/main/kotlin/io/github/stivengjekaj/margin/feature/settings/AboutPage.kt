package io.github.stivengjekaj.margin.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.ConfirmDialog
import io.github.stivengjekaj.margin.core.ui.MarginCard
import io.github.stivengjekaj.margin.core.ui.SectionHeader
import java.time.LocalDate

/** The licenses that the app shows. The font licenses are files in the assets of core/theme. */
private val LIBRARIES = listOf(
    "AndroidX, Jetpack Compose, Room, DataStore, WorkManager, Glance" to "Apache License 2.0",
    "Kotlin, kotlinx.coroutines, kotlinx.serialization" to "Apache License 2.0",
    "Dagger Hilt" to "Apache License 2.0",
    "commonmark-java" to "BSD 2-Clause License",
    "Material Symbols" to "Apache License 2.0",
    "ML Kit Entity Extraction, ML Kit Language ID" to "ML Kit Terms of Service"
)

@Composable
internal fun AboutPage() {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }
    val fontLicenses = remember { runCatching { context.assets.list("licenses")?.sorted().orEmpty() }.getOrDefault(emptyList()) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }

    MarginCard(Modifier.padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.sm)) {
        Column(Modifier.padding(Margin.spacing.lg)) {
            Text(stringResource(R.string.ab_app_name), style = Margin.type.heading1, color = Margin.colors.textPrimary)
            Text(stringResource(R.string.ab_version, version), style = Margin.type.label, color = Margin.colors.textSecondary)
            Text(
                stringResource(R.string.ab_tagline),
                style = Margin.type.body,
                color = Margin.colors.textPrimary,
                modifier = Modifier.padding(top = Margin.spacing.sm)
            )
        }
    }
    SectionHeader(stringResource(R.string.ab_privacy))
    Text(
        stringResource(R.string.ab_privacy_text),
        style = Margin.type.body,
        color = Margin.colors.textPrimary,
        modifier = Modifier.padding(horizontal = Margin.spacing.lg)
    )
    SectionHeader(stringResource(R.string.up_title))
    UpdateSection()
    SectionHeader(stringResource(R.string.ab_license))
    Text(
        stringResource(R.string.ab_license_text),
        style = Margin.type.body,
        color = Margin.colors.textPrimary,
        modifier = Modifier.padding(horizontal = Margin.spacing.lg)
    )
    io.github.stivengjekaj.margin.core.ui.MarginListItem(
        title = stringResource(R.string.ab_license_open),
        subtitle = "gnu.org/licenses/gpl-3.0",
        onClick = {
            runCatching {
                context.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://www.gnu.org/licenses/gpl-3.0.html"))
                )
            }
        }
    )
    SectionHeader(stringResource(R.string.ab_libraries))
    LIBRARIES.forEach { (name, license) -> io.github.stivengjekaj.margin.core.ui.MarginListItem(title = name, subtitle = license) }
    SectionHeader(stringResource(R.string.ab_fonts))
    fontLicenses.forEach { file ->
        val name = file.substringBefore("-OFL").replaceFirstChar { it.uppercase() }
        io.github.stivengjekaj.margin.core.ui.MarginListItem(title = name, subtitle = "SIL Open Font License 1.1", onClick = { open = file })
    }
    open?.let { file ->
        val text = remember(file) { runCatching { context.assets.open("licenses/$file").bufferedReader().readText() }.getOrDefault("") }
        AlertDialog(
            onDismissRequest = { open = null },
            containerColor = Margin.colors.surface,
            title = { Text(file, style = Margin.type.title, color = Margin.colors.textPrimary) },
            text = {
                Text(text, style = Margin.type.caption, color = Margin.colors.textSecondary, modifier = Modifier.verticalScroll(rememberScrollState()))
            },
            confirmButton = { TextButton(onClick = { open = null }) { Text(stringResource(R.string.ab_close)) } }
        )
    }
}
