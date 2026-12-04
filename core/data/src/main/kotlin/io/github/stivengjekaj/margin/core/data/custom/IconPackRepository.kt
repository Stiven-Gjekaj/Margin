package io.github.stivengjekaj.margin.core.data.custom

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/** An installed launcher icon pack. */
data class IconPack(val packageName: String, val label: String)

/**
 * Reads launcher icon packs that follow the ADW and Nova conventions:
 * an `appfilter.xml` in `res/xml` or in `assets` maps app components to drawable names.
 * The app uses an icon of the pack for an in-app icon when a mapping exists.
 */
@Singleton
class IconPackRepository @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val maps = ConcurrentHashMap<String, Map<String, String>>()
    private val cache = ConcurrentHashMap<String, Bitmap?>()

    suspend fun installedPacks(): List<IconPack> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        THEME_ACTIONS.flatMap { action ->
            runCatching { pm.queryIntentActivities(Intent(action), PackageManager.GET_META_DATA) }.getOrDefault(emptyList())
        }.map { it.activityInfo.packageName }.distinct().mapNotNull { pkg ->
            runCatching { IconPack(pkg, pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()) }.getOrNull()
        }.sortedBy { it.label.lowercase() }
    }

    /** The map from "package/activity" to a drawable name, read once per pack. */
    private fun mapping(pkg: String): Map<String, String> = maps.getOrPut(pkg) {
        val res = runCatching { context.packageManager.getResourcesForApplication(pkg) }.getOrNull() ?: return@getOrPut emptyMap()
        val out = HashMap<String, String>()
        parser(res, pkg)?.let { p ->
            var event = p.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && p.name == "item") {
                    val component = p.getAttributeValue(null, "component")
                    val drawable = p.getAttributeValue(null, "drawable")
                    if (component != null && drawable != null) {
                        // ComponentInfo{com.app/com.app.Activity}
                        val key = component.removePrefix("ComponentInfo{").removeSuffix("}")
                        out.putIfAbsent(key, drawable)
                        out.putIfAbsent(key.substringBefore('/'), drawable)
                    }
                }
                event = runCatching { p.next() }.getOrDefault(XmlPullParser.END_DOCUMENT)
            }
        }
        out
    }

    @SuppressLint("DiscouragedApi")
    private fun parser(res: Resources, pkg: String): XmlPullParser? {
        val id = res.getIdentifier("appfilter", "xml", pkg)
        if (id != 0) return runCatching { res.getXml(id) }.getOrNull()
        return runCatching {
            val stream = res.assets.open("appfilter.xml")
            XmlPullParserFactory.newInstance().newPullParser().apply { setInput(stream, "UTF-8") }
        }.getOrNull()
    }

    /** The icon for the first component in [candidates] that the pack maps. Null when none matches. */
    @SuppressLint("DiscouragedApi")
    suspend fun icon(pkg: String, candidates: List<String>): Bitmap? = withContext(Dispatchers.IO) {
        val key = pkg + "|" + candidates.joinToString(",")
        if (cache.containsKey(key)) return@withContext cache[key]
        val map = mapping(pkg)
        val name = candidates.firstNotNullOfOrNull { map[it] }
        val bmp = name?.let { n ->
            runCatching {
                val res = context.packageManager.getResourcesForApplication(pkg)
                val id = res.getIdentifier(n, "drawable", pkg)
                if (id == 0) null else toBitmap(res.getDrawable(id, null))
            }.getOrNull()
        }
        cache[key] = bmp
        bmp
    }

    private fun toBitmap(d: Drawable): Bitmap {
        if (d is BitmapDrawable && d.bitmap != null) return d.bitmap
        val size = 192
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        d.setBounds(0, 0, size, size)
        d.draw(c)
        return b
    }

    companion object {
        val THEME_ACTIONS = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme", "com.anddoes.launcher.THEME")
    }
}
