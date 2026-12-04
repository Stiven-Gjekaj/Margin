package io.github.stivengjekaj.margin.feature.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.data.custom.IconPack
import io.github.stivengjekaj.margin.core.theme.BackgroundKind
import io.github.stivengjekaj.margin.core.theme.BackgroundSpec
import io.github.stivengjekaj.margin.core.theme.BundledFonts
import io.github.stivengjekaj.margin.core.theme.ColorMath
import io.github.stivengjekaj.margin.core.theme.Density
import io.github.stivengjekaj.margin.core.theme.FontRef
import io.github.stivengjekaj.margin.core.theme.FontResolver
import io.github.stivengjekaj.margin.core.theme.IconStyle
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.theme.ThemeColors
import io.github.stivengjekaj.margin.core.theme.ThemeSpec
import io.github.stivengjekaj.margin.core.theme.hex
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.ConfirmDialog
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.core.ui.MarginTopBar
import io.github.stivengjekaj.margin.core.ui.SectionHeader
import kotlin.math.roundToInt

/** One editable color of the palette: its label, how to read it, and how to write it. */
private class ColorSlot(
    val label: Int,
    val arg: Int?,
    val get: (ThemeColors) -> String,
    val set: (ThemeColors, String) -> ThemeColors,
    val against: ((ThemeColors) -> String)? = null
)

private val slots = listOf(
    ColorSlot(R.string.c_background, null, { it.background }, { c, v -> c.copy(background = v) }),
    ColorSlot(R.string.c_surface, null, { it.surface }, { c, v -> c.copy(surface = v) }),
    ColorSlot(R.string.c_surfaceHigh, null, { it.surfaceHigh }, { c, v -> c.copy(surfaceHigh = v) }),
    ColorSlot(R.string.c_surfaceHighest, null, { it.surfaceHighest }, { c, v -> c.copy(surfaceHighest = v) }),
    ColorSlot(R.string.c_textPrimary, null, { it.textPrimary }, { c, v -> c.copy(textPrimary = v) }, { it.background }),
    ColorSlot(R.string.c_textSecondary, null, { it.textSecondary }, { c, v -> c.copy(textSecondary = v) }, { it.background }),
    ColorSlot(R.string.c_textTertiary, null, { it.textTertiary }, { c, v -> c.copy(textTertiary = v) }, { it.background }),
    ColorSlot(R.string.c_primary, null, { it.primary }, { c, v -> c.copy(primary = v) }),
    ColorSlot(R.string.c_onPrimary, null, { it.onPrimary }, { c, v -> c.copy(onPrimary = v) }, { it.primary }),
    ColorSlot(R.string.c_secondary, null, { it.secondary }, { c, v -> c.copy(secondary = v) }),
    ColorSlot(R.string.c_onSecondary, null, { it.onSecondary }, { c, v -> c.copy(onSecondary = v) }, { it.secondary }),
    ColorSlot(R.string.c_accent, null, { it.accent }, { c, v -> c.copy(accent = v) }),
    ColorSlot(R.string.c_onAccent, null, { it.onAccent }, { c, v -> c.copy(onAccent = v) }, { it.accent }),
    ColorSlot(R.string.c_mention, null, { it.mentionHighlight }, { c, v -> c.copy(mentionHighlight = v) }, { it.background }),
    ColorSlot(R.string.c_border, null, { it.border }, { c, v -> c.copy(border = v) }),
    ColorSlot(R.string.c_error, null, { it.error }, { c, v -> c.copy(error = v) }, { it.background }),
    ColorSlot(R.string.c_onError, null, { it.onError }, { c, v -> c.copy(onError = v) }, { it.error })
) + (0 until 5).map { i ->
    ColorSlot(R.string.c_ramp, i + 1, { c -> c.densityRamp.getOrElse(i) { c.primary } }, { c, v ->
        c.copy(
            densityRamp = c.densityRamp.toMutableList().also { l ->
                while (l.size < 5) l += c.primary
                l[i] = v
            }
        )
    })
}

