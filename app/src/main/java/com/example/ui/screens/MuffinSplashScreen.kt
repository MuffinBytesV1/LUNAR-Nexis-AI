package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.EclipseVoiceHorizonBackdrop
import com.example.ui.components.ZarbSpaceSantaLogo
import com.example.ui.components.rememberDeviceGravityTilt
import com.example.ui.theme.EclipseRimCore
import com.example.ui.theme.EclipseRimLight
import com.example.ui.theme.NexisBlack
import com.example.ui.theme.NexisBorderSubtle
import com.example.ui.theme.NexisOrange
import com.example.ui.theme.NexisOrangeBright
import com.example.ui.theme.NexisSerifFontFamily
import com.example.ui.theme.NexisTextMuted
import com.example.ui.theme.NexisTextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MuffinSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val logoScale = remember { Animatable(0.76f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val loadProgress = remember { Animatable(0f) }

    val transition = rememberInfiniteTransition(label = "splashAmbient")
    val ringRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "splashRingSpin",
    )
    val haloPulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "splashHaloPulse",
    )

    LaunchedEffect(Unit) {
        val enterScale = launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 220f),
            )
        }
        val enterAlpha = launch {
            logoAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            )
        }
        val enterText = launch {
            delay(140)
            textAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
            )
        }
        val progressJob = launch {
            loadProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 980, easing = FastOutSlowInEasing),
            )
        }
        enterScale.join()
        enterAlpha.join()
        enterText.join()
        progressJob.join()
        delay(100)
        onFinished()
    }

    val tilt by rememberDeviceGravityTilt(enabled = true)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NexisBlack)
            .testTag("muffin_splash_screen"),
        contentAlignment = Alignment.Center,
    ) {
        EclipseVoiceHorizonBackdrop(
            energy = 0.32f * loadProgress.value,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 28.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(164.dp)
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (size.minDimension <= 0f) return@Canvas
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = size.minDimension * 0.5f

                    drawCircle(
                        brush = Brush.radialGradient(
                            0.00f to EclipseRimCore.copy(alpha = 0.20f),
                            0.55f to NexisOrange.copy(alpha = 0.16f * haloPulse),
                            1.00f to Color.Transparent,
                            center = c,
                            radius = r * haloPulse,
                        ),
                        radius = r * haloPulse,
                        center = c,
                    )

                    val arcR = r * 0.78f
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.00f to Color.Transparent,
                            0.24f to EclipseRimLight.copy(alpha = 0.60f),
                            0.48f to EclipseRimCore.copy(alpha = 0.90f),
                            0.72f to NexisOrange.copy(alpha = 0.45f),
                            1.00f to Color.Transparent,
                            center = c,
                        ),
                        startAngle = ringRotation,
                        sweepAngle = 210f,
                        useCenter = false,
                        topLeft = Offset(c.x - arcR, c.y - arcR),
                        size = Size(arcR * 2f, arcR * 2f),
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                ZarbSpaceSantaLogo(
                    size = 122.dp,
                    glowEnergy = 0.35f * loadProgress.value,
                    tiltDegrees = tilt.tiltAngleDeg,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Zarb-AI",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = NexisSerifFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 31.sp,
                    letterSpacing = 0.4.sp,
                ),
                color = NexisTextPrimary,
                modifier = Modifier.alpha(textAlpha.value),
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "The Better Version Of Lunar",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = NexisOrangeBright,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(textAlpha.value),
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Dark-white frost edition · Santa Moon & MAKI V2",
                style = MaterialTheme.typography.bodySmall,
                color = NexisTextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(textAlpha.value),
            )

            Spacer(modifier = Modifier.height(26.dp))

            Box(
                modifier = Modifier
                    .width(156.dp)
                    .height(4.dp)
                    .alpha(textAlpha.value)
                    .clip(RoundedCornerShape(50))
                    .background(NexisBorderSubtle),
            ) {
                Box(
                    modifier = Modifier
                        .width((156f * loadProgress.value.coerceIn(0.06f, 1f)).dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(NexisOrange, NexisOrangeBright, EclipseRimCore),
                            ),
                        ),
                )
            }
        }
    }
}
