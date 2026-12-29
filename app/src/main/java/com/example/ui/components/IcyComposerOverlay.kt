package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Frosted glass icy composer overlay inspired by Google AI Studio's idle frozen text bar.
 * When untouched for 4 seconds, glacier ice crusts over the bar and 5 volumetric 3D-shaded
 * miniature humans arrive one after another to play sequential winter roles:
 *   1. Skater      — glides smoothly carving twin blade tracks & spraying snow, then skates off.
 *   2. Ice Driller — brings a spinning 3D auger drill, bores an icy fishing hole, then exits.
 *   3. Tent Builder— pitches a glowing 3D A-frame winter tent on the snowbank, then leaves.
 *   4. Fire Maker  — stacks stones & logs, lights a crackling 3D campfire casting warm glow on the ice.
 *   5. Fisherman   — sits by the drilled hole with a rod & bobber, catches a shimmering 3D fish, then leaves.
 */
@Composable
fun IcyComposerOverlay(
    iceProgress: Float,
    shardsActive: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val shardsAlpha by animateFloatAsState(
        targetValue = if (shardsActive && iceProgress > 0.25f) 1f else 0f,
        animationSpec = tween(durationMillis = if (shardsActive) 320 else 650),
        label = "iceShardsAlpha",
    )

    if (iceProgress <= 0.01f && shardsAlpha <= 0.01f) return

    val infinite = rememberInfiniteTransition(label = "icyStoryOverlay")
    // Full 5-act story loop (36 seconds so every character feels calm, readable & lifelike)
    val storyTick by if (reducedMotion) {
        animateFloatAsState(targetValue = 0.85f, label = "staticStoryTick")
    } else {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 36_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "storyTick",
        )
    }
    val fastTick by if (reducedMotion) {
        animateFloatAsState(targetValue = 0.3f, label = "staticFastTick")
    } else {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 920, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "fastTick",
        )
    }
    val sheenTick by if (reducedMotion) {
        animateFloatAsState(targetValue = 0.25f, label = "staticSheenTick")
    } else {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "sheenTick",
        )
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val corner = 24.dp.toPx()
        val p = iceProgress.coerceIn(0f, 1f)
        val unit = 3.05.dp.toPx()
        val tau = (2.0 * PI).toFloat()
        val t = storyTick // 0f..1f across all 5 acts

        // Graceful snow-reset fade during the final 5% of the loop
        val campFadeOut = if (t > 0.94f) ((1f - t) / 0.06f).coerceIn(0f, 1f) else 1f

        if (p > 0.01f) {
            // 1. Frosted glacier ice glass shell (clean luminous top rim + cool sapphire bottom)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.00f to Color(0xFFF4FCFF).copy(alpha = 0.62f * p),
                    0.26f to Color(0xFFC8EEFF).copy(alpha = 0.40f * p),
                    0.66f to Color(0xFF7EC8FA).copy(alpha = 0.30f * p),
                    1.00f to Color(0xFF2B6CB0).copy(alpha = 0.36f * p),
                ),
                cornerRadius = CornerRadius(corner, corner),
            )

            // Diagonal glacial crystal facets & moving frost sheen
            drawIceFacets(w, h, p)
            val sweepX = w * ((sheenTick * 1.55f) % 1.55f - 0.28f)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFE0F7FA).copy(alpha = 0.26f * p),
                        Color.White.copy(alpha = 0.50f * p),
                        Color(0xFF93C5FD).copy(alpha = 0.18f * p),
                        Color.Transparent,
                    ),
                    start = Offset(sweepX - 58.dp.toPx(), 0f),
                    end = Offset(sweepX + 58.dp.toPx(), h),
                ),
                cornerRadius = CornerRadius(corner, corner),
            )

            // Double crystalline frosted border
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.96f * p),
                        Color(0xFF38BDF8).copy(alpha = 0.88f * p),
                        Color(0xFFE0F7FA).copy(alpha = 0.95f * p),
                        Color(0xFF2563EB).copy(alpha = 0.78f * p),
                    )
                ),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = 2.4.dp.toPx()),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.58f * p),
                topLeft = Offset(2.4.dp.toPx(), 2.4.dp.toPx()),
                size = Size((w - 4.8.dp.toPx()).coerceAtLeast(1f), (h - 4.8.dp.toPx()).coerceAtLeast(1f)),
                cornerRadius = CornerRadius((corner - 2.4.dp.toPx()).coerceAtLeast(0f), (corner - 2.4.dp.toPx()).coerceAtLeast(0f)),
                style = Stroke(width = 1.dp.toPx()),
            )

            drawRealisticIceCracks(w, h, p)
            drawSnowDrifts(w, p)
            drawMultiFacetIcicles(w, h, p, sheenTick, tau)

            // Key world anchors on the frozen composer floor
            val groundY = h * 0.77f
            val tentX = w * 0.24f
            val fireX = w * 0.45f
            val holeX = w * 0.70f

            // Persistent props built sequentially by the characters
            // a) Skate carve tracks fade gradually after Act 1
            val tracksAlpha = when {
                t < 0.20f -> ((t / 0.08f).coerceIn(0f, 1f)) * p
                t < 0.45f -> ((1f - (t - 0.20f) / 0.25f).coerceIn(0f, 1f)) * p
                else -> 0f
            }
            if (tracksAlpha > 0.02f) {
                drawSkateTracks(w, h, tracksAlpha * 0.65f)
            }

            // b) Drilled ice fishing hole (appears as Driller bores in Act 2, stays until reset)
            val holeProgress = ((t - 0.28f) / 0.08f).coerceIn(0f, 1f) * campFadeOut
            if (holeProgress > 0.02f) {
                drawIceFishingHole(holeX, groundY + 1.5.dp.toPx(), unit, holeProgress, p)
            }

            // c) Warm campfire light glow on the ice floor & tent (appears in Act 4)
            val fireProgress = ((t - 0.67f) / 0.06f).coerceIn(0f, 1f) * campFadeOut
            if (fireProgress > 0.02f) {
                val glowFlicker = 0.88f + 0.12f * sin(sheenTick * tau * 4.5f)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFB923C).copy(alpha = 0.34f * fireProgress * p * glowFlicker),
                            Color(0xFFF59E0B).copy(alpha = 0.14f * fireProgress * p),
                            Color.Transparent,
                        ),
                        center = Offset(fireX, groundY + 1.dp.toPx()),
                        radius = 44.dp.toPx(),
                    ),
                    topLeft = Offset(fireX - 44.dp.toPx(), groundY - 14.dp.toPx()),
                    size = Size(88.dp.toPx(), 28.dp.toPx()),
                )
            }

            // d) 3D A-frame expedition tent pitched in Act 3
            val tentBuildProgress = ((t - 0.47f) / 0.08f).coerceIn(0f, 1f) * campFadeOut
            if (tentBuildProgress > 0.02f) {
                draw3DWinterTent(
                    x = tentX,
                    groundY = groundY - 0.5.dp.toPx(),
                    u = unit,
                    buildProgress = tentBuildProgress,
                    glowIntensity = fireProgress,
                    alpha = p * campFadeOut,
                )
            }

            // e) Crackling 3D campfire built in Act 4
            val fireLogsProgress = ((t - 0.65f) / 0.04f).coerceIn(0f, 1f) * campFadeOut
            if (fireLogsProgress > 0.02f) {
                draw3DCampfire(
                    x = fireX,
                    groundY = groundY + 1.dp.toPx(),
                    u = unit,
                    logsProgress = fireLogsProgress,
                    flameProgress = fireProgress,
                    flickerTick = sheenTick * tau * 5.2f,
                    alpha = p * campFadeOut,
                )
            }

            // =====================================================================================
            // SEQUENTIAL ROLE-PLAYING 3D CHARACTERS (ARRIVE -> PLAY ROLE -> WALK AWAY)
            // =====================================================================================

            // --- ACT 1: SKATER (0.00 .. 0.22) ---
            if (t in 0.00f..0.22f) {
                val uAct = (t / 0.22f).coerceIn(0f, 1f)
                val sx = when {
                    uAct < 0.16f -> lerpF(-0.08f, 0.20f, uAct / 0.16f) * w
                    uAct < 0.84f -> {
                        val sPhase = (uAct - 0.16f) / 0.68f
                        w * (0.50f + 0.34f * sin(sPhase * tau * 1.4f - 1.1f))
                    }
                    else -> lerpF(w * 0.72f, w * 1.09f, (uAct - 0.84f) / 0.16f)
                }
                val sy = when {
                    uAct in 0.16f..0.84f -> {
                        val sPhase = (uAct - 0.16f) / 0.68f
                        h * (0.64f + 0.16f * sin(sPhase * tau * 2.8f))
                    }
                    else -> groundY
                }
                val sDir = if (uAct in 0.16f..0.84f) {
                    val sPhase = (uAct - 0.16f) / 0.68f
                    if (cos(sPhase * tau * 1.4f - 1.1f) >= 0f) 1f else -1f
                } else {
                    1f
                }
                drawCarveTrail(sx, sy, sDir, sheenTick * tau, 22.dp.toPx(), p)
                draw3DWinterSkater(
                    footX = sx,
                    footY = sy,
                    u = unit,
                    dir = sDir,
                    hatColor = Color(0xFFDC2626),
                    coatColor = Color(0xFF0284C7),
                    scarfA = Color(0xFFFBBF24),
                    scarfB = Color(0xFFEF4444),
                    stride = fastTick,
                    blink = sin(sheenTick * tau * 1.1f) > 0.94f,
                    alpha = p,
                )
            }

            // --- ACT 2: ICE DRILLER WITH SPINNING 3D AUGER (0.20 .. 0.42) ---
            if (t in 0.20f..0.42f) {
                val uAct = ((t - 0.20f) / 0.22f).coerceIn(0f, 1f)
                val drillerX: Float
                val drillerDir: Float
                val isDrilling: Boolean
                val drillDepth: Float
                when {
                    uAct < 0.26f -> {
                        val wt = smoothStep(uAct / 0.26f)
                        drillerX = lerpF(w * 1.09f, holeX + 3.8f * unit, wt)
                        drillerDir = -1f
                        isDrilling = false
                        drillDepth = 0f
                    }
                    uAct < 0.74f -> {
                        drillerX = holeX + 3.8f * unit
                        drillerDir = -1f
                        isDrilling = true
                        drillDepth = sin(((uAct - 0.26f) / 0.48f) * PI).toFloat().coerceIn(0f, 1f)
                    }
                    else -> {
                        val wt = smoothStep((uAct - 0.74f) / 0.26f)
                        drillerX = lerpF(holeX + 3.8f * unit, w * 1.09f, wt)
                        drillerDir = 1f
                        isDrilling = false
                        drillDepth = 0f
                    }
                }
                draw3DIceDriller(
                    footX = drillerX,
                    footY = groundY,
                    u = unit,
                    facing = drillerDir,
                    isDrilling = isDrilling,
                    drillDepth = drillDepth,
                    walkCycle = fastTick,
                    spinTick = sheenTick * tau * 10f,
                    blink = sin(sheenTick * tau * 0.9f + 1.1f) > 0.95f,
                    alpha = p,
                )
            }

            // --- ACT 3: TENT BUILDER (0.40 .. 0.62) ---
            if (t in 0.40f..0.62f) {
                val uAct = ((t - 0.40f) / 0.22f).coerceIn(0f, 1f)
                val builderX: Float
                val builderDir: Float
                val isBuilding: Boolean
                when {
                    uAct < 0.26f -> {
                        builderX = lerpF(-0.09f * w, tentX + 4.8f * unit, smoothStep(uAct / 0.26f))
                        builderDir = 1f
                        isBuilding = false
                    }
                    uAct < 0.76f -> {
                        builderX = tentX + 4.8f * unit
                        builderDir = -1f
                        isBuilding = true
                    }
                    else -> {
                        builderX = lerpF(tentX + 4.8f * unit, -0.09f * w, smoothStep((uAct - 0.76f) / 0.24f))
                        builderDir = -1f
                        isBuilding = false
                    }
                }
                draw3DCamper(
                    footX = builderX,
                    footY = groundY,
                    u = unit,
                    facing = builderDir,
                    hatColor = Color(0xFF15803D),
                    coatColor = Color(0xFFEA580C),
                    scarfColor = Color(0xFFFEF08A),
                    isWorking = isBuilding,
                    workTool = if (isBuilding) CamperTool.MALLET else CamperTool.PACK,
                    cycle = fastTick,
                    blink = sin(sheenTick * tau * 0.8f + 2.2f) > 0.95f,
                    alpha = p,
                )
            }

            // --- ACT 4: CAMPFIRE MAKER (0.60 .. 0.82) ---
            if (t in 0.60f..0.82f) {
                val uAct = ((t - 0.60f) / 0.22f).coerceIn(0f, 1f)
                val makerX: Float
                val makerDir: Float
                val isTending: Boolean
                when {
                    uAct < 0.26f -> {
                        makerX = lerpF(w * 1.09f, fireX + 4.6f * unit, smoothStep(uAct / 0.26f))
                        makerDir = -1f
                        isTending = false
                    }
                    uAct < 0.74f -> {
                        makerX = fireX + 4.6f * unit
                        makerDir = -1f
                        isTending = true
                    }
                    else -> {
                        makerX = lerpF(fireX + 4.6f * unit, w * 1.09f, smoothStep((uAct - 0.74f) / 0.26f))
                        makerDir = 1f
                        isTending = false
                    }
                }
                draw3DCamper(
                    footX = makerX,
                    footY = groundY,
                    u = unit,
                    facing = makerDir,
                    hatColor = Color(0xFF92400E),
                    coatColor = Color(0xFFBE123C),
                    scarfColor = Color(0xFFFDE68A),
                    isWorking = isTending,
                    workTool = if (isTending) CamperTool.WARM_HANDS else CamperTool.LOGS,
                    cycle = fastTick,
                    blink = sin(sheenTick * tau * 1.0f + 3.0f) > 0.95f,
                    alpha = p,
                )
            }

            // --- ACT 5: ICE FISHERMAN CATCHING A 3D FISH (0.78 .. 0.98) ---
            if (t in 0.78f..0.98f) {
                val uAct = ((t - 0.78f) / 0.20f).coerceIn(0f, 1f)
                val anglerX: Float
                val anglerDir: Float
                val isFishing: Boolean
                val catchPhase: Float
                when {
                    uAct < 0.20f -> {
                        anglerX = lerpF(w * 1.08f, holeX + 4.2f * unit, smoothStep(uAct / 0.20f))
                        anglerDir = -1f
                        isFishing = false
                        catchPhase = 0f
                    }
                    uAct < 0.80f -> {
                        anglerX = holeX + 4.2f * unit
                        anglerDir = -1f
                        isFishing = true
                        val fishU = (uAct - 0.20f) / 0.60f
                        catchPhase = if (fishU > 0.56f) ((fishU - 0.56f) / 0.44f).coerceIn(0f, 1f) else 0f
                    }
                    else -> {
                        anglerX = lerpF(holeX + 4.2f * unit, w * 1.09f, smoothStep((uAct - 0.80f) / 0.20f))
                        anglerDir = 1f
                        isFishing = false
                        catchPhase = 1f
                    }
                }
                draw3DIceFisherman(
                    footX = anglerX,
                    footY = groundY,
                    holeX = holeX,
                    u = unit,
                    facing = anglerDir,
                    isFishing = isFishing,
                    catchPhase = catchPhase,
                    bobberTick = sheenTick * tau * 3.5f,
                    walkCycle = fastTick,
                    blink = sin(sheenTick * tau * 0.9f + 4.1f) > 0.95f,
                    alpha = p * campFadeOut,
                )
            }
        }

        if (shardsAlpha > 0.01f) {
            drawDroppingIceShards(w, h, sheenTick, shardsAlpha)
        }
    }
}

