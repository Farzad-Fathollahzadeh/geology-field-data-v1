package com.example

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// -------------------------------------------------------------------------
// REUSABLE GEOLOGICAL INSTRUMENT & CALCULATION COMPOSABLES
// -------------------------------------------------------------------------
fun getCardinalDirection(angleString: String): String {
    val angle = angleString.toIntOrNull() ?: return "N"
    val normalizedAngle = ((angle % 360) + 360) % 360
    return when (normalizedAngle) {
        in 338..360, in 0..22 -> "N"
        in 23..67 -> "NE"
        in 68..112 -> "E"
        in 113..157 -> "SE"
        in 158..202 -> "S"
        in 203..247 -> "SW"
        in 248..292 -> "W"
        in 293..337 -> "NW"
        else -> "N"
    }
}

fun classifySandstoneQFL(q: Float, f: Float, l: Float): String {
    val total = q + f + l
    if (total <= 0f) return "Sandstone (Indeterminate)"
    val qNorm = (q / total) * 100f
    val fNorm = (f / total) * 100f
    val lNorm = (l / total) * 100f
    
    val fRatio = if ((fNorm + lNorm) > 0f) fNorm / (fNorm + lNorm) else 0.5f

    return when {
        qNorm >= 95f -> "Quartz Arenite (Pure Quartz)"
        qNorm >= 75f -> {
            if (fRatio > 0.5f) "Subarkose (Quartz-Feldspar)"
            else "Sublitharenite (Quartz-Lithic)"
        }
        else -> {
            if (fRatio > 0.5f) "Arkose / Feldspathic Arenite"
            else "Litharenite (Feldspathic-Lithics)"
        }
    }
}

fun classifyPlutonicQAP(q: Float, a: Float, p: Float): String {
    if (q >= 90f) return "Quartzolite"
    if (q >= 60f) return "Quartz-rich Granitoid"
    
    val totalFeldspar = a + p
    if (totalFeldspar <= 0f) return "Plutonic Rock (Indeterminate)"
    val pRatio = p / totalFeldspar
    
    if (q >= 20f) {
        return when {
            pRatio < 0.10f -> "Alkali Feldspar Granite"
            pRatio < 0.35f -> "Syenogranite (Granite)"
            pRatio < 0.65f -> "Monzogranite"
            pRatio < 0.90f -> "Granodiorite"
            else -> "Tonalite"
        }
    } else if (q >= 5f) {
        return when {
            pRatio < 0.10f -> "Quartz Alkali Feldspar Syenite"
            pRatio < 0.35f -> "Quartz Syenite"
            pRatio < 0.65f -> "Quartz Monzonite"
            pRatio < 0.90f -> "Quartz Monzodiorite"
            else -> "Quartz Diorite / Quartz Gabbro"
        }
    } else {
        return when {
            pRatio < 0.10f -> "Alkali Feldspar Syenite"
            pRatio < 0.35f -> "Syenite"
            pRatio < 0.65f -> "Monzonite"
            pRatio < 0.90f -> "Monzodiorite / Monzogabbro"
            else -> "Diorite / Gabbro / Anorthosite"
        }
    }
}

fun classifyVolcanicQAP(q: Float, a: Float, p: Float): String {
    if (q >= 90f) return "Quartzolite (Volcanic tuff equivalent / Silexite)"
    if (q >= 60f) return "Quartz-rich Glassy/Aphanitic Rock (Acid Tuff)"
    
    val totalFeldspar = a + p
    if (totalFeldspar <= 0f) return "Volcanic Rock (Indeterminate)"
    val pRatio = p / totalFeldspar
    
    if (q >= 20f) {
        return when {
            pRatio < 0.10f -> "Alkali Feldspar Rhyolite"
            pRatio < 0.35f -> "Rhyolite (Granite equivalent)"
            pRatio < 0.65f -> "Rhyodacite / Dacite"
            pRatio < 0.90f -> "Dacite"
            else -> "Plagidacite / Quartz Andesite"
        }
    } else if (q >= 5f) {
        return when {
            pRatio < 0.10f -> "Quartz Alkali Feldspar Trachyte"
            pRatio < 0.35f -> "Quartz Trachyte"
            pRatio < 0.65f -> "Quartz Latite"
            pRatio < 0.90f -> "Quartz Latite-Andesite"
            else -> "Quartz Andesite / Quartz Basalt"
        }
    } else {
        return when {
            pRatio < 0.10f -> "Alkali Feldspar Trachyte"
            pRatio < 0.35f -> "Trachyte"
            pRatio < 0.65f -> "Latite"
            pRatio < 0.90f -> "Latite-Andesite / Mugearite"
            else -> "Andesite / Basalt (Aphanitic)"
        }
    }
}

