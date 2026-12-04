package io.github.stivengjekaj.margin.core.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimationPolicyTest {
    @Test
    fun movesOnlyWhenOnScreenWithNoBatterySaverAndAnimationsOn() {
        assertTrue(AnimationPolicy.shouldAnimate(resumed = true, powerSave = false, animatorScale = 1f))
        assertTrue(AnimationPolicy.shouldAnimate(resumed = true, powerSave = false, animatorScale = 0.5f))
    }

    @Test
    fun stopsInTheBackground() {
        assertFalse(AnimationPolicy.shouldAnimate(resumed = false, powerSave = false, animatorScale = 1f))
    }

    @Test
    fun stopsWithBatterySaver() {
        assertFalse(AnimationPolicy.shouldAnimate(resumed = true, powerSave = true, animatorScale = 1f))
    }

    @Test
    fun stopsWhenTheUserTurnsOffAnimations() {
        assertFalse(AnimationPolicy.shouldAnimate(resumed = true, powerSave = false, animatorScale = 0f))
    }
}