private enum class CamperTool { PACK, MALLET, LOGS, WARM_HANDS }

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)
private fun smoothStep(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

// =================================================================================================
// VOLUMETRIC 3D PROPS (TENT, CAMPFIRE, ICE FISHING HOLE)
// =================================================================================================

private fun DrawScope.drawIceFishingHole(
    x: Float,
    y: Float,
    u: Float,
    progress: Float,
    alpha: Float,
) {
    val rx = 3.2f * u * progress
    val ry = 1.25f * u * progress
    // Packed snow rim around drilled hole
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.90f * alpha), Color(0xFFBAE6FD).copy(alpha = 0.55f * alpha), Color.Transparent),
            center = Offset(x, y),
            radius = rx * 1.48f,
        ),
        topLeft = Offset(x - rx * 1.42f, y - ry * 1.45f),
        size = Size(rx * 2.84f, ry * 2.9f),
    )
    // Deep cold arctic water inside bored hole
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color(0xFF0C4A6E).copy(alpha = 0.95f * alpha), Color(0xFF082F49).copy(alpha = 0.98f * alpha)),
            center = Offset(x, y + 0.3f * u),
            radius = rx.coerceAtLeast(1f),
        ),
        topLeft = Offset(x - rx, y - ry),
        size = Size(rx * 2f, ry * 2f),
    )
    // Water glint arc
    drawArc(
        color = Color(0xFF7DD3FC).copy(alpha = 0.65f * alpha * progress),
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(x - rx * 0.72f, y - ry * 0.62f),
        size = Size(rx * 1.44f, ry * 1.24f),
        style = Stroke(width = (0.55f * u).coerceAtLeast(0.8f), cap = StrokeCap.Round),
    )
}

