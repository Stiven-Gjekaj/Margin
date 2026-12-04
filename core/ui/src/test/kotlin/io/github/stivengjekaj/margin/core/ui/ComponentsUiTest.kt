package io.github.stivengjekaj.margin.core.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import io.github.stivengjekaj.margin.core.theme.MarginTheme
import io.github.stivengjekaj.margin.core.theme.ThemePresets
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ComponentsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun cappedFontScaleLimitsALargeScale() {
        var inner = 0f
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2.625f, fontScale = 2f)) {
                CappedFontScale(max = 1.3f) { inner = LocalDensity.current.fontScale }
            }
        }
        compose.waitForIdle()
        assertEquals(1.3f, inner)
    }

    @Test
    fun cappedFontScaleKeepsASmallScale() {
        var inner = 0f
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2.625f, fontScale = 1.15f)) {
                CappedFontScale(max = 1.3f) { inner = LocalDensity.current.fontScale }
            }
        }
        compose.waitForIdle()
        assertEquals(1.15f, inner)
    }

    @Test
    fun emptyStateShowsItsTitleMessageAndAction() {
        compose.setContent {
            MarginTheme(ThemePresets.Light) {
                EmptyState(AppIcon.Note, "No notes", "Make a note.", action = { Text("New note") })
            }
        }
        compose.onNodeWithText("No notes").assertExists()
        compose.onNodeWithText("Make a note.").assertExists()
        compose.onNodeWithText("New note").assertExists()
    }

    @Test
    fun aClickableListItemIsOneButtonForTalkBack() {
        var clicks = 0
        compose.setContent {
            MarginTheme(ThemePresets.Light) {
                MarginListItem(title = "Plans", subtitle = "Just now", onClick = { clicks++ })
            }
        }
        // The title and the subtitle merge into the one node that has the click.
        val node = compose.onNodeWithText("Plans", useUnmergedTree = false)
        node.assertHasClickAction()
        node.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        node.performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun relativeTimeSaysJustNowInTheFirstMinute() {
        val now = 1_800_000_000_000L
        assertEquals("Just now", relativeTime(now - 30_000, now, justNow = "Just now"))
        assertEquals("Just now", relativeTime(now - 59_999, now, justNow = "Just now"))
        assertEquals(false, relativeTime(now - 120_000, now, justNow = "Just now") == "Just now")
    }
}
