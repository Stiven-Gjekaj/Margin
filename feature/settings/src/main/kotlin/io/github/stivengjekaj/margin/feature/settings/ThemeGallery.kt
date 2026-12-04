package io.github.stivengjekaj.margin.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.stivengjekaj.margin.core.model.AppInfo
import io.github.stivengjekaj.margin.core.theme.FontResolver
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.theme.ThemePresets
import io.github.stivengjekaj.margin.core.theme.ThemeSpec
import io.github.stivengjekaj.margin.core.ui.SectionHeader

@Composable
internal fun ThemeGallery(vm: SettingsViewModel, themes: List<ThemeSpec>, fonts: FontResolver, onEdit: (ThemeSpec) -> Unit) {
    val (light, dark) = vm.activeIds()
    var exportTheme by remember { mutableStateOf<ThemeSpec?>(null) }
    var pasteOpen by remember { mutableStateOf(false) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val t = exportTheme
        if (uri != null && t != null) vm.exportTo(uri, t)
        exportTheme = null
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importFrom(uri) }

    // A new theme starts as a copy of the theme in use, so the user changes only what they want.
    val current = themes.firstOrNull { it.id == light } ?: themes.first()
    androidx.compose.foundation.layout.FlowRow(
        Modifier.padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Margin.spacing.sm)
    ) {
        androidx.compose.material3.Button(onClick = {
            onEdit(current.copy(id = "", name = current.name.removeSuffix(" +") + " +"))
        }) { Text(stringResource(R.string.th_new)) }
        OutlinedButton(onClick = { importer.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.th_import_file)) }
        OutlinedButton(onClick = { pasteOpen = true }) { Text(stringResource(R.string.th_import_text)) }
    }
    Text(
        stringResource(R.string.th_hint),
        style = Margin.type.caption,
        color = Margin.colors.textSecondary,
        modifier = Modifier.padding(horizontal = Margin.spacing.lg)
    )
    val presets = themes.filter { ThemePresets.byId(it.id) != null }
    val mine = themes.filter { ThemePresets.byId(it.id) == null }
    SectionHeader(stringResource(R.string.th_presets))
    Grid(presets, fonts, light, dark, vm, onEdit) {
        exportTheme = it
        exporter.launch(it.name + "." + AppInfo.THEME_FILE_EXTENSION)
    }
    if (mine.isNotEmpty()) {
        SectionHeader(stringResource(R.string.th_mine))
        Grid(mine, fonts, light, dark, vm, onEdit) {
            exportTheme = it
            exporter.launch(it.name + "." + AppInfo.THEME_FILE_EXTENSION)
        }
    }
    if (pasteOpen) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pasteOpen = false },
            containerColor = Margin.colors.surface,
            title = { Text(stringResource(R.string.th_import_text)) },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it }, placeholder = { Text(stringResource(R.string.th_paste_hint)) }, minLines = 3)
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.importText(text)
                    pasteOpen = false
                }, enabled = text.isNotBlank()) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pasteOpen = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Grid(
    list: List<ThemeSpec>,
    fonts: FontResolver,
    light: String,
    dark: String,
    vm: SettingsViewModel,
    onEdit: (ThemeSpec) -> Unit,
    onExport: (ThemeSpec) -> Unit
) {
    Column(Modifier.padding(horizontal = Margin.spacing.lg), verticalArrangement = Arrangement.spacedBy(Margin.spacing.sm)) {
        list.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Margin.spacing.sm)) {
                row.forEach { t ->
                    var menu by remember { mutableStateOf(false) }
                    val active = t.id == light || t.id == dark
                    val activeLabel = stringResource(R.string.th_active)
                    Box(Modifier.weight(1f)) {
                        ThemeTile(
                            t,
                            fonts,
                            active,
                            Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    role = Role.Button,
                                    onClickLabel = stringResource(R.string.th_apply),
                                    onClick = { vm.apply(t) },
                                    onLongClickLabel = stringResource(R.string.th_more_actions),
                                    onLongClick = { menu = true }
                                )
                                .semantics { contentDescription = t.name + if (active) ", $activeLabel" else "" }
                        )
                        DropdownMenu(menu, { menu = false }, containerColor = Margin.colors.surfaceHigh) {
                            val preset = ThemePresets.byId(t.id) != null
                            DropdownMenuItem(text = { Text(stringResource(R.string.th_apply)) }, onClick = {
                                menu = false
                                vm.apply(t)
                            })
                            DropdownMenuItem(text = { Text(stringResource(if (preset) R.string.th_copy else R.string.th_edit)) }, onClick = {
                                menu = false
                                onEdit(t)
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.th_export)) }, onClick = {
                                menu = false
                                onExport(t)
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.th_share)) }, onClick = {
                                menu = false
                                vm.shareText(t)
                            })
                            if (!preset) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.th_delete), color = Margin.colors.error) }, onClick = {
                                    menu =
                                        false
                                    vm.delete(t)
                                })
                            }
                        }
                    }
                }
                repeat(3 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** Shows an imported theme before the user keeps it. */
@Composable
internal fun ImportPreviewDialog(theme: ThemeSpec, vm: SettingsViewModel, fonts: FontResolver) {
    AlertDialog(
        onDismissRequest = vm::cancelImport,
        containerColor = Margin.colors.surface,
        title = { Text(stringResource(R.string.th_preview) + ": " + theme.name) },
        text = { ThemePreview(theme, fonts, vm.backgroundDir) },
        confirmButton = { TextButton(onClick = { vm.confirmImport(applyIt = true) }) { Text(stringResource(R.string.th_save_apply)) } },
        dismissButton = {
            Row {
                TextButton(onClick = vm::cancelImport) { Text(stringResource(R.string.cancel)) }
                TextButton(onClick = { vm.confirmImport(applyIt = false) }) { Text(stringResource(R.string.th_save)) }
            }
        }
    )
}