private fun DrawScope.draw3DWinterTent(
    x: Float,
    groundY: Float,
    u: Float,
    buildProgress: Float,
    glowIntensity: Float,
    alpha: Float,
) {
    val ease = smoothStep(buildProgress)
    val tentW = 10.6f * u
    val tentH = 7.4f * u * ease
    val halfW = tentW * 0.5f

    // Grounded 3D shadow
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color(0xFF0F172A).copy(alpha = 0.36f * alpha * ease), Color.Transparent),
            center = Offset(x, groundY + 0.4f * u),
            radius = halfW * 1.22f,
        ),
        topLeft = Offset(x - halfW * 1.2f, groundY - 0.8f * u),
        size = Size(tentW * 1.2f, 2.5f * u),
    )

    // Back warm canvas wall
    val frontLeft = Offset(x - halfW, groundY)
    val frontRight = Offset(x + halfW * 0.42f, groundY)
    val ridgeFront = Offset(x - halfW * 0.25f, groundY - tentH)
    val backRight = Offset(x + halfW * 1.15f, groundY - 1.1f * u)
    val ridgeBack = Offset(x + halfW * 0.48f, groundY - tentH + 0.7f * u)

    // Shaded side roof panel (catches subtle warm orange campfire bounce!)
    val sideColorA = lerp(Color(0xFFDC2626), Color(0xFFF97316), glowIntensity * 0.35f)
    val sideColorB = lerp(Color(0xFF7F1D1D), Color(0xFFEA580C), glowIntensity * 0.25f)
    val sidePanel = Path().apply {
        moveTo(ridgeFront.x, ridgeFront.y)
        lineTo(ridgeBack.x, ridgeBack.y)
        lineTo(backRight.x, backRight.y)
        lineTo(frontRight.x, frontRight.y)
        close()
    }
    drawPath(
        path = sidePanel,
        brush = Brush.linearGradient(
            colors = listOf(sideColorA.copy(alpha = alpha), sideColorB.copy(alpha = alpha)),
            start = ridgeFront,
            end = backRight,
        ),
    )

    // Crisp sunlit front triangular face
    val frontPanel = Path().apply {
        moveTo(frontLeft.x, frontLeft.y)
        lineTo(ridgeFront.x, ridgeFront.y)
        lineTo(frontRight.x, frontRight.y)
        close()
    }
    drawPath(
        path = frontPanel,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFEF4444).copy(alpha = alpha), Color(0xFF991B1B).copy(alpha = alpha)),
            startY = ridgeFront.y,
            endY = groundY,
        ),
    )

    // Glowing lantern-lit zipped doorway
    if (ease > 0.45f) {
        val doorPath = Path().apply {
            moveTo(ridgeFront.x - 1.4f * u, groundY)
            lineTo(ridgeFront.x, groundY - tentH * 0.62f)
            lineTo(ridgeFront.x + 1.4f * u, groundY)
            close()
        }
        drawPath(
            path = doorPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFEF08A).copy(alpha = alpha * ease), Color(0xFFD97706).copy(alpha = alpha * ease)),
                startY = groundY - tentH * 0.62f,
                endY = groundY,
            ),
        )
    }

    // Light snow dusting along roof ridge
    if (ease > 0.55f) {
        drawLine(
            color = Color.White.copy(alpha = 0.88f * alpha),
            start = ridgeFront,
            end = ridgeBack,
            strokeWidth = (1.1f * u).coerceAtLeast(1.2f),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.draw3DCampfire(
    x: Float,
    groundY: Float,
    u: Float,
    logsProgress: Float,
    flameProgress: Float,
    flickerTick: Float,
    alpha: Float,
) {
    // Stone ring
    for (i in 0..4) {
        val sx = x + (i - 2) * 1.45f * u
        val sy = groundY + (if (i % 2 == 0) 0.35f else -0.1f) * u
        draw3DSphere(Offset(sx, sy), 0.72f * u * logsProgress, Color(0xFF64748B), alpha)
    }
    // Criss-cross logs
    rotate(degrees = 18f, pivot = Offset(x, groundY - 0.5f * u)) {
        draw3DCapsule(
            Offset(x - 2.6f * u, groundY - 0.9f * u),
            Size(5.2f * u * logsProgress, 0.95f * u),
            0.4f * u,
            Color(0xFF78350F),
            alpha,
        )
    }
    rotate(degrees = -18f, pivot = Offset(x, groundY - 0.5f * u)) {
        draw3DCapsule(
            Offset(x - 2.6f * u, groundY - 0.9f * u),
            Size(5.2f * u * logsProgress, 0.95f * u),
            0.4f * u,
            Color(0xFF92400E),
            alpha,
        )
    }
    // Animated layered flames + rising embers
    if (flameProgress > 0.02f) {
        val sway = sin(flickerTick) * 0.55f * u
        val fh = (4.6f + 0.85f * sin(flickerTick * 1.7f)) * u * flameProgress
        val outerFlame = Path().apply {
            moveTo(x - 1.8f * u, groundY - 0.5f * u)
            cubicTo(x - 2.4f * u, groundY - fh * 0.55f, x + sway - 0.4f * u, groundY - fh, x + sway, groundY - fh * 1.15f)
            cubicTo(x + sway + 0.8f * u, groundY - fh * 0.9f, x + 2.4f * u, groundY - fh * 0.5f, x + 1.8f * u, groundY - 0.5f * u)
            close()
        }
        drawPath(
            path = outerFlame,
            brush = Brush.verticalGradient(
                listOf(Color(0xFFF97316).copy(alpha = alpha), Color(0xFFEA580C).copy(alpha = alpha)),
                startY = groundY - fh * 1.15f,
                endY = groundY,
            ),
        )
        val innerH = fh * 0.65f
        val innerFlame = Path().apply {
            moveTo(x - 0.95f * u, groundY - 0.6f * u)
            cubicTo(x - 1.1f * u, groundY - innerH * 0.6f, x + sway * 0.6f, groundY - innerH, x + sway * 0.6f, groundY - innerH * 1.1f)
            cubicTo(x + sway * 0.6f + 0.6f * u, groundY - innerH * 0.7f, x + 1.0f * u, groundY - innerH * 0.5f, x + 0.95f * u, groundY - 0.6f * u)
            close()
        }
        drawPath(
            path = innerFlame,
            brush = Brush.verticalGradient(
                listOf(Color(0xFFFFFFFF).copy(alpha = alpha), Color(0xFFFDE047).copy(alpha = alpha)),
                startY = groundY - innerH * 1.1f,
                endY = groundY,
            ),
        )
        // Floating embers
        for (e in 0..2) {
            val ep = ((flickerTick * 0.16f + e * 0.33f) % 1f)
            drawCircle(
                color = Color(0xFFFDE047).copy(alpha = (1f - ep) * alpha * flameProgress),
                radius = 0.35f * u,
                center = Offset(x + sin(flickerTick + e * 2.1f) * 1.6f * u, groundY - fh - ep * 5.5f * u),
            )
        }
    }
}

// =================================================================================================
// VOLUMETRIC 3D CHARACTER PRIMITIVES
// =================================================================================================

private fun DrawScope.draw3DSphere(center: Offset, radius: Float, color: Color, alpha: Float) {
    if (radius <= 0f) return
    val light = lerp(color, Color.White, 0.50f).copy(alpha = alpha)
    val mid = color.copy(alpha = alpha)
    val dark = lerp(color, Color(0xFF0F172A), 0.42f).copy(alpha = alpha)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(light, mid, dark),
            center = Offset(center.x - radius * 0.32f, center.y - radius * 0.32f),
            radius = radius * 1.38f,
        ),
        radius = radius,
        center = center,
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.36f * alpha),
        radius = radius * 0.24f,
        center = Offset(center.x - radius * 0.32f, center.y - radius * 0.34f),
    )
}

