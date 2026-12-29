package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.diagnostics.LocalDevicePerformance
import com.example.data.local.ConversationEntity
import com.example.data.voice.VoicePhase
import com.example.ui.theme.EclipseRimCore
import com.example.ui.theme.EclipseRimLight
import com.example.ui.theme.LocalNexisVisualExtras
import com.example.ui.theme.NexisBlack
import com.example.ui.theme.NexisBorderSubtle
import com.example.ui.theme.NexisCharcoal
import com.example.ui.theme.NexisFrostWhite
import com.example.ui.theme.NexisOrange
import com.example.ui.theme.NexisOrangeBright
import com.example.ui.theme.NexisOrangeContainer
import com.example.ui.theme.NexisOrangeCore
import com.example.ui.theme.NexisOrangeDeep
import com.example.ui.theme.NexisSurfaceElevated
import com.example.ui.theme.NexisSurfaceHigh
import com.example.ui.theme.NexisTextMuted
import com.example.ui.theme.NexisTextPrimary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Circular frosted dark-white glass top bar icon button for `<`, `≡`, and `⚙` controls.
 * Preserves a full 48.dp touch target around the 40.dp visual circle.
 */
@Composable
fun EclipseCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = NexisTextPrimary,
    containerColor: Color = NexisSurfaceHigh.copy(alpha = 0.88f),
    borderColor: Color = NexisBorderSubtle,
    iconSize: Dp = 20.dp,
    testTag: String? = null,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .let { if (testTag != null) it.testTag(testTag) else it },
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(containerColor)
                .border(1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Signature centered header shared across AI Assistant, Voice Assistant, and Profile screens.
 */
@Composable
fun EclipseTopHeader(
    title: String,
    onLeadingClick: () -> Unit,
    leadingContentDescription: String,
    onTrailingClick: () -> Unit,
    trailingIcon: ImageVector = Icons.Outlined.Menu,
    trailingContentDescription: String,
    leadingIcon: ImageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
    leadingTestTag: String? = null,
    trailingTestTag: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        EclipseCircleIconButton(
            icon = leadingIcon,
            contentDescription = leadingContentDescription,
            onClick = onLeadingClick,
            testTag = leadingTestTag,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                letterSpacing = 0.1.sp,
            ),
            color = NexisTextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        )
        EclipseCircleIconButton(
            icon = trailingIcon,
            contentDescription = trailingContentDescription,
            onClick = onTrailingClick,
            testTag = trailingTestTag,
        )
    }
}

/**
 * AI Assistant dark-white frosted Christmas backdrop with soft icy horizon arc & falling tilt snow VFX.
 */
