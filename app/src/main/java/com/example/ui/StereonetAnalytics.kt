package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

enum class StereonetDisplayMode(val label: String) {
    BOTH("Both"),
    POLES("Poles"),
    PLANES("Planes"),
    CONTOURS("Contours")
}

data class FisherStats(
    val n: Int,
    val meanPlunge: Double,
    val meanTrend: Double,
    val meanDip: Double,
    val meanDipDir: Double,
    val rLength: Double,
    val k: Double,
    val alpha95: Double
)

data class FoldAxisResult(
    val plunge: Double,
    val trend: Double,
    val girdleDip: Double,
    val girdleDipDir: Double,
    val cylindricityPercent: Double
)

data class DensityGrid(
    val cells: Int,
    val values: FloatArray,
    val maxCount: Float,
    val totalPoles: Int
)

fun unitVectorToScreen(
    vx: Double,
    vy: Double,
    vz: Double,
    cx: Float,
    cy: Float,
    r: Float,
    isEqualArea: Boolean,
    isUpperHemisphere: Boolean
): Offset {
    var x = vx
    var y = vy
    var z = vz
    if (isUpperHemisphere) {
        if (z < 0.0) {
            x = -x
            y = -y
            z = -z
        }
    } else {
        if (z > 0.0) {
            x = -x
            y = -y
            z = -z
        }
    }
    val polarAngleDeg = Math.toDegrees(acos(abs(z).coerceIn(0.0, 1.0)))
    val trend = atan2(x, y)
    val rad = getProjectionRadius(polarAngleDeg, r, isEqualArea)
    return Offset(cx + rad * sin(trend).toFloat(), cy - rad * cos(trend).toFloat())
}

fun screenToPoleOrientation(
    dx: Float,
    dy: Float,
    r: Float,
    isEqualArea: Boolean,
    isUpperHemisphere: Boolean
): Pair<Int, Int>? {
    val dist = sqrt((dx * dx + dy * dy).toDouble())
    if (dist > r || r <= 0f) return null
    val dipDeg = if (isEqualArea) {
        2.0 * Math.toDegrees(asin((dist / (r * sqrt(2.0))).coerceIn(0.0, 1.0)))
    } else {
        2.0 * Math.toDegrees(atan((dist / r).coerceIn(0.0, 1.0)))
    }
    val clampedDip = dipDeg.coerceIn(0.0, 90.0)
    var trendDeg = Math.toDegrees(atan2(dx.toDouble(), dy.toDouble()))
    if (trendDeg < 0.0) trendDeg += 360.0
    // On lower hemisphere pole plots at (dipDir + 180) % 360; on upper hemisphere pole plots directly at dipDir.
    val dipDir = if (isUpperHemisphere) trendDeg % 360.0 else (trendDeg + 180.0) % 360.0
    return clampedDip.roundToInt().coerceIn(0, 90) to dipDir.roundToInt() % 360
}

fun projectPlanePole(
    dip: Double,
    dipDir: Double,
    rotX: Double,
    rotY: Double,
    rotZ: Double,
    cx: Float,
    cy: Float,
    r: Float,
    isEqualArea: Boolean,
    isUpperHemisphere: Boolean
): Offset {
    val dipRad = Math.toRadians(dip)
    val dipDirRad = Math.toRadians(dipDir)
    // Lower-hemisphere unit pole vector
    val l = -sin(dipRad) * sin(dipDirRad)
    val m = -sin(dipRad) * cos(dipDirRad)
    val n = -cos(dipRad)
    val (rx, ry, rz) = rotateUnitVector(l, m, n, rotX, rotY, rotZ)
    return unitVectorToScreen(rx, ry, rz, cx, cy, r, isEqualArea, isUpperHemisphere)
}

fun projectLineationPoint(
    plunge: Double,
    trend: Double,
    rotX: Double,
    rotY: Double,
    rotZ: Double,
    cx: Float,
    cy: Float,
    r: Float,
    isEqualArea: Boolean,
    isUpperHemisphere: Boolean
): Offset {
    val plungeRad = Math.toRadians(plunge)
    val trendRad = Math.toRadians(trend)
    val l = cos(plungeRad) * sin(trendRad)
    val m = cos(plungeRad) * cos(trendRad)
    val n = -sin(plungeRad)
    val (rx, ry, rz) = rotateUnitVector(l, m, n, rotX, rotY, rotZ)
    return unitVectorToScreen(rx, ry, rz, cx, cy, r, isEqualArea, isUpperHemisphere)
}