private fun DrawScope.draw3DCapsule(topLeft: Offset, size: Size, corner: Float, color: Color, alpha: Float) {
    if (size.width <= 0f || size.height <= 0f) return
    val light = lerp(color, Color.White, 0.36f).copy(alpha = alpha)
    val mid = color.copy(alpha = alpha)
    val dark = lerp(color, Color(0xFF0F172A), 0.40f).copy(alpha = alpha)
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(light, mid, dark),
            start = topLeft,
            end = Offset(topLeft.x + size.width, topLeft.y + size.height),
        ),
        topLeft = topLeft,
        size = size,
        cornerRadius = CornerRadius(corner, corner),
    )
}

private fun DrawScope.drawFloorShadow(x: Float, y: Float, u: Float, alpha: Float, scale: Float = 1f) {
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color(0xFF0F172A).copy(alpha = 0.34f * alpha), Color.Transparent),
            center = Offset(x, y + 0.1f * u),
            radius = 2.8f * u * scale,
        ),
        topLeft = Offset(x - 2.8f * u * scale, y - 0.6f * u),
        size = Size(5.6f * u * scale, 1.4f * u),
    )
}

private fun DrawScope.draw3DFaceAndHat(
    cx: Float,
    headCy: Float,
    u: Float,
    dir: Float,
    hatColor: Color,
    blink: Boolean,
    alpha: Float,
) {
    draw3DSphere(Offset(cx, headCy), 1.65f * u, Color(0xFFFFD8B4), alpha)
    drawCircle(
        color = Color(0xFFF43F5E).copy(alpha = 0.38f * alpha),
        radius = 0.36f * u,
        center = Offset(cx + dir * 0.35f * u, headCy + 0.45f * u),
    )
    val eyeX = cx + dir * 0.62f * u
    val eyeY = headCy - 0.08f * u
    if (!blink) {
        drawCircle(Color(0xFF0F172A).copy(alpha = alpha), 0.30f * u, Offset(eyeX, eyeY))
        drawCircle(Color.White.copy(alpha = 0.90f * alpha), 0.10f * u, Offset(eyeX - 0.09f * u, eyeY - 0.09f * u))
    } else {
        drawLine(Color(0xFF0F172A).copy(alpha = alpha), Offset(eyeX - 0.25f * u, eyeY), Offset(eyeX + 0.25f * u, eyeY), strokeWidth = 0.20f * u, cap = StrokeCap.Round)
    }
    draw3DCapsule(Offset(cx - 1.72f * u, headCy - 1.78f * u), Size(3.44f * u, 1.32f * u), 0.65f * u, hatColor, alpha)
    draw3DCapsule(Offset(cx - 1.88f * u, headCy - 0.94f * u), Size(3.76f * u, 0.72f * u), 0.36f * u, Color(0xFFF8FAFC), alpha)
    draw3DSphere(Offset(cx - dir * 0.55f * u, headCy - 2.08f * u), 0.62f * u, Color.White, alpha)
}

