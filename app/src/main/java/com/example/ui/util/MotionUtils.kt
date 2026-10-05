package com.example.ui.util

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Standard Motion Easing & Physics Constants according to Material 3 Motion Design.
 */
object MotionPhysics {
    val EmphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val StandardEasing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
    val SmoothOvershoot = CubicBezierEasing(0.34f, 1.25f, 0.64f, 1.0f)

    fun <T> springSilky(): SpringSpec<T> = spring(
        dampingRatio = 0.85f,
        stiffness = 320f
    )

    fun <T> springBouncy(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> springSnappy(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> springSmooth(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessLow
    )

    fun <T> springFast(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessHigh
    )
}

/**
 * The app's motion system (Material 3): one set of durations and easings, used by every tab.
 * No overshoot on layout motion — content settles calmly instead of bouncing.
 */
object Motion {
    const val SHORT = 90
    const val MEDIUM = 210
    const val LONG = 300

    /** Spring for items moving to a new place in a list: quick, critically damped. */
    fun <T> placement(visibilityThreshold: T? = null): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = visibilityThreshold)
}

/**
 * Fade through: switching between top-level destinations (bottom-bar tabs, whole content
 * states). The old content fades out quickly, then the new one fades and grows in slightly.
 */
fun fadeThrough(): ContentTransform =
    (fadeIn(tween(Motion.MEDIUM, delayMillis = Motion.SHORT, easing = MotionPhysics.EmphasizedDecelerate)) +
        scaleIn(initialScale = 0.96f, animationSpec = tween(Motion.MEDIUM, delayMillis = Motion.SHORT, easing = MotionPhysics.EmphasizedDecelerate)))
        .togetherWith(fadeOut(tween(Motion.SHORT, easing = MotionPhysics.EmphasizedAccelerate)))

/**
 * Shared axis (Z): opening a screen on top of a tab (settings) and coming back from it.
 * Forward grows in from slightly smaller; back shrinks away.
 */
fun sharedAxisZ(forward: Boolean): ContentTransform {
    val enterScale = if (forward) 0.92f else 1.06f
    val exitScale = if (forward) 1.06f else 0.92f
    return (fadeIn(tween(Motion.MEDIUM, delayMillis = Motion.SHORT, easing = MotionPhysics.EmphasizedDecelerate)) +
        scaleIn(initialScale = enterScale, animationSpec = tween(Motion.LONG, easing = MotionPhysics.EmphasizedEasing)))
        .togetherWith(
            fadeOut(tween(Motion.SHORT, easing = MotionPhysics.EmphasizedAccelerate)) +
                scaleOut(targetScale = exitScale, animationSpec = tween(Motion.LONG, easing = MotionPhysics.EmphasizedEasing))
        )
}

/**
 * Shared axis (X): moving to the next or previous item of a sequence (months, days). [forward]
 * means "later"; in a right-to-left layout later content comes in from the left.
 */
fun sharedAxisX(forward: Boolean, rtl: Boolean): ContentTransform {
    val sign = (if (forward) 1 else -1) * (if (rtl) -1 else 1)
    return (slideInHorizontally(tween(Motion.LONG, easing = MotionPhysics.EmphasizedEasing)) { width -> sign * width / 8 } +
        fadeIn(tween(Motion.MEDIUM, delayMillis = Motion.SHORT, easing = MotionPhysics.EmphasizedDecelerate)))
        .togetherWith(
            slideOutHorizontally(tween(Motion.LONG, easing = MotionPhysics.EmphasizedEasing)) { width -> -sign * width / 8 } +
                fadeOut(tween(Motion.SHORT, easing = MotionPhysics.EmphasizedAccelerate))
        )
}

/** Kept for existing callers: tab switches now fade through. */
@Suppress("UNUSED_PARAMETER")
fun mainTabTransitionSpec(targetIndex: Int = 0, initialIndex: Int = 0): ContentTransform = fadeThrough()

/** Sub-tab transition (inside a tab): a quick fade through. */
fun subTabTransitionSpec(): ContentTransform = fadeThrough()

/** Item animation for lazy lists: fade in, glide to a new place, fade out. */
fun androidx.compose.foundation.lazy.LazyItemScope.smoothItem(modifier: Modifier = Modifier): Modifier =
    modifier.animateItem(
        fadeInSpec = tween(Motion.MEDIUM, easing = MotionPhysics.EmphasizedDecelerate),
        placementSpec = Motion.placement(IntOffset.VisibilityThreshold),
        fadeOutSpec = tween(Motion.SHORT, easing = MotionPhysics.EmphasizedAccelerate)
    )

/** [smoothItem] for lazy grids. */
fun androidx.compose.foundation.lazy.grid.LazyGridItemScope.smoothItem(modifier: Modifier = Modifier): Modifier =
    modifier.animateItem(
        fadeInSpec = tween(Motion.MEDIUM, easing = MotionPhysics.EmphasizedDecelerate),
        placementSpec = Motion.placement(IntOffset.VisibilityThreshold),
        fadeOutSpec = tween(Motion.SHORT, easing = MotionPhysics.EmphasizedAccelerate)
    )

/**
 * Press-down bouncy tactile feedback modifier for buttons, cards, and list items.
 */
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    scaleDownFactor: Float = 0.94f,
    onClick: () -> Unit
): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDownFactor else 1.0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 700f),
        label = "bouncyClickScale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            while (true) {
                awaitPointerEventScope {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    val up = waitForUpOrCancellation()
                    isPressed = false
                    if (up != null) {
                        onClick()
                    }
                }
            }
        }
}

/**
 * Staggered entrance animation for lists, grids, and cards.
 */
