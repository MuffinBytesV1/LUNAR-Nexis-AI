package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.data.preferences.LunarOrbStyle
import com.example.data.preferences.LunarVfxPreset
import com.example.ui.theme.EclipseEmberDark
import com.example.ui.theme.EclipseEmberMid
import com.example.ui.theme.EclipseRimCore
import com.example.ui.theme.EclipseRimLight
import com.example.ui.theme.LocalNexisVisualExtras
import com.example.ui.theme.NexisOrange
import com.example.ui.theme.NexisOrangeBright
import com.example.ui.theme.NexisOrangeCore
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Shared frame-synced clock for realistic 60/120Hz atmospheric VFX.
 * Automatically freezes cleanly when reduced motion is enabled.
 */
@Composable
fun rememberVfxClockSeconds(): Float {
    val extras = LocalNexisVisualExtras.current
    if (extras.reducedMotion) return 1.5f

    var startNanos by remember { mutableLongStateOf(0L) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    val transition = rememberInfiniteTransition(label = "vfxFrameDriver")
    // Smooth lightweight continuous float driver paired with real monotonic time
    val smoothPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 60_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "vfxClockLoop",
    )
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { now ->
                if (startNanos == 0L) startNanos = now
                elapsedSec = (now - startNanos)
            }
        }
    }
    return (elapsedSec / 1_000_000_000.0).toFloat() + smoothPhase * 0.0001f
}

@Immutable
private data class EmberParticle(
    val xSeed: Float,
    val yPhase: Float,
    val speed: Float,
    val radiusDp: Float,
    val depth: Float, // 0f = far bokeh, 1f = crisp foreground micro-ember
    val swayAmp: Float,
    val swayFreq: Float,
    val flickerSeed: Float,
    val isHotCore: Boolean,
)

@Immutable
private data class DustStreak(
    val xSeed: Float,
    val ySeed: Float,
    val lengthFraction: Float,
    val angleDeg: Float,
    val driftSpeed: Float,
    val alpha: Float,
)

@Immutable
private data class TouchRippleEffect(
    val id: Long,
    val origin: Offset,
    val createdAtMs: Long,
)

@Immutable
private data class TouchSpark(
    val angleRad: Float,
    val speedPx: Float,
    val sizeDp: Float,
)

private val TouchSparkTemplate: List<TouchSpark> = List(8) { idx ->
    val rng = Random(9100 + idx)
    TouchSpark(
        angleRad = (idx * (2.0 * PI / 8.0) + rng.nextFloat() * 0.45).toFloat(),
        speedPx = 58f + rng.nextFloat() * 76f,
        sizeDp = 1.4f + rng.nextFloat() * 1.8f,
    )
}

/**
 * Generates deterministic multi-depth ember/bokeh particles so recompositions never allocate.
 */
private fun buildEmberParticles(count: Int): List<EmberParticle> {
    val rng = Random(4207)
    return List(count) { i ->
        val depth = when {
            i % 5 == 0 -> 0.18f + rng.nextFloat() * 0.22f // Soft depth-of-field bokeh sphere
            i % 2 == 0 -> 0.72f + rng.nextFloat() * 0.28f // Crisp bright micro-ember
            else -> 0.42f + rng.nextFloat() * 0.30f // Mid-plane glowing dust
        }
        EmberParticle(
            xSeed = rng.nextFloat(),
            yPhase = rng.nextFloat(),
            speed = 0.022f + depth * 0.048f + rng.nextFloat() * 0.025f,
            radiusDp = if (depth < 0.42f) (5.5f + rng.nextFloat() * 9.5f) else (1.0f + rng.nextFloat() * 2.1f),
            depth = depth,
            swayAmp = 10f + rng.nextFloat() * 26f,
            swayFreq = 0.6f + rng.nextFloat() * 1.3f,
            flickerSeed = rng.nextFloat() * 6.283f,
            isHotCore = i % 3 == 0,
        )
    }
}

private fun buildAtmosphericStreaks(count: Int): List<DustStreak> {
    val rng = Random(7311)
    return List(count) {
        DustStreak(
            xSeed = rng.nextFloat(),
            ySeed = rng.nextFloat(),
            lengthFraction = 0.18f + rng.nextFloat() * 0.32f,
            angleDeg = -28f + rng.nextFloat() * 16f,
            driftSpeed = 0.04f + rng.nextFloat() * 0.06f,
            alpha = 0.04f + rng.nextFloat() * 0.06f,
        )
    }
}

