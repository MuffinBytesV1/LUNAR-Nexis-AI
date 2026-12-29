package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.preferences.LunarOrbStyle
import com.example.data.voice.VoicePhase
import com.example.ui.theme.LocalNexisVisualExtras
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Immutable
data class DeviceTiltState(
    val gravityX: Float = 0f,
    val gravityY: Float = 1f,
    val tiltAngleDeg: Float = 0f,
)

/**
 * Tracks physical phone orientation using Gravity (fallback Accelerometer) remapped safely
 * through DisplayManager so falling snowfall VFX and logos dynamically follow any tilt or rotation.
 */
@Composable
fun rememberDeviceGravityTilt(enabled: Boolean = true): State<DeviceTiltState> {
    val context = LocalContext.current
    var rawGx by remember { mutableFloatStateOf(0f) }
    var rawGy by remember { mutableFloatStateOf(1f) }

    DisposableEffect(context, enabled) {
        if (!enabled) {
            rawGx = 0f
            rawGy = 1f
            return@DisposableEffect onDispose {}
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val ax = event.values.getOrElse(0) { 0f }
                val ay = event.values.getOrElse(1) { 9.81f }
                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                val (sx, sy) = when (rotation) {
                    Surface.ROTATION_90 -> ay to ax
                    Surface.ROTATION_180 -> ax to -ay
                    Surface.ROTATION_270 -> -ay to -ax
                    else -> -ax to ay
                }
                val mag = hypot(sx, sy).coerceAtLeast(1.8f)
                val nx = (sx / mag).coerceIn(-1f, 1f)
                val ny = (sy / mag).coerceIn(-1f, 1f)
                rawGx = rawGx * 0.72f + nx * 0.28f
                rawGy = rawGy * 0.72f + ny * 0.28f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    val smoothGx by animateFloatAsState(
        targetValue = if (enabled) rawGx else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "gravityX",
    )
    val smoothGy by animateFloatAsState(
        targetValue = if (enabled) rawGy else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "gravityY",
    )

    val tiltAngle = remember(smoothGx, smoothGy) {
        Math.toDegrees(atan2(-smoothGx.toDouble(), smoothGy.toDouble())).toFloat()
    }
    return androidx.compose.runtime.rememberUpdatedState(
        DeviceTiltState(
            gravityX = smoothGx,
            gravityY = smoothGy,
            tiltAngleDeg = tiltAngle,
        )
    )
}

/**
 * Zarb-AI primary emblem: the realistic Santa hat with space stars & snowflakes artwork.
 */
@Composable
fun ZarbSpaceSantaLogo(
    size: Dp,
    glowEnergy: Float = 0f,
    tiltDegrees: Float = 0f,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .drawBehind {
                val r = this.size.minDimension * 0.62f
                if (r <= 0f) return@drawBehind
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.28f + glowEnergy * 0.22f),
                            Color(0xFFC62828).copy(alpha = 0.14f + glowEnergy * 0.12f),
                            Color.Transparent,
                        ),
                    ),
                    radius = r,
                )
            },
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_mii_logo),
            contentDescription = "Zarb-AI Santa Hat Space Logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = tiltDegrees }
                .clip(CircleShape)
                .border(1.5.dp, Color(0xFF60A5FA).copy(alpha = 0.68f), CircleShape),
        )
    }
}

/**
 * Heavily detailed fixed full Christmas moon wearing the user's chosen customizable 3D Christmas hat.
 * Always keeps the same crisp bare full moon photo and changes only the hat style, crown color, and fur/trim color.
 */
