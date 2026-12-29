package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.data.diagnostics.LocalDevicePerformance
import com.example.data.preferences.LunarBackdropTheme
import com.example.data.preferences.LunarOrbStyle
import com.example.data.preferences.LunarVfxPreset
import com.example.ui.theme.LocalNexisVisualExtras
import com.example.ui.theme.NexisBlack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val HollySnowPalette = listOf(
    Color(0xFFC62828), // Holly Crimson
    Color(0xFF15803D), // Evergreen Pine
    Color(0xFFFFFFFF), // Fresh Snow
    Color(0xFF2563EB), // Glacier Blue
    Color(0xFFD97706), // Candlelight Gold
)

/**
 * Full-bleed dark-white frosted Christmas backdrop supporting 6 winter dark-white themes
 * and dynamic phone-tilt 360-degree snowfall, ice crystal, holly, peppermint & stardust VFX.
 */
@Composable
fun LunarSpaceBackdrop(
    energy: Float = 0f,
    scrimAlpha: Float = 0.24f,
    showMeteors: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val extras = LocalNexisVisualExtras.current
    val perf = LocalDevicePerformance.current
    val visual = extras.visualState
    val theme = visual.backdropTheme
    val vfx = visual.vfxPreset
    val reduced = extras.reducedMotion
    val glowMult = extras.glowAlphaMultiplier
    val tilt by rememberDeviceGravityTilt(enabled = !reduced)

    val smoothEnergy by animateFloatAsState(
        targetValue = energy.coerceIn(0f, 1f),
        animationSpec = tween(240),
        label = "winterGlowEnergy",
    )

    val masterTick by if (reduced) {
        animateFloatAsState(targetValue = 0.32f, label = "staticWinterBackdrop")
    } else {
        val infinite = rememberInfiniteTransition(label = "winterBackdropMaster")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "winterTick",
        )
    }

    Box(modifier = modifier.background(NexisBlack)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val tau = (2.0 * PI).toFloat()
            val vfxScale = when {
                perf.flameLayerCount <= 6 -> 0.55f
                perf.flameLayerCount <= 10 -> 0.8f
                else -> 1f
            }

            when (theme) {
                LunarBackdropTheme.DARK_WHITE_SNOW -> drawDarkWhiteWinterWash(
                    w, h, masterTick, tau,
                    Color(0xFFDCE3EE), Color(0xFFD4DCE8), Color(0xFFC6D1E0),
                    Color(0xFF93C5FD), Color(0xFFFCA5A5),
                )
                LunarBackdropTheme.GLACIER_MIST -> drawDarkWhiteWinterWash(
                    w, h, masterTick, tau,
                    Color(0xFFD3E2F0), Color(0xFFC8D9EB), Color(0xFFB8CCE2),
                    Color(0xFF38BDF8), Color(0xFF60A5FA),
                )
                LunarBackdropTheme.HOLLY_ALABASTER -> drawDarkWhiteWinterWash(
                    w, h, masterTick, tau,
                    Color(0xFFE2DCDF), Color(0xFFD9D2D7), Color(0xFFCCC3C9),
                    Color(0xFFE11D48), Color(0xFF16A34A),
                )
                LunarBackdropTheme.SILVER_MOONBEAM -> drawDarkWhiteWinterWash(
                    w, h, masterTick, tau,
                    Color(0xFFD4DBE6), Color(0xFFCAD2DF), Color(0xFFB9C4D6),
                    Color(0xFFE2E8F0), Color(0xFF64748B),
                )
                LunarBackdropTheme.EVERGREEN_FROST -> drawDarkWhiteWinterWash(
                    w, h, masterTick, tau,
                    Color(0xFFD3E0DC), Color(0xFFC8D8D3), Color(0xFFB9CCC6),
                    Color(0xFF22C55E), Color(0xFF93C5FD),
                )
                LunarBackdropTheme.CANDLELIGHT_SNOW -> drawDarkWhiteWinterWash(
                    w, h, masterTick, tau,
                    Color(0xFFE3DED6), Color(0xFFD9D2C8), Color(0xFFCCC3B6),
                    Color(0xFFFBBF24), Color(0xFFF87171),
                )
            }

            // Soft frosted readability scrim keeping dark-white contrast crisp
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        NexisBlack.copy(alpha = (scrimAlpha * 0.45f).coerceIn(0.05f, 0.35f)),
                        Color.Transparent,
                        NexisBlack.copy(alpha = (scrimAlpha * 0.48f).coerceIn(0.06f, 0.40f)),
                    )
                )
            )

            if (smoothEnergy > 0.02f) {
                val topBloom = (smoothEnergy * 0.20f * glowMult).coerceIn(0f, 0.34f)
                val topAccent = visual.effectiveTopColor
                val cupAccent = visual.effectiveCupColor
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(cupAccent.copy(alpha = topBloom * 0.50f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.22f),
                        radius = w * 0.85f,
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.5f, h * 0.22f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(topAccent.copy(alpha = topBloom * 0.42f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.94f),
                        radius = w * 0.85f,
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.5f, h * 0.94f),
                )
            }

            if (showMeteors && !reduced && vfx != LunarVfxPreset.MINIMAL) {
                drawChristmasSnowVfx(
                    w = w,
                    h = h,
                    tick = masterTick,
                    smoothEnergy = smoothEnergy,
                    scale = vfxScale,
                    vfx = vfx,
                    gravityX = tilt.gravityX,
                    gravityY = tilt.gravityY,
                    tiltDeg = tilt.tiltAngleDeg,
                    cupColor = visual.effectiveCupColor,
                    topColor = visual.effectiveTopColor,
                    orbStyle = visual.orbStyle,
                    densityMultiplier = 1f,
                )
            }
        }
    }
}

