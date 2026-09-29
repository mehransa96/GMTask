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
 * Standard AnimatedContent transition for main screen and tab navigation.
 * Silky smooth parallax and soft scale transition tuned for 60Hz and 120Hz displays.
 */
fun mainTabTransitionSpec(
    targetIndex: Int = 0,
    initialIndex: Int = 0
): ContentTransform {
    val direction = if (targetIndex >= initialIndex) 1 else -1
    return (
        slideInHorizontally(
            initialOffsetX = { fullWidth -> (fullWidth * 0.18f * direction).toInt() },
            animationSpec = spring(
                dampingRatio = 0.86f,
                stiffness = 360f
            )
        ) + fadeIn(
            animationSpec = tween(durationMillis = 240, easing = MotionPhysics.EmphasizedDecelerate)
        ) + scaleIn(
            initialScale = 0.975f,
            animationSpec = spring(
                dampingRatio = 0.9f,
                stiffness = 360f
            )
        )
    ).togetherWith(
        slideOutHorizontally(
            targetOffsetX = { fullWidth -> (-fullWidth * 0.18f * direction).toInt() },
            animationSpec = spring(
                dampingRatio = 0.9f,
                stiffness = 380f
            )
        ) + fadeOut(
            animationSpec = tween(durationMillis = 160, easing = MotionPhysics.EmphasizedAccelerate)
        ) + scaleOut(
            targetScale = 0.975f,
            animationSpec = tween(durationMillis = 160)
        )
    )
}

/**
 * Sub-tab transition spec (e.g., inside AI Planner, Filters, or Calendars).
 */
fun subTabTransitionSpec(): ContentTransform {
    return (
        fadeIn(animationSpec = tween(200, easing = MotionPhysics.EmphasizedDecelerate)) +
        slideInHorizontally(
            initialOffsetX = { 32 },
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
        ) + scaleIn(initialScale = 0.98f, animationSpec = tween(180))
    ).togetherWith(
        fadeOut(animationSpec = tween(140, easing = MotionPhysics.EmphasizedAccelerate)) +
        slideOutHorizontally(targetOffsetX = { -32 }, animationSpec = tween(140))
    )
}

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
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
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
        targetValue = if (isAnimated) 0f else 32f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "staggeredOffsetY"
    )

    val scale by animateFloatAsState(
        targetValue = if (isAnimated) 1f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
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
    val animatedCount by animateIntAsState(
        targetValue = targetValue,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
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