private fun DrawScope.draw3DWinterSkater(
    footX: Float, footY: Float, u: Float, dir: Float,
    hatColor: Color, coatColor: Color, scarfA: Color, scarfB: Color,
    stride: Float, blink: Boolean, alpha: Float,
) {
    val bob = abs(sin(stride * 2.0 * PI)).toFloat() * 0.55f * u
    val legSwing = sin(stride * 2.0 * PI).toFloat() * 1.15f * u
    val bodyCy = footY - 3.6f * u - bob
    drawFloorShadow(footX, footY, u, alpha)
    draw3DCapsule(Offset(footX - 0.55f * u - legSwing * 0.5f, bodyCy + 1.0f * u), Size(1.05f * u, 1.85f * u), 0.45f * u, Color(0xFF1E293B), alpha)
    draw3DCapsule(Offset(footX - 0.9f * u - legSwing * 0.5f, footY - 0.42f * u), Size(1.9f * u, 0.42f * u), 0.2f * u, Color(0xFFE2E8F0), alpha)
    draw3DCapsule(Offset(footX - 1.65f * u, bodyCy - 1.15f * u), Size(3.3f * u, 2.55f * u), 1.15f * u, coatColor, alpha)
    draw3DCapsule(Offset(footX - 0.45f * u + legSwing * 0.6f, bodyCy + 1.0f * u), Size(1.05f * u, 1.85f * u), 0.45f * u, Color(0xFF334155), alpha)
    draw3DCapsule(Offset(footX - 0.7f * u + legSwing * 0.6f, footY - 0.42f * u), Size(1.95f * u, 0.44f * u), 0.2f * u, Color.White, alpha)
    val tailWave = sin(stride * 2.0 * PI).toFloat() * 0.35f * u
    draw3DCapsule(Offset(if (dir > 0f) footX - 3.25f * u else footX + 1.25f * u, bodyCy - 1.35f * u + tailWave), Size(2.0f * u, 0.72f * u), 0.36f * u, scarfB, alpha)
    draw3DCapsule(Offset(footX - 1.55f * u, bodyCy - 1.55f * u), Size(3.1f * u, 0.82f * u), 0.4f * u, scarfA, alpha)
    draw3DSphere(Offset(footX + dir * 1.55f * u + legSwing * 0.35f, bodyCy - 0.1f * u), 0.56f * u, Color(0xFFFACC15), alpha)
    draw3DFaceAndHat(footX, bodyCy - 2.95f * u, u, dir, hatColor, blink, alpha)
}