@Composable
fun ChristmasMoonArtwork(
    size: Dp,
    accentColor: Color = Color.Unspecified,
    haloColor: Color = Color.Unspecified,
    hatStyle: LunarOrbStyle? = null,
    energy: Float = 0f,
    tiltDegrees: Float = 0f,
    shakeRotationDeg: Float = 0f,
    showGlowHalo: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val visual = LocalNexisVisualExtras.current.visualState
    val activeStyle = hatStyle ?: visual.orbStyle
    val hatColor = if (accentColor != Color.Unspecified) accentColor else visual.effectiveTopColor
    val trimColor = if (haloColor != Color.Unspecified) haloColor else visual.effectiveCupColor
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(id = R.drawable.img_mii_logo)
    } else {
        null
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .drawBehind {
                if (showGlowHalo) {
                    val r = this.size.minDimension * 0.62f
                    if (r <= 0f) return@drawBehind
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF93C5FD).copy(alpha = 0.30f + energy * 0.22f),
                                hatColor.copy(alpha = 0.16f + energy * 0.12f),
                                Color.Transparent,
                            ),
                        ),
                        radius = r,
                    )
                }
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = tiltDegrees + shakeRotationDeg
                    val s = 1f + energy * 0.035f
                    scaleX = s
                    scaleY = s
                },
        ) {
            // Fixed bare full Christmas moon photo (scaled slightly inside container so the 3D hat sits naturally over the upper edge)
            AsyncImage(
                model = R.drawable.img_mii_logo,
                contentDescription = "Full Christmas Moon wearing ${activeStyle.label}",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize(0.86f)
                    .clip(CircleShape)
                    .border(
                        width = 1.6.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.85f),
                                Color(0xFF93C5FD).copy(alpha = 0.65f),
                                hatColor.copy(alpha = 0.45f),
                            )
                        ),
                        shape = CircleShape,
                    ),
            )

            // Customizable 3D Christmas Hat perched cleanly on the moon's top-right crown
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dim = this.size.minDimension
                if (dim <= 0f) return@Canvas
                drawCustomizableChristmasHatOverlay(
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                    dim = dim,
                    hatStyle = activeStyle,
                    hatColor = hatColor,
                    trimColor = trimColor,
                )
            }
        }
    }
}

