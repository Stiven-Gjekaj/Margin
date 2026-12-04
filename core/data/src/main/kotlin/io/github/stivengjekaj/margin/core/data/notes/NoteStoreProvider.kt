package io.github.stivengjekaj.margin.core.data.notes

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.stivengjekaj.margin.core.data.di.AppScope
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.data.storage.FileNoteStore
import io.github.stivengjekaj.margin.core.data.storage.NoteStore
import io.github.stivengjekaj.margin.core.data.storage.SafNoteStore
import io.github.stivengjekaj.margin.core.data.storage.SubfolderNoteStore
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Gives the [NoteStore] for the folder that the user chose. */
@Singleton
class NoteStoreProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    settings: SettingsRepository,
    @AppScope scope: CoroutineScope
) {
    val store: StateFlow<NoteStore?> = settings.settings
        .map { it.notesRootUri }
        .distinctUntilChanged()
        .map { uri -> uri?.let(::open) }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * Opens the store for [uri]. A fragment "sub=Name" selects a subfolder of the picked folder.
     * The app adds it when the user asks for a new folder in a picked place.
     */
    fun open(uri: String): NoteStore? = runCatching {
        val sub = uri.substringAfter('#', "").takeIf { it.startsWith("sub=") }?.removePrefix("sub=")?.let(Uri::decode)
        val base = openBase(uri.substringBefore('#')) ?: return@runCatching null
        if (sub.isNullOrEmpty()) base else SubfolderNoteStore(base, sub)
    }.getOrNull()

    private fun openBase(uri: String): NoteStore? = runCatching {
        val parsed = Uri.parse(uri)
        when (parsed.scheme) {
            "file" -> FileNoteStore(File(requireNotNull(parsed.path)))

            else -> {
                // The permission is gone if the user removed it in the system settings.
                val granted = context.contentResolver.persistedUriPermissions.any {
                    it.uri == parsed && it.isReadPermission &&
                        it.isWritePermission
                }
                if (granted) SafNoteStore(context.contentResolver, parsed) else null
            }
        }
    }.getOrNull()

    /** A short name of the folder, for the UI. */
    fun displayName(uri: String?): String? {
        if (uri == null) return null
        uri.substringAfter('#', "").takeIf { it.startsWith("sub=") }?.let { return Uri.decode(it.removePrefix("sub=")) }
        val decoded = Uri.decode(uri)
        return decoded.substringAfterLast(':').substringAfterLast('/').ifEmpty { decoded }
    }
}
