package io.github.stivengjekaj.margin.core.data.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The repository that publishes the releases of Margin. */
const val UPDATE_REPOSITORY = "ZeroWarnings/Margin"

/**
 * An APK must come from one of these places. Any other address is refused. The repository moved from the account
 * `Stiven-Gjekaj` to the organization, and GitHub gives the address of the present owner.
 */
private val DOWNLOAD_PREFIXES = listOf(UPDATE_REPOSITORY, "Stiven-Gjekaj/Margin").map { "https://github.com/$it/releases/download/" }

@Serializable
data class ReleaseAsset(
    val name: String,
    @SerialName("browser_download_url") val url: String,
    val size: Long = 0
)

/** The part of a GitHub release that the update check needs. */
@Serializable
data class Release(
    @SerialName("tag_name") val tag: String,
    @SerialName("html_url") val page: String = "",
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<ReleaseAsset> = emptyList()
)

/** A newer version that this device can install. */
data class AvailableUpdate(
    val version: String,
    val notes: String,
    val page: String,
    val apkName: String,
    val apkUrl: String,
    val size: Long
)

/** The pure rules of the update check. They have no Android code, so tests can ask them directly. */
object UpdateMath {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseRelease(text: String): Release = json.decodeFromString(Release.serializer(), text)

    /** "v1.2.3" or "1.2.3" gives [1, 2, 3]. A part that is missing counts as 0. Any other text gives null. */
    fun parseVersion(text: String): List<Int>? {
        val parts = text.trim().removePrefix("v").split('.')
        if (parts.isEmpty() || parts.size > 3) return null
        val numbers = parts.map { it.toIntOrNull()?.takeIf { n -> n >= 0 } ?: return null }
        return numbers + List(3 - numbers.size) { 0 }
    }

    fun isNewer(remote: String, local: String): Boolean {
        val r = parseVersion(remote) ?: return false
        val l = parseVersion(local) ?: return false
        for (i in 0 until 3) {
            if (r[i] != l[i]) return r[i] > l[i]
        }
        return false
    }

    /** True when the address is a release file of this repository, at its present or its old owner. */
    fun isReleaseAddress(url: String): Boolean = DOWNLOAD_PREFIXES.any { url.startsWith(it) }

    /**
     * The APK for the first processor type that the device supports, as the release names it, for example
     * `app-arm64-v8a-release.apk`. If the release has none of them, the universal APK.
     * An asset with an address outside the releases of the repository is never chosen.
     */
    fun pickAsset(assets: List<ReleaseAsset>, abis: List<String>): ReleaseAsset? {
        val safe = assets.filter { isReleaseAddress(it.url) && it.name.endsWith(".apk") }
        for (abi in abis) {
            safe.firstOrNull { it.name == "app-$abi-release.apk" }?.let { return it }
        }
        return safe.firstOrNull { it.name == "app-universal-release.apk" }
    }

    /** The update that the device can install, or null when the release is not newer or has no APK for the device. */
    fun availableUpdate(release: Release, installedVersion: String, abis: List<String>): AvailableUpdate? {
        if (release.draft || release.prerelease) return null
        if (!isNewer(release.tag, installedVersion)) return null
        val asset = pickAsset(release.assets, abis) ?: return null
        return AvailableUpdate(
            version = release.tag.removePrefix("v"),
            notes = release.body.orEmpty().trim(),
            page = release.page,
            apkName = asset.name,
            apkUrl = asset.url,
            size = asset.size
        )
    }

    /** True when the last automatic check is a day old or more. */
    fun checkIsDue(lastCheck: Long, now: Long): Boolean = now - lastCheck >= 24 * 60 * 60 * 1000L || now < lastCheck
}