/** Text and background pairs that the WCAG AA check reads. */
private val contrastPairs: List<Triple<Int, Int, (ThemeColors) -> Pair<String, String>>> = listOf(
    Triple(R.string.c_textPrimary, R.string.c_background, { c -> c.textPrimary to c.background }),
    Triple(R.string.c_textSecondary, R.string.c_background, { c -> c.textSecondary to c.background }),
    Triple(R.string.c_textTertiary, R.string.c_background, { c -> c.textTertiary to c.background }),
    Triple(R.string.c_textPrimary, R.string.c_surface, { c -> c.textPrimary to c.surface }),
    Triple(R.string.c_textSecondary, R.string.c_surface, { c -> c.textSecondary to c.surface }),
    Triple(R.string.c_onPrimary, R.string.c_primary, { c -> c.onPrimary to c.primary }),
    Triple(R.string.c_onAccent, R.string.c_accent, { c -> c.onAccent to c.accent }),
    Triple(R.string.c_onError, R.string.c_error, { c -> c.onError to c.error })
)

@Composable
internal fun ThemeEditor(vm: SettingsViewModel, spec: ThemeSpec, fonts: FontResolver, packs: List<IconPack>, onClose: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var askDiscard by remember { mutableStateOf(false) }
    val close = { if (vm.hasChanges()) askDiscard = true else onClose() }
    BackHandler(onBack = close)
    Scaffold(
        containerColor = Margin.colors.background,
        topBar = {
            MarginTopBar(
                spec.name.ifBlank {
                    stringResource(R.string.th_name)
                },
                onBack = close,
                backDescription = stringResource(R.string.set_back),
                actions = {
                    TextButton(onClick = { vm.saveWorking(applyIt = true) }) { Text(stringResource(R.string.th_save_apply)) }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            ThemePreview(spec, fonts, vm.backgroundDir, Modifier.padding(horizontal = Margin.spacing.lg))
            val tabs = listOf(R.string.th_tab_colors, R.string.th_tab_text, R.string.th_tab_shape, R.string.th_tab_background, R.string.th_tab_icons)
            PrimaryScrollableTabRow(selectedTabIndex = tab, containerColor = Color.Transparent, edgePadding = Margin.spacing.lg) {
                tabs.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(stringResource(t)) }) }
            }
            // Each tab starts at the top.
            val scroll = androidx.compose.runtime.key(tab) { rememberScrollState() }
            Column(Modifier.weight(1f).verticalScroll(scroll).padding(bottom = Margin.spacing.xl)) {
                when (tab) {
                    0 -> ColorsTab(vm, spec)
                    1 -> TextTab(vm, spec)
                    2 -> ShapeTab(vm, spec)
                    3 -> BackgroundTab(vm, spec)
                    else -> IconsTab(vm, spec, packs)
                }
            }
        }
    }
    if (askDiscard) {
        ConfirmDialog(
            title = stringResource(R.string.th_discard),
            message = "",
            confirmLabel = stringResource(R.string.th_discard_yes),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = {
                askDiscard = false
                onClose()
            },
            onDismiss = { askDiscard = false },
            destructive = true
        )
    }
}