private fun DrawScope.drawDarkWhiteWinterWash(
    w: Float,
    h: Float,
    tick: Float,
    tau: Float,
    topCol: Color,
    midCol: Color,
    bottomCol: Color,
    glowA: Color,
    glowB: Color,
) {
    drawRect(brush = Brush.verticalGradient(listOf(topCol, midCol, bottomCol)))
    val drift = sin(tick * tau) * 18.dp.toPx()
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glowA.copy(alpha = 0.22f), glowA.copy(alpha = 0.06f), Color.Transparent),
            center = Offset(w * 0.28f + drift, h * 0.22f),
            radius = w * 0.78f,
        ),
        radius = w * 0.78f,
        center = Offset(w * 0.28f + drift, h * 0.22f),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glowB.copy(alpha = 0.18f), glowB.copy(alpha = 0.05f), Color.Transparent),
            center = Offset(w * 0.76f - drift, h * 0.74f),
            radius = w * 0.74f,
        ),
        radius = w * 0.74f,
        center = Offset(w * 0.76f - drift, h * 0.74f),
    )
}

/**
 * Gravity-steered Christmas snow & winter particle renderer: responds dynamically when tilting the phone.
 */
fun DrawScope.drawChristmasSnowVfx(
    w: Float,
    h: Float,
    tick: Float,
    smoothEnergy: Float,
    scale: Float,
    vfx: LunarVfxPreset,
    gravityX: Float,
    gravityY: Float,
    tiltDeg: Float,
    cupColor: Color,
    topColor: Color,
    @Suppress("UNUSED_PARAMETER") orbStyle: LunarOrbStyle,
    densityMultiplier: Float = 1f,
) {
    if (vfx == LunarVfxPreset.MINIMAL || w <= 0f || h <= 0f) return

    val tau = (2.0 * PI).toFloat()
    val mag = hypot(gravityX, gravityY).coerceAtLeast(0.001f)
    val ux = gravityX / mag
    val uy = gravityY / mag
    val px = -uy
    val py = ux
    val margin = 42.dp.toPx()
    val span = hypot(w, h) + margin * 2f
    val cx0 = w * 0.5f
    val cy0 = h * 0.5f

    val baseCount = when (vfx) {
        LunarVfxPreset.SNOWFALL -> 34
        LunarVfxPreset.MOONLIGHT_DUST -> 38
        LunarVfxPreset.CANDY_FLAKES -> 28
        LunarVfxPreset.ICE_CRYSTALS,
        LunarVfxPreset.HOLLY_SPARKLES -> 24
        LunarVfxPreset.MINIMAL -> 0
    }
    val count = (baseCount * scale * densityMultiplier).toInt().coerceAtLeast(6)

    for (i in 0 until count) {
        val speed = (0.58f + (i % 5) * 0.18f) * (1f + smoothEnergy * 0.25f)
        val progress = (tick * speed + i * 0.137f) % 1f
        val along = (progress - 0.5f) * span
        val laneFrac = (((i * 73 + 19) % 97) / 97f) - 0.5f
        val flutter = sin(tick * tau * 1.6f + i * 1.3f) * 12.dp.toPx()
        val perp = laneFrac * span * 1.04f + flutter

        val x = cx0 + ux * along + px * perp
        val y = cy0 + uy * along + py * perp
        if (x < -margin || x > w + margin || y < -margin || y > h + margin) continue

        val spin = tiltDeg + sin(tick * tau * 1.4f + i * 0.9f) * 24f
        val sizePx = (10f + (i % 4) * 3.8f).dp.toPx()
        val alpha = (0.72f + smoothEnergy * 0.22f).coerceIn(0.45f, 0.95f)

        when (vfx) {
            LunarVfxPreset.SNOWFALL -> {
                if (i % 3 == 0) {
                    rotate(degrees = spin, pivot = Offset(x, y)) {
                        drawCrystalSnowflake(
                            center = Offset(x, y),
                            radius = sizePx * 0.55f,
                            color = Color.White.copy(alpha = alpha),
                            strokeW = 1.4.dp.toPx(),
                        )
                        drawCrystalSnowflake(
                            center = Offset(x + 0.6.dp.toPx(), y + 0.8.dp.toPx()),
                            radius = sizePx * 0.55f,
                            color = Color(0xFF60A5FA).copy(alpha = alpha * 0.32f),
                            strokeW = 1.0.dp.toPx(),
                        )
                    }
                } else {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color.White.copy(alpha = alpha), Color(0xFFBAE6FD).copy(alpha = alpha * 0.35f), Color.Transparent),
                            center = Offset(x, y),
                            radius = sizePx * 0.42f,
                        ),
                        radius = sizePx * 0.42f,
                        center = Offset(x, y),
                    )
                }
            }

            LunarVfxPreset.ICE_CRYSTALS -> {
                rotate(degrees = spin, pivot = Offset(x, y)) {
                    drawIceCrystalDiamond(Offset(x, y), sizePx * 0.65f, alpha, cupColor)
                }
            }

            LunarVfxPreset.HOLLY_SPARKLES -> {
                rotate(degrees = spin, pivot = Offset(x, y)) {
                    drawHollyBerryCluster(Offset(x, y), sizePx * 0.55f, alpha)
                }
            }

            LunarVfxPreset.CANDY_FLAKES -> {
                val col = HollySnowPalette[i % HollySnowPalette.size].copy(alpha = alpha)
                val len = (9f + (i % 3) * 4f).dp.toPx()
                val thick = 3.2.dp.toPx()
                rotate(degrees = spin + (i % 6) * 24f, pivot = Offset(x, y)) {
                    drawRoundRect(
                        color = col,
                        topLeft = Offset(x - len * 0.5f, y - thick * 0.5f),
                        size = Size(len, thick),
                        cornerRadius = CornerRadius(thick * 0.5f, thick * 0.5f),
                    )
                }
            }

            LunarVfxPreset.MOONLIGHT_DUST -> {
                val col = if (i % 2 == 0) Color.White else topColor
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(col.copy(alpha = alpha * 0.85f), Color.Transparent),
                        center = Offset(x, y),
                        radius = sizePx * 0.45f,
                    ),
                    radius = sizePx * 0.45f,
                    center = Offset(x, y),
                )
            }

            LunarVfxPreset.MINIMAL -> Unit
        }
    }
}

