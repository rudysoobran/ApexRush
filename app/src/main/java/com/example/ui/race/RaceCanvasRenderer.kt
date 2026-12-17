package com.example.ui.race

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.engine.RacePhysicsEngine
import com.example.engine.RaceState
import com.example.model.LiveryPalette
import com.example.model.TrackSpec
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingCrimson
import com.example.ui.theme.TrackEmerald
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 60fps pseudo-3D horizon road, combat projectiles, target-lock reticle & supercar chase renderer.
 */
@Composable
fun RaceCanvas(
    state: RaceState,
    track: TrackSpec,
    playerLivery: LiveryPalette,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val palette = track.palette

        val shakeX = if (state.cameraShake > 0.02f) {
            sin(state.totalRaceTimeMs * 0.17f) * 8f * state.cameraShake
        } else 0f
        val shakeY = if (state.cameraShake > 0.02f) {
            cos(state.totalRaceTimeMs * 0.23f) * 6f * state.cameraShake
        } else 0f

        val horizonY = h * 0.35f + shakeY

        // 1. Sky & Horizon Backdrop
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(palette.skyTop, palette.skyBottom),
                startY = 0f,
                endY = horizonY
            ),
            topLeft = Offset.Zero,
            size = Size(w, horizonY + 8f)
        )

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, palette.horizonGlow.copy(alpha = 0.28f)),
                startY = horizonY * 0.55f,
                endY = horizonY
            ),
            topLeft = Offset(0f, horizonY * 0.55f),
            size = Size(w, horizonY * 0.45f)
        )

        drawHorizonSilhouette(
            trackId = track.id,
            w = w,
            horizonY = horizonY,
            scrollX = state.horizonScrollX,
            glowColor = palette.horizonGlow
        )

        // 2. Perspective Road Slices
        val slices = 54
        val maxLookMeters = 190f
        val roadH = h - horizonY
        val baseHalfRoadNear = w * 0.49f
        val baseHalfRoadFar = w * 0.045f

        var curveAccumX = 0f
        var curveVel = 0f

        val sliceY = FloatArray(slices + 1)
        val sliceCenterX = FloatArray(slices + 1)
        val sliceHalfW = FloatArray(slices + 1)
        val cameraOffsetX = -state.playerLaneOffset * baseHalfRoadNear * 0.55f

        for (i in 0..slices) {
            val t = i.toFloat() / slices
            val perspective = (1f - t) * (1f - t * 0.52f)
            val y = horizonY + roadH * perspective
            val worldDist = state.playerDistanceMeters + t * maxLookMeters
            val sample = RacePhysicsEngine.sampleTrack(track, worldDist)

            curveVel += sample.smoothCurvature * (0.015f + t * 0.025f) * w * 0.085f
            curveAccumX += curveVel * 0.55f

            val halfW = baseHalfRoadFar + (baseHalfRoadNear - baseHalfRoadFar) * perspective
            val center = w * 0.5f + shakeX + cameraOffsetX * perspective + curveAccumX * (t * 0.9f)

            sliceY[i] = y
            sliceCenterX[i] = center
            sliceHalfW[i] = halfW
        }

        fun projectPoint(relDist: Float, laneOffset: Float): Triple<Float, Float, Float> {
            val t = (relDist / maxLookMeters).coerceIn(0f, 1f)
            val idxF = t * slices
            val idx0 = idxF.toInt().coerceIn(0, slices - 1)
            val frac = idxF - idx0
            val y = sliceY[idx0] + (sliceY[idx0 + 1] - sliceY[idx0]) * frac
            val cx = sliceCenterX[idx0] + (sliceCenterX[idx0 + 1] - sliceCenterX[idx0]) * frac
            val hw = sliceHalfW[idx0] + (sliceHalfW[idx0 + 1] - sliceHalfW[idx0]) * frac
            return Triple(cx + laneOffset * hw * 0.86f, y, hw)
        }

        // Draw strips from horizon down to camera
        for (i in (slices - 1) downTo 0) {
            val yTop = sliceY[i + 1]
            val yBot = sliceY[i]
            val cxTop = sliceCenterX[i + 1]
            val cxBot = sliceCenterX[i]
            val hwTop = sliceHalfW[i + 1]
            val hwBot = sliceHalfW[i]

            val t = i.toFloat() / slices
            val worldDist = state.playerDistanceMeters + t * maxLookMeters
            val stripeIndex = ((worldDist / 12f).toInt()) and 1
            val isAlt = stripeIndex == 1
            val sample = RacePhysicsEngine.sampleTrack(track, worldDist)

            drawRect(
                color = if (isAlt) palette.groundStripe else palette.groundOuter,
                topLeft = Offset(0f, yTop - 1f),
                size = Size(w, (yBot - yTop) + 2f)
            )

            val curbTop = hwTop * 1.13f
            val curbBot = hwBot * 1.13f
            drawQuad(
                x1 = cxTop - curbTop, y1 = yTop,
                x2 = cxTop + curbTop, y2 = yTop,
                x3 = cxBot + curbBot, y3 = yBot,
                x4 = cxBot - curbBot, y4 = yBot,
                color = if (isAlt) palette.curbPrimary else palette.curbSecondary
            )

            drawQuad(
                x1 = cxTop - hwTop, y1 = yTop,
                x2 = cxTop + hwTop, y2 = yTop,
                x3 = cxBot + hwBot, y3 = yBot,
                x4 = cxBot - hwBot, y4 = yBot,
                color = if (isAlt) palette.roadStripe else palette.roadAsphalt
            )

            val lapWrapped = worldDist % track.totalLapMeters
            if (lapWrapped < 10f) {
                drawQuad(
                    x1 = cxTop - hwTop, y1 = yTop,
                    x2 = cxTop + hwTop, y2 = yTop,
                    x3 = cxBot + hwBot, y3 = yBot,
                    x4 = cxBot - hwBot, y4 = yBot,
                    color = if (isAlt) Color.White else Color(0xFF101319)
                )
            }

            if (!isAlt) {
                val markWTop = (hwTop * 0.032f).coerceAtLeast(1.5f)
                val markWBot = (hwBot * 0.032f).coerceAtLeast(2f)
                for (laneFactor in listOf(-0.34f, 0.34f)) {
                    drawQuad(
                        x1 = cxTop + hwTop * laneFactor - markWTop, y1 = yTop,
                        x2 = cxTop + hwTop * laneFactor + markWTop, y2 = yTop,
                        x3 = cxBot + hwBot * laneFactor + markWBot, y3 = yBot,
                        x4 = cxBot + hwBot * laneFactor - markWBot, y4 = yBot,
                        color = palette.laneMark
                    )
                }
            }

            if (sample.segment.hasBoostPad && sample.segmentProgress in 0.44f..0.54f) {
                val padWTop = hwTop * 0.30f
                val padWBot = hwBot * 0.30f
                drawQuad(
                    x1 = cxTop - padWTop, y1 = yTop,
                    x2 = cxTop + padWTop, y2 = yTop,
                    x3 = cxBot + padWBot, y3 = yBot,
                    x4 = cxBot - padWBot, y4 = yBot,
                    color = if (isAlt) NitroCyan else Color(0xFF0099BB)
                )
            }

            if (sample.segment.isTunnel && (worldDist.toInt() % 30) < 4) {
                drawLine(
                    color = NitroCyan.copy(alpha = 0.55f),
                    start = Offset(cxTop - curbTop * 1.05f, yTop),
                    end = Offset(cxTop + curbTop * 1.05f, yTop - hwTop * 0.42f),
                    strokeWidth = (hwTop * 0.04f).coerceIn(2f, 7f)
                )
            }
        }

        // 3. Draw Rivals (sorted far-to-near) with HP bar & Target Lock reticle
        val visibleRivals = state.rivals
            .map { it to (it.progressMeters - state.playerDistanceMeters) }
            .filter { (_, relDist) -> relDist in 2f..maxLookMeters }
            .sortedByDescending { it.second }

        for ((rival, relDist) in visibleRivals) {
            val (carX, y, hw) = projectPoint(relDist, rival.laneOffset)
            val carW = (hw * 0.30f).coerceAtLeast(12f)
            val carH = carW * 0.60f
            val center = Offset(carX, y - carH * 0.45f)

            val spinYaw = if (rival.stunTimerSec > 0f) {
                sin(rival.stunTimerSec * 22f) * 2.4f
            } else 0f

            val bodyCol = if (rival.hitFlashTimerSec > 0f) Color.White else rival.primaryColor
            drawChaseCar(
                center = center,
                carWidth = carW,
                carHeight = carH,
                bodyColor = bodyCol,
                stripeColor = Color.White,
                yaw = spinYaw,
                nitroActive = false,
                braking = rival.stunTimerSec > 0f,
                driftSparks = rival.stunTimerSec > 0f,
                timeSeed = state.totalRaceTimeMs
            )

            // Target Lock Reticle if locked by player weapon
            val isLocked = state.lockedRivalId == rival.id
            if (isLocked && rival.stunTimerSec <= 0f) {
                drawTargetReticle(
                    center = center,
                    width = carW * 1.38f,
                    height = carH * 1.38f,
                    color = RacingCrimson
                )
            }

            // Rival HP Bar when damaged or target locked
            if ((rival.hp < rival.maxHp || isLocked) && rival.stunTimerSec <= 0f && carW > 20f) {
                val barW = carW * 0.95f
                val barH = (carH * 0.14f).coerceIn(3f, 7f)
                val barX = center.x - barW * 0.5f
                val barY = center.y - carH * 0.78f
                val hpFrac = (rival.hp.toFloat() / rival.maxHp.toFloat()).coerceIn(0f, 1f)
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.7f),
                    topLeft = Offset(barX - 1f, barY - 1f),
                    size = Size(barW + 2f, barH + 2f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
                drawRoundRect(
                    color = if (hpFrac > 0.45f) TrackEmerald else RacingCrimson,
                    topLeft = Offset(barX, barY),
                    size = Size(barW * hpFrac, barH),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }

        // 4. Draw Active Weapon Projectiles
        for (proj in state.projectiles) {
            val relDist = proj.distanceMeters - state.playerDistanceMeters
            if (relDist !in 1f..maxLookMeters) continue
            val (px, py, hw) = projectPoint(relDist, proj.laneOffset)
            val boltR = (hw * 0.048f).coerceIn(3.5f, 13f)
            val boltLen = boltR * 3.1f

            // Glowing plasma bolt
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, proj.color, Color.Transparent),
                    center = Offset(px, py),
                    radius = boltR * 2.2f
                ),
                topLeft = Offset(px - boltR * 2.2f, py - boltR * 2.2f),
                size = Size(boltR * 4.4f, boltR * 4.4f)
            )
            drawLine(
                color = Color.White,
                start = Offset(px, py - boltLen * 0.6f),
                end = Offset(px, py + boltLen * 0.4f),
                strokeWidth = boltR * 0.75f
            )
        }

        // 5. Draw Impact & Takedown Explosion Bursts
        for (burst in state.impacts) {
            val relDist = burst.distanceMeters - state.playerDistanceMeters
            if (relDist !in 1f..maxLookMeters) continue
            val (bx, by, hw) = projectPoint(relDist, burst.laneOffset)
            val maxLife = if (burst.isTakedown) 0.55f else 0.24f
            val progress = 1f - (burst.lifeRemainingSec / maxLife).coerceIn(0f, 1f)
            val baseR = hw * (if (burst.isTakedown) 0.55f else 0.24f)
            val radius = baseR * (0.35f + progress * 1.15f)
            val alpha = (1f - progress).coerceIn(0f, 1f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = alpha),
                        ChampionshipGold.copy(alpha = alpha * 0.9f),
                        RacingCrimson.copy(alpha = alpha * 0.65f),
                        Color.Transparent
                    ),
                    center = Offset(bx, by - hw * 0.08f),
                    radius = radius
                ),
                radius = radius,
                center = Offset(bx, by - hw * 0.08f)
            )
        }

        // 6. Player Supercar in foreground + Mounted Weapon Turret & Muzzle Flash
        val playerCarW = w * 0.24f
        val playerCarH = playerCarW * 0.58f
        val playerY = h * 0.835f + shakeY
        val playerX = w * 0.5f + state.playerLaneOffset * (baseHalfRoadNear * 0.34f) + shakeX

        if (state.isSlipstreaming) {
            for (k in -1..1) {
                drawLine(
                    color = NitroCyan.copy(alpha = 0.55f),
                    start = Offset(playerX + k * playerCarW * 0.28f, playerY - playerCarH * 1.6f),
                    end = Offset(playerX + k * playerCarW * 0.42f, playerY + playerCarH * 0.6f),
                    strokeWidth = 3f
                )
            }
        }

        drawChaseCar(
            center = Offset(playerX, playerY),
            carWidth = playerCarW,
            carHeight = playerCarH,
            bodyColor = playerLivery.bodyColor,
            stripeColor = playerLivery.stripeColor,
            yaw = state.playerVisualYaw,
            nitroActive = state.isNitroActive || state.boostPadTimerSec > 0f,
            braking = false,
            driftSparks = state.isDrifting,
            weaponLevel = state.weaponLevel,
            muzzleFlash = state.muzzleFlashTimerSec > 0f,
            timeSeed = state.totalRaceTimeMs
        )

        // 7. Peripheral Speed Lines
        val speedNorm = (state.playerSpeedKmh / 290f).coerceIn(0f, 1.3f)
        if (speedNorm > 0.72f || state.isNitroActive || state.boostPadTimerSec > 0f) {
            val lineAlpha = if (state.isNitroActive) 0.42f else (speedNorm - 0.72f) * 0.7f
            val lineColor = if (state.isNitroActive || state.boostPadTimerSec > 0f) NitroCyan else Color.White
            val count = 14
            for (k in 0 until count) {
                val angle = (k.toFloat() / count) * (Math.PI.toFloat() * 2f) + (state.totalRaceTimeMs * 0.005f)
                val rStart = w * 0.42f
                val rEnd = w * 0.75f
                val cx = w * 0.5f
                val cy = h * 0.52f
                drawLine(
                    color = lineColor.copy(alpha = lineAlpha.coerceIn(0f, 0.5f)),
                    start = Offset(cx + cos(angle) * rStart, cy + sin(angle) * rStart),
                    end = Offset(cx + cos(angle) * rEnd, cy + sin(angle) * rEnd),
                    strokeWidth = 2.5f
                )
            }
        }
    }
}