/**
 * Draws physically-grounded rising thermal embers, depth-of-field amber optical bokeh,
 * and volumetric light shafts blended seamlessly into the warm-obsidian atmosphere.
 */
fun DrawScope.drawRealisticAtmosphereVfx(
    timeSec: Float,
    energy: Float,
    glowScale: Float,
    particleBudget: Int,
    vfxPreset: LunarVfxPreset,
    emergeFromBottom: Boolean = true,
    gravityX: Float = 0f,
    gravityY: Float = 1f,
    tiltDeg: Float = 0f,
    cupColor: Color = Color(0xFFF2821E),
    topColor: Color = Color(0xFFFF6FA8),
    muffinType: LunarOrbStyle = LunarOrbStyle.SANTA_MOON,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f || vfxPreset == LunarVfxPreset.MINIMAL) return

    val effectiveCount = (particleBudget * 2 + 10).coerceIn(10, 38)
    val particles = AtmosphericParticleCache.getParticles(effectiveCount)
    val streaks = AtmosphericParticleCache.getStreaks(5)
    val speedBoost = 1f + energy * 0.85f
    val intensity = (glowScale * (0.75f + energy * 0.55f)).coerceIn(0.35f, 1.85f)

    // 1. Subtle warm volumetric diagonal light shafts
    for (s in streaks) {
        val drift = sin(timeSec * s.driftSpeed * 4f + s.xSeed * 6.28f)
        val cx = w * (s.xSeed + drift * 0.08f)
        val cy = h * (s.ySeed * 0.85f)
        val len = w * s.lengthFraction
        val rad = Math.toRadians(s.angleDeg.toDouble())
        val dx = (cos(rad) * len).toFloat()
        val dy = (sin(rad) * len).toFloat()
        val shaftAlpha = (s.alpha * intensity).coerceAtMost(0.14f)
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    EclipseRimLight.copy(alpha = shaftAlpha),
                    EclipseRimCore.copy(alpha = shaftAlpha * 0.7f),
                    Color.Transparent,
                ),
                start = Offset(cx - dx, cy - dy),
                end = Offset(cx + dx, cy + dy),
            ),
            start = Offset(cx - dx, cy - dy),
            end = Offset(cx + dx, cy + dy),
            strokeWidth = 34.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }

    // 2. Soft bakery bokeh & gravity-tilted sugar embers
    val tiltShiftX = gravityX * w * 0.08f
    for (p in particles) {
        val rawProgress = (p.yPhase + timeSec * p.speed * speedBoost) % 1f
        val yNorm = if (!emergeFromBottom) rawProgress else (1f - rawProgress)
        val edgeFade = sin(yNorm * PI).toFloat().coerceIn(0f, 1f).pow(0.75f)
        if (edgeFade <= 0.02f) continue

        val sway = sin(timeSec * p.swayFreq + p.flickerSeed + yNorm * 4.2f) * p.swayAmp.dp.toPx()
        val x = (p.xSeed * w + sway + tiltShiftX * (rawProgress - 0.5f)).coerceIn(-24f, w + 24f)
        val y = yNorm * h

        val flicker = 0.58f + 0.42f * sin(timeSec * (2.6f + p.swayFreq * 2f) + p.flickerSeed)
        val radiusPx = p.radiusDp.dp.toPx() * (1f + energy * 0.18f)
        val baseAlpha = (edgeFade * flicker * intensity).coerceIn(0f, 1f)

        if (p.depth < 0.42f) {
            val bokehAlpha = (baseAlpha * 0.14f).coerceAtMost(0.22f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to topColor.copy(alpha = bokehAlpha * 0.50f),
                    0.68f to cupColor.copy(alpha = bokehAlpha * 0.35f),
                    0.92f to EclipseRimCore.copy(alpha = bokehAlpha * 0.75f),
                    1.00f to Color.Transparent,
                    center = Offset(x, y),
                    radius = radiusPx,
                ),
                radius = radiusPx,
                center = Offset(x, y),
            )
        } else {
            val coreColor = if (p.isHotCore) topColor else EclipseRimCore
            val emberAlpha = (baseAlpha * (0.36f + p.depth * 0.42f)).coerceAtMost(0.86f)
            val haloRadius = radiusPx * 3.0f
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to coreColor.copy(alpha = emberAlpha),
                    0.35f to cupColor.copy(alpha = emberAlpha * 0.42f),
                    1.00f to Color.Transparent,
                    center = Offset(x, y),
                    radius = haloRadius,
                ),
                radius = haloRadius,
                center = Offset(x, y),
            )
        }
    }

    // 3. Tilt-reactive falling Christmas snowfall particles!
    val masterTick = (timeSec / 8.4f) % 1f
    val budgetScale = (particleBudget / 12f).coerceIn(0.45f, 1f)
    drawChristmasSnowVfx(
        w = w,
        h = h,
        tick = masterTick,
        smoothEnergy = energy,
        scale = budgetScale,
        vfx = vfxPreset,
        gravityX = gravityX,
        gravityY = gravityY,
        tiltDeg = tiltDeg,
        cupColor = cupColor,
        topColor = topColor,
        orbStyle = muffinType,
        densityMultiplier = 0.56f,
    )
}