@Composable
private fun ColorsTab(vm: SettingsViewModel, spec: ThemeSpec) {
    var editing by remember { mutableStateOf<ColorSlot?>(null) }
    OutlinedTextField(
        value = spec.name,
        onValueChange = { n -> vm.edit { it.copy(name = n) } },
        label = { Text(stringResource(R.string.th_name)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.sm)
    )
    SwitchRow(stringResource(R.string.th_dark), spec.isDark, { d -> vm.edit { it.copy(isDark = d) } })
    SwitchRow(stringResource(R.string.th_dynamic), spec.dynamicColor, { d -> vm.edit { it.copy(dynamicColor = d) } })
    SectionHeader(stringResource(R.string.th_contrast))
    contrastPairs.forEach { (fg, bg, pick) ->
        val (f, b) = pick(spec.colors)
        val ratio = ColorMath.contrast(ColorMath.composite(ColorMath.parseOrFallback(f), ColorMath.parseOrFallback(b)), ColorMath.parseOrFallback(b))
        val ok = ratio >= 4.5
        Row(Modifier.padding(horizontal = Margin.spacing.lg, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            MarginIcon(if (ok) AppIcon.Check else AppIcon.Warning, null, size = 18.dp, tint = if (ok) Margin.colors.primary else Margin.colors.error)
            Text(
                stringResource(if (ok) R.string.th_contrast_ok else R.string.th_contrast_bad, stringResource(fg), stringResource(bg), "%.1f".format(ratio)),
                style = Margin.type.caption,
                color = if (ok) Margin.colors.textSecondary else Margin.colors.error,
                modifier = Modifier.padding(start = Margin.spacing.sm)
            )
        }
    }
    SectionHeader(stringResource(R.string.th_tab_colors))
    slots.forEach { slot ->
        val value = slot.get(spec.colors)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { editing = slot }.padding(horizontal = Margin.spacing.lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Swatch(hex(value))
            Text(
                if (slot.arg != null) stringResource(slot.label, slot.arg) else stringResource(slot.label),
                style = Margin.type.body,
                color = Margin.colors.textPrimary,
                modifier = Modifier.weight(1f).padding(start = Margin.spacing.md)
            )
            Text(value, style = Margin.type.mono, color = Margin.colors.textSecondary)
        }
    }
    editing?.let { slot ->
        ColorPickerDialog(
            title = if (slot.arg != null) stringResource(slot.label, slot.arg) else stringResource(slot.label),
            initialHex = slot.get(spec.colors),
            contrastAgainst = slot.against?.invoke(spec.colors),
            onConfirm = { v ->
                vm.edit { it.copy(colors = slot.set(it.colors, v)) }
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
}

@Composable
private fun TextTab(vm: SettingsViewModel, spec: ThemeSpec) {
    val t = spec.typography
    var imported by remember { mutableStateOf(vm.importedFonts()) }
    var importTarget by remember { mutableStateOf<((FontRef) -> Unit)?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = importTarget
        if (uri != null && target != null) {
            vm.importFont(uri) { name ->
                imported = vm.importedFonts()
                target(FontRef.Imported(name))
            }
        }
    }
    val sansLabel = stringResource(R.string.ty_system_sans)
    val serifLabel = stringResource(R.string.ty_system_serif)
    val monoLabel = stringResource(R.string.ty_system_mono)
    fun options(): List<Pair<FontRef, String>> = listOf<Pair<FontRef, String>>(
        FontRef.System("sans") to sansLabel,
        FontRef.System("serif") to serifLabel,
        FontRef.System("mono") to monoLabel
    ) + BundledFonts.entries.map { FontRef.Bundled(it.id) to it.displayName } + imported.map { FontRef.Imported(it) to it }

    @Composable
    fun FontPicker(label: Int, value: FontRef, set: (FontRef) -> Unit) {
        SectionHeader(stringResource(label))
        ChipFlow(options(), value, set)
        TextButton(onClick = {
            importTarget = set
            picker.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream"))
        }, modifier = Modifier.padding(horizontal = Margin.spacing.sm)) { Text(stringResource(R.string.ty_import)) }
    }
    Text(stringResource(R.string.ty_sample), style = Margin.type.editor, color = Margin.colors.textPrimary, modifier = Modifier.padding(Margin.spacing.lg))
    FontPicker(R.string.ty_ui, t.ui) { f -> vm.edit { it.copy(typography = it.typography.copy(ui = f)) } }
    FontPicker(R.string.ty_editor, t.editor) { f -> vm.edit { it.copy(typography = it.typography.copy(editor = f)) } }
    FontPicker(R.string.ty_headings, t.headings) { f -> vm.edit { it.copy(typography = it.typography.copy(headings = f)) } }
    FontPicker(R.string.ty_mono, t.mono) { f -> vm.edit { it.copy(typography = it.typography.copy(mono = f)) } }
    HorizontalDivider(color = Margin.colors.border, modifier = Modifier.padding(vertical = Margin.spacing.sm))
    SliderRow(stringResource(R.string.ty_size), t.sizeScale, 0.8f..1.4f, "${(t.sizeScale * 100).roundToInt()}%", { v ->
        vm.edit { it.copy(typography = it.typography.copy(sizeScale = v)) }
    })
    SliderRow(stringResource(R.string.ty_line), t.lineHeightScale, 0.9f..1.6f, "${(t.lineHeightScale * 100).roundToInt()}%", { v ->
        vm.edit { it.copy(typography = it.typography.copy(lineHeightScale = v)) }
    })
    SliderRow(stringResource(R.string.ty_spacing), t.letterSpacing, -0.02f..0.1f, "%.2f em".format(t.letterSpacing), { v ->
        vm.edit { it.copy(typography = it.typography.copy(letterSpacing = v)) }
    })
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipFlow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = Margin.spacing.lg),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Margin.spacing.sm),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Margin.spacing.sm)
    ) {
        options.forEach { (value, label) ->
            androidx.compose.material3.FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

@Composable
private fun ShapeTab(vm: SettingsViewModel, spec: ThemeSpec) {
    val s = spec.shape
    SliderRow(stringResource(R.string.sh_radius), s.cornerRadiusDp, 0f..32f, "${s.cornerRadiusDp.roundToInt()} dp", { v ->
        vm.edit { it.copy(shape = it.shape.copy(cornerRadiusDp = v)) }
    })
    SliderRow(stringResource(R.string.sh_elevation), s.cardElevationDp, 0f..8f, "${s.cardElevationDp.roundToInt()} dp", { v ->
        vm.edit { it.copy(shape = it.shape.copy(cardElevationDp = v)) }
    })
    SwitchRow(stringResource(R.string.sh_border), s.cardBorder, { b -> vm.edit { it.copy(shape = it.shape.copy(cardBorder = b)) } })
    SectionHeader(stringResource(R.string.sh_density))
    ChipChoice(
        listOf(
            Density.COMPACT to stringResource(R.string.sh_compact),
            Density.COMFORTABLE to stringResource(R.string.sh_comfortable),
            Density.SPACIOUS to stringResource(R.string.sh_spacious)
        ),
        s.density
    ) { d -> vm.edit { it.copy(shape = it.shape.copy(density = d)) } }
}

@Composable
private fun BackgroundTab(vm: SettingsViewModel, spec: ThemeSpec) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val bg = when (mode) {
        0 -> spec.backgrounds.notes
        1 -> spec.backgrounds.calendar
        else -> spec.backgrounds.dashboard
    }
    fun set(f: (BackgroundSpec) -> BackgroundSpec) = vm.edit { t ->
        t.copy(
            backgrounds = when (mode) {
                0 -> t.backgrounds.copy(notes = f(t.backgrounds.notes))
                1 -> t.backgrounds.copy(calendar = f(t.backgrounds.calendar))
                else -> t.backgrounds.copy(dashboard = f(t.backgrounds.dashboard))
            }
        )
    }
    var pickColor by remember { mutableStateOf<Int?>(null) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importBackground(uri) { name -> set { it.copy(kind = BackgroundKind.IMAGE, imageFile = name) } }
    }
    SectionHeader(stringResource(R.string.bg_mode))
    ChipChoice(listOf(0 to stringResource(R.string.bg_notes), 1 to stringResource(R.string.bg_calendar), 2 to stringResource(R.string.bg_dashboard)), mode) {
        mode =
            it
    }
    SectionHeader(stringResource(R.string.bg_kind))
    ChipChoice(
        listOf(
            BackgroundKind.SOLID to stringResource(R.string.bg_solid),
            BackgroundKind.GRADIENT to stringResource(R.string.bg_gradient),
            BackgroundKind.IMAGE to stringResource(R.string.bg_image)
        ),
        bg.kind
    ) { k -> set { it.copy(kind = k) } }
    val c1 = bg.colors.getOrNull(0) ?: spec.colors.background
    val c2 = bg.colors.getOrNull(1) ?: spec.colors.surfaceHighest
    when (bg.kind) {
        BackgroundKind.SOLID -> ColorRow(stringResource(R.string.bg_color), c1) { pickColor = 0 }

        BackgroundKind.GRADIENT -> {
            ColorRow(stringResource(R.string.bg_color), c1) { pickColor = 0 }
            ColorRow(stringResource(R.string.bg_color2), c2) { pickColor = 1 }
            SliderRow(stringResource(R.string.bg_angle), bg.gradientAngle, 0f..360f, "${bg.gradientAngle.roundToInt()}°", { v ->
                set { it.copy(gradientAngle = v) }
            })
        }

        BackgroundKind.IMAGE -> {
            OutlinedButton(onClick = { imagePicker.launch(arrayOf("image/*")) }, modifier = Modifier.padding(horizontal = Margin.spacing.lg)) {
                Text(stringResource(R.string.bg_pick_image))
            }
            Text(
                stringResource(R.string.bg_animated_hint),
                style = Margin.type.caption,
                color = Margin.colors.textSecondary,
                modifier = Modifier.padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.xs)
            )
            SliderRow(stringResource(R.string.bg_blur), bg.blurDp, 0f..40f, "${bg.blurDp.roundToInt()} dp", { v -> set { it.copy(blurDp = v) } })
            SwitchRow(stringResource(R.string.bg_parallax), bg.parallax, { p -> set { it.copy(parallax = p) } })
        }
    }
    SliderRow(stringResource(R.string.bg_dim), bg.dim, 0f..0.9f, "${(bg.dim * 100).roundToInt()}%", { v -> set { it.copy(dim = v) } })
    ColorRow(stringResource(R.string.bg_tint), bg.tint ?: spec.colors.primary) { pickColor = 2 }
    SliderRow(stringResource(R.string.bg_tint_strength), bg.tintStrength, 0f..0.8f, "${(bg.tintStrength * 100).roundToInt()}%", { v ->
        set { it.copy(tintStrength = v, tint = it.tint ?: spec.colors.primary) }
    })
    TextButton(onClick = { set { BackgroundSpec() } }, modifier = Modifier.padding(horizontal = Margin.spacing.sm)) { Text(stringResource(R.string.bg_reset)) }
    pickColor?.let { which ->
        ColorPickerDialog(
            title = stringResource(if (which == 2) R.string.bg_tint else R.string.bg_color),
            initialHex = when (which) {
                0 -> c1
                1 -> c2
                else -> bg.tint ?: spec.colors.primary
            },
            contrastAgainst = null,
            onConfirm = { v ->
                set {
                    when (which) {
                        0 -> it.copy(colors = listOf(v, c2))
                        1 -> it.copy(colors = listOf(c1, v))
                        else -> it.copy(tint = v, tintStrength = if (it.tintStrength == 0f) 0.3f else it.tintStrength)
                    }
                }
                pickColor = null
            },
            onDismiss = { pickColor = null }
        )
    }
}

@Composable
private fun ColorRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick).padding(horizontal = Margin.spacing.lg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Swatch(hex(value))
        Text(label, style = Margin.type.body, color = Margin.colors.textPrimary, modifier = Modifier.weight(1f).padding(start = Margin.spacing.md))
        Text(value, style = Margin.type.mono, color = Margin.colors.textSecondary)
    }
}