fun classifySedimentaryMixedQCC(q: Float, c: Float, clay: Float): String {
    val total = q + c + clay
    if (total <= 0f) return "Mixed Clay-Lime-Silica Rock (Indeterminate)"
    val qNorm = (q / total) * 100f
    val cNorm = (c / total) * 100f
    val clayNorm = (clay / total) * 100f

    return when {
        // High Sandy / Siliceous
        qNorm >= 90f -> "Pure Quartz Arenite (Siliceous Sandstone)"
        qNorm >= 50f -> {
            when {
                cNorm >= 30f -> "Calcareous Sandstone / Sandy Limestone transition"
                clayNorm >= 30f -> "Argillaceous Sandstone"
                else -> "Quartzose Sandstone (Siliceous Mixed)"
            }
        }
        // High Carbonate
        cNorm >= 90f -> "Pure Limestone / Chalk (Carbonate)"
        cNorm >= 50f -> {
            when {
                qNorm >= 30f -> "Sandy Limestone (Calcite-Rich)"
                clayNorm >= 30f -> "Marly Limestone / Margel (Calc-Clay)"
                else -> "Dolostone / Limestone"
            }
        }
        // High Shale / Clay
        clayNorm >= 90f -> "Pure Claystone / Mudshale"
        clayNorm >= 50f -> {
            when {
                qNorm >= 30f -> "Silty Shale / Sandy Mudstone"
                cNorm >= 30f -> "Calcareous Shale / Marl"
                else -> "Pelitic Mudstone / Shale"
            }
        }
        // Evenly Mixed
        else -> "Mixed Calcareous Argillaceous Sandstone / Greywacke"
    }
}

fun classifyCarbonateDunham(
    grainPercent: Float,
    mudPercent: Float,
    boundOrganic: Boolean,
    crystallineTexture: Boolean
): String {
    if (crystallineTexture) return "Crystalline Carbonate (Texture Not Recognizable)"
    if (boundOrganic) return "Boundstone (Organic components bound together during deposition)"
    val total = grainPercent + mudPercent
    if (total <= 0f) return "Limestone / Carbonate (Indeterminate)"
    val grainRatio = grainPercent / total
    
    return if (mudPercent > 0.1f) {
        if (grainRatio < 0.10f) {
            "Mudstone (< 10% grains, Mud-supported Carbonate)"
        } else if (grainRatio < 0.50f) {
            "Wackestone (> 10% grains, Mud-supported Lime)"
        } else {
            "Packstone (Grain-supported Carbonate with muddy matrix)"
        }
    } else {
        "Grainstone (Grain-supported Carbonate, containing no Lime Mud)"
    }
}

fun classifyMetamorphic(tempC: Float, depthKm: Float, protolith: String): String {
    val pressureKb = depthKm * 0.27f
    val facies = when {
        tempC < 150f -> "Low-Temperature Diagenetic Zone"
        tempC < 300f -> "Zeolite / Prehnite-Pumpellyite Facies"
        pressureKb < 2.5f -> "Sanidinite / Hornfels Facies (Contact Metamorphism)"
        pressureKb >= 10f && tempC >= 600f -> "Eclogite Facies (High-Pressure Mantle Zone)"
        pressureKb >= 8f && tempC in 300f..500f -> "Blueschist Facies (Subduction Metamorphism)"
        tempC in 300f..450f -> "Greenschist Facies (Low-Grade Regional)"
        tempC in 450f..650f -> "Amphibolite Facies (Medium-to-High Regional)"
        tempC >= 650f -> "Granulite Facies (High-Grade Crustal)"
        else -> "Greenschist-Amphibolite Transition Facies"
    }

    val rockName = when (protolith.lowercase().trim()) {
        "shale", "mudstone", "claystone" -> {
            when {
                tempC < 250f -> "Slate"
                tempC < 400f -> "Phyllite"
                tempC < 600f -> "Mica Schist (Quartz-Mica-Garnet)"
                else -> "Paragneiss / Migmatite"
            }
        }
        "basalt", "gabbro", "volcanic" -> {
            when {
                facies.contains("Blueschist") -> "Blueschist"
                facies.contains("Greenschist") -> "Greenschist / Greenstone"
                facies.contains("Amphibolite") -> "Amphibolite (Hornblende rock)"
                facies.contains("Eclogite") -> "Eclogite (Omphacite-Garnet)"
                else -> "Metabasite / Greenstone"
            }
        }
        "limestone", "dolostone", "carbonate" -> {
            if (tempC >= 200f) "Marble" else "Metacalcite / Carbonate Slate"
        }
        "sandstone", "quartzose", "silica" -> {
            if (tempC >= 200f) "Quartzite" else "Meta-sandstone"
        }
        "granite", "rhyolite" -> {
            if (tempC >= 500f) "Orthogneiss (Granitic Gneiss)" else "Meta-granitoid"
        }
        else -> {
            when {
                tempC < 300f -> "Meta-rock"
                tempC < 550f -> "Schistose Crystal Rock"
                else -> "Foliated Gneiss"
            }
        }
    }

    return "$rockName ($facies)"
}