@Composable
fun EclipseAssistantBackdrop(
    energy: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val extras = LocalNexisVisualExtras.current
    val perf = LocalDevicePerformance.current
    val timeSec = rememberVfxClockSeconds()
    val tilt by rememberDeviceGravityTilt(enabled = !extras.reducedMotion)
    val smoothEnergy by animateFloatAsState(
        targetValue = energy.coerceIn(0f, 1f),
        animationSpec = tween(260),
        label = "assistantBackdropEnergy",
    )
    val backdropTheme = extras.visualState.backdropTheme
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(NexisBlack),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val glowScale = extras.glowAlphaMultiplier.coerceIn(0.4f, 1.8f)
        val glowBoost = (1f + smoothEnergy * 0.25f) * (0.85f + glowScale * 0.15f)
        val breath = 0.94f + 0.06f * sin(timeSec * 0.9f)

        // Frosted dark-white canvas base tinted subtly by active winter backdrop preset
        drawRect(
            brush = Brush.verticalGradient(
                listOf(
                    backdropTheme.previewTop,
                    NexisBlack,
                    backdropTheme.previewBottom,
                )
            )
        )

        // Soft cool arctic moonlight bloom behind header
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to Color(0xFF93C5FD).copy(alpha = (0.34f * glowBoost * breath).coerceAtMost(0.54f)),
                0.45f to Color(0xFFBFDBFE).copy(alpha = 0.22f),
                1.00f to Color.Transparent,
                center = Offset(w * 0.5f, -h * 0.04f),
                radius = w * 0.90f,
            ),
            radius = w * 0.90f,
            center = Offset(w * 0.5f, -h * 0.04f),
        )

        // Warm holly reflection bottom-right behind composer bar
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to NexisOrange.copy(alpha = (0.14f + smoothEnergy * 0.10f).coerceAtMost(0.30f)),
                0.55f to EclipseRimLight.copy(alpha = 0.14f),
                1.00f to Color.Transparent,
                center = Offset(w * 0.72f, h * 0.98f),
                radius = w * 0.85f,
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.72f, h * 0.98f),
        )

        drawRealisticAtmosphereVfx(
            timeSec = timeSec,
            energy = smoothEnergy,
            glowScale = glowScale,
            particleBudget = perf.ambientMoteCount,
            vfxPreset = extras.visualState.vfxPreset,
            emergeFromBottom = false,
            gravityX = tilt.gravityX,
            gravityY = tilt.gravityY,
            tiltDeg = tilt.tiltAngleDeg,
            cupColor = extras.visualState.effectiveCupColor,
            topColor = extras.visualState.effectiveTopColor,
            muffinType = extras.visualState.orbStyle,
        )

        // Clean frosted horizon arc at the top edge
        val arcR = w * 0.92f
        val arcCenter = Offset(w * 0.5f, h * 0.088f - arcR)
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(
                    NexisSurfaceHigh,
                    NexisSurfaceElevated.copy(alpha = 0.90f),
                ),
                startY = 0f,
                endY = h * 0.095f,
            ),
            radius = arcR,
            center = arcCenter,
        )
        drawArc(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFF93C5FD).copy(alpha = 0.65f),
                    NexisOrangeCore.copy(alpha = 0.85f),
                    Color(0xFF93C5FD).copy(alpha = 0.65f),
                    Color.Transparent,
                ),
                startX = w * 0.08f,
                endX = w * 0.92f,
            ),
            startAngle = 48f,
            sweepAngle = 84f,
            useCenter = false,
            topLeft = Offset(arcCenter.x - arcR, arcCenter.y - arcR),
            size = Size(arcR * 2f, arcR * 2f),
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

/**
 * Voice Assistant frosted dark-white backdrop with luminous snow dome horizon.
 */
