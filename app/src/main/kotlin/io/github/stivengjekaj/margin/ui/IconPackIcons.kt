package io.github.stivengjekaj.margin.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import io.github.stivengjekaj.margin.core.data.custom.IconPackRepository
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.IconPainterProvider

/**
 * In-app icons that an icon pack can replace, and the apps whose icons stand for them.
 * The first app that the pack has an icon for wins.
 */
private val candidates: Map<AppIcon, List<String>> = mapOf(
    AppIcon.Calendar to listOf(
        "com.google.android.calendar/com.android.calendar.AllInOneActivity",
        "com.google.android.calendar",
        "com.samsung.android.calendar",
        "com.android.calendar",
        "org.fossify.calendar"
    ),
    AppIcon.Notes to listOf(
        "com.google.android.keep/com.google.android.keep.activities.BrowseActivity",
        "com.google.android.keep",
        "md.obsidian",
        "com.samsung.android.app.notes",
        "com.miui.notes",
        "org.fossify.notes"
    ),
    AppIcon.Settings to listOf("com.android.settings/com.android.settings.Settings", "com.android.settings"),
    AppIcon.Search to listOf("com.google.android.googlequicksearchbox"),
    AppIcon.Alarm to
        listOf(
            "com.google.android.deskclock/com.android.deskclock.DeskClock",
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage"
        ),
    AppIcon.Inbox to listOf("com.google.android.gm"),
    AppIcon.Image to listOf("com.google.android.apps.photos"),
    AppIcon.Folder to listOf("com.google.android.apps.nbu.files", "com.android.documentsui"),
    AppIcon.Dashboard to listOf("com.google.android.apps.nexuslauncher", "com.android.launcher3")
)

/** Loads the icons of [pack] once, and gives them to the themed icon composables. */
@Composable
fun rememberIconPackProvider(pack: String?, repo: IconPackRepository): IconPainterProvider {
    val icons by produceState<Map<AppIcon, ImageBitmap>>(emptyMap(), pack) {
        value = if (pack == null) {
            emptyMap()
        } else {
            candidates.mapNotNull { (icon, list) -> repo.icon(pack, list)?.let { icon to it.asImageBitmap() } }.toMap()
        }
    }
    return remember(icons) {
        val painters = icons.mapValues { BitmapPainter(it.value) }
        IconPainterProvider { icon -> painters[icon] }
    }
}