private fun DrawScope.draw3DIceDriller(
    footX: Float, footY: Float, u: Float, facing: Float,
    isDrilling: Boolean, drillDepth: Float, walkCycle: Float, spinTick: Float,
    blink: Boolean, alpha: Float,
) {
    val jitter = if (isDrilling) sin(spinTick * 1.8f) * 0.28f * u else 0f
    val bob = if (isDrilling) drillDepth * 0.45f * u else abs(sin(walkCycle * 2.0 * PI)).toFloat() * 0.5f * u
    val leg = if (isDrilling) 0f else sin(walkCycle * 2.0 * PI).toFloat() * 0.85f * u
    val bodyCy = footY - 3.6f * u - bob + jitter
    drawFloorShadow(footX, footY, u, alpha)
    draw3DCapsule(Offset(footX - 1.2f * u + leg, footY - 1.55f * u), Size(1.08f * u, 1.55f * u), 0.46f * u, Color(0xFF4E342E), alpha)
    draw3DCapsule(Offset(footX + 0.12f * u - leg, footY - 1.55f * u), Size(1.08f * u, 1.55f * u), 0.46f * u, Color(0xFF3E2723), alpha)
    // Bright construction yellow winter parka
    draw3DCapsule(Offset(footX - 1.62f * u, bodyCy - 1.15f * u), Size(3.24f * u, 2.5f * u), 1.1f * u, Color(0xFFF59E0B), alpha)
    draw3DCapsule(Offset(footX - 1.52f * u, bodyCy - 1.52f * u), Size(3.04f * u, 0.72f * u), 0.35f * u, Color(0xFF1E293B), alpha)

    // 3D motorized ice auger / drill
    val drillX = footX + facing * 3.1f * u + jitter
    val drillTopY = bodyCy - 0.9f * u + drillDepth * 1.4f * u
    // Powerhead engine box
    draw3DCapsule(Offset(drillX - 1.25f * u, drillTopY - 1.1f * u), Size(2.5f * u, 1.35f * u), 0.4f * u, Color(0xFFDC2626), alpha)
    // Handlebar & mitten holding it
    drawLine(Color(0xFF0F172A).copy(alpha = alpha), Offset(drillX - 1.45f * u, drillTopY - 0.85f * u), Offset(drillX + 1.45f * u, drillTopY - 0.85f * u), strokeWidth = 0.42f * u, cap = StrokeCap.Round)
    draw3DSphere(Offset(footX + facing * 1.85f * u, drillTopY - 0.65f * u), 0.56f * u, Color(0xFF1E293B), alpha)
    // Steel spiral drill shaft
    val shaftBottomY = (footY + 0.55f * u).coerceAtLeast(drillTopY + 1.5f * u)
    drawLine(Color(0xFFE2E8F0).copy(alpha = alpha), Offset(drillX, drillTopY + 0.25f * u), Offset(drillX, shaftBottomY), strokeWidth = 0.62f * u, cap = StrokeCap.Round)
    // Spinning auger flute marks
    val flutes = 4
    for (f in 0 until flutes) {
        val fy = drillTopY + 0.7f * u + ((f / flutes.toFloat() + (if (isDrilling) (spinTick % 1f) * 0.25f else 0f)) * (shaftBottomY - drillTopY - 0.7f * u))
        if (fy < shaftBottomY) {
            drawLine(Color(0xFF334155).copy(alpha = alpha), Offset(drillX - 0.75f * u, fy), Offset(drillX + 0.75f * u, fy + 0.35f * u), strokeWidth = 0.34f * u, cap = StrokeCap.Round)
        }
    }
    // Spraying flying ice shavings while drilling!
    if (isDrilling) {
        for (i in 0..4) {
            val sp = ((spinTick * 0.28f + i * 0.2f) % 1f)
            val cx = drillX + (if (i % 2 == 0) -1f else 1f) * (0.9f + sp * 3.1f) * u
            val cy = footY - sp * 3.4f * u
            draw3DSphere(Offset(cx, cy), (0.42f * (1f - sp * 0.4f)) * u, if (i % 2 == 0) Color.White else Color(0xFFBAE6FD), alpha * (1f - sp))
        }
    }
    draw3DFaceAndHat(footX, bodyCy - 2.9f * u, u, facing, Color(0xFF0284C7), blink, alpha)
}

private fun DrawScope.draw3DCamper(
    footX: Float, footY: Float, u: Float, facing: Float,
    hatColor: Color, coatColor: Color, scarfColor: Color,
    isWorking: Boolean, workTool: CamperTool, cycle: Float,
    blink: Boolean, alpha: Float,
) {
    val bob = if (isWorking) 0f else abs(sin(cycle * 2.0 * PI)).toFloat() * 0.5f * u
    val leg = if (isWorking) 0f else sin(cycle * 2.0 * PI).toFloat() * 0.85f * u
    val bodyCy = footY - 3.6f * u - bob
    drawFloorShadow(footX, footY, u, alpha)
    draw3DCapsule(Offset(footX - 1.2f * u + leg, footY - 1.55f * u), Size(1.08f * u, 1.55f * u), 0.46f * u, Color(0xFF3E2723), alpha)
    draw3DCapsule(Offset(footX + 0.12f * u - leg, footY - 1.55f * u), Size(1.08f * u, 1.55f * u), 0.46f * u, Color(0xFF4E342E), alpha)

    if (workTool == CamperTool.PACK) {
        // Rolled tent bundle carried on back
        draw3DCapsule(Offset(footX - facing * 2.3f * u, bodyCy - 1.4f * u), Size(1.4f * u, 2.5f * u), 0.5f * u, Color(0xFFDC2626), alpha)
    }

    draw3DCapsule(Offset(footX - 1.6f * u, bodyCy - 1.15f * u), Size(3.2f * u, 2.5f * u), 1.1f * u, coatColor, alpha)
    draw3DCapsule(Offset(footX - 1.5f * u, bodyCy - 1.52f * u), Size(3.0f * u, 0.74f * u), 0.36f * u, scarfColor, alpha)

    when (workTool) {
        CamperTool.MALLET -> {
            val swing = sin(cycle * 2.0 * PI).toFloat() * 0.9f * u
            val handPos = Offset(footX + facing * 1.9f * u, bodyCy - 0.5f * u + swing)
            draw3DSphere(handPos, 0.55f * u, Color(0xFFFACC15), alpha)
            draw3DCapsule(Offset(handPos.x - 0.25f * u, handPos.y - 1.6f * u), Size(0.5f * u, 1.8f * u), 0.2f * u, Color(0xFF78350F), alpha)
            draw3DCapsule(Offset(handPos.x - 0.85f * u, handPos.y - 1.85f * u), Size(1.7f * u, 0.72f * u), 0.25f * u, Color(0xFF64748B), alpha)
        }
        CamperTool.LOGS -> {
            draw3DCapsule(Offset(footX + facing * 0.9f * u, bodyCy - 0.1f * u), Size(2.2f * u, 0.9f * u), 0.35f * u, Color(0xFF78350F), alpha)
            draw3DSphere(Offset(footX + facing * 1.6f * u, bodyCy + 0.35f * u), 0.52f * u, Color(0xFFFACC15), alpha)
        }
        CamperTool.WARM_HANDS -> {
            val reach = sin(cycle * 2.0 * PI).toFloat() * 0.25f * u
            draw3DSphere(Offset(footX + facing * 2.0f * u, bodyCy - 0.2f * u + reach), 0.56f * u, Color(0xFFFACC15), alpha)
        }
        else -> {
            draw3DSphere(Offset(footX + facing * 1.45f * u, bodyCy - 0.1f * u), 0.54f * u, Color(0xFFFACC15), alpha)
        }
    }

    draw3DFaceAndHat(footX, bodyCy - 2.9f * u, u, facing, hatColor, blink, alpha)
}