@Composable
fun EclipseVoiceHorizonBackdrop(
    energy: Float = 0.15f,
    modifier: Modifier = Modifier,
) {
    val extras = LocalNexisVisualExtras.current
    val perf = LocalDevicePerformance.current
    val timeSec = rememberVfxClockSeconds()
    val tilt by rememberDeviceGravityTilt(enabled = !extras.reducedMotion)
    val smoothEnergy by animateFloatAsState(
        targetValue = energy.coerceIn(0f, 1f),
        animationSpec = tween(240),
        label = "voiceBackdropEnergy",
    )
    val backdropTheme = extras.visualState.backdropTheme
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(NexisBlack),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val glowScale = extras.glowAlphaMultiplier.coerceIn(0.4f, 1.8f)
        val glowBoost = (1f + smoothEnergy * 0.35f) * (0.85f + glowScale * 0.15f)
        val pulse = 0.93f + 0.07f * sin(timeSec * 1.15f)

        drawRect(
            brush = Brush.verticalGradient(
                listOf(backdropTheme.previewTop, NexisBlack, backdropTheme.previewBottom)
            )
        )

        drawCircle(
            brush = Brush.radialGradient(
                0.00f to Color(0xFF93C5FD).copy(alpha = ((0.30f + smoothEnergy * 0.18f) * pulse).coerceAtMost(0.55f)),
                0.55f to NexisOrange.copy(alpha = 0.12f),
                1.00f to Color.Transparent,
                center = Offset(w * 0.5f, h * 0.34f),
                radius = w * 0.72f,
            ),
            radius = w * 0.72f,
            center = Offset(w * 0.5f, h * 0.34f),
        )

        drawRealisticAtmosphereVfx(
            timeSec = timeSec,
            energy = smoothEnergy,
            glowScale = glowScale,
            particleBudget = perf.ambientMoteCount + 4,
            vfxPreset = extras.visualState.vfxPreset,
            emergeFromBottom = false,
            gravityX = tilt.gravityX,
            gravityY = tilt.gravityY,
            tiltDeg = tilt.tiltAngleDeg,
            cupColor = extras.visualState.effectiveCupColor,
            topColor = extras.visualState.effectiveTopColor,
            muffinType = extras.visualState.orbStyle,
        )

        val domeR = w * 0.82f
        val domeCenter = Offset(w * 0.5f, h * 0.77f + domeR)
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(NexisSurfaceHigh, NexisCharcoal, NexisBlack),
                startY = h * 0.77f,
                endY = h,
            ),
            radius = domeR,
            center = domeCenter,
        )
        drawArc(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    EclipseRimLight.copy(alpha = 0.55f),
                    NexisOrangeCore.copy(alpha = (0.94f * glowBoost).coerceAtMost(1f)),
                    EclipseRimLight.copy(alpha = 0.55f),
                    Color.Transparent,
                ),
                startX = w * 0.04f,
                endX = w * 0.96f,
            ),
            startAngle = 222f,
            sweepAngle = 96f,
            useCenter = false,
            topLeft = Offset(domeCenter.x - domeR, domeCenter.y - domeR),
            size = Size(domeR * 2f, domeR * 2f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

/**
 * Profile backdrop: dark-white frosted snow canvas & gentle winter snowfall.
 */
@Composable
fun EclipseProfileBackdrop(modifier: Modifier = Modifier) {
    val extras = LocalNexisVisualExtras.current
    val perf = LocalDevicePerformance.current
    val timeSec = rememberVfxClockSeconds()
    val tilt by rememberDeviceGravityTilt(enabled = !extras.reducedMotion)
    val backdropTheme = extras.visualState.backdropTheme
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(NexisBlack),
    ) {
        val w = size.width
        val h = size.height
        val glowScale = extras.glowAlphaMultiplier.coerceIn(0.4f, 1.8f)

        drawRect(
            brush = Brush.verticalGradient(
                listOf(backdropTheme.previewTop, NexisBlack, backdropTheme.previewBottom)
            )
        )

        drawRealisticAtmosphereVfx(
            timeSec = timeSec,
            energy = 0.14f,
            glowScale = glowScale * 0.82f,
            particleBudget = (perf.ambientMoteCount * 0.7f).toInt().coerceAtLeast(6),
            vfxPreset = extras.visualState.vfxPreset,
            emergeFromBottom = false,
            gravityX = tilt.gravityX,
            gravityY = tilt.gravityY,
            tiltDeg = tilt.tiltAngleDeg,
            cupColor = extras.visualState.effectiveCupColor,
            topColor = extras.visualState.effectiveTopColor,
            muffinType = extras.visualState.orbStyle,
        )
    }
}

/**
 * Voice screen interactive centerpiece: Detailed Full Christmas Moon wearing a realistic Santa hat
 * framed inside reactive acoustic shockwaves & tilted ice-crystal orbits.
 */