private fun DrawScope.drawTargetReticle(
    center: Offset,
    width: Float,
    height: Float,
    color: Color
) {
    val left = center.x - width * 0.5f
    val right = center.x + width * 0.5f
    val top = center.y - height * 0.5f
    val bottom = center.y + height * 0.5f
    val corner = minOf(width, height) * 0.28f
    val stroke = 3f

    // Top-left bracket
    drawLine(color, Offset(left, top), Offset(left + corner, top), strokeWidth = stroke)
    drawLine(color, Offset(left, top), Offset(left, top + corner), strokeWidth = stroke)
    // Top-right bracket
    drawLine(color, Offset(right, top), Offset(right - corner, top), strokeWidth = stroke)
    drawLine(color, Offset(right, top), Offset(right, top + corner), strokeWidth = stroke)
    // Bottom-left bracket
    drawLine(color, Offset(left, bottom), Offset(left + corner, bottom), strokeWidth = stroke)
    drawLine(color, Offset(left, bottom), Offset(left, bottom - corner), strokeWidth = stroke)
    // Bottom-right bracket
    drawLine(color, Offset(right, bottom), Offset(right - corner, bottom), strokeWidth = stroke)
    drawLine(color, Offset(right, bottom), Offset(right, bottom - corner), strokeWidth = stroke)
}