private fun DrawScope.draw3DIceFisherman(
    footX: Float, footY: Float, holeX: Float, u: Float, facing: Float,
    isFishing: Boolean, catchPhase: Float, bobberTick: Float, walkCycle: Float,
    blink: Boolean, alpha: Float,
) {
    val bodyShift = if (isFishing) 0.95f * u else 0f
    val hop = if (catchPhase > 0.35f && isFishing) abs(sin(catchPhase * PI * 3.0)).toFloat() * 0.85f * u else 0f
    val bob = if (isFishing) hop else abs(sin(walkCycle * 2.0 * PI)).toFloat() * 0.5f * u
    val leg = if (isFishing) 0f else sin(walkCycle * 2.0 * PI).toFloat() * 0.85f * u
    val bodyCy = footY - 3.6f * u + bodyShift - bob
    drawFloorShadow(footX, footY, u, alpha)

    if (isFishing) {
        // Tiny wooden fishing stool crate
        draw3DCapsule(Offset(footX - 1.3f * u, footY - 1.85f * u), Size(2.6f * u, 1.85f * u), 0.32f * u, Color(0xFF92400E), alpha)
    } else {
        draw3DCapsule(Offset(footX - 1.2f * u + leg, footY - 1.55f * u), Size(1.08f * u, 1.55f * u), 0.46f * u, Color(0xFF334155), alpha)
        draw3DCapsule(Offset(footX + 0.12f * u - leg, footY - 1.55f * u), Size(1.08f * u, 1.55f * u), 0.46f * u, Color(0xFF1E293B), alpha)
    }

    draw3DCapsule(Offset(footX - 1.6f * u, bodyCy - 1.15f * u), Size(3.2f * u, 2.5f * u), 1.1f * u, Color(0xFF0F766E), alpha)
    draw3DCapsule(Offset(footX - 1.5f * u, bodyCy - 1.52f * u), Size(3.0f * u, 0.74f * u), 0.36f * u, Color(0xFFFDE68A), alpha)

    val handPos = Offset(footX + facing * 1.8f * u, bodyCy - 0.15f * u)
    draw3DSphere(handPos, 0.56f * u, Color(0xFFFACC15), alpha)

    // 3D curved fishing rod
    val rodLift = if (catchPhase > 0.05f) catchPhase * 2.2f * u else 0f
    val tipPos = if (isFishing) {
        Offset(holeX, bodyCy - 2.6f * u - rodLift + sin(bobberTick) * 0.25f * u)
    } else {
        Offset(footX + facing * 3.8f * u, bodyCy - 3.6f * u)
    }
    val rodPath = Path().apply {
        moveTo(handPos.x, handPos.y)
        quadraticTo(
            (handPos.x + tipPos.x) * 0.5f,
            minOf(handPos.y, tipPos.y) - 1.4f * u,
            tipPos.x,
            tipPos.y,
        )
    }
    drawPath(rodPath, Color(0xFF78350F).copy(alpha = alpha), style = Stroke(width = 0.45f * u, cap = StrokeCap.Round))

    if (isFishing) {
        // Fishing line plunging into the dark ice hole (or pulling up a 3D silver fish!)
        val fishY = if (catchPhase > 0.05f) {
            lerpF(footY - 0.2f * u, tipPos.y + 1.8f * u, smoothStep(catchPhase))
        } else {
            footY + 0.6f * u + sin(bobberTick) * 0.35f * u
        }
        drawLine(Color.White.copy(alpha = 0.78f * alpha), tipPos, Offset(holeX, fishY), strokeWidth = 0.22f * u)

        if (catchPhase > 0.05f) {
            // Shimmering 3D caught fish wriggling on the hook!
            val fishAngle = sin(bobberTick * 2.8f) * 18f
            rotate(degrees = fishAngle, pivot = Offset(holeX, fishY)) {
                drawOval(
                    brush = Brush.verticalGradient(listOf(Color(0xFFE0F2FE).copy(alpha = alpha), Color(0xFF38BDF8).copy(alpha = alpha), Color(0xFF0369A1).copy(alpha = alpha))),
                    topLeft = Offset(holeX - 1.45f * u, fishY - 0.72f * u),
                    size = Size(2.9f * u, 1.44f * u),
                )
                val tail = Path().apply {
                    moveTo(holeX + 1.35f * u, fishY)
                    lineTo(holeX + 2.2f * u, fishY - 0.75f * u)
                    lineTo(holeX + 2.2f * u, fishY + 0.75f * u)
                    close()
                }
                drawPath(tail, Color(0xFF0284C7).copy(alpha = alpha))
                drawCircle(Color(0xFF0F172A).copy(alpha = alpha), 0.22f * u, Offset(holeX - 0.72f * u, fishY - 0.15f * u))
            }
        } else {
            // Floating red & white bobber
            draw3DSphere(Offset(holeX, footY + 0.55f * u + sin(bobberTick) * 0.3f * u), 0.45f * u, Color(0xFFEF4444), alpha)
        }
    }

    draw3DFaceAndHat(footX, bodyCy - 2.9f * u, u, facing, Color(0xFF1D4ED8), blink, alpha)
}

// =================================================================================================
// ICE SHELL TEXTURES, SNOW DRIFTS, ICICLES & DROPPING SHARDS
// =================================================================================================

private fun DrawScope.drawIceFacets(w: Float, h: Float, p: Float) {
    val facet1 = Path().apply {
        moveTo(w * 0.04f, h * 0.16f); lineTo(w * 0.19f, h * 0.05f); lineTo(w * 0.12f, h * 0.68f); close()
    }
    drawPath(facet1, color = Color.White.copy(alpha = 0.22f * p))
    val facet2 = Path().apply {
        moveTo(w * 0.44f, h * 0.06f); lineTo(w * 0.64f, h * 0.12f); lineTo(w * 0.50f, h * 0.88f); close()
    }
    drawPath(facet2, color = Color(0xFFBAE6FD).copy(alpha = 0.16f * p))
    val facet3 = Path().apply {
        moveTo(w * 0.78f, h * 0.18f); lineTo(w * 0.95f, h * 0.44f); lineTo(w * 0.82f, h * 0.92f); close()
    }
    drawPath(facet3, color = Color.White.copy(alpha = 0.15f * p))
}