fun Modifier.staggeredEntrance(
    index: Int,
    baseDelayMs: Int = 40,
    visible: Boolean = true
): Modifier = composed {
    val delay = (index * baseDelayMs).coerceAtMost(300)
    var isAnimated by remember { mutableStateOf(!visible) }

    LaunchedEffect(visible) {
        if (visible) {
            kotlinx.coroutines.delay(delay.toLong())
            isAnimated = true
        } else {
            isAnimated = false
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (isAnimated) 1f else 0f,
        animationSpec = tween(durationMillis = 350, easing = MotionPhysics.EmphasizedDecelerate),
        label = "staggeredAlpha"
    )

    val offsetY by animateFloatAsState(
        targetValue = if (isAnimated) 0f else 24f,
        animationSpec = tween(Motion.LONG + 50, easing = MotionPhysics.EmphasizedDecelerate),
        label = "staggeredOffsetY"
    )

    val scale by animateFloatAsState(
        targetValue = if (isAnimated) 1f else 0.97f,
        animationSpec = tween(Motion.LONG + 50, easing = MotionPhysics.EmphasizedDecelerate),
        label = "staggeredScale"
    )

    this
        .graphicsLayer {
            this.alpha = alpha
            this.translationY = offsetY
            this.scaleX = scale
            this.scaleY = scale
        }
}

/**
 * Continuous gentle floating / breathing motion for medals, empty states, and focus timers.
 */
fun Modifier.floatingMotion(
    amplitudeDp: Float = 6f,
    durationMillis: Int = 2400
): Modifier = composed {
    // Decorative; with animations turned off the element simply stays in place.
    if (rememberReducedMotion()) return@composed this
    val infiniteTransition = rememberInfiniteTransition(label = "floatingTransition")
    val offsetY by infiniteTransition.animateFloat(
        initialValue = -amplitudeDp,
        targetValue = amplitudeDp,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatingOffsetY"
    )

    this.offset { IntOffset(0, offsetY.roundToInt()) }
}

/**
 * Continuous pulsing glow animation for active items, live voice recording, and streak badges.
 */
fun Modifier.pulseGlow(
    color: Color,
    minAlpha: Float = 0.15f,
    maxAlpha: Float = 0.55f,
    durationMillis: Int = 1200
): Modifier = composed {
    if (rememberReducedMotion()) {
        // Keep the glow (it marks the item as active) but hold it steady.
        val steadyAlpha = (minAlpha + maxAlpha) / 2f
        return@composed this.drawBehind {
            drawCircle(color = color.copy(alpha = steadyAlpha), radius = size.maxDimension / 1.7f, center = center)
        }
    }
    val infiniteTransition = rememberInfiniteTransition(label = "pulseGlowTransition")
    val alpha by infiniteTransition.animateFloat(
        initialValue = minAlpha,
        targetValue = maxAlpha,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseGlowAlpha"
    )

    this.drawBehind {
        drawCircle(
            color = color.copy(alpha = alpha),
            radius = size.maxDimension / 1.7f,
            center = center
        )
    }
}

/**
 * Shimmer skeleton loading effect for cards and placeholders.
 */
fun Modifier.shimmerLoading(
    durationMillis: Int = 1100,
    colors: List<Color>? = null
): Modifier = composed {
    val defaultColors = listOf(
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    )
    val actualColors = colors ?: defaultColors

    if (rememberReducedMotion()) {
        // A plain placeholder still says "loading" without the moving highlight.
        return@composed this.drawBehind { drawRect(color = actualColors[actualColors.size / 2]) }
    }
    val transition = rememberInfiniteTransition(label = "shimmerTransition")
    val translateAnimation by transition.animateFloat(
        initialValue = -400f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTranslate"
    )

    this.drawBehind {
        val brush = Brush.linearGradient(
            colors = actualColors,
            start = Offset(translateAnimation, translateAnimation),
            end = Offset(translateAnimation + 300f, translateAnimation + 300f)
        )
        drawRect(brush = brush)
    }
}

/**
 * Animated number counter with smooth interpolation.
 */
@Composable
fun AnimatedNumberCounter(
    targetValue: Int,
    modifier: Modifier = Modifier,
    prefix: String = "",
    suffix: String = "",
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    // No overshoot: a bouncing counter would briefly show numbers that are not true.
    val animatedCount by animateIntAsState(
        targetValue = targetValue,
        animationSpec = tween(600, easing = MotionPhysics.EmphasizedDecelerate),
        label = "animatedCounter"
    )

    Text(
        text = "$prefix${com.example.calendar.PersianText.toPersianDigits(animatedCount.toString())}$suffix",
        style = textStyle,
        color = textColor,
        modifier = modifier
    )
}

/**
 * Animated Progress Bar with silky physics-based spring interpolation.
 */
@Composable
fun AnimatedProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    height: Dp = 8.dp,
    shape: Shape = RoundedCornerShape(height / 2)
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = Spring.StiffnessLow
        ),
        label = "animatedProgress"
    )

    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedProgress)
                .clip(shape)
                .background(color)
        )
    }
}

/**
 * Subtle tactile press scale effect that preserves standard clickables and ripple indications
 * with native haptic tactile response on touch.
 */
fun Modifier.pressScaleEffect(
    pressedScale: Float = 0.96f,
    enableHaptic: Boolean = true
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 500f
        ),
        label = "pressScaleEffect"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enableHaptic) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    if (enableHaptic) {
                        try {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } catch (_: Throwable) {}
                    }
                    isPressed = true
                    waitForUpOrCancellation()
                    isPressed = false
                }
            }
        }
}