@Composable
fun GeologicalCompassDial(
    strike: String,
    dip: String,
    dipDirection: String,
    onStrikeChange: (String) -> Unit,
    onDipChange: (String) -> Unit,
    onDipDirectionChange: (String) -> Unit,
    autoCalcDipDir: Boolean,
    modifier: Modifier = Modifier
) {
    val strikeVal = strike.toIntOrNull() ?: 0
    val dipVal = dip.toIntOrNull() ?: 0
    val dipDirVal = dipDirection.toIntOrNull() ?: 0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Interactive Clinometer Compass Tool",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    .pointerInput(autoCalcDipDir) {
                        detectTapGestures { offset ->
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            var angle = Math.toDegrees(Math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
                            angle = (angle + 90f + 360f) % 360f
                            val newStrike = angle.toInt()
                            onStrikeChange(newStrike.toString())
                            if (autoCalcDipDir) {
                                val newDipDir = (newStrike + 90) % 360
                                onDipDirectionChange(String.format(Locale.ROOT, "%03d", newDipDir))
                            }
                        }
                    }
                    .pointerInput(autoCalcDipDir) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = change.position.x - cx
                            val dy = change.position.y - cy
                            var angle = Math.toDegrees(Math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
                            angle = (angle + 90f + 360f) % 360f
                            val newStrike = angle.toInt()
                            onStrikeChange(newStrike.toString())
                            if (autoCalcDipDir) {
                                val newDipDir = (newStrike + 90) % 360
                                onDipDirectionChange(String.format(Locale.ROOT, "%03d", newDipDir))
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2, size.height / 2)
                    val r = size.width / 2

                    drawCircle(
                        color = Color.LightGray.copy(alpha = 0.3f),
                        radius = r - 10,
                        style = Stroke(1f)
                    )

                    drawContext.canvas.nativeCanvas.apply {
                        val paint = android.graphics.Paint().apply {
                            color = android.graphics.Color.GRAY
                            textSize = 24f
                            textAlign = android.graphics.Paint.Align.CENTER
                            typeface = android.graphics.Typeface.DEFAULT_BOLD
                        }
                        drawText("N", center.x, 24f, paint)
                        drawText("S", center.x, size.height - 8f, paint)
                        drawText("E", size.width - 20f, center.y + 8f, paint)
                        drawText("W", 20f, center.y + 8f, paint)
                    }

                    val strikeRad = Math.toRadians((strikeVal - 90).toDouble())
                    val strikeX1 = center.x + (r - 12) * Math.cos(strikeRad).toFloat()
                    val strikeY1 = center.y + (r - 12) * Math.sin(strikeRad).toFloat()
                    val strikeX2 = center.x - (r - 12) * Math.cos(strikeRad).toFloat()
                    val strikeY2 = center.y - (r - 12) * Math.sin(strikeRad).toFloat()

                    drawLine(
                        color = Color(0xFFE53935),
                        start = Offset(strikeX1, strikeY1),
                        end = Offset(strikeX2, strikeY2),
                        strokeWidth = 4f
                    )

                    val dipDirRad = Math.toRadians((dipDirVal - 90).toDouble())
                    val dipLength = (r - 20) * (dipVal / 90f)
                    val dipX = center.x + dipLength * Math.cos(dipDirRad).toFloat()
                    val dipY = center.y + dipLength * Math.sin(dipDirRad).toFloat()

                    drawLine(
                        color = Color(0xFF1E88E5),
                        start = center,
                        end = Offset(dipX, dipY),
                        strokeWidth = 6f
                    )
                    drawCircle(
                        color = Color(0xFF1E88E5),
                        radius = 6f,
                        center = Offset(dipX, dipY)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Strike: ${strikeVal}°",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = getCardinalDirection(strikeVal.toString()),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                Slider(
                    value = strikeVal.toFloat(),
                    onValueChange = {
                        val newStrike = it.toInt()
                        onStrikeChange(newStrike.toString())
                        if (autoCalcDipDir) {
                            val newDipDir = (newStrike + 90) % 360
                            onDipDirectionChange(String.format(Locale.ROOT, "%03d", newDipDir))
                        }
                    },
                    valueRange = 0f..360f,
                    modifier = Modifier.height(28.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Dip: ${dipVal}°",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (dipVal < 20) "Flat" else if (dipVal < 60) "Moderate" else "Steep",
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Slider(
                    value = dipVal.toFloat(),
                    onValueChange = {
                        onDipChange(it.toInt().toString())
                    },
                    valueRange = 0f..90f,
                    modifier = Modifier.height(28.dp)
                )
            }
        }
        Text(
            text = "Tap or drag compass visually to configure measurements on-the-field.",
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
        )
    }
}