/**
 * Draws shimmering solar eclipse corona flames & anamorphic lens flare along an arc edge.
 */
fun DrawScope.drawEclipseCoronaWaves(
    center: Offset,
    radius: Float,
    startAngleDeg: Float,
    sweepAngleDeg: Float,
    timeSec: Float,
    energy: Float,
    glowScale: Float,
) {
    val boost = (glowScale * (0.85f + energy * 0.75f)).coerceIn(0.4f, 1.9f)
    val segments = 36
    val stepDeg = sweepAngleDeg / segments
    val path = Path()

    for (waveLayer in 0..1) {
        path.reset()
        val freq = if (waveLayer == 0) 6f else 11f
        val speed = if (waveLayer == 0) 1.35f else -2.1f
        val ampPx = (if (waveLayer == 0) 4.5f else 2.6f).dp.toPx() * (0.65f + energy * 1.15f)
        for (i in 0..segments) {
            val deg = startAngleDeg + i * stepDeg
            val rad = Math.toRadians(deg.toDouble())
            val edgeEnvelope = sin((i.toFloat() / segments) * PI).toFloat()
            val ripple = sin(rad.toFloat() * freq + timeSec * speed + waveLayer * 1.7f) * ampPx * edgeEnvelope
            val r = radius + ripple
            val px = center.x + (cos(rad) * r).toFloat()
            val py = center.y + (sin(rad) * r).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(
            path = path,
            color = (if (waveLayer == 0) NexisOrangeBright else EclipseRimCore)
                .copy(alpha = ((if (waveLayer == 0) 0.30f else 0.42f) * boost).coerceAtMost(0.75f)),
            style = Stroke(
                width = (if (waveLayer == 0) 5.5f else 2.0f).dp.toPx(),
                cap = StrokeCap.Round,
            ),
        )
    }

    // Subtle anamorphic horizontal lens flare glint at the apex of the eclipse arc
    val midDeg = startAngleDeg + sweepAngleDeg * 0.5f
    val midRad = Math.toRadians(midDeg.toDouble())
    val apex = Offset(
        x = center.x + (cos(midRad) * radius).toFloat(),
        y = center.y + (sin(midRad) * radius).toFloat(),
    )
    val flareHalfW = size.width * (0.19f + 0.06f * sin(timeSec * 1.4f))
    val flareAlpha = (0.28f * boost).coerceAtMost(0.55f)
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                EclipseRimLight.copy(alpha = flareAlpha * 0.55f),
                EclipseRimCore.copy(alpha = flareAlpha),
                EclipseRimLight.copy(alpha = flareAlpha * 0.55f),
                Color.Transparent,
            ),
            startX = apex.x - flareHalfW,
            endX = apex.x + flareHalfW,
        ),
        start = Offset(apex.x - flareHalfW, apex.y),
        end = Offset(apex.x + flareHalfW, apex.y),
        strokeWidth = 2.4.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                EclipseRimCore.copy(alpha = flareAlpha * 0.72f),
                EclipseRimLight.copy(alpha = flareAlpha * 0.25f),
                Color.Transparent,
            ),
            center = apex,
            radius = 28.dp.toPx(),
        ),
        radius = 28.dp.toPx(),
        center = apex,
    )
}

/**
 * Draws a subtle rotating specular light-sweep border & glass sheen across cards (Composer, Hero Card).
 */
