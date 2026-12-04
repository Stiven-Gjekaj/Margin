package io.github.stivengjekaj.margin.core.data.custom

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.stivengjekaj.margin.core.data.theme.ThemeRepository
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Copies fonts and images that the user picks into app storage, so that themes keep working. */
@Singleton
class ImportFiles @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val themes: ThemeRepository
) {
    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    /** Imports a .ttf or .otf file. Returns the file name in the font folder, or null when the file is not a font. */
    suspend fun importFont(uri: Uri): String? = withContext(Dispatchers.IO) {
        val name = displayName(uri) ?: "font.ttf"
        val ext = name.substringAfterLast('.', "ttf").lowercase()
        if (ext !in setOf("ttf", "otf")) return@withContext null
        val safe = name.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9_-]"), "_").take(40) + "." + ext
        val target = File(themes.fontDir, safe)
        context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } } ?: return@withContext null
        // Check that Android can read it.
        val ok = runCatching { Typeface.createFromFile(target) != null }.getOrDefault(false)
        if (!ok) {
            target.delete()
            null
        } else {
            safe
        }
    }

    fun importedFonts(): List<String> = themes.fontDir.listFiles()?.map { it.name }?.sorted().orEmpty()

    /** Copies an image into the background folder. Returns its file name. */
    suspend fun importBackground(uri: Uri): String? = withContext(Dispatchers.IO) {
        val target = File(themes.backgroundDir, "bg_" + UUID.randomUUID().toString().take(8) + ".img")
        context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } } ?: return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(target.path, bounds)
        if (bounds.outWidth <= 0) {
            target.delete()
            null
        } else {
            target.name
        }
    }

    /** Reads an image for a pinned shortcut. */
    suspend fun readBitmap(uri: Uri) = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    suspend fun readText(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
    }

    suspend fun writeText(uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null }.getOrDefault(false)
    }
}
