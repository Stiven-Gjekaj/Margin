package io.github.stivengjekaj.margin.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.TextUnit
import androidx.glance.GlanceTheme
import androidx.glance.material3.ColorProviders
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.stivengjekaj.margin.core.data.mentions.MentionRepository
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.data.theme.ThemeRepository
import io.github.stivengjekaj.margin.core.model.AppSettings
import io.github.stivengjekaj.margin.core.theme.FontResolver
import io.github.stivengjekaj.margin.core.theme.MarginColors
import io.github.stivengjekaj.margin.core.theme.resolveColors
import io.github.stivengjekaj.margin.core.theme.resolveType
import io.github.stivengjekaj.margin.core.theme.toMaterialScheme
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun mentions(): MentionRepository

    fun notes(): NotesRepository

    fun themes(): ThemeRepository

    fun settings(): SettingsRepository
}

internal fun Context.widgetDeps(): WidgetEntryPoint = EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)

/** Text sizes for widgets, from the type scale of the theme. Widgets can use only system fonts. */
internal data class WidgetText(val big: TextUnit, val title: TextUnit, val body: TextUnit, val small: TextUnit, val caption: TextUnit, val tiny: TextUnit)

/** The colors and text sizes of the app theme for widgets: the light and the dark theme that the user chose. */
internal data class WidgetColors(val light: MarginColors, val dark: MarginColors, val dynamic: Boolean, val text: WidgetText)

internal suspend fun Context.widgetColors(settings: AppSettings): WidgetColors {
    val deps = widgetDeps()
    deps.themes().load()
    val choice = deps.themes().choice.first()
    val t = resolveType(choice.light.typography, FontResolver.Default)
    return WidgetColors(
        light = resolveColors(choice.light.colors, choice.light.isDark),
        dark = resolveColors(choice.dark.colors, choice.dark.isDark),
        dynamic = settings.widgetsFollowDynamicColor,
        text = WidgetText(
            big = t.title.fontSize * 0.9f,
            title = t.body.fontSize,
            body = t.bodySmall.fontSize,
            small = t.bodySmall.fontSize * 0.93f,
            caption = t.caption.fontSize,
            tiny = t.caption.fontSize * 0.9f
        )
    )
}

/** Widgets follow the app theme, or the wallpaper colors when the user chose that. */
@Composable
internal fun WidgetTheme(colors: WidgetColors, content: @Composable () -> Unit) {
    if (colors.dynamic) {
        GlanceTheme(content = content)
    } else {
        GlanceTheme(colors = ColorProviders(light = toMaterialScheme(colors.light), dark = toMaterialScheme(colors.dark)), content = content)
    }
}

/** Opens the app, or a note at an offset. */
internal fun Context.openAppIntent(path: String? = null, offset: Int = -1): Intent {
    val i = packageManager.getLaunchIntentForPackage(packageName) ?: Intent()
    i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    if (path != null) {
        i.putExtra("margin.openPath", path)
        i.putExtra("margin.openOffset", offset)
    }
    return i
}