fun DrawScope.drawGlassSpecularSheen(
    timeSec: Float,
    energy: Float,
    glowScale: Float,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    // Diagonal light beam sweeping smoothly across every ~6.5 seconds
    val sweepCycle = (timeSec * 0.16f) % 1.4f
    val beamX = (-0.25f + sweepCycle) * w
    val sheenAlpha = (0.09f + energy * 0.08f) * glowScale.coerceIn(0.4f, 1.5f)
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                EclipseRimLight.copy(alpha = sheenAlpha * 0.45f),
                EclipseRimCore.copy(alpha = sheenAlpha),
                EclipseRimLight.copy(alpha = sheenAlpha * 0.45f),
                Color.Transparent,
            ),
            start = Offset(beamX - w * 0.22f, 0f),
            end = Offset(beamX + w * 0.22f, h),
        ),
    )

    // Warm micro-caustic glow pooling in the lower-right copper zone
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                EclipseRimCore.copy(alpha = (0.14f + energy * 0.12f).coerceAtMost(0.32f)),
                NexisOrange.copy(alpha = 0.06f),
                Color.Transparent,
            ),
            center = Offset(w * 0.84f, h * 0.88f),
            radius = w * 0.42f,
        ),
        radius = w * 0.42f,
        center = Offset(w * 0.84f, h * 0.88f),
    )
}

/**
 * Non-intercepting overlay that emits optical golden shockwave ripples & fading ember sparks
 * whenever the user taps anywhere inside a screen. Respects Reduced Motion.
 */
@Composable
fun EclipseTouchVfxOverlay(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val extras = LocalNexisVisualExtras.current
    val active = enabled && !extras.reducedMotion
    val ripples = remember { mutableStateListOf<TouchRippleEffect>() }
    var nowMs by remember { mutableLongStateOf(0L) }
    var nextId by remember { mutableLongStateOf(1L) }

    LaunchedEffect(active, ripples.size) {
        if (!active || ripples.isEmpty()) return@LaunchedEffect
        while (ripples.isNotEmpty()) {
            withFrameNanos { frameNanos ->
                val current = frameNanos / 1_000_000L
                nowMs = current
                ripples.removeAll { (current - it.createdAtMs) > 680L }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (active) {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                event.changes.forEach { change ->
                                    if (change.changedToDownIgnoreConsumed()) {
                                        val stamp = System.nanoTime() / 1_000_000L
                                        if (nowMs == 0L) nowMs = stamp
                                        if (ripples.size >= 5) ripples.removeAt(0)
                                        ripples.add(
                                            TouchRippleEffect(
                                                id = nextId++,
                                                origin = change.position,
                                                createdAtMs = nowMs.coerceAtLeast(stamp),
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
    ) {
        content()

        if (active && ripples.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frameNow = nowMs
                ripples.forEach { ripple ->
                    val age = (frameNow - ripple.createdAtMs).coerceIn(0L, 680L) / 680f
                    if (age >= 1f) return@forEach
                    val easeOut = 1f - (1f - age).pow(2.4f)
                    val alpha = (1f - age).pow(1.6f) * 0.55f
                    val radius = (10.dp.toPx() + easeOut * 54.dp.toPx())

                    // Concentric optical lens ring
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.00f to Color.Transparent,
                            0.65f to NexisOrange.copy(alpha = alpha * 0.25f),
                            0.92f to EclipseRimCore.copy(alpha = alpha * 0.85f),
                            1.00f to Color.Transparent,
                            center = ripple.origin,
                            radius = radius,
                        ),
                        radius = radius,
                        center = ripple.origin,
                    )
                    drawCircle(
                        color = EclipseRimCore.copy(alpha = alpha * 0.72f),
                        radius = radius * 0.88f,
                        center = ripple.origin,
                        style = Stroke(width = 1.2.dp.toPx()),
                    )

                    // 8 tiny warm micro-sparks radiating outward
                    TouchSparkTemplate.forEach { spark ->
                        val dist = easeOut * spark.speedPx
                        val sx = ripple.origin.x + cos(spark.angleRad) * dist
                        val sy = ripple.origin.y + sin(spark.angleRad) * dist
                        val sparkR = spark.sizeDp.dp.toPx() * (1f - age * 0.7f)
                        drawCircle(
                            color = EclipseRimCore.copy(alpha = alpha * 0.95f),
                            radius = sparkR,
                            center = Offset(sx, sy),
                        )
                    }
                }
            }
        }
    }
}

private object AtmosphericParticleCache {
    private val particleMap = mutableMapOf<Int, List<EmberParticle>>()
    private val streakMap = mutableMapOf<Int, List<DustStreak>>()

    fun getParticles(count: Int): List<EmberParticle> =
        particleMap.getOrPut(count) { buildEmberParticles(count) }

    fun getStreaks(count: Int): List<DustStreak> =
        streakMap.getOrPut(count) { buildAtmosphericStreaks(count) }
}
