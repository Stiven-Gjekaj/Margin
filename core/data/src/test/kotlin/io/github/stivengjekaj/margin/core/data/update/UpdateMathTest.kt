package io.github.stivengjekaj.margin.core.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateMathTest {
    private fun asset(name: String, tag: String = "v1.0.3") = ReleaseAsset(name, "https://github.com/ZeroWarnings/Margin/releases/download/$tag/$name", 100)

    private val allAssets = listOf(
        asset("app-arm64-v8a-release.apk"),
        asset("app-armeabi-v7a-release.apk"),
        asset("app-universal-release.apk"),
        asset("app-x86_64-release.apk")
    )

    @Test
    fun comparesVersionsByNumberNotByText() {
        assertTrue(UpdateMath.isNewer("v1.0.10", "1.0.9"))
        assertTrue(UpdateMath.isNewer("v2.0.0", "1.9.9"))
        assertTrue(UpdateMath.isNewer("1.1", "1.0.5"))
        assertFalse(UpdateMath.isNewer("v1.0.2", "1.0.2"))
        assertFalse(UpdateMath.isNewer("v1.0.1", "1.0.2"))
    }

    @Test
    fun refusesAVersionThatIsNotANumber() {
        assertNull(UpdateMath.parseVersion("v1.0.2-beta"))
        assertNull(UpdateMath.parseVersion("latest"))
        assertFalse(UpdateMath.isNewer("nightly", "1.0.0"))
    }

    @Test
    fun picksTheApkOfTheFirstSupportedProcessor() {
        assertEquals("app-arm64-v8a-release.apk", UpdateMath.pickAsset(allAssets, listOf("arm64-v8a", "armeabi-v7a"))?.name)
        assertEquals("app-armeabi-v7a-release.apk", UpdateMath.pickAsset(allAssets, listOf("armeabi-v7a", "armeabi"))?.name)
    }

    @Test
    fun fallsBackToTheUniversalApk() {
        assertEquals("app-universal-release.apk", UpdateMath.pickAsset(allAssets, listOf("riscv64"))?.name)
    }

    @Test
    fun acceptsTheReleasesOfThePresentAndTheOldOwner() {
        for (owner in listOf("ZeroWarnings", "Stiven-Gjekaj")) {
            val url = "https://github.com/$owner/Margin/releases/download/v1.0.4/app-arm64-v8a-release.apk"
            assertEquals(url, UpdateMath.pickAsset(listOf(ReleaseAsset("app-arm64-v8a-release.apk", url, 1)), listOf("arm64-v8a"))?.url)
        }
    }

    @Test
    fun refusesEachAddressThatIsNotAReleaseOfThisRepository() {
        val file = "releases/download/v1.0.4/app-arm64-v8a-release.apk"
        val bad = listOf(
            "https://github.com/someone/Margin/$file",
            "https://github.com/ZeroWarnings-/Margin/$file",
            "https://github.com/ZeroWarning/Margin/$file",
            "https://github.com/xStiven-Gjekaj/Margin/$file",
            "https://github.com/Stiven-Gjekaj2/Margin/$file",
            "https://github.com/ZeroWarnings/Other/$file",
            "https://github.com/ZeroWarnings/Margin2/$file",
            "https://github.com/Stiven-Gjekaj/Other/$file",
            "http://github.com/ZeroWarnings/Margin/$file",
            "http://github.com/Stiven-Gjekaj/Margin/$file",
            "https://github.com.evil.com/ZeroWarnings/Margin/$file",
            "https://github.com@evil.com/ZeroWarnings/Margin/$file",
            "https://evil.com/https://github.com/ZeroWarnings/Margin/$file",
            "https://github.com/ZeroWarnings/Margin/releases/download.evil.com/app-arm64-v8a-release.apk"
        )
        for (url in bad) {
            assertNull(url, UpdateMath.pickAsset(listOf(ReleaseAsset("app-arm64-v8a-release.apk", url, 1)), listOf("arm64-v8a")))
        }
    }

    @Test
    fun neverPicksAnApkFromAnotherPlace() {
        val bad = listOf(ReleaseAsset("app-arm64-v8a-release.apk", "https://example.com/app-arm64-v8a-release.apk", 1))
        assertNull(UpdateMath.pickAsset(bad, listOf("arm64-v8a")))
    }

    @Test
    fun readsAGitHubReleaseAndGivesTheUpdate() {
        val text = """
            {"tag_name":"v1.0.3","html_url":"https://github.com/$UPDATE_REPOSITORY/releases/tag/v1.0.3",
             "body":"- A fix.","draft":false,"prerelease":false,"author":{"login":"x"},
             "assets":[{"name":"app-arm64-v8a-release.apk","size":10655026,
               "browser_download_url":"https://github.com/ZeroWarnings/Margin/releases/download/v1.0.3/app-arm64-v8a-release.apk"}]}
        """.trimIndent()
        val u = UpdateMath.availableUpdate(UpdateMath.parseRelease(text), "1.0.2", listOf("arm64-v8a"))
        assertEquals("1.0.3", u?.version)
        assertEquals("- A fix.", u?.notes)
        assertEquals(10655026L, u?.size)
    }

    @Test
    fun givesNothingForTheSameVersionOrAPrerelease() {
        val same = Release("v1.0.2", assets = allAssets)
        assertNull(UpdateMath.availableUpdate(same, "1.0.2", listOf("arm64-v8a")))
        val pre = Release("v1.0.3", prerelease = true, assets = allAssets)
        assertNull(UpdateMath.availableUpdate(pre, "1.0.2", listOf("arm64-v8a")))
    }

    @Test
    fun checksAtMostOnceADay() {
        val day = 24 * 60 * 60 * 1000L
        assertTrue(UpdateMath.checkIsDue(0, day * 100))
        assertFalse(UpdateMath.checkIsDue(day * 100, day * 100 + day - 1))
        assertTrue(UpdateMath.checkIsDue(day * 100, day * 101))
        // A clock that went back must not stop the checks.
        assertTrue(UpdateMath.checkIsDue(day * 100, day * 50))
    }
}