private fun DrawScope.drawCustomizableChristmasHatOverlay(
    center: Offset,
    dim: Float,
    hatStyle: LunarOrbStyle,
    hatColor: Color,
    trimColor: Color,
) {
    val u = dim / 100f
    // Slight tilt so the hat drapes organically over the upper-right curve of the moon
    rotate(degrees = 18f, pivot = center) {
        val brimY = center.y - 31.5f * u
        val brimHalfW = 24.5f * u

        // 1. Soft cast contact shadow along the upper brow of the moon
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF020617).copy(alpha = 0.48f), Color.Transparent),
                center = Offset(center.x, brimY + 3.2f * u),
                radius = brimHalfW * 1.15f,
            ),
            topLeft = Offset(center.x - brimHalfW * 1.05f, brimY - 1.5f * u),
            size = androidx.compose.ui.geometry.Size(brimHalfW * 2.10f, 10.5f * u),
        )

        val crownLight = lerp(hatColor, Color.White, 0.34f)
        val crownDark = lerp(hatColor, Color(0xFF090D16), 0.44f)
        val trimLight = lerp(trimColor, Color.White, 0.45f)
        val trimDark = lerp(trimColor, Color(0xFF334155), 0.30f)

        when (hatStyle) {
            LunarOrbStyle.AURORA_SOLSTICE -> {
                // Cozy ribbed knitted winter beanie with folded cuff & top yarn puff
                val beaniePath = Path().apply {
                    moveTo(center.x - brimHalfW + 1.5f * u, brimY + 2f * u)
                    cubicTo(
                        center.x - brimHalfW - 1f * u, brimY - 22f * u,
                        center.x - 10f * u, brimY - 30f * u,
                        center.x, brimY - 30f * u,
                    )
                    cubicTo(
                        center.x + 12f * u, brimY - 30f * u,
                        center.x + brimHalfW + 1f * u, brimY - 22f * u,
                        center.x + brimHalfW - 1.5f * u, brimY + 2f * u,
                    )
                    close()
                }
                drawPath(
                    path = beaniePath,
                    brush = Brush.radialGradient(
                        colors = listOf(crownLight, hatColor, crownDark),
                        center = Offset(center.x - 7f * u, brimY - 19f * u),
                        radius = 36f * u,
                    ),
                )
                clipPath(beaniePath) {
                    // Ribbed knit seams
                    for (i in -4..4) {
                        val rx = center.x + i * 5.2f * u
                        drawLine(
                            color = Color.White.copy(alpha = 0.22f),
                            start = Offset(rx, brimY + 2f * u),
                            end = Offset(center.x + i * 2.1f * u, brimY - 30f * u),
                            strokeWidth = (1.1f * u).coerceAtLeast(1f),
                        )
                        drawLine(
                            color = Color.Black.copy(alpha = 0.16f),
                            start = Offset(rx + 1.5f * u, brimY + 2f * u),
                            end = Offset(center.x + i * 2.1f * u + 0.8f * u, brimY - 30f * u),
                            strokeWidth = (1.0f * u).coerceAtLeast(1f),
                        )
                    }
                }
                // Folded ribbed cuff
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(trimLight, trimColor, trimDark),
                        startY = brimY - 6f * u,
                        endY = brimY + 5f * u,
                    ),
                    topLeft = Offset(center.x - brimHalfW - 1.2f * u, brimY - 5.5f * u),
                    size = androidx.compose.ui.geometry.Size((brimHalfW + 1.2f * u) * 2f, 9.8f * u),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.8f * u, 4.8f * u),
                )
                for (i in -5..5) {
                    val tx = center.x + i * 4.2f * u
                    drawLine(
                        color = Color.Black.copy(alpha = 0.14f),
                        start = Offset(tx, brimY - 4.5f * u),
                        end = Offset(tx, brimY + 3.5f * u),
                        strokeWidth = (0.9f * u).coerceAtLeast(1f),
                    )
                }
                // Yarn pom-pom centered at top
                val pomCenter = Offset(center.x, brimY - 31.5f * u)
                val pomR = 6.8f * u
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, trimLight, trimDark),
                        center = Offset(pomCenter.x - 2f * u, pomCenter.y - 2f * u),
                        radius = pomR * 1.35f,
                    ),
                    radius = pomR,
                    center = pomCenter,
                )
            }

            LunarOrbStyle.HOLLY_PINE -> {
                // Curly elf cap with scalloped brim & golden jingle bell
                val tip = Offset(center.x + 28f * u, brimY - 12f * u)
                val elfCrown = Path().apply {
                    moveTo(center.x - brimHalfW + 2f * u, brimY + 1f * u)
                    cubicTo(
                        center.x - 16f * u, brimY - 29f * u,
                        center.x + 8f * u, brimY - 34f * u,
                        center.x + 20f * u, brimY - 24f * u,
                    )
                    cubicTo(
                        center.x + 30f * u, brimY - 16f * u,
                        center.x + 31f * u, brimY - 14f * u,
                        tip.x, tip.y,
                    )
                    cubicTo(
                        center.x + 20f * u, brimY - 16f * u,
                        center.x + 17f * u, brimY - 6f * u,
                        center.x + brimHalfW - 2f * u, brimY + 1f * u,
                    )
                    close()
                }
                drawPath(
                    path = elfCrown,
                    brush = Brush.radialGradient(
                        colors = listOf(crownLight, hatColor, crownDark),
                        center = Offset(center.x - 5f * u, brimY - 18f * u),
                        radius = 40f * u,
                    ),
                )
                drawPath(
                    path = elfCrown,
                    color = Color.Black.copy(alpha = 0.28f),
                    style = Stroke(width = (1.1f * u).coerceAtLeast(1f), join = StrokeJoin.Round),
                )
                // Scalloped zigzag elf collar brim
                val scallop = Path().apply {
                    moveTo(center.x - brimHalfW - 1.5f * u, brimY - 1.5f * u)
                    lineTo(center.x + brimHalfW + 1.5f * u, brimY - 1.5f * u)
                    val teeth = 6
                    val startX = center.x + brimHalfW + 1.5f * u
                    val step = (brimHalfW * 2f + 3f * u) / teeth
                    for (t in 0 until teeth) {
                        val midX = startX - step * (t + 0.5f)
                        val endX = startX - step * (t + 1f)
                        lineTo(midX, brimY + 8.5f * u)
                        lineTo(endX, brimY + 2.5f * u)
                    }
                    close()
                }
                drawPath(
                    path = scallop,
                    brush = Brush.verticalGradient(
                        colors = listOf(trimLight, trimColor, trimDark),
                        startY = brimY - 1.5f * u,
                        endY = brimY + 8.5f * u,
                    ),
                )
                // Tiny holly berries at brim center
                drawCircle(Color(0xFFDC2626), 2.1f * u, Offset(center.x - 1.5f * u, brimY + 1.2f * u))
                drawCircle(Color(0xFFDC2626), 1.9f * u, Offset(center.x + 2.2f * u, brimY + 1.8f * u))
                // Metallic golden jingle bell hanging at tip
                val bellR = 5.4f * u
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFEF9C3), Color(0xFFF59E0B), Color(0xFF92400E)),
                        center = Offset(tip.x - 1.5f * u, tip.y - 1.5f * u),
                        radius = bellR * 1.4f,
                    ),
                    radius = bellR,
                    center = tip,
                )
                drawLine(
                    color = Color(0xFF78350F),
                    start = Offset(tip.x - 3f * u, tip.y + 1.5f * u),
                    end = Offset(tip.x + 3f * u, tip.y + 1.5f * u),
                    strokeWidth = (1.1f * u).coerceAtLeast(1f),
                    cap = StrokeCap.Round,
                )
            }

            else -> {
                // Shared lush drooping 3D Santa crown silhouette for Classic, Candy Striped, Frost Crystal & Royal Star
                val tipX = center.x + 27.5f * u
                val tipY = brimY + 7.5f * u
                val crownPath = Path().apply {
                    moveTo(center.x - brimHalfW + 1.5f * u, brimY + 0.5f * u)
                    cubicTo(
                        center.x - 19f * u, brimY - 30f * u,
                        center.x + 12f * u, brimY - 35f * u,
                        center.x + 25f * u, brimY - 14f * u,
                    )
                    cubicTo(
                        center.x + 31f * u, brimY - 4f * u,
                        center.x + 32f * u, brimY + 2f * u,
                        tipX, tipY,
                    )
                    cubicTo(
                        center.x + 22f * u, brimY + 4f * u,
                        center.x + 18f * u, brimY - 11f * u,
                        center.x + brimHalfW - 2f * u, brimY + 0.5f * u,
                    )
                    close()
                }
                drawPath(
                    path = crownPath,
                    brush = Brush.radialGradient(
                        colors = listOf(crownLight, hatColor, crownDark),
                        center = Offset(center.x - 6f * u, brimY - 18f * u),
                        radius = 40f * u,
                    ),
                )

                // Style-specific surface texture clipped cleanly inside the hat crown
                clipPath(crownPath) {
                    when (hatStyle) {
                        LunarOrbStyle.CANDY_PEPPERMINT -> {
                            for (s in -3..5) {
                                val sx = center.x + s * 10f * u
                                drawLine(
                                    color = Color.White.copy(alpha = 0.88f),
                                    start = Offset(sx - 8f * u, brimY + 12f * u),
                                    end = Offset(sx + 16f * u, brimY - 36f * u),
                                    strokeWidth = 4.2f * u,
                                )
                            }
                        }
                        LunarOrbStyle.GLACIER_ICE -> {
                            val facetA = Path().apply {
                                moveTo(center.x - 18f * u, brimY + 2f * u)
                                lineTo(center.x - 2f * u, brimY - 28f * u)
                                lineTo(center.x + 6f * u, brimY - 2f * u)
                                close()
                            }
                            drawPath(facetA, Color.White.copy(alpha = 0.30f))
                            val facetB = Path().apply {
                                moveTo(center.x + 10f * u, brimY - 26f * u)
                                lineTo(center.x + 28f * u, brimY - 8f * u)
                                lineTo(center.x + 14f * u, brimY + 4f * u)
                                close()
                            }
                            drawPath(facetB, Color(0xFFBAE6FD).copy(alpha = 0.32f))
                        }
                        LunarOrbStyle.NORTH_STAR -> {
                            // Subtle golden stitched chevron ribbon
                            drawLine(
                                color = Color(0xFFFBBF24).copy(alpha = 0.72f),
                                start = Offset(center.x - brimHalfW, brimY - 6f * u),
                                end = Offset(center.x + brimHalfW + 8f * u, brimY - 6f * u),
                                strokeWidth = 2.4f * u,
                            )
                        }
                        else -> Unit
                    }
                    // Soft fabric fold crease highlight for realistic velvet depth
                    drawLine(
                        color = Color.White.copy(alpha = 0.22f),
                        start = Offset(center.x - 12f * u, brimY - 4f * u),
                        end = Offset(center.x + 3f * u, brimY - 23f * u),
                        strokeWidth = 3.2f * u,
                        cap = StrokeCap.Round,
                    )
                }

                drawPath(
                    path = crownPath,
                    color = Color(0xFF020617).copy(alpha = 0.30f),
                    style = Stroke(width = (1.1f * u).coerceAtLeast(1f), join = StrokeJoin.Round),
                )

                // Style-specific brim garnish
                if (hatStyle == LunarOrbStyle.GLACIER_ICE) {
                    drawCrystalSnowflake(
                        center = Offset(center.x - 3f * u, brimY - 12f * u),
                        radius = 5.4f * u,
                        color = Color.White.copy(alpha = 0.94f),
                        strokeW = (1.25f * u).coerceAtLeast(1f),
                    )
                } else if (hatStyle == LunarOrbStyle.NORTH_STAR) {
                    // Shining 4-point North Star badge
                    val starC = Offset(center.x - 2f * u, brimY - 13f * u)
                    val sr = 6.2f * u
                    val starPath = Path().apply {
                        moveTo(starC.x, starC.y - sr)
                        lineTo(starC.x + sr * 0.28f, starC.y - sr * 0.28f)
                        lineTo(starC.x + sr, starC.y)
                        lineTo(starC.x + sr * 0.28f, starC.y + sr * 0.28f)
                        lineTo(starC.x, starC.y + sr)
                        lineTo(starC.x - sr * 0.28f, starC.y + sr * 0.28f)
                        lineTo(starC.x - sr, starC.y)
                        lineTo(starC.x - sr * 0.28f, starC.y - sr * 0.28f)
                        close()
                    }
                    drawPath(starPath, Color(0xFFFDE047))
                    drawPath(starPath, Color(0xFFB45309), style = Stroke(width = (0.7f * u).coerceAtLeast(0.7f)))
                }

                // Plush multi-puff 3D faux-fur trim cuff wrapping around the moon's crown
                val puffCount = 8
                for (i in 0 until puffCount) {
                    val t = i.toFloat() / (puffCount - 1)
                    val px = center.x - brimHalfW + t * (brimHalfW * 2f)
                    val arch = sin(t * PI).toFloat() * (-2.6f * u)
                    val py = brimY + 0.5f * u + arch
                    val pr = (5.4f + (i % 2) * 0.9f) * u
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, trimLight, trimDark),
                            center = Offset(px - 1.4f * u, py - 1.8f * u),
                            radius = pr * 1.32f,
                        ),
                        radius = pr,
                        center = Offset(px, py),
                    )
                }

                // Fluffy drooping pom-pom at tip
                val pomCenter = Offset(tipX + 2.2f * u, tipY + 1.5f * u)
                val pomR = 7.4f * u
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, trimLight, trimDark),
                        center = Offset(pomCenter.x - 2.1f * u, pomCenter.y - 2.3f * u),
                        radius = pomR * 1.38f,
                    ),
                    radius = pomR,
                    center = pomCenter,
                )
            }
        }
    }
}