fun projectPlaneGreatCircle(
    dip: Double,
    dipDir: Double,
    rotX: Double,
    rotY: Double,
    rotZ: Double,
    cx: Float,
    cy: Float,
    r: Float,
    isEqualArea: Boolean,
    isUpperHemisphere: Boolean
): List<List<Offset>> {
    val strikeRad = Math.toRadians((dipDir - 90.0 + 360.0) % 360.0)
    val dipRad = Math.toRadians(dip)
    val sx = sin(strikeRad)
    val sy = cos(strikeRad)
    val vx = cos(strikeRad) * cos(dipRad)
    val vy = -sin(strikeRad) * cos(dipRad)
    val vz = -sin(dipRad)

    // Trace full 360° circle and split contiguous segments crossing the primitive circle so rotated planes never jump straight across the net
    val segments = mutableListOf<MutableList<Offset>>()
    var current: MutableList<Offset>? = null
    for (alphaDeg in 0..360 step 3) {
        val alphaRad = Math.toRadians(alphaDeg.toDouble())
        val x0 = cos(alphaRad) * sx + sin(alphaRad) * vx
        val y0 = cos(alphaRad) * sy + sin(alphaRad) * vy
        val z0 = sin(alphaRad) * vz
        val (rx, ry, rz) = rotateUnitVector(x0, y0, z0, rotX, rotY, rotZ)
        val onVisibleHemisphere = if (isUpperHemisphere) rz >= -0.002 else rz <= 0.002
        if (onVisibleHemisphere) {
            val pt = unitVectorToScreen(rx, ry, rz, cx, cy, r, isEqualArea, isUpperHemisphere)
            val seg = current
            if (seg == null) {
                val created = mutableListOf(pt)
                segments.add(created)
                current = created
            } else {
                val prev = seg.last()
                if (hypot((pt.x - prev.x).toDouble(), (pt.y - prev.y).toDouble()) > r * 0.45) {
                    val created = mutableListOf(pt)
                    segments.add(created)
                    current = created
                } else {
                    seg.add(pt)
                }
            }
        } else {
            current = null
        }
    }
    return segments
}

fun buildSmallCircleSegments(
    centerPlunge: Double,
    centerTrend: Double,
    coneAngleDeg: Double,
    rotX: Double,
    rotY: Double,
    rotZ: Double,
    cx: Float,
    cy: Float,
    r: Float,
    isEqualArea: Boolean,
    isUpperHemisphere: Boolean
): List<List<Offset>> {
    if (coneAngleDeg <= 0.2 || coneAngleDeg >= 89.5) return emptyList()
    val pRad = Math.toRadians(centerPlunge)
    val tRad = Math.toRadians(centerTrend)
    val ax = cos(pRad) * sin(tRad)
    val ay = cos(pRad) * cos(tRad)
    val az = -sin(pRad)

    // Orthonormal basis u, v perpendicular to axis a
    val refX = if (abs(az) < 0.9) 0.0 else 1.0
    val refY = 0.0
    val refZ = if (abs(az) < 0.9) 1.0 else 0.0
    var ux = ay * refZ - az * refY
    var uy = az * refX - ax * refZ
    var uz = ax * refY - ay * refX
    val uLen = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(1e-9)
    ux /= uLen; uy /= uLen; uz /= uLen
    val vx = ay * uz - az * uy
    val vy = az * ux - ax * uz
    val vz = ax * uy - ay * ux

    val coneRad = Math.toRadians(coneAngleDeg)
    val cosC = cos(coneRad)
    val sinC = sin(coneRad)

    val segments = mutableListOf<MutableList<Offset>>()
    var current: MutableList<Offset>? = null
    for (deg in 0..360 step 5) {
        val phi = Math.toRadians(deg.toDouble())
        val cx0 = ax * cosC + (ux * cos(phi) + vx * sin(phi)) * sinC
        val cy0 = ay * cosC + (uy * cos(phi) + vy * sin(phi)) * sinC
        val cz0 = az * cosC + (uz * cos(phi) + vz * sin(phi)) * sinC
        val (rx, ry, rz) = rotateUnitVector(cx0, cy0, cz0, rotX, rotY, rotZ)
        val pt = unitVectorToScreen(rx, ry, rz, cx, cy, r, isEqualArea, isUpperHemisphere)
        val seg = current
        if (seg == null) {
            val created = mutableListOf(pt)
            segments.add(created)
            current = created
        } else {
            val prev = seg.last()
            if (hypot((pt.x - prev.x).toDouble(), (pt.y - prev.y).toDouble()) > r * 0.45) {
                val created = mutableListOf(pt)
                segments.add(created)
                current = created
            } else {
                seg.add(pt)
            }
        }
    }
    return segments
}

