package io.github.stivengjekaj.margin.core.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface UpdateState {
    data object Idle : UpdateState

    data object Checking : UpdateState

    data class UpToDate(val version: String) : UpdateState

    data class Available(val update: AvailableUpdate) : UpdateState

    /** [progress] is from 0 to 1, or null when the size is not known. */
    data class Downloading(val update: AvailableUpdate, val progress: Float?) : UpdateState

    data class Ready(val update: AvailableUpdate, val file: File) : UpdateState

    data class Failed(val reason: Reason, val update: AvailableUpdate? = null) : UpdateState

    enum class Reason { NETWORK, DOWNLOAD }
}

/**
 * Finds a newer release of Margin on GitHub, downloads the APK for this device, and gives the intent that opens
 * the installer of Android. Android installs the APK only when it has the same signature as the installed app.
 */
@Singleton
class UpdateRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private val lock = Mutex()

    val installedVersion: String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "0"

    /** A debug build has a different signature, so it cannot install a release. It does not check by itself. */
    val isDebugBuild: Boolean = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    /**
     * The check on each start of the app. It runs only when the setting is on, the last check is a day old,
     * and the build is a release build. It gives an update that the user did not skip, or null.
     */
    suspend fun checkOnStart(now: Long = System.currentTimeMillis()): AvailableUpdate? {
        val s = settings.current()
        if (!s.updateCheck || isDebugBuild || !UpdateMath.checkIsDue(s.lastUpdateCheck, now)) return null
        val update = check() ?: return null
        settings.update { it.copy(lastUpdateCheck = now) }
        return update.takeIf { it.version != s.skippedUpdateVersion }
    }

    /** Asks GitHub for the newest release now. The user started it, or the check on start did. */
    suspend fun check(): AvailableUpdate? = lock.withLock {
        _state.value = UpdateState.Checking
        val release = runCatching { withContext(Dispatchers.IO) { fetchLatest() } }.getOrElse {
            _state.value = UpdateState.Failed(UpdateState.Reason.NETWORK)
            return null
        }
        val update = UpdateMath.availableUpdate(release, installedVersion, Build.SUPPORTED_ABIS.toList())
        _state.value = if (update == null) UpdateState.UpToDate(installedVersion) else UpdateState.Available(update)
        update
    }

    suspend fun skip(update: AvailableUpdate) = settings.update { it.copy(skippedUpdateVersion = update.version) }

    /** Downloads the APK into the cache of the app. An old download is deleted first. */
    suspend fun download(update: AvailableUpdate): File? = lock.withLock {
        require(update.apkUrl.startsWith(UPDATE_DOWNLOAD_PREFIX)) { "The APK is not from the releases of Margin." }
        _state.value = UpdateState.Downloading(update, 0f)
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "margin-${update.version}.apk")
        val ok = runCatching {
            withContext(Dispatchers.IO) {
                val conn = open(update.apkUrl)
                try {
                    if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: update.size.takeIf { it > 0 }
                    conn.inputStream.use { input ->
                        target.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            var done = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                done += n
                                _state.value = UpdateState.Downloading(update, total?.let { (done.toFloat() / it).coerceIn(0f, 1f) })
                            }
                        }
                    }
                    if (update.size > 0 && target.length() != update.size) throw IOException("The file is not complete.")
                } finally {
                    conn.disconnect()
                }
            }
        }.isSuccess
        if (!ok) {
            target.delete()
            _state.value = UpdateState.Failed(UpdateState.Reason.DOWNLOAD, update)
            return null
        }
        _state.value = UpdateState.Ready(update, target)
        target
    }

    /** True when Android lets this app open the installer. The user allows it one time in the system settings. */
    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun installIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun fetchLatest(): Release {
        val conn = open("https://api.github.com/repos/$UPDATE_REPOSITORY/releases/latest")
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
            return UpdateMath.parseRelease(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Margin/$installedVersion")
    }
}