/**
 * Compatibility canvas wrapper kept for vector previews, Settings Studio tiles, and live Voice orb.
 * Renders the requested winter/Christmas theme emblem or snow charm cleanly with 3D shading.
 */
@Composable
fun MuffinCharacterCanvas(
    muffinType: LunarOrbStyle,
    cupColor: Color,
    topColor: Color,
    modifier: Modifier = Modifier,
    phase: VoicePhase = VoicePhase.IDLE,
    amplitude: Float = 0f,
    energy: Float = 0f,
    tiltDegrees: Float = 0f,
    shakeOffsetPx: Offset = Offset.Zero,
    shakeRotationDeg: Float = 0f,
    showGlowHalo: Boolean = true,
) {
    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f + shakeOffsetPx.x, size.height / 2f + shakeOffsetPx.y)
        val dim = size.minDimension
        if (dim <= 0f) return@Canvas
        val totalRotation = tiltDegrees + shakeRotationDeg

        if (showGlowHalo) {
            val haloAlpha = when (phase) {
                VoicePhase.LISTENING -> 0.40f + amplitude * 0.25f
                VoicePhase.SPEAKING -> 0.44f
                VoicePhase.THINKING -> 0.36f
                VoicePhase.ERROR -> 0.22f
                VoicePhase.IDLE -> 0.24f + energy * 0.20f
            }.coerceIn(0.14f, 0.72f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        topColor.copy(alpha = haloAlpha * 0.56f),
                        cupColor.copy(alpha = haloAlpha * 0.32f),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = dim * 0.54f,
                ),
                radius = dim * 0.54f,
                center = c,
            )
        }

        rotate(degrees = totalRotation, pivot = c) {
            val scaleFactor = 1f + amplitude * 0.05f + energy * 0.03f
            drawMuffinCharacter(
                center = c,
                sizePx = dim * 0.86f * scaleFactor,
                muffinType = muffinType,
                cupColor = cupColor,
                topColor = topColor,
            )
        }
    }
}