fun buildAnnularSectorPath(
    innerDipDeg: Double,
    outerDipDeg: Double,
    centerAzimuthDeg: Double,
    halfWidthDeg: Double,
    cx: Float,
    cy: Float,
    r: Float,
    isEqualArea: Boolean,
    path: Path
): Boolean {
    if (outerDipDeg <= innerDipDeg || halfWidthDeg <= 0.0) return false
    val innerR = getProjectionRadius(innerDipDeg.coerceIn(0.0, 90.0), r, isEqualArea)
    val outerR = getProjectionRadius(outerDipDeg.coerceIn(0.0, 90.0), r, isEqualArea)
    val steps = 28
    val startAng = centerAzimuthDeg - halfWidthDeg
    val sweep = 2.0 * halfWidthDeg
    path.reset()
    for (i in 0..steps) {
        val ang = Math.toRadians(startAng + sweep * (i.toDouble() / steps))
        val px = cx + outerR * sin(ang).toFloat()
        val py = cy - outerR * cos(ang).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    for (i in steps downTo 0) {
        val ang = Math.toRadians(startAng + sweep * (i.toDouble() / steps))
        val px = cx + innerR * sin(ang).toFloat()
        val py = cy - innerR * cos(ang).toFloat()
        path.lineTo(px, py)
    }
    path.close()
    return true
}

fun buildWedgeSlidingZonePath(
    slopeDip: Double,
    slopeDipDir: Double,
    frictionAngle: Double,
    cx: Float,
    cy: Float,
    r: Float,
    isEqualArea: Boolean,
    isUpperHemisphere: Boolean,
    path: Path
): Boolean {
    if (slopeDip <= frictionAngle) return false
    val maxPlungeRad = Math.toRadians(slopeDip)
    val fricRad = Math.toRadians(frictionAngle)
    // Apparent dip equals frictionAngle when cos(delta) = tan(friction) / tan(slopeDip)
    val cosHalfSpan = (tan(fricRad) / tan(maxPlungeRad).coerceAtLeast(1e-6)).coerceIn(0.0, 1.0)
    val halfSpanDeg = Math.toDegrees(acos(cosHalfSpan))
    if (halfSpanDeg <= 1.0) return false

    val centerDir = if (isUpperHemisphere) (slopeDipDir + 180.0) % 360.0 else slopeDipDir
    val frictionR = getProjectionRadius(90.0 - frictionAngle, r, isEqualArea)
    val steps = 36
    path.reset()
    // Outer boundary: slope face great circle (lower plunge -> larger radius)
    for (i in 0..steps) {
        val deltaDeg = -halfSpanDeg + (2.0 * halfSpanDeg) * (i.toDouble() / steps)
        val apparentDip = Math.toDegrees(atan(tan(maxPlungeRad) * cos(Math.toRadians(deltaDeg))))
        val rad = getProjectionRadius(90.0 - apparentDip, r, isEqualArea)
        val ang = Math.toRadians(centerDir + deltaDeg)
        val px = cx + rad * sin(ang).toFloat()
        val py = cy - rad * cos(ang).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    // Inner boundary: friction circle arc
    for (i in steps downTo 0) {
        val deltaDeg = -halfSpanDeg + (2.0 * halfSpanDeg) * (i.toDouble() / steps)
        val ang = Math.toRadians(centerDir + deltaDeg)
        val px = cx + frictionR * sin(ang).toFloat()
        val py = cy - frictionR * cos(ang).toFloat()
        path.lineTo(px, py)
    }
    path.close()
    return true
}

fun computeDensityGrid(
    joints: List<StereonetJoint>,
    cells: Int = 34,
    isEqualArea: Boolean = true,
    isUpperHemisphere: Boolean = false,
    rotX: Double = 0.0,
    rotY: Double = 0.0,
    rotZ: Double = 0.0
): DensityGrid? {
    val planes = joints.filter { it.type != StereonetFeatureType.LINE }
    if (planes.isEmpty()) return null

    val poles = Array(planes.size) { idx ->
        val j = planes[idx]
        val dRad = Math.toRadians(j.dip.toDouble())
        val ddRad = Math.toRadians(j.dipDirection.toDouble())
        val l = -sin(dRad) * sin(ddRad)
        val m = -sin(dRad) * cos(ddRad)
        val n = -cos(dRad)
        val (rx, ry, rz) = rotateUnitVector(l, m, n, rotX, rotY, rotZ)
        doubleArrayOf(rx, ry, rz)
    }

    // Standard ~1% counting circle half-angle (~8.1°); slightly widened when N is tiny for smooth Kamb-style contours
    val halfAngleDeg = when {
        planes.size < 6 -> 16.0
        planes.size < 15 -> 12.5
        else -> 9.5
    }
    val cosThresh = cos(Math.toRadians(halfAngleDeg))
    val sigma = 1.0 - cosThresh

    val values = FloatArray(cells * cells)
    var maxCount = 0f

    for (gy in 0 until cells) {
        val ny = 1.0 - (2.0 * (gy + 0.5) / cells) // +1 north, -1 south
        for (gx in 0 until cells) {
            val nx = (2.0 * (gx + 0.5) / cells) - 1.0 // -1 west, +1 east
            val rr = sqrt(nx * nx + ny * ny)
            if (rr > 1.0) continue

            val polarAngleRad = if (isEqualArea) {
                2.0 * asin((rr / sqrt(2.0)).coerceIn(0.0, 1.0))
            } else {
                2.0 * atan(rr.coerceIn(0.0, 1.0))
            }
            val az = atan2(nx, ny)
            val vx = sin(polarAngleRad) * sin(az)
            val vy = sin(polarAngleRad) * cos(az)
            val vz = if (isUpperHemisphere) cos(polarAngleRad) else -cos(polarAngleRad)

            var density = 0.0
            for (p in poles) {
                // Antipodal-safe dot product for axial pole data
                val dot = abs(vx * p[0] + vy * p[1] + vz * p[2])
                if (dot >= cosThresh) {
                    val weight = exp(-((1.0 - dot) / sigma) * 1.4)
                    density += weight
                }
            }
            val fv = density.toFloat()
            values[gy * cells + gx] = fv
            if (fv > maxCount) maxCount = fv
        }
    }
    if (maxCount <= 0f) return null
    return DensityGrid(cells = cells, values = values, maxCount = maxCount, totalPoles = planes.size)
}

fun densityColorForNormalized(t: Float): Color {
    val c = t.coerceIn(0f, 1f)
    return when {
        c < 0.25f -> Color(0xFF3B82F6).copy(alpha = 0.16f + c * 0.6f)
        c < 0.50f -> Color(0xFF06B6D4).copy(alpha = 0.34f)
        c < 0.72f -> Color(0xFF10B981).copy(alpha = 0.44f)
        c < 0.88f -> Color(0xFFF59E0B).copy(alpha = 0.56f)
        else -> Color(0xFFDC2626).copy(alpha = 0.68f)
    }
}

fun computeFisherStats(joints: List<StereonetJoint>): FisherStats? {
    val planes = joints.filter { it.type != StereonetFeatureType.LINE }
    if (planes.isEmpty()) return null

    // Align poles into the hemisphere of the principal orientation eigenvector to prevent antipodal cancellation
    val tensor = calculateOrientationTensor(planes) ?: return null
    val ref = tensor.eigenvectors[0]

    var sx = 0.0
    var sy = 0.0
    var sz = 0.0
    planes.forEach { j ->
        val dRad = Math.toRadians(j.dip.toDouble())
        val ddRad = Math.toRadians(j.dipDirection.toDouble())
        var lx = -sin(dRad) * sin(ddRad)
        var ly = -sin(dRad) * cos(ddRad)
        var lz = -cos(dRad)
        if (lx * ref[0] + ly * ref[1] + lz * ref[2] < 0.0) {
            lx = -lx; ly = -ly; lz = -lz
        }
        sx += lx; sy += ly; sz += lz
    }

    val rLen = sqrt(sx * sx + sy * sy + sz * sz)
    if (rLen < 1e-6) return null

    var mx = sx / rLen
    var my = sy / rLen
    var mz = sz / rLen
    if (mz > 0.0) {
        mx = -mx; my = -my; mz = -mz
    }
    val meanPlunge = Math.toDegrees(asin(abs(mz).coerceIn(0.0, 1.0)))
    val meanTrend = (Math.toDegrees(atan2(mx, my)) + 360.0) % 360.0
    val meanDip = (90.0 - meanPlunge).coerceIn(0.0, 90.0)
    val meanDipDir = (meanTrend + 180.0) % 360.0

    val n = planes.size
    val k = if (n > 1) ((n - 1.0) / (n - rLen).coerceAtLeast(1e-4)) else 0.0
    val alpha95 = if (n > 1 && rLen > 1e-4) {
        val term = 1.0 - ((n - rLen) / rLen) * (20.0.pow(1.0 / (n - 1.0)) - 1.0)
        if (term in -1.0..1.0) Math.toDegrees(acos(term)) else 140.0 / sqrt((k * n).coerceAtLeast(1e-4))
    } else 0.0

    return FisherStats(
        n = n,
        meanPlunge = meanPlunge,
        meanTrend = meanTrend,
        meanDip = meanDip,
        meanDipDir = meanDipDir,
        rLength = rLen,
        k = k,
        alpha95 = alpha95
    )
}

fun computeFoldAxis(joints: List<StereonetJoint>): FoldAxisResult? {
    val planes = joints.filter { it.type != StereonetFeatureType.LINE }
    if (planes.size < 2) return null
    val eigen = calculateOrientationTensor(planes) ?: return null
    val s1 = eigen.eigenvalues[0]
    val s2 = eigen.eigenvalues[1]
    val s3 = eigen.eigenvalues[2]
    val e3 = eigen.eigenvectors[2]
    var tx = e3[0]
    var ty = e3[1]
    var tz = e3[2]
    if (tz > 0.0) {
        tx = -tx; ty = -ty; tz = -tz
    }
    val plunge = Math.toDegrees(asin(abs(tz).coerceIn(0.0, 1.0)))
    val trend = (Math.toDegrees(atan2(tx, ty)) + 360.0) % 360.0
    val girdleDip = (90.0 - plunge).coerceIn(0.0, 90.0)
    val girdleDipDir = (trend + 180.0) % 360.0
    val cyl = if (s1 > 1e-6) (((s2 - s3) / s1) * 100.0).coerceIn(0.0, 100.0) else 0.0
    return FoldAxisResult(
        plunge = plunge,
        trend = trend,
        girdleDip = girdleDip,
        girdleDipDir = girdleDipDir,
        cylindricityPercent = cyl
    )
}

fun computeStrikeRoseBins(joints: List<StereonetJoint>, binSizeDeg: Int = 15): IntArray {
    val numBins = 360 / binSizeDeg
    val bins = IntArray(numBins)
    joints.filter { it.type != StereonetFeatureType.LINE }.forEach { j ->
        val strike = ((j.dipDirection - 90 + 360) % 360)
        val oppStrike = (strike + 180) % 360
        bins[(strike / binSizeDeg).coerceIn(0, numBins - 1)]++
        bins[(oppStrike / binSizeDeg).coerceIn(0, numBins - 1)]++
    }
    return bins
}

@Composable
fun StrikeRoseDiagram(
    joints: List<StereonetJoint>,
    theme: StereonetTheme,
    modifier: Modifier = Modifier
) {
    val binSize = 15
    val bins = remember(joints) { computeStrikeRoseBins(joints, binSize) }
    val maxBin = bins.maxOrNull() ?: 0
    val dominantIndex = bins.indices.take(bins.size / 2).maxByOrNull { bins[it] } ?: 0
    val dominantStart = dominantIndex * binSize
    val dominantEnd = dominantStart + binSize
    val bgCol = when (theme) {
        StereonetTheme.OBSIDIAN -> Color(0xFF0F172A)
        StereonetTheme.SLATE -> Color(0xFF1E293B)
        StereonetTheme.PAPER -> Color(0xFFFFFFFF)
        StereonetTheme.TERMINAL -> Color(0xFF0B1120)
    }
    val gridCol = if (theme == StereonetTheme.PAPER) Color(0xFFCBD5E1) else Color(0xFF475569)
    val labelCol = if (theme == StereonetTheme.PAPER) Color(0xFF0F172A) else Color(0xFFE2E8F0)
    val petalCol = if (theme == StereonetTheme.PAPER) Color(0xFF0D47A1) else Color(0xFF38BDF8)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgCol)
            .border(1.dp, gridCol.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Strike Rose Diagram (15° bins)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = labelCol
            )
            Text(
                text = if (maxBin > 0) "Peak: ${dominantStart}°–${dominantEnd}° (${bins[dominantIndex]})" else "No planes",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = petalCol
            )
        }
        val textPaint = remember {
            android.graphics.Paint().apply {
                isAntiAlias = true
                textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            }
        }
        val petalPath = remember { Path() }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = (min(size.width, size.height) / 2f) - 20f
            if (r <= 10f) return@Canvas

            listOf(0.33f, 0.66f, 1f).forEach { frac ->
                drawCircle(
                    color = gridCol.copy(alpha = if (frac == 1f) 0.9f else 0.45f),
                    radius = r * frac,
                    center = Offset(cx, cy),
                    style = Stroke(width = if (frac == 1f) 1.5.dp.toPx() else 0.7.dp.toPx())
                )
            }
            for (deg in 0 until 360 step 30) {
                val rad = Math.toRadians(deg.toDouble())
                drawLine(
                    color = gridCol.copy(alpha = 0.35f),
                    start = Offset(cx, cy),
                    end = Offset(cx + r * sin(rad).toFloat(), cy - r * cos(rad).toFloat()),
                    strokeWidth = 0.7.dp.toPx()
                )
            }
            if (maxBin > 0) {
                bins.forEachIndexed { idx, count ->
                    if (count <= 0) return@forEachIndexed
                    val pr = r * (count.toFloat() / maxBin.toFloat())
                    val a0 = Math.toRadians((idx * binSize).toDouble())
                    val a1 = Math.toRadians(((idx + 1) * binSize).toDouble())
                    petalPath.reset()
                    petalPath.moveTo(cx, cy)
                    petalPath.lineTo(cx + pr * sin(a0).toFloat(), cy - pr * cos(a0).toFloat())
                    val mid = (a0 + a1) / 2.0
                    petalPath.lineTo(cx + pr * sin(mid).toFloat(), cy - pr * cos(mid).toFloat())
                    petalPath.lineTo(cx + pr * sin(a1).toFloat(), cy - pr * cos(a1).toFloat())
                    petalPath.close()
                    drawPath(petalPath, color = petalCol.copy(alpha = 0.62f))
                    drawPath(petalPath, color = petalCol, style = Stroke(width = 1.dp.toPx()))
                }
            }
            textPaint.color = labelCol.toArgb()
            textPaint.textSize = 10.dp.toPx()
            drawContext.canvas.nativeCanvas.drawText("N", cx, cy - r - 6f, textPaint)
            drawContext.canvas.nativeCanvas.drawText("S", cx, cy + r + 14f, textPaint)
            drawContext.canvas.nativeCanvas.drawText("E", cx + r + 10f, cy + 4f, textPaint)
            drawContext.canvas.nativeCanvas.drawText("W", cx - r - 10f, cy + 4f, textPaint)
        }
    }
}