private fun DrawScope.drawRealisticIceCracks(w: Float, h: Float, alpha: Float) {
    val shadowColor = Color(0xFF1E3A8A).copy(alpha = 0.38f * alpha)
    val rimColor = Color.White.copy(alpha = 0.76f * alpha)
    val mainW = 1.2.dp.toPx()
    val shift = Offset(0.85.dp.toPx(), 0.85.dp.toPx())
    val cracks = listOf(
        listOf(Offset(w * 0.11f, 2.dp.toPx()), Offset(w * 0.15f, h * 0.32f), Offset(w * 0.12f, h * 0.58f), Offset(w * 0.17f, h * 0.86f)),
        listOf(Offset(w * 0.86f, h - 2.dp.toPx()), Offset(w * 0.81f, h * 0.58f), Offset(w * 0.85f, h * 0.28f), Offset(w * 0.79f, h * 0.08f)),
    )
    cracks.forEach { pts ->
        for (i in 0 until pts.size - 1) {
            drawLine(shadowColor, pts[i] + shift, pts[i + 1] + shift, strokeWidth = mainW * 1.25f, cap = StrokeCap.Round)
            drawLine(rimColor, pts[i], pts[i + 1], strokeWidth = mainW, cap = StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawSnowDrifts(w: Float, p: Float) {
    val crest = Path().apply {
        moveTo(16.dp.toPx(), 2.dp.toPx())
        quadraticTo(w * 0.22f, -6.5.dp.toPx(), w * 0.40f, 0.5.dp.toPx())
        quadraticTo(w * 0.58f, -7.5.dp.toPx(), w * 0.75f, 0.5.dp.toPx())
        quadraticTo(w * 0.89f, -5.5.dp.toPx(), w - 16.dp.toPx(), 3.dp.toPx())
        lineTo(w - 20.dp.toPx(), 7.dp.toPx())
        lineTo(20.dp.toPx(), 7.dp.toPx())
        close()
    }
    drawPath(
        path = crest,
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.96f * p), Color(0xFFD9F3FF).copy(alpha = 0.86f * p)),
            startY = -7.5.dp.toPx(),
            endY = 7.dp.toPx(),
        ),
    )
}

private fun DrawScope.drawMultiFacetIcicles(w: Float, h: Float, p: Float, animTick: Float, tau: Float) {
    val count = 15
    for (i in 0 until count) {
        val ix = w * (0.07f + (i.toFloat() / (count - 1)) * 0.86f)
        val ilen = (6.5f + ((i * 11) % 6) * 2.9f).dp.toPx() * p
        val ihalf = (2.3f + (i % 3) * 0.9f).dp.toPx()
        val topY = h - 1.5.dp.toPx()
        val tipY = h + ilen

        val left = Path().apply { moveTo(ix - ihalf, topY); lineTo(ix, topY); lineTo(ix, tipY); close() }
        drawPath(left, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.94f * p), Color(0xFFBAE6FD).copy(alpha = 0.82f * p)), topY, tipY))
        val right = Path().apply { moveTo(ix, topY); lineTo(ix + ihalf, topY); lineTo(ix, tipY); close() }
        drawPath(right, Brush.verticalGradient(listOf(Color(0xFF60A5FA).copy(alpha = 0.80f * p), Color(0xFF1E40AF).copy(alpha = 0.70f * p)), topY, tipY))
        val bead = 0.55f + 0.45f * sin(animTick * tau * 2f + i * 1.1f)
        drawCircle(Color.White.copy(alpha = 0.78f * p * bead), 1.15.dp.toPx(), Offset(ix, tipY))
    }
}

private fun DrawScope.drawSkateTracks(w: Float, h: Float, alpha: Float) {
    val scarColor = Color.White.copy(alpha = 0.52f * alpha)
    val pts = 24
    var prev = Offset(w * 0.50f, h * 0.64f)
    for (i in 1..pts) {
        val a = (i.toFloat() / pts) * (2.0 * PI).toFloat()
        val cur = Offset(w * (0.50f + 0.34f * sin(a)), h * (0.64f + 0.16f * sin(a * 2f)))
        if (i % 2 == 0) drawLine(scarColor, prev, cur, strokeWidth = 1.05.dp.toPx(), cap = StrokeCap.Round)
        prev = cur
    }
}

private fun DrawScope.drawCarveTrail(headX: Float, headY: Float, dir: Float, tick: Float, trailLen: Float, alpha: Float) {
    val startX = headX - dir * trailLen
    val startY = headY + sin(tick * 2f) * 1.8.dp.toPx()
    drawLine(
        brush = Brush.linearGradient(
            listOf(Color.Transparent, Color.White.copy(alpha = 0.78f * alpha)),
            start = Offset(startX, startY - 1.dp.toPx()),
            end = Offset(headX, headY - 1.dp.toPx()),
        ),
        start = Offset(startX, startY - 1.dp.toPx()),
        end = Offset(headX, headY - 1.dp.toPx()),
        strokeWidth = 1.3.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawDroppingIceShards(w: Float, h: Float, animTick: Float, shardsAlpha: Float) {
    val count = 13
    for (i in 0 until count) {
        val speed = 1.05f + (i % 4) * 0.28f
        val progress = (animTick * speed * 2.1f + i * 0.11f) % 1f
        val startX = w * (0.07f + (i.toFloat() / (count - 1)) * 0.86f)
        val x = startX + sin(progress * PI.toFloat() * 2f + i) * 4.dp.toPx()
        val fallY = h + progress * progress * 80.dp.toPx()
        val a = ((1f - progress * progress) * 0.94f * shardsAlpha).coerceIn(0f, 1f)
        val spin = (if (i % 2 == 0) 1f else -1f) * progress * 145f
        val sw = (2.7f + (i % 3) * 0.85f).dp.toPx()
        val sh = (9.2f + (i % 4) * 2.6f).dp.toPx()
        rotate(degrees = spin, pivot = Offset(x, fallY)) {
            val left = Path().apply { moveTo(x, fallY - sh * 0.58f); lineTo(x + sw * 0.12f, fallY + sh * 0.68f); lineTo(x - sw * 0.85f, fallY + sh * 0.04f); close() }
            val right = Path().apply { moveTo(x, fallY - sh * 0.58f); lineTo(x + sw, fallY - sh * 0.08f); lineTo(x + sw * 0.12f, fallY + sh * 0.68f); close() }
            drawPath(left, Color.White.copy(alpha = a))
            drawPath(right, Color(0xFF3B82F6).copy(alpha = a * 0.82f))
        }
    }
}