/**
 * Draws a 3D-shaded Christmas Moon wearing a realistic Santa hat (or themed winter emblem) in Canvas.
 */
fun DrawScope.drawMuffinCharacter(
    center: Offset,
    sizePx: Float,
    muffinType: LunarOrbStyle,
    cupColor: Color,
    topColor: Color,
    outlineWidthFactor: Float = 1f,
) {
    if (sizePx <= 0f) return
    val u = sizePx / 100f
    val moonCenter = Offset(center.x, center.y + 8f * u)
    val moonR = 34f * u

    // Subtle winter twilight aura behind the moon
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                cupColor.copy(alpha = 0.28f),
                Color.Transparent,
            ),
            center = moonCenter,
            radius = moonR * 1.45f,
        ),
        radius = moonR * 1.45f,
        center = moonCenter,
    )

    // 3D shaded full Christmas moon with craters
    val moonLight = lerp(Color(0xFFF8FAFC), Color.White, 0.45f)
    val moonMid = lerp(Color(0xFFCBD5E1), cupColor, 0.14f)
    val moonDark = lerp(Color(0xFF64748B), cupColor, 0.24f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(moonLight, moonMid, moonDark),
            center = Offset(moonCenter.x - moonR * 0.32f, moonCenter.y - moonR * 0.32f),
            radius = moonR * 1.35f,
        ),
        radius = moonR,
        center = moonCenter,
    )
    // Detailed lunar craters
    val craters = listOf(
        Triple(-12f, -4f, 6.2f),
        Triple(10f, 8f, 7.5f),
        Triple(-6f, 15f, 4.6f),
        Triple(4f, -14f, 4.0f),
        Triple(-18f, 8f, 3.2f),
    )
    craters.forEach { (dx, dy, cr) ->
        val p = Offset(moonCenter.x + dx * u, moonCenter.y + dy * u)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF94A3B8).copy(alpha = 0.55f), Color(0xFF475569).copy(alpha = 0.22f)),
                center = Offset(p.x + cr * 0.2f * u, p.y + cr * 0.2f * u),
                radius = cr * u,
            ),
            radius = cr * u,
            center = p,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.35f),
            radius = cr * u,
            center = p,
            style = Stroke(width = (0.7f * u).coerceAtLeast(0.7.dp.toPx())),
        )
    }

    // Mode highlight garnish or Santa hat on top of the moon
    when (muffinType) {
        LunarOrbStyle.HOLLY_PINE -> {
            // Festive green holly leaves & bright red berries on hat band
            drawChristmasSantaHatOnMoon(moonCenter, moonR, topColor, u, outlineWidthFactor)
            drawCircle(Color(0xFF15803D), 4.5f * u, Offset(moonCenter.x - 14f * u, moonCenter.y - 23f * u))
            drawCircle(Color(0xFFDC2626), 2.8f * u, Offset(moonCenter.x - 10f * u, moonCenter.y - 22f * u))
        }
        LunarOrbStyle.NORTH_STAR -> {
            drawChristmasSantaHatOnMoon(moonCenter, moonR, topColor, u, outlineWidthFactor)
            drawCrystalSnowflake(
                center = Offset(moonCenter.x + 25f * u, moonCenter.y - 22f * u),
                radius = 7f * u,
                color = Color(0xFFFDE047),
                strokeW = 1.4.dp.toPx(),
            )
        }
        LunarOrbStyle.GLACIER_ICE -> {
            drawChristmasSantaHatOnMoon(moonCenter, moonR, topColor, u, outlineWidthFactor)
            drawCrystalSnowflake(
                center = Offset(moonCenter.x - 24f * u, moonCenter.y - 12f * u),
                radius = 6f * u,
                color = Color(0xFFE0F2FE),
                strokeW = 1.2.dp.toPx(),
            )
        }
        else -> {
            drawChristmasSantaHatOnMoon(moonCenter, moonR, topColor, u, outlineWidthFactor)
        }
    }
}

