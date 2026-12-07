package io.github.stivengjekaj.margin.core.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.stivengjekaj.margin.core.model.AppSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Keeps [AppSettings] in DataStore as one JSON value. Unknown keys are ignored, so old values still load. */
@Singleton
class SettingsRepository internal constructor(private val store: DataStore<Preferences>) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context.settingsStore)

    val settings: Flow<AppSettings> = store.data
        .map { prefs -> prefs[KEY]?.let(::decode) ?: AppSettings() }
        .distinctUntilChanged()

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs ->
            val now = prefs[KEY]?.let(::decode) ?: AppSettings()
            prefs[KEY] = json.encodeToString(AppSettings.serializer(), transform(now))
        }
    }

    /** The settings as JSON, for backup. */
    suspend fun exportJson(): String = json.encodeToString(AppSettings.serializer(), current())

    /**
     * Restores settings from a backup. The values that belong to this device stay the same:
     * the notes folder, the onboarding state, the device calendar ids, the launcher icon, the index version
     * and the state of the update check.
     */
    suspend fun importJson(text: String) {
        val incoming = json.decodeFromString(AppSettings.serializer(), text)
        update { now ->
            incoming.copy(
                notesRootUri = now.notesRootUri,
                onboardingDone = now.onboardingDone,
                hiddenSystemCalendarIds = now.hiddenSystemCalendarIds,
                appIconAlias = now.appIconAlias,
                extractionVersion = now.extractionVersion,
                lastUpdateCheck = now.lastUpdateCheck,
                skippedUpdateVersion = now.skippedUpdateVersion
            )
        }
    }

    private fun decode(text: String): AppSettings = runCatching {
        json.decodeFromString(AppSettings.serializer(), text)
    }.getOrDefault(AppSettings())

    companion object {
        private val KEY = stringPreferencesKey("app_settings")
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            coerceInputValues = true
        }
    }
}