private fun DrawScope.drawHorizonSilhouette(
    trackId: String,
    w: Float,
    horizonY: Float,
    scrollX: Float,
    glowColor: Color
) {
    val shift = ((scrollX * w) % w + w) % w
    when (trackId) {
        "neon_tokyo" -> {
            val buildingHeights = listOf(0.28f, 0.48f, 0.34f, 0.62f, 0.42f, 0.55f, 0.30f, 0.50f)
            val bWidth = w / buildingHeights.size
            for (pass in -1..1) {
                buildingHeights.forEachIndexed { idx, hRatio ->
                    val bx = pass * w + shift + idx * bWidth
                    val bh = horizonY * hRatio
                    drawRect(
                        color = Color(0xFF0C1222),
                        topLeft = Offset(bx, horizonY - bh),
                        size = Size(bWidth * 0.88f, bh)
                    )
                    drawRect(
                        color = if (idx % 2 == 0) glowColor.copy(alpha = 0.7f) else RacingCrimson.copy(alpha = 0.7f),
                        topLeft = Offset(bx, horizonY - bh),
                        size = Size(bWidth * 0.88f, 3f)
                    )
                }
            }
        }
        "alpine_pass" -> {
            val peaks = listOf(0.0f to 0.25f, 0.16f to 0.62f, 0.32f to 0.35f, 0.50f to 0.74f, 0.68f to 0.38f, 0.85f to 0.58f, 1.0f to 0.25f)
            for (pass in -1..1) {
                val path = Path()
                peaks.forEachIndexed { idx, (px, py) ->
                    val x = pass * w + shift + px * w
                    val y = horizonY - horizonY * py
                    if (idx == 0) path.moveTo(x, horizonY)
                    path.lineTo(x, y)
                }
                path.lineTo(pass * w + shift + w, horizonY)
                path.close()
                drawPath(path, color = Color(0xFF1A2238))
            }
        }
        else -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ChampionshipGold, Color(0xFFFF5522), Color.Transparent),
                    center = Offset(w * 0.5f, horizonY * 0.58f),
                    radius = w * 0.22f
                ),
                radius = w * 0.22f,
                center = Offset(w * 0.5f, horizonY * 0.58f)
            )
            val mesas = listOf(0.0f to 0.20f, 0.14f to 0.48f, 0.28f to 0.48f, 0.36f to 0.18f, 0.60f to 0.54f, 0.74f to 0.54f, 0.84f to 0.22f, 1.0f to 0.20f)
            for (pass in -1..1) {
                val path = Path()
                mesas.forEachIndexed { idx, (px, py) ->
                    val x = pass * w + shift + px * w
                    val y = horizonY - horizonY * py
                    if (idx == 0) path.moveTo(x, horizonY)
                    path.lineTo(x, y)
                }
                path.lineTo(pass * w + shift + w, horizonY)
                path.close()
                drawPath(path, color = Color(0xFF281316))
            }
        }
    }
}

