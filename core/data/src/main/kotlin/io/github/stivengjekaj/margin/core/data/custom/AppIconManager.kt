package io.github.stivengjekaj.margin.core.data.custom

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Switches between the launcher icons that ship with the app.
 * Android lets an app change its launcher icon only among icons that are in the app.
 * Each icon is an `activity-alias` in the manifest. One alias is on at a time.
 */
@Singleton
class AppIconManager @Inject constructor(@param:ApplicationContext private val context: Context) {
    private fun component(alias: String) = ComponentName(context.packageName, "${context.packageName}.icon.$alias")

    fun current(): String = ALIASES.firstOrNull { a ->
        val state = context.packageManager.getComponentEnabledSetting(component(a))
        state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && a == DEFAULT)
    } ?: DEFAULT

    /** Turns on [alias] and turns off the others. The launcher can take some seconds to show the change. */
    fun select(alias: String) {
        require(alias in ALIASES)
        val pm = context.packageManager
        pm.setComponentEnabledSetting(component(alias), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        ALIASES.filter { it != alias }.forEach {
            pm.setComponentEnabledSetting(component(it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }

    fun canPinShortcut() = ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    /** Asks the launcher to pin a shortcut with any image of the user. This is the way to use a custom picture. */
    fun pinShortcut(label: String, image: Bitmap): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent(Intent.ACTION_MAIN).setPackage(context.packageName)
        launch.action = Intent.ACTION_MAIN
        val info = ShortcutInfoCompat.Builder(context, "custom-${System.currentTimeMillis()}")
            .setShortLabel(label)
            .setIcon(IconCompat.createWithAdaptiveBitmap(image))
            .setIntent(launch)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }

    companion object {
        const val DEFAULT = "Default"
        val ALIASES = listOf(DEFAULT, "Dark", "Ink", "Ember")
    }
}