@Composable
fun VoicePetalOrb(
    phase: VoicePhase,
    amplitude: Float = 0f,
    energy: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val extras = LocalNexisVisualExtras.current
    val visual = extras.visualState
    val reduced = extras.reducedMotion
    val timeSec = rememberVfxClockSeconds()
    val glowScale = extras.glowAlphaMultiplier.coerceIn(0.45f, 1.8f)
    val tilt by rememberDeviceGravityTilt(enabled = !reduced)

    val smoothedAmp by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 280f),
        label = "petalAmp",
    )
    val transition = rememberInfiniteTransition(label = "petalOrb")
    val breathe by if (reduced) {
        animateFloatAsState(targetValue = 0.5f, label = "petalStaticBreathe")
    } else {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (phase) {
                        VoicePhase.LISTENING -> 240
                        VoicePhase.SPEAKING -> 680
                        VoicePhase.THINKING -> 960
                        else -> 2600
                    },
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "petalBreathe",
        )
    }

    val pulseScale = when (phase) {
        VoicePhase.LISTENING -> 1f + smoothedAmp * 0.10f + sin(breathe * PI).toFloat() * 0.03f
        VoicePhase.SPEAKING -> 1f + sin(breathe * PI).toFloat() * 0.06f + 0.02f
        VoicePhase.THINKING -> 0.98f + sin(breathe * PI).toFloat() * 0.04f
        VoicePhase.ERROR -> 0.94f
        VoicePhase.IDLE -> 1f + sin(breathe * PI).toFloat() * 0.02f
    }
    val voiceShakeDeg = when (phase) {
        VoicePhase.LISTENING -> ((breathe - 0.5f) * 2f) * (3.5f + smoothedAmp * 11f)
        VoicePhase.SPEAKING -> ((breathe - 0.5f) * 2f) * 4.5f
        else -> 0f
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.5f
            if (r <= 0f) return@Canvas
            val topTint = visual.effectiveTopColor
            val cupTint = visual.effectiveCupColor
            val glowAlpha = ((0.30f + energy * 0.25f + smoothedAmp * 0.22f) * glowScale).coerceIn(0.20f, 0.78f)

            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to topTint.copy(alpha = glowAlpha * 0.34f),
                    0.50f to cupTint.copy(alpha = glowAlpha * 0.38f),
                    1.00f to Color.Transparent,
                    center = c,
                    radius = r,
                ),
                radius = r,
                center = c,
            )

            val shockSpeed = when (phase) {
                VoicePhase.LISTENING -> 0.95f
                VoicePhase.SPEAKING -> 1.15f
                VoicePhase.THINKING -> 0.72f
                else -> 0.28f
            }
            val waveCount = if (phase == VoicePhase.IDLE) 2 else 3
            for (i in 0 until waveCount) {
                val p = (timeSec * shockSpeed + i / waveCount.toFloat()) % 1f
                val ringR = r * (0.68f + p * (0.36f + smoothedAmp * 0.14f))
                val ringAlpha = (1f - p).pow(1.65f) * when (phase) {
                    VoicePhase.IDLE -> 0.22f
                    VoicePhase.THINKING -> 0.42f
                    else -> (0.42f + smoothedAmp * 0.36f)
                } * glowScale.coerceAtMost(1.3f)
                drawCircle(
                    color = cupTint.copy(alpha = ringAlpha.coerceIn(0f, 0.72f)),
                    radius = ringR,
                    center = c,
                    style = Stroke(width = (2.1f * (1f - p * 0.55f)).dp.toPx()),
                )
            }

            val orbitSpeed = if (phase == VoicePhase.THINKING) 2.2f else 0.95f
            for (ringIdx in 0..1) {
                val tiltDeg = if (ringIdx == 0) -24f else 28f
                val rx = r * (0.86f + ringIdx * 0.06f)
                val ry = r * (0.32f + ringIdx * 0.05f)
                rotate(degrees = tiltDeg + tilt.tiltAngleDeg * 0.35f + sin(timeSec * 0.4f + ringIdx) * 4f, pivot = c) {
                    drawOval(
                        brush = Brush.sweepGradient(
                            0.00f to Color.Transparent,
                            0.35f to topTint.copy(alpha = 0.24f * glowScale.coerceAtMost(1.3f)),
                            0.62f to cupTint.copy(alpha = 0.46f * glowScale.coerceAtMost(1.3f)),
                            0.82f to topTint.copy(alpha = 0.18f),
                            1.00f to Color.Transparent,
                            center = c,
                        ),
                        topLeft = Offset(c.x - rx, c.y - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = Stroke(width = 1.3.dp.toPx()),
                    )

                    val theta = timeSec * orbitSpeed * (if (ringIdx == 0) 1f else -1.18f) + ringIdx * 2.1f
                    val px = c.x + cos(theta) * rx
                    val py = c.y + sin(theta) * ry
                    drawCircle(
                        color = Color.White.copy(alpha = 0.92f),
                        radius = 2.4.dp.toPx(),
                        center = Offset(px, py),
                    )
                }
            }
        }

        ChristmasMoonArtwork(
            size = 166.dp,
            hatStyle = visual.orbStyle,
            accentColor = visual.effectiveTopColor,
            haloColor = visual.effectiveCupColor,
            energy = energy + smoothedAmp * 0.4f,
            tiltDegrees = tilt.tiltAngleDeg,
            shakeRotationDeg = voiceShakeDeg,
            showGlowHalo = false,
            modifier = Modifier.scale(pulseScale),
        )
    }
}

