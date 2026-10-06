package com.example.desktop.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset

/** The same motion system as the phone app (Material 3 durations and easings, no overshoot). */
object Motion {
    const val SHORT = 90
    const val MEDIUM = 210
    val Decelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val Accelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
}

/** Switching between sections of the side rail: the old one fades out, the new one fades in. */
fun fadeThrough(): ContentTransform =
    (fadeIn(tween(Motion.MEDIUM, delayMillis = Motion.SHORT, easing = Motion.Decelerate)) +
        scaleIn(initialScale = 0.98f, animationSpec = tween(Motion.MEDIUM, delayMillis = Motion.SHORT, easing = Motion.Decelerate)))
        .togetherWith(fadeOut(tween(Motion.SHORT, easing = Motion.Accelerate)))

/** List items fade in, glide to a new place and fade out. */
fun LazyItemScope.smoothItem(modifier: Modifier = Modifier): Modifier = modifier.animateItem(
    fadeInSpec = tween(Motion.MEDIUM, easing = Motion.Decelerate),
    placementSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold),
    fadeOutSpec = tween(Motion.SHORT, easing = Motion.Accelerate)
)

fun LazyGridItemScope.smoothItem(modifier: Modifier = Modifier): Modifier = modifier.animateItem(
    fadeInSpec = tween(Motion.MEDIUM, easing = Motion.Decelerate),
    placementSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold),
    fadeOutSpec = tween(Motion.SHORT, easing = Motion.Accelerate)
)
