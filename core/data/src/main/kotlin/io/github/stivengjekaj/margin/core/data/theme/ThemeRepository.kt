package io.github.stivengjekaj.margin.core.data.theme

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.data.util.AtomicFiles
import io.github.stivengjekaj.margin.core.theme.ThemeCodec
import io.github.stivengjekaj.margin.core.theme.ThemePresets
import io.github.stivengjekaj.margin.core.theme.ThemeSpec
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

/** The light and the dark theme that the user chose. */
data class ThemeChoice(val light: ThemeSpec, val dark: ThemeSpec, val followSystem: Boolean) {
    fun pick(systemDark: Boolean): ThemeSpec = if (followSystem && systemDark) dark else light
}

/** Keeps the themes of the user as JSON files in app storage. Presets are read only. */
@Singleton
class ThemeRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository
) {
    private val dir: File get() = File(context.filesDir, "themes").apply { mkdirs() }

    /** The folder for imported fonts. */
    val fontDir: File get() = File(context.filesDir, "fonts").apply { mkdirs() }

    /** The folder for background images. */
    val backgroundDir: File get() = File(context.filesDir, "backgrounds").apply { mkdirs() }

    private val custom = MutableStateFlow<List<ThemeSpec>>(emptyList())
    val customThemes: Flow<List<ThemeSpec>> = custom.asStateFlow()

    /** Presets first, then the themes of the user. */
    val allThemes: Flow<List<ThemeSpec>> = custom.combine(settings.settings) { c, _ -> ThemePresets.all + c }

    val choice: Flow<ThemeChoice> = combine(settings.settings, custom) { s, c ->
        fun find(id: String, fallback: ThemeSpec) = c.firstOrNull { it.id == id } ?: ThemePresets.byId(id) ?: fallback
        ThemeChoice(
            light = find(s.activeThemeId, ThemePresets.MaterialYouLight),
            dark = find(s.darkThemeId, ThemePresets.MaterialYouDark),
            followSystem = s.followSystemDarkMode
        )
    }

    suspend fun load() = withContext(Dispatchers.IO) {
        custom.value = dir.listFiles { f -> f.extension == "json" }.orEmpty()
            .mapNotNull { f -> runCatching { ThemeCodec.decode(f.readText()) }.getOrNull() }
            .sortedBy { it.name.lowercase() }
    }

    /** Saves a theme of the user. A preset id gets a new id, so presets stay unchanged. */
    suspend fun save(theme: ThemeSpec): ThemeSpec = withContext(Dispatchers.IO) {
        val toSave = if (ThemePresets.byId(theme.id) != null || theme.id.isBlank()) theme.copy(id = newId()) else theme
        AtomicFiles.writeText(File(dir, "${toSave.id}.json"), ThemeCodec.encode(toSave))
        load()
        toSave
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        File(dir, "$id.json").delete()
        load()
        settings.update { s ->
            s.copy(
                activeThemeId = if (s.activeThemeId == id) ThemePresets.MaterialYouLight.id else s.activeThemeId,
                darkThemeId = if (s.darkThemeId == id) ThemePresets.MaterialYouDark.id else s.darkThemeId
            )
        }
    }

    /**
     * Makes [theme] visible now. With "follow the system", a theme that matches the current mode goes into
     * the slot of that mode. A theme that does not match turns "follow the system" off, so the user sees it at once.
     */
    suspend fun apply(theme: ThemeSpec, systemDark: Boolean) {
        settings.update { s ->
            when {
                !s.followSystemDarkMode -> s.copy(activeThemeId = theme.id)
                theme.isDark && systemDark -> s.copy(darkThemeId = theme.id)
                !theme.isDark && !systemDark -> s.copy(activeThemeId = theme.id)
                else -> s.copy(followSystemDarkMode = false, activeThemeId = theme.id)
            }
        }
    }

    /** Imports a theme from a file or a share string. It always gets a new id. */
    fun parse(text: String): ThemeSpec {
        val t = text.trim()
        val theme = if (t.startsWith(ThemeCodec.SHARE_PREFIX)) ThemeCodec.fromShareString(t) else ThemeCodec.decode(t)
        return theme.copy(id = newId())
    }

    suspend fun exportAllJson(): List<String> = withContext(Dispatchers.IO) { custom.value.map(ThemeCodec::encode) }

    private fun newId() = "user_" + UUID.randomUUID().toString().take(8)
}
