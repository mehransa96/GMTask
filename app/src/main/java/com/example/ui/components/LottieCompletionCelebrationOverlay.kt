package com.example.ui.components

import com.example.ui.util.rememberReducedMotion
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.airbnb.lottie.compose.*
import com.example.R
import kotlinx.coroutines.delay
import androidx.compose.ui.res.stringResource

@Composable
fun LottieCompletionCelebrationOverlay(
    showConfettiBurst: Boolean,
    showAllDoneCelebration: Boolean,
    onDismissBurst: () -> Unit,
    onDismissAllDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    // With animations turned off the confetti is skipped (the haptic still confirms the
    // completion) and the "all done" card appears without scaling or a playing animation.
    val reducedMotion = rememberReducedMotion()

    LaunchedEffect(showConfettiBurst) {
        if (showConfettiBurst) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (!reducedMotion) delay(1600)
            onDismissBurst()
        }
    }

    AnimatedVisibility(
        visible = showConfettiBurst && !reducedMotion,
        enter = fadeIn(animationSpec = tween(150)) + scaleIn(initialScale = 0.6f),
        exit = fadeOut(animationSpec = tween(400)),
        modifier = modifier
            .fillMaxSize()
            .zIndex(90f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismissBurst() },
            contentAlignment = Alignment.TopCenter
        ) {
            val confettiComposition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.lottie_confetti))
            val confettiAnim = rememberLottieAnimatable()

            LaunchedEffect(showConfettiBurst) {
                if (showConfettiBurst) {
                    confettiAnim.animate(
                        composition = confettiComposition,
                        initialProgress = 0f,
                        speed = 1.2f
                    )
                }
            }

            LottieAnimation(
                composition = confettiComposition,
                progress = { confettiAnim.progress },
                modifier = Modifier
                    .padding(top = 80.dp)
                    .size(280.dp)
            )
        }
    }

    AnimatedVisibility(
        visible = showAllDoneCelebration,
        enter = if (reducedMotion) fadeIn() else fadeIn() + scaleIn(initialScale = 0.85f),
        exit = if (reducedMotion) fadeOut() else fadeOut() + scaleOut(targetScale = 0.85f),
        modifier = modifier
            .fillMaxSize()
            .zIndex(100f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismissAllDone() },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* absorb */ }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(
                            onClick = onDismissAllDone
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.ai_memory_dialog_15),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val trophyComposition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.lottie_all_done))
                    val trophyAnim = rememberLottieAnimatable()

                    LaunchedEffect(showAllDoneCelebration) {
                        if (showAllDoneCelebration && !reducedMotion) {
                            trophyAnim.animate(
                                composition = trophyComposition,
                                iterations = 2,
                                speed = 1.0f
                            )
                        }
                    }

                    Box(
                        modifier = Modifier.size(130.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        LottieAnimation(
                            composition = trophyComposition,
                            // Static final frame when animations are off.
                            progress = { if (reducedMotion) 1f else trophyAnim.progress },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.lottie_completion_celebration_overlay_01),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = stringResource(R.string.lottie_completion_celebration_overlay_02),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = onDismissAllDone,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.lottie_completion_celebration_overlay_03),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}