@Composable
fun RecentObservationsTimeline(
    allObservations: List<Observation>,
    onNavigateToTab: (MainTab) -> Unit
) {
    val recentObs = allObservations.sortedByDescending { it.createdAt }.take(3)

    Card(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Recent Field Journal",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                
                TextButton(
                    onClick = { onNavigateToTab(MainTab.GeologicalMapping) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(26.dp)
                ) {
                    Text("View Journal", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (recentObs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "No recent field notes. Click 'Seeding' in settings to load rich test dataset!",
                            fontSize = 9.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    recentObs.forEach { obs ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(20.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(
                                            when (obs.observationType) {
                                                "Lithology" -> Color(0xFF1E88E5)
                                                "Alteration" -> Color(0xFFE65100)
                                                "Fault", "Joint", "Vein", "Structure" -> Color(0xFF15803D)
                                                "Mineralization" -> Color(0xFFFFB020)
                                                else -> MaterialTheme.colorScheme.primary
                                            },
                                            CircleShape
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .width(1.5.dp)
                                        .height(30.dp)
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val typeLabel = when (obs.observationType) {
                                        "Lithology" -> "Lithology: ${obs.lithologyType ?: "Rock Unit"}"
                                        "Alteration" -> "Alteration: ${obs.alterationType ?: "Index"}"
                                        "Fault" -> "Fault: ${obs.faultType ?: "Fracture"}"
                                        "Mineralization" -> "Mineralization"
                                        else -> obs.observationType
                                    }
                                    Text(
                                        text = typeLabel,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date(obs.createdAt))
                                    Text(
                                        text = timeStr,
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = obs.notes ?: "No descriptive remarks logged.",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GeotechnicalUnitConverter() {
    var expanded by remember { mutableStateOf(false) }
    var inputVal by remember { mutableStateOf("100") }
    // 0: MPa to psi, 1: psi to MPa, 2: g/cm3 to kg/m3, 3: kg/m3 to g/cm3, 4: meters to ft, 5: ft to meters
    var conversionType by remember { mutableStateOf(0) }

    val types = listOf(
        "UCS Strength: MPa ➔ psi",
        "UCS Strength: psi ➔ MPa",
        "Rock Density: g/cm³ ➔ kg/m³",
        "Rock Density: kg/m³ ➔ g/cm³",
        "Core Length: meters ➔ feet",
        "Core Length: feet ➔ meters"
    )

    val d = inputVal.toDoubleOrNull() ?: 0.0
    val outputVal = when (conversionType) {
        0 -> d * 145.0377
        1 -> d / 145.0377
        2 -> d * 1000.0
        3 -> d / 1000.0
        4 -> d * 3.28084
        5 -> d / 3.28084
        else -> 0.0
    }

    val outputUnit = when (conversionType) {
        0 -> "psi"
        1 -> "MPa"
        2 -> "kg/m³"
        3 -> "g/cm³"
        4 -> "ft"
        5 -> "m"
        else -> ""
    }

    val inputUnit = when (conversionType) {
        0 -> "MPa"
        1 -> "psi"
        2 -> "g/cm³"
        3 -> "kg/m³"
        4 -> "m"
        5 -> "ft"
        else -> ""
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.animateContentSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Calculate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Geotechnical Unit Converter",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (expanded) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Quick calculator and standard rock mechanics unit converter for field actions:",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    var menuExpanded by remember { mutableStateOf(false) }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(types[conversionType], fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            modifier = Modifier.fillMaxWidth(0.9f)
                        ) {
                            types.forEachIndexed { index, label ->
                                DropdownMenuItem(
                                    text = { Text(label, fontSize = 11.sp) },
                                    onClick = {
                                        conversionType = index
                                        menuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputVal,
                            onValueChange = { inputVal = it },
                            label = { Text("Input Value ($inputUnit)", fontSize = 10.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )

                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f))
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "${String.format(Locale.US, "%.3f", outputVal)} $outputUnit",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