private fun DrawScope.drawChaseCar(
    center: Offset,
    carWidth: Float,
    carHeight: Float,
    bodyColor: Color,
    stripeColor: Color,
    yaw: Float,
    nitroActive: Boolean,
    braking: Boolean,
    driftSparks: Boolean,
    weaponLevel: Int = 0,
    muzzleFlash: Boolean = false,
    timeSeed: Long = 0L
) {
    val left = center.x - carWidth * 0.5f
    val top = center.y - carHeight * 0.5f

    rotate(degrees = yaw * 11f, pivot = center) {
        drawOval(
            color = Color.Black.copy(alpha = 0.65f),
            topLeft = Offset(left - carWidth * 0.04f, top + carHeight * 0.65f),
            size = Size(carWidth * 1.08f, carHeight * 0.48f)
        )

        if (nitroActive) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(NitroCyan.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(center.x, center.y + carHeight * 0.25f),
                    radius = carWidth * 0.72f
                ),
                topLeft = Offset(left - carWidth * 0.2f, top),
                size = Size(carWidth * 1.4f, carHeight * 1.2f)
            )
        }

        val tireW = carWidth * 0.16f
        val tireH = carHeight * 0.34f
        drawRoundRect(
            color = Color(0xFF0A0C10),
            topLeft = Offset(left, top + carHeight * 0.58f),
            size = Size(tireW, tireH),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = Color(0xFF0A0C10),
            topLeft = Offset(left + carWidth - tireW, top + carHeight * 0.58f),
            size = Size(tireW, tireH),
            cornerRadius = CornerRadius(4f, 4f)
        )

        val bodyPath = Path().apply {
            moveTo(left + carWidth * 0.12f, top + carHeight * 0.12f)
            lineTo(left + carWidth * 0.88f, top + carHeight * 0.12f)
            lineTo(left + carWidth * 0.98f, top + carHeight * 0.56f)
            lineTo(left + carWidth * 0.93f, top + carHeight * 0.86f)
            lineTo(left + carWidth * 0.07f, top + carHeight * 0.86f)
            lineTo(left + carWidth * 0.02f, top + carHeight * 0.56f)
            close()
        }
        drawPath(bodyPath, color = bodyColor)
        drawPath(bodyPath, color = Color.White.copy(alpha = 0.22f), style = Stroke(width = 1.8f))

        drawRect(
            color = stripeColor.copy(alpha = 0.85f),
            topLeft = Offset(center.x - carWidth * 0.06f, top + carHeight * 0.12f),
            size = Size(carWidth * 0.12f, carHeight * 0.72f)
        )

        val cabin = Path().apply {
            moveTo(left + carWidth * 0.22f, top + carHeight * 0.15f)
            lineTo(left + carWidth * 0.78f, top + carHeight * 0.15f)
            lineTo(left + carWidth * 0.84f, top + carHeight * 0.44f)
            lineTo(left + carWidth * 0.16f, top + carHeight * 0.44f)
            close()
        }
        drawPath(cabin, color = Color(0xFF101622))

        // Roof/fender mounted weapon pods on player car
        if (weaponLevel >= 1) {
            val podW = carWidth * 0.09f
            val podH = carHeight * 0.22f
            val podPositions = if (weaponLevel == 1) {
                listOf(center.x - podW * 0.5f)
            } else {
                listOf(left + carWidth * 0.23f, left + carWidth * 0.77f - podW)
            }
            for (podX in podPositions) {
                drawRoundRect(
                    color = Color(0xFF283244),
                    topLeft = Offset(podX, top + carHeight * 0.02f),
                    size = Size(podW, podH),
                    cornerRadius = CornerRadius(3f, 3f)
                )
                if (muzzleFlash) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, ChampionshipGold, Color.Transparent)
                        ),
                        radius = carWidth * 0.10f,
                        center = Offset(podX + podW * 0.5f, top - carHeight * 0.05f)
                    )
                }
            }
        }

        drawRoundRect(
            color = Color(0xFF121722),
            topLeft = Offset(left + carWidth * 0.04f, top + carHeight * 0.34f),
            size = Size(carWidth * 0.92f, carHeight * 0.11f),
            cornerRadius = CornerRadius(3f, 3f)
        )

        val tailColor = if (braking) Color(0xFFFF4D67) else RacingCrimson
        drawRoundRect(
            color = tailColor,
            topLeft = Offset(left + carWidth * 0.10f, top + carHeight * 0.62f),
            size = Size(carWidth * 0.22f, carHeight * 0.11f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        drawRoundRect(
            color = tailColor,
            topLeft = Offset(left + carWidth * 0.68f, top + carHeight * 0.62f),
            size = Size(carWidth * 0.22f, carHeight * 0.11f),
            cornerRadius = CornerRadius(3f, 3f)
        )

        if (nitroActive) {
            val flicker = 0.82f + 0.32f * sin(timeSeed * 0.09f)
            for (exX in listOf(left + carWidth * 0.33f, left + carWidth * 0.67f)) {
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White, NitroCyan, Color.Transparent)
                    ),
                    topLeft = Offset(exX - carWidth * 0.055f, top + carHeight * 0.82f),
                    size = Size(carWidth * 0.11f, carHeight * 0.55f * flicker)
                )
            }
        }

        if (driftSparks) {
            val sparkPulse = abs(sin(timeSeed * 0.06f))
            for (side in listOf(left + carWidth * 0.08f, left + carWidth * 0.92f)) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f),
                    radius = carWidth * (0.09f + sparkPulse * 0.04f),
                    center = Offset(side, top + carHeight * 0.86f)
                )
                drawCircle(
                    color = ChampionshipGold.copy(alpha = 0.85f),
                    radius = carWidth * 0.03f,
                    center = Offset(side - yaw * 14f, top + carHeight * 0.95f)
                )
            }
        }
    }
}

private fun DrawScope.drawQuad(
    x1: Float, y1: Float,
    x2: Float, y2: Float,
    x3: Float, y3: Float,
    x4: Float, y4: Float,
    color: Color
) {
    val path = Path().apply {
        moveTo(x1, y1 - 0.5f)
        lineTo(x2, y2 - 0.5f)
        lineTo(x3, y3 + 0.5f)
        lineTo(x4, y4 + 0.5f)
        close()
    }
    drawPath(path = path, color = color)
}