private fun DrawScope.drawChristmasSantaHatOnMoon(
    moonCenter: Offset,
    moonR: Float,
    hatColor: Color,
    u: Float,
    outlineWidthFactor: Float,
) {
    val hatPeak = Offset(moonCenter.x + 14f * u, moonCenter.y - moonR - 24f * u)
    val brimLeft = Offset(moonCenter.x - 27f * u, moonCenter.y - moonR + 8f * u)
    val brimRight = Offset(moonCenter.x + 27f * u, moonCenter.y - moonR + 10f * u)
    val crownPath = Path().apply {
        moveTo(brimLeft.x + 4f * u, brimLeft.y)
        cubicTo(
            moonCenter.x - 18f * u, moonCenter.y - moonR - 22f * u,
            moonCenter.x + 2f * u, moonCenter.y - moonR - 28f * u,
            hatPeak.x, hatPeak.y,
        )
        cubicTo(
            moonCenter.x + 24f * u, moonCenter.y - moonR - 14f * u,
            brimRight.x + 6f * u, moonCenter.y - moonR - 4f * u,
            brimRight.x - 3f * u, brimRight.y,
        )
        close()
    }
    drawPath(
        path = crownPath,
        brush = Brush.radialGradient(
            colors = listOf(lerp(hatColor, Color.White, 0.28f), hatColor, lerp(hatColor, Color.Black, 0.35f)),
            center = Offset(moonCenter.x - 4f * u, moonCenter.y - moonR - 10f * u),
            radius = 38f * u,
        ),
    )
    drawPath(
        path = crownPath,
        color = Color(0xFF450A0A).copy(alpha = 0.65f),
        style = Stroke(width = (1.2f * u * outlineWidthFactor).coerceAtLeast(0.8.dp.toPx()), join = StrokeJoin.Round),
    )

    // Fluffy white faux-fur trim roll
    for (i in 0..5) {
        val t = i / 5f
        val px = brimLeft.x + (brimRight.x - brimLeft.x) * t
        val py = brimLeft.y + (brimRight.y - brimLeft.y) * t + sin(t * PI).toFloat() * (-3f * u)
        val fluffR = (6.6f + (i % 2) * 1.1f) * u
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White, Color(0xFFE2E8F0)),
                center = Offset(px - 1.5f * u, py - 1.8f * u),
                radius = fluffR * 1.2f,
            ),
            radius = fluffR,
            center = Offset(px, py),
        )
    }

    // Fluffy pom-pom
    val pomPos = Offset(hatPeak.x + 12f * u, hatPeak.y + 11f * u)
    val pomR = 7.4f * u
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White, Color(0xFFE2E8F0), Color(0xFF94A3B8)),
            center = Offset(pomPos.x - 2f * u, pomPos.y - 2f * u),
            radius = pomR * 1.3f,
        ),
        radius = pomR,
        center = pomPos,
    )
}

fun DrawScope.drawCrystalSnowflake(
    center: Offset,
    radius: Float,
    color: Color,
    strokeW: Float,
) {
    for (arm in 0 until 6) {
        val a = arm * (PI / 3.0)
        val cosA = cos(a).toFloat()
        val sinA = sin(a).toFloat()
        val end = Offset(center.x + cosA * radius, center.y + sinA * radius)
        drawLine(color = color, start = center, end = end, strokeWidth = strokeW, cap = StrokeCap.Round)
        val mid = Offset(center.x + cosA * radius * 0.58f, center.y + sinA * radius * 0.58f)
        val branchLen = radius * 0.34f
        listOf(a + 0.65, a - 0.65).forEach { ba ->
            val bx = mid.x + cos(ba).toFloat() * branchLen
            val by = mid.y + sin(ba).toFloat() * branchLen
            drawLine(color = color.copy(alpha = color.alpha * 0.85f), start = mid, end = Offset(bx, by), strokeWidth = strokeW * 0.78f, cap = StrokeCap.Round)
        }
    }
}