/**
 * Frosted winter globe microphone trigger nestled inside the Voice Assistant's bottom horizon dome.
 */
@Composable
fun AmberMicDomeButton(
    isActive: Boolean,
    isListening: Boolean,
    amplitude: Float = 0f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "voice_mic_button",
) {
    val extras = LocalNexisVisualExtras.current
    val timeSec = rememberVfxClockSeconds()
    val pulse = rememberInfiniteTransition(label = "domeMicPulse")
    val ringScale by if (extras.reducedMotion) {
        animateFloatAsState(targetValue = 1f, label = "staticRing")
    } else {
        pulse.animateFloat(
            initialValue = 1f,
            targetValue = 1.24f,
            animationSpec = infiniteRepeatable(
                animation = tween(900),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "micRing",
        )
    }

    Box(
        modifier = modifier.size(116.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.5f
            val radarSpeed = if (isActive) 0.95f else 0.35f
            for (i in 0 until 2) {
                val p = (timeSec * radarSpeed + i * 0.5f) % 1f
                val r = maxR * (0.56f + p * 0.44f)
                val alpha = (1f - p).pow(1.6f) * if (isActive) 0.52f else 0.24f
                drawCircle(
                    color = (if (isActive) NexisOrange else EclipseRimCore).copy(alpha = alpha),
                    radius = r,
                    center = c,
                    style = Stroke(width = (1.6f * (1f - p * 0.4f)).dp.toPx()),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(96.dp)
                .scale(if (isListening) ringScale else 1f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            NexisOrangeCore.copy(alpha = if (isListening) 0.30f else 0.14f),
                            NexisOrange.copy(alpha = if (isActive) 0.22f else 0.08f),
                            Color.Transparent,
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = EclipseRimLight.copy(alpha = if (isActive) 0.62f else 0.32f),
                    shape = CircleShape,
                ),
        )
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(NexisSurfaceHigh.copy(alpha = 0.92f))
                .border(
                    width = 1.2.dp,
                    color = if (isActive) NexisOrange else NexisBorderSubtle,
                    shape = CircleShape,
                ),
        )
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(62.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = if (isActive) {
                            listOf(Color(0xFFEF4444), NexisOrange, NexisOrangeDeep)
                        } else {
                            listOf(Color(0xFF3B82F6), NexisOrangeCore, Color(0xFF1E40AF))
                        },
                        center = Offset(0.42f, 0.30f),
                    )
                )
                .border(
                    width = 1.5.dp,
                    color = Color.White.copy(alpha = 0.72f),
                    shape = CircleShape,
                )
                .clickable(onClick = onClick)
                .testTag(testTag),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isActive) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = if (isActive) "Stop voice assistant" else "Tap to speak",
                tint = NexisFrostWhite,
                modifier = Modifier.size((24f + amplitude.coerceIn(0f, 1f) * 4f).dp),
            )
        }
    }
}

