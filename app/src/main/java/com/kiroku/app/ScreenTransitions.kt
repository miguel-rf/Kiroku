package com.kiroku.app

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.unit.IntOffset
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay

/**
 * How screens replace each other. Whole screens move calmly: the springy motion
 * of the theme is meant for the small things on them.
 */
internal object ScreenTransitions {
    private const val FADE_OUT_MILLIS = 90
    private const val FADE_IN_MILLIS = 210

    // A short way is enough to show the direction. Moving across the whole
    // screen would suggest pages that can be swiped.
    private const val SLIDE_FRACTION = 8

    /** A screen that was opened from another one comes from the side it lies on. */
    val forward: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = { slide(SlideDirection.Start) }

    val backward: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = { slide(SlideDirection.End) }

    /** Main screens lie next to each other in no order, so they only fade. */
    val betweenTabs: Map<String, Any> =
        NavDisplay.transitionSpec { appear() togetherWith disappear() } +
            NavDisplay.popTransitionSpec { appear() togetherWith disappear() }

    private fun AnimatedContentTransitionScope<*>.slide(direction: SlideDirection): ContentTransform {
        val movement: FiniteAnimationSpec<IntOffset> = MotionScheme.standard().defaultSpatialSpec()
        val enter = slideIntoContainer(direction, movement) { it / SLIDE_FRACTION } + appear()
        val exit = slideOutOfContainer(direction, movement) { it / SLIDE_FRACTION } + disappear()
        return enter togetherWith exit
    }

    // One screen is gone before the next one shows, so their texts never mix.
    private fun appear(): EnterTransition = fadeIn(tween(FADE_IN_MILLIS, delayMillis = FADE_OUT_MILLIS))

    private fun disappear(): ExitTransition = fadeOut(tween(FADE_OUT_MILLIS))
}
