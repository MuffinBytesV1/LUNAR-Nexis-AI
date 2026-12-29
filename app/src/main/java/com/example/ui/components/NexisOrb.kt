package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.preferences.LunarOrbStyle
import com.example.data.voice.VoicePhase
import com.example.ui.theme.LocalNexisVisualExtras
import com.example.ui.theme.NexisOrangeBright
import kotlin.math.PI
import kotlin.math.sin

/**
 * Interactive Zarb-AI Christmas centerpiece reacting to voice phase, speech amplitude, typing energy,
 * custom theme swatches, and physical device gravity tilt.
 */
@Composable
fun NexisOrb(
    phase: VoicePhase,
    amplitude: Float = 0f,
    energy: Float = 0f,
    overrideStyle: LunarOrbStyle? = null,
    modifier: Modifier = Modifier,
) {
    val extras = LocalNexisVisualExtras.current
    val visual = extras.visualState
    val orbStyle = overrideStyle ?: visual.orbStyle
    val cupColor = if (overrideStyle != null && overrideStyle != visual.orbStyle) overrideStyle.cupColor else visual.effectiveCupColor
    val topColor = if (overrideStyle != null && overrideStyle != visual.orbStyle) overrideStyle.accentColor else visual.effectiveTopColor
    val reduced = extras.reducedMotion
    val glowMult = extras.glowAlphaMultiplier
    val tilt by rememberDeviceGravityTilt(enabled = !reduced)

    val smoothedAmp by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 320f),
        label = "zarbAmp",
    )
    val smoothedEnergy by animateFloatAsState(
        targetValue = energy.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 260f),
        label = "zarbEnergy",
    )
    val infiniteTransition = rememberInfiniteTransition(label = "zarbOrbPulse")
    val breathe by if (reduced) {
        animateFloatAsState(targetValue = 0.5f, label = "staticZarbBreathe")
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (phase) {
                        VoicePhase.SPEAKING -> 720
                        VoicePhase.LISTENING -> 850
                        VoicePhase.THINKING -> 1050
                        VoicePhase.ERROR -> 2400
                        VoicePhase.IDLE -> 2600
                    },
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "zarbBreathe",
        )
    }

    val haloBoost = 1f + sin(breathe * PI).toFloat() * 0.08f + smoothedEnergy * 0.14f + smoothedAmp * 0.16f
    val ringColor = if (phase == VoicePhase.ERROR) Color(0xFFB91C1C) else topColor

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.48f * haloBoost
            val alpha = ((0.28f + smoothedEnergy * 0.24f + smoothedAmp * 0.20f) * glowMult).coerceIn(0.16f, 0.72f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = alpha * 0.48f),
                        cupColor.copy(alpha = alpha * 0.28f),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = r,
                ),
                radius = r,
                center = c,
            )
            if (smoothedEnergy > 0.1f || phase == VoicePhase.LISTENING || phase == VoicePhase.SPEAKING) {
                drawCircle(
                    color = ringColor.copy(alpha = (alpha * 0.58f).coerceAtMost(0.75f)),
                    radius = size.minDimension * 0.44f,
                    center = c,
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }
        }

        MuffinCharacterCanvas(
            muffinType = orbStyle,
            cupColor = cupColor,
            topColor = topColor,
            phase = phase,
            amplitude = smoothedAmp,
            energy = smoothedEnergy,
            tiltDegrees = tilt.tiltAngleDeg,
            showGlowHalo = false,
            modifier = Modifier.fillMaxSize(0.84f),
        )
    }
}

/** Compact glowing emblem used inside headers and status badges. */
@Composable
fun LunarFireBadge(
    energy: Float = 0f,
    sizeDp: Dp = 32.dp,
    @Suppress("UNUSED_PARAMETER") fontSizeSp: Float = 22f,
    modifier: Modifier = Modifier,
) {
    val reduced = LocalNexisVisualExtras.current.reducedMotion
    val tilt by rememberDeviceGravityTilt(enabled = !reduced)
    val smoothEnergy by animateFloatAsState(
        targetValue = energy.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f),
        label = "badgeEnergy",
    )

    ZarbSpaceSantaLogo(
        size = sizeDp,
        glowEnergy = smoothEnergy,
        tiltDegrees = tilt.tiltAngleDeg,
        modifier = modifier,
    )
}

/** Realistic Santa-hat in space with snowflakes Zarb-AI brand mark. */
@Composable
fun NexisBrandMark(
    size: Dp = 24.dp,
    glowEnergy: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val tilt by rememberDeviceGravityTilt(enabled = !LocalNexisVisualExtras.current.reducedMotion)
    val boost by animateFloatAsState(
        targetValue = glowEnergy.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 280f),
        label = "brandEmblemGlow",
    )

    ZarbSpaceSantaLogo(
        size = size,
        glowEnergy = boost,
        tiltDegrees = tilt.tiltAngleDeg,
        modifier = modifier,
    )
}

/** Luminous typing dots tinted dynamically with the active Christmas theme color. */
@Composable
fun NexisTypingDots(
    modifier: Modifier = Modifier,
    dotSize: Dp = 7.dp,
) {
    val reduced = LocalNexisVisualExtras.current.reducedMotion
    val accent = LocalNexisVisualExtras.current.visualState.effectiveTopColor
    val infiniteTransition = rememberInfiniteTransition(label = "fastTypingDots")
    val phase by if (reduced) {
        animateFloatAsState(targetValue = 0.5f, label = "reducedDots")
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "dotsPhase",
        )
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val shifted = (phase + index * 0.24f) % 1f
            val wave = sin(shifted * PI).toFloat().coerceIn(0f, 1f)
            val alpha = if (reduced) 0.78f else 0.40f + wave * 0.60f
            val scale = if (reduced) 1f else 0.80f + wave * 0.40f
            Canvas(modifier = Modifier.size(dotSize * 1.45f)) {
                val r = (size.minDimension / 2.6f) * scale
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = alpha * 0.6f),
                            NexisOrangeBright.copy(alpha = alpha * 0.28f),
                            Color.Transparent,
                        ),
                        center = c,
                        radius = r * 1.85f,
                    ),
                    radius = r * 1.85f,
                    center = c,
                )
                drawCircle(
                    color = accent.copy(alpha = alpha),
                    radius = r,
                    center = c,
                )
            }
        }
    }
}