/**
 * Sleek navigation & history menu sheet launched by the top-right `≡` button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EclipseNavigationMenuSheet(
    title: String = "Menu",
    conversations: List<ConversationEntity> = emptyList(),
    activeConversationId: Long? = null,
    onDismiss: () -> Unit,
    onNewChat: (() -> Unit)? = null,
    onOpenAssistant: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenCodeStudio: () -> Unit,
    onOpenConverter: () -> Unit,
    onOpenPhoneControls: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onOpenTutorial: (() -> Unit)? = null,
    onOpenConversation: ((Long) -> Unit)? = null,
    onDeleteConversation: ((Long) -> Unit)? = null,
    extraVoiceSection: (@Composable () -> Unit)? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = NexisCharcoal,
        contentColor = NexisTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = NexisTextPrimary,
                )
                if (onNewChat != null) {
                    Surface(
                        onClick = {
                            onDismiss()
                            onNewChat()
                        },
                        shape = RoundedCornerShape(50),
                        color = NexisOrange,
                        modifier = Modifier.testTag("history_new_chat_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = NexisFrostWhite,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "New Chat",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = NexisFrostWhite,
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = NexisSurfaceElevated,
                border = BorderStroke(1.dp, NexisBorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    MenuNavRow(Icons.AutoMirrored.Filled.Chat, "AI Assistant", "Chat, images & live search") {
                        onDismiss(); onOpenAssistant()
                    }
                    MenuHairline()
                    MenuNavRow(Icons.Filled.GraphicEq, "Voice Assistant", "Hands-free live Christmas moon mode") {
                        onDismiss(); onOpenVoice()
                    }
                    MenuHairline()
                    MenuNavRow(Icons.Filled.Person, "Profile", "Safety, plans, feedback & data") {
                        onDismiss(); onOpenProfile()
                    }
                }
            }

            if (extraVoiceSection != null) {
                extraVoiceSection()
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = NexisSurfaceElevated,
                border = BorderStroke(1.dp, NexisBorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    if (onOpenPhoneControls != null) {
                        MenuNavRow(Icons.Filled.Bolt, "Phone Controls", "Launch apps, flashlight & alarms") {
                            onDismiss(); onOpenPhoneControls()
                        }
                        MenuHairline()
                    }
                    MenuNavRow(Icons.Filled.Code, "Code Studio", "Generate & iterate code snippets") {
                        onDismiss(); onOpenCodeStudio()
                    }
                    MenuHairline()
                    MenuNavRow(Icons.Filled.CurrencyExchange, "Currency Converter", "Live exchange rates") {
                        onDismiss(); onOpenConverter()
                    }
                    MenuHairline()
                    MenuNavRow(Icons.Filled.Settings, "Settings", "Google Sign-In, Tutorial, Winter Studio & AI") {
                        onDismiss(); onOpenSettings()
                    }
                    if (onOpenTutorial != null) {
                        MenuHairline()
                        MenuNavRow(Icons.Filled.AutoAwesome, "Feature Tutorial", "4s icy bar, MAKI V2, calendar & more") {
                            onDismiss(); onOpenTutorial()
                        }
                    }
                }
            }

            if (conversations.isNotEmpty() && onOpenConversation != null) {
                Text(
                    text = "Recent Chats",
                    style = MaterialTheme.typography.labelMedium,
                    color = NexisTextMuted,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    conversations.take(5).forEach { convo ->
                        val active = convo.id == activeConversationId
                        Surface(
                            onClick = {
                                onDismiss()
                                onOpenConversation(convo.id)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) NexisOrangeContainer else NexisSurfaceElevated,
                            border = BorderStroke(1.dp, if (active) NexisOrange.copy(alpha = 0.55f) else NexisBorderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = convo.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (active) NexisOrangeBright else NexisTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (onDeleteConversation != null) {
                                    IconButton(
                                        onClick = { onDeleteConversation(convo.id) },
                                        modifier = Modifier.testTag("delete_conversation_${convo.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete chat",
                                            tint = NexisTextMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(NexisOrangeContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NexisOrangeBright,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = NexisTextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = NexisTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = NexisTextMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun MenuHairline() {
    HorizontalDivider(
        color = NexisBorderSubtle.copy(alpha = 0.7f),
        thickness = 0.75.dp,
        modifier = Modifier.padding(horizontal = 12.dp),
    )
}
