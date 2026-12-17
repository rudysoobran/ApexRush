package com.example.ui.components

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
import com.example.model.CarSpec
import com.example.model.LiveryPalette
import com.example.model.TrackSpec
import com.example.ui.theme.CarbonAsphalt
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingCrimson
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws a sleek angled top-down supercar preview for Paddock and Garage cards.
 */
@Composable
fun CarVectorPreview(
    car: CarSpec,
    livery: LiveryPalette,
    modifier: Modifier = Modifier,
    locked: Boolean = false
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f

        val bodyColor = if (locked) Color(0xFF394356) else livery.bodyColor
        val stripeColor = if (locked) Color(0xFF5D6B82) else livery.stripeColor

        // Ambient underglow
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    bodyColor.copy(alpha = if (locked) 0.14f else 0.36f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = w * 0.45f
            ),
            topLeft = Offset(cx - w * 0.42f, cy - h * 0.25f),
            size = Size(w * 0.84f, h * 0.5f)
        )

        rotate(degrees = -14f, pivot = Offset(cx, cy)) {
            val carLen = minOf(w * 0.72f, h * 1.45f)
            val carWidth = carLen * 0.44f
            val left = cx - carLen * 0.5f
            val top = cy - carWidth * 0.5f

            // Ground shadow
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.55f),
                topLeft = Offset(left + 4f, top + 8f),
                size = Size(carLen, carWidth),
                cornerRadius = CornerRadius(carWidth * 0.32f, carWidth * 0.32f)
            )

            // Wheels
            val wheelW = carLen * 0.17f
            val wheelH = carWidth * 0.16f
            listOf(
                Offset(left + carLen * 0.16f, top - wheelH * 0.25f),
                Offset(left + carLen * 0.67f, top - wheelH * 0.25f),
                Offset(left + carLen * 0.16f, top + carWidth - wheelH * 0.75f),
                Offset(left + carLen * 0.67f, top + carWidth - wheelH * 0.75f)
            ).forEach { pos ->
                drawRoundRect(
                    color = Color(0xFF0A0D12),
                    topLeft = pos,
                    size = Size(wheelW, wheelH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }

            // Sculpted chassis silhouette (front facing right)
            val bodyPath = Path().apply {
                moveTo(left + carLen * 0.04f, top + carWidth * 0.14f)
                lineTo(left + carLen * 0.82f, top + carWidth * 0.08f)
                quadraticTo(
                    left + carLen * 1.03f, cy,
                    left + carLen * 0.82f, top + carWidth * 0.92f
                )
                lineTo(left + carLen * 0.04f, top + carWidth * 0.86f)
                quadraticTo(
                    left - carLen * 0.02f, cy,
                    left + carLen * 0.04f, top + carWidth * 0.14f
                )
                close()
            }
            drawPath(bodyPath, color = bodyColor)
            drawPath(bodyPath, color = Color.White.copy(alpha = 0.25f), style = Stroke(width = 2f))

            // Racing twin-stripe
            drawRect(
                color = stripeColor.copy(alpha = 0.85f),
                topLeft = Offset(left + carLen * 0.06f, cy - carWidth * 0.09f),
                size = Size(carLen * 0.88f, carWidth * 0.07f)
            )
            drawRect(
                color = stripeColor.copy(alpha = 0.85f),
                topLeft = Offset(left + carLen * 0.06f, cy + carWidth * 0.02f),
                size = Size(carLen * 0.88f, carWidth * 0.07f)
            )

            // Aerodynamic cockpit canopy
            val canopy = Path().apply {
                moveTo(left + carLen * 0.25f, top + carWidth * 0.24f)
                lineTo(left + carLen * 0.64f, top + carWidth * 0.20f)
                quadraticTo(
                    left + carLen * 0.78f, cy,
                    left + carLen * 0.64f, top + carWidth * 0.80f
                )
                lineTo(left + carLen * 0.25f, top + carWidth * 0.76f)
                close()
            }
            drawPath(
                path = canopy,
                brush = Brush.linearGradient(
                    colors = listOf(CarbonAsphalt, Color(0xFF28374D))
                )
            )

            // Rear GT Wing (tailored by car tier)
            val wingWidth = if (car.id == "phantom_lmp") carLen * 0.12f else carLen * 0.08f
            drawRoundRect(
                color = Color(0xFF10141D),
                topLeft = Offset(left - wingWidth * 0.35f, top - carWidth * 0.04f),
                size = Size(wingWidth, carWidth * 1.08f),
                cornerRadius = CornerRadius(4f, 4f)
            )

            // LED Headlights
            drawRoundRect(
                color = NitroCyan,
                topLeft = Offset(left + carLen * 0.88f, top + carWidth * 0.14f),
                size = Size(carLen * 0.07f, carWidth * 0.16f),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = NitroCyan,
                topLeft = Offset(left + carLen * 0.88f, top + carWidth * 0.70f),
                size = Size(carLen * 0.07f, carWidth * 0.16f),
                cornerRadius = CornerRadius(3f, 3f)
            )

            // Taillight bar
            drawRoundRect(
                color = RacingCrimson,
                topLeft = Offset(left + carLen * 0.02f, top + carWidth * 0.16f),
                size = Size(carLen * 0.03f, carWidth * 0.68f),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
    }
}

/**
 * Draws a crisp vector silhouette map of a circuit from its segment curvatures.
 */
@Composable
fun CircuitMiniMap(
    track: TrackSpec,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val points = buildTrackPoints(track)
        if (points.size < 2) return@Canvas

        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (p in points) {
            minX = minOf(minX, p.x)
            maxX = maxOf(maxX, p.x)
            minY = minOf(minY, p.y)
            maxY = maxOf(maxY, p.y)
        }
        val spanX = (maxX - minX).coerceAtLeast(1f)
        val spanY = (maxY - minY).coerceAtLeast(1f)
        val pad = size.minDimension * 0.16f
        val scale = minOf((size.width - pad * 2f) / spanX, (size.height - pad * 2f) / spanY)
        val offsetX = (size.width - spanX * scale) * 0.5f - minX * scale
        val offsetY = (size.height - spanY * scale) * 0.5f - minY * scale

        val path = Path()
        points.forEachIndexed { idx, pt ->
            val sx = pt.x * scale + offsetX
            val sy = pt.y * scale + offsetY
            if (idx == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
        }
        path.close()

        drawPath(
            path = path,
            color = accentColor.copy(alpha = 0.25f),
            style = Stroke(width = 10f)
        )
        drawPath(
            path = path,
            color = accentColor,
            style = Stroke(width = 4f)
        )
        val start = points.first()
        drawCircle(
            color = Color.White,
            radius = 5f,
            center = Offset(start.x * scale + offsetX, start.y * scale + offsetY)
        )
    }
}

private fun buildTrackPoints(track: TrackSpec): List<Offset> {
    val pts = mutableListOf<Offset>()
    var x = 0f
    var y = 0f
    var angle = 0f
    val totalTurn = track.segments.sumOf { (it.curvature * it.lengthMeters * 0.0055).toDouble() }.toFloat()
    val angleCorrection = if (totalTurn != 0f) (Math.PI.toFloat() * 2f) / totalTurn else 1f

    for (seg in track.segments) {
        val steps = 12
        val stepLen = seg.lengthMeters / steps
        val dAngle = seg.curvature * stepLen * 0.0055f * angleCorrection
        repeat(steps) {
            pts.add(Offset(x, y))
            angle += dAngle
            x += cos(angle) * stepLen
            y += sin(angle) * stepLen
        }
    }
    return pts
}
