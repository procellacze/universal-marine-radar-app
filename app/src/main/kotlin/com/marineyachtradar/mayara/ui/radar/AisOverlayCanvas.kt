package com.marineyachtradar.mayara.ui.radar

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marineyachtradar.mayara.data.model.AisTarget
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// AIS symbol colour — cyan to match IALA standard and webapp ppi.js
private val COLOR_AIS = Color(0xFF00FFFF.toInt())  // cyan

/**
 * Compose [Canvas] overlay that draws AIS vessel targets on top of the radar PPI.
 *
 * Each target is rendered as an isosceles triangle pointing in the vessel's true heading
 * direction (or COG if heading is unavailable). A dashed COG vector is drawn ahead for a
 * 10-minute projection, capped at 80 dp. The vessel name (up to 8 characters) or last
 * 6 digits of the MMSI is printed as a label.
 *
 * Coordinate system mirrors [TargetOverlayCanvas] and the webapp `ppi.js`:
 * ```
 * pixelsPerMeter = radarRadius / rangeMeters
 * adjustedBearing = trueBearing - headingRad + headingRotationRad
 * x = cx + distPx * sin(adjustedBearing)
 * y = cy - distPx * cos(adjustedBearing)
 * ```
 *
 * @param aisTargets         Map of MMSI → [AisTarget].
 * @param ownShipLat         Own-ship latitude in decimal degrees (or null if unknown).
 * @param ownShipLon         Own-ship longitude in decimal degrees (or null if unknown).
 * @param currentRangeMeters Current radar display range in metres.
 * @param headingRotationRad Heading rotation applied to the GL layer (radians). 0 in HEAD_UP.
 * @param headingRad         Own-ship true heading in radians. Used to convert target true
 *                           bearings to screen angles.
 * @param panX               Horizontal pan offset in fractions of radar diameter.
 * @param panY               Vertical pan offset in fractions of radar diameter.
 * @param zoomLevel          Current zoom factor (1.0 = no zoom).
 */
@Composable
fun AisOverlayCanvas(
    aisTargets: Map<String, AisTarget>,
    ownShipLat: Double?,
    ownShipLon: Double?,
    currentRangeMeters: Int,
    headingRotationRad: Float,
    headingRad: Float,
    panX: Float,
    panY: Float,
    zoomLevel: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (aisTargets.isEmpty() || currentRangeMeters <= 0) return@Canvas
        if (ownShipLat == null || ownShipLon == null) return@Canvas

        val w = size.width
        val h = size.height
        val diameter = min(w, h)
        val radarRadius = diameter / 2f * zoomLevel
        val cx = w / 2f + panX * diameter
        val cy = h / 2f - panY * diameter
        val pixelsPerMeter = radarRadius / currentRangeMeters

        aisTargets.values.forEach { target ->
            val (bearingRad, distMeters) = haversine(ownShipLat, ownShipLon, target.lat, target.lon)
            drawAisTarget(
                target = target,
                cx = cx,
                cy = cy,
                pixelsPerMeter = pixelsPerMeter,
                targetBearingRad = bearingRad,
                distMeters = distMeters,
                headingRad = headingRad,
                headingRotationRad = headingRotationRad,
            )
        }
    }
}

// ------------------------------------------------------------------
// Internal drawing
// ------------------------------------------------------------------