@Composable
private fun IconsTab(vm: SettingsViewModel, spec: ThemeSpec, packs: List<IconPack>) {
    SectionHeader(stringResource(R.string.ic_style))
    ChipChoice(
        listOf(
            IconStyle.OUTLINED to stringResource(R.string.ic_outlined),
            IconStyle.FILLED to stringResource(R.string.ic_filled),
            IconStyle.ROUNDED to stringResource(R.string.ic_rounded)
        ),
        spec.icons.style
    ) { s -> vm.edit { it.copy(icons = it.icons.copy(style = s)) } }
    Row(Modifier.padding(Margin.spacing.lg)) {
        listOf(AppIcon.Notes, AppIcon.Calendar, AppIcon.Dashboard, AppIcon.Settings, AppIcon.Alarm, AppIcon.Search).forEach {
            MarginIcon(it, null, tint = Margin.colors.primary, modifier = Modifier.padding(end = Margin.spacing.md))
        }
    }
    SectionHeader(stringResource(R.string.ic_pack))
    Text(
        stringResource(R.string.ic_pack_note),
        style = Margin.type.caption,
        color = Margin.colors.textSecondary,
        modifier = Modifier.padding(horizontal = Margin.spacing.lg)
    )
    if (packs.isEmpty()) {
        Text(
            stringResource(R.string.ic_pack_none_installed),
            style = Margin.type.bodySmall,
            color = Margin.colors.textTertiary,
            modifier = Modifier.padding(Margin.spacing.lg)
        )
    }
    ChoiceRows(
        listOf<Pair<String?, String>>(null to stringResource(R.string.ic_pack_none)) + packs.map {
            it.packageName to it.label
        },
        spec.icons.iconPackPackage
    ) { p ->
        vm.edit { it.copy(icons = it.icons.copy(iconPackPackage = p)) }
    }
}