private fun DrawScope.drawIceCrystalDiamond(
    center: Offset,
    r: Float,
    alpha: Float,
    tint: Color,
) {
    val diamond = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x + r * 0.68f, center.y)
        lineTo(center.x, center.y + r)
        lineTo(center.x - r * 0.68f, center.y)
        close()
    }
    drawPath(
        path = diamond,
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = alpha), tint.copy(alpha = alpha * 0.65f)),
            start = Offset(center.x - r, center.y - r),
            end = Offset(center.x + r, center.y + r),
        ),
    )
    drawPath(
        path = diamond,
        color = Color(0xFF0284C7).copy(alpha = alpha * 0.55f),
        style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawHollyBerryCluster(
    center: Offset,
    r: Float,
    alpha: Float,
) {
    drawOval(
        color = Color(0xFF15803D).copy(alpha = alpha),
        topLeft = Offset(center.x - r * 1.1f, center.y - r * 0.45f),
        size = Size(r * 1.15f, r * 0.7f),
    )
    drawCircle(Color(0xFFDC2626).copy(alpha = alpha), r * 0.36f, Offset(center.x + r * 0.15f, center.y - r * 0.1f))
    drawCircle(Color(0xFFB91C1C).copy(alpha = alpha), r * 0.32f, Offset(center.x + r * 0.45f, center.y + r * 0.25f))
}