private fun DrawScope.drawAisTarget(
    target: AisTarget,
    cx: Float,
    cy: Float,
    pixelsPerMeter: Float,
    targetBearingRad: Double,
    distMeters: Double,
    headingRad: Float,
    headingRotationRad: Float,
) {
    // Screen position
    val adjustedBearing = (targetBearingRad - headingRad + headingRotationRad).toFloat()
    val distPx = (distMeters * pixelsPerMeter).toFloat()
    val tx = cx + distPx * sin(adjustedBearing)
    val ty = cy - distPx * cos(adjustedBearing)

    // Triangle orientation: point bow in true heading direction (fall back to COG)
    val vesselDirRad = (target.headingRad ?: target.cogRad)?.let {
        (it - headingRad + headingRotationRad).toFloat()
    } ?: adjustedBearing  // last resort: point toward bearing

    val bowPx = 14.dp.toPx()
    val sternHalfPx = 8.dp.toPx()
    val sternOffPx = 6.dp.toPx()

    // Bow point (ahead)
    val bx = tx + bowPx * sin(vesselDirRad)
    val by = ty - bowPx * cos(vesselDirRad)

    // Stern left / right (perpendicular to heading, set back sternOffPx)
    val sternCx = tx - sternOffPx * sin(vesselDirRad)
    val sternCy = ty + sternOffPx * cos(vesselDirRad)
    val perpX = sin(vesselDirRad + (PI / 2f).toFloat())
    val perpY = -cos(vesselDirRad + (PI / 2f).toFloat())
    val slx = sternCx + sternHalfPx * perpX
    val sly = sternCy + sternHalfPx * perpY
    val srx = sternCx - sternHalfPx * perpX
    val sry = sternCy - sternHalfPx * perpY

    val path = Path().apply {
        moveTo(bx, by)
        lineTo(slx, sly)
        lineTo(srx, sry)
        close()
    }

    // Fill (30% alpha)
    drawPath(path = path, color = COLOR_AIS.copy(alpha = 0.3f), style = Fill)
    // Stroke
    drawPath(path = path, color = COLOR_AIS, style = Stroke(width = 2.dp.toPx()))

    // COG vector: 10-minute projection, capped at 80 dp
    if (target.cogRad != null && target.sogMs != null && target.sogMs > 0.1) {
        val maxVectorPx = 80.dp.toPx()
        val projectionMeters = target.sogMs * 600.0   // 10 minutes
        val vectorPx = (projectionMeters * pixelsPerMeter).toFloat().coerceAtMost(maxVectorPx)
        val adjustedCog = (target.cogRad - headingRad + headingRotationRad).toFloat()
        val vx = tx + vectorPx * sin(adjustedCog)
        val vy = ty - vectorPx * cos(adjustedCog)
        drawLine(
            color = COLOR_AIS,
            start = Offset(tx, ty),
            end = Offset(vx, vy),
            strokeWidth = 1.5.dp.toPx(),
        )
    }

    // Label: vessel name (≤8 chars) or last-6 MMSI
    val label = if (!target.name.isNullOrBlank()) {
        target.name.take(8)
    } else {
        target.mmsi.takeLast(6)
    }
    val paint = android.graphics.Paint().apply {
        textSize = 11.sp.toPx()
        typeface = android.graphics.Typeface.MONOSPACE
        isAntiAlias = true
        setARGB(
            (COLOR_AIS.alpha * 255).toInt(),
            (COLOR_AIS.red * 255).toInt(),
            (COLOR_AIS.green * 255).toInt(),
            (COLOR_AIS.blue * 255).toInt(),
        )
    }
    drawContext.canvas.nativeCanvas.drawText(
        label,
        tx + bowPx + 3.dp.toPx(),
        ty + 4.dp.toPx(),
        paint,
    )
}

// ------------------------------------------------------------------
// Haversine helper — internal so unit tests can reference it directly
// ------------------------------------------------------------------

/**
 * Compute the initial bearing and great-circle distance from point 1 to point 2.
 *
 * @return [Pair] of (bearingRad [0, 2π), distanceMeters).
 */
internal fun haversine(
    lat1Deg: Double,
    lon1Deg: Double,
    lat2Deg: Double,
    lon2Deg: Double,
): Pair<Double, Double> {
    val r = 6_371_000.0  // Earth radius in metres
    val lat1 = Math.toRadians(lat1Deg)
    val lat2 = Math.toRadians(lat2Deg)
    val dLat = Math.toRadians(lat2Deg - lat1Deg)
    val dLon = Math.toRadians(lon2Deg - lon1Deg)

    val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) *
            sin(dLon / 2) * sin(dLon / 2)
    val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
    val distance = r * c

    val y = sin(dLon) * cos(lat2)
    val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
    val bearingRad = (atan2(y, x) + 2 * PI) % (2 * PI)

    return bearingRad to distance
}
