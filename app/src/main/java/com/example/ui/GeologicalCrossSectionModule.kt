package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.GeologyViewModel
import com.example.MainTab
import java.text.DecimalFormat
import java.util.Locale
import kotlin.math.*

// -------------------------------------------------------------
// Geological Cross-Section Data Models
// -------------------------------------------------------------

enum class TopoProfileType(val enName: String) {
    HILL("Ridge / Hill"),
    VALLEY("Valley / Depr."),
    SLOPE("Uniform Slope"),
    PLATEAU("Flat Plateau"),
    ANTICLINE_LAND("Folded Land")
}

enum class LithoPattern(val enName: String, val color: Color) {
    LIMESTONE("Limestone", Color(0xFF64B5F6)),
    DOLOMITE("Dolomite", Color(0xFF4FC3F7)),
    SANDSTONE("Sandstone", Color(0xFFFFD54F)),
    SHALE("Shale / Siltstone", Color(0xFFA1887F)),
    CONGLOMERATE("Conglomerate", Color(0xFFFF8A65)),
    BASALT("Basalt / Volcanic", Color(0xFF78909C)),
    ANDESITE("Andesite", Color(0xFF8D6E63)),
    GRANITE("Granite / Plutonic", Color(0xFFF06292)),
    SCHIST("Schist / Metamorphic", Color(0xFF81C784)),
    ALLUVIUM("Quaternary Alluvium", Color(0xFFFFE082))
}

data class GeoFormationLayer(
    val id: String,
    val name: String,
    val pattern: LithoPattern,
    val trueThickness: Double, // in meters
    val trueDip: Double, // 0 to 90 degrees
    val trueDipDir: Double // 0 to 360 azimuth
)

data class GeoFault(
    val enabled: Boolean = true,
    val faultName: String = "Fault F-1",
    val positionRatio: Float = 0.55f, // 0.0 to 1.0 along the section
    val dipAngle: Double = 65.0, // Dip angle of fault plane (e.g. 60 deg)
    val dipDirectionRight: Boolean = true, // dips towards right or left of section
    val verticalThrow: Double = 60.0 // displacement in meters (positive = downthrown block)
)

// -------------------------------------------------------------
// Geological Cross-Section Component
// -------------------------------------------------------------

private fun matchLithoPatternFromName(raw: String): LithoPattern {
    val s = raw.lowercase(Locale.US)
    return when {
        s.contains("limestone") || s.contains("carbonate") -> LithoPattern.LIMESTONE
        s.contains("dolomit") -> LithoPattern.DOLOMITE
        s.contains("sand") -> LithoPattern.SANDSTONE
        s.contains("shale") || s.contains("marl") || s.contains("silt") -> LithoPattern.SHALE
        s.contains("conglom") -> LithoPattern.CONGLOMERATE
        s.contains("basalt") -> LithoPattern.BASALT
        s.contains("andesit") || s.contains("dacit") -> LithoPattern.ANDESITE
        s.contains("gran") || s.contains("diorit") -> LithoPattern.GRANITE
        s.contains("schist") || s.contains("gneiss") -> LithoPattern.SCHIST
        s.contains("alluv") || s.contains("soil") -> LithoPattern.ALLUVIUM
        else -> LithoPattern.LIMESTONE
    }
}

@Composable
fun GeologicalCrossSectionModule(
    viewModel: GeologyViewModel? = null
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val isDark = com.example.ui.theme.isAppDarkTheme()

    // Section Parameters
    var sectionAzimuthStr by remember { mutableStateOf("045") }
    var sectionLengthStr by remember { mutableStateOf("1000") }
    var selectedTopoType by remember { mutableStateOf(TopoProfileType.HILL) }
    var baseElevationStr by remember { mutableStateOf("1600") }
    var maxElevationRelStr by remember { mutableStateOf("180") }

    // Fault Parameters
    var hasFault by remember { mutableStateOf(true) }
    var faultDipStr by remember { mutableStateOf("60") }
    var faultThrowStr by remember { mutableStateOf("45") }
    var faultDipRight by remember { mutableStateOf(false) }

    // Formations List
    var formations by remember {
        mutableStateOf(
            listOf(
                GeoFormationLayer(
                    id = "1",
                    name = "Qom Fm (Limestone)",
                    pattern = LithoPattern.LIMESTONE,
                    trueThickness = 120.0,
                    trueDip = 35.0,
                    trueDipDir = 40.0
                ),
                GeoFormationLayer(
                    id = "2",
                    name = "Upper Red Sandstone",
                    pattern = LithoPattern.SANDSTONE,
                    trueThickness = 180.0,
                    trueDip = 38.0,
                    trueDipDir = 45.0
                ),
                GeoFormationLayer(
                    id = "3",
                    name = "Karaj Fm (Shale)",
                    pattern = LithoPattern.SHALE,
                    trueThickness = 140.0,
                    trueDip = 40.0,
                    trueDipDir = 50.0
                ),
                GeoFormationLayer(
                    id = "4",
                    name = "Basal Conglomerate",
                    pattern = LithoPattern.CONGLOMERATE,
                    trueThickness = 90.0,
                    trueDip = 42.0,
                    trueDipDir = 55.0
                )
            )
        )
    }

    // Modal / Layer Add State
    var showAddLayerDialog by remember { mutableStateOf(false) }
    var newLayerName by remember { mutableStateOf("") }
    var newLayerPattern by remember { mutableStateOf(LithoPattern.LIMESTONE) }
    var newLayerThickness by remember { mutableStateOf("100") }
    var newLayerDip by remember { mutableStateOf("30") }
    var newLayerDipDir by remember { mutableStateOf("045") }

    val sectionAzimuth = sectionAzimuthStr.toDoubleOrNull() ?: 45.0
    val sectionLength = (sectionLengthStr.toDoubleOrNull() ?: 1000.0).coerceAtLeast(100.0)
    val baseElevation = baseElevationStr.toDoubleOrNull() ?: 1600.0
    val maxRelElevation = maxElevationRelStr.toDoubleOrNull() ?: 180.0
    val faultDip = faultDipStr.toDoubleOrNull() ?: 60.0
    val faultThrow = faultThrowStr.toDoubleOrNull() ?: 45.0

    var activeMapSeedSummary by remember { mutableStateOf<String?>(null) }
    val pendingCrossSectionState = viewModel?.pendingCrossSection?.collectAsStateWithLifecycle()
    val pendingCrossSection = pendingCrossSectionState?.value

    LaunchedEffect(pendingCrossSection) {
        val req = pendingCrossSection ?: return@LaunchedEffect
        sectionAzimuthStr = String.format(Locale.US, "%03d", req.azimuthDeg)
        sectionLengthStr = req.lengthMeters.toInt().coerceAtLeast(150).toString()
        baseElevationStr = req.baseElevationM.toInt().toString()
        maxElevationRelStr = req.reliefM.toInt().coerceIn(30, 1500).toString()
        hasFault = req.hasFault
        faultDipStr = req.faultDip.toInt().coerceIn(15, 89).toString()
        if (req.seedFormations.isNotEmpty()) {
            formations = req.seedFormations.mapIndexed { idx, seed ->
                GeoFormationLayer(
                    id = "map_${req.seq}_$idx",
                    name = seed.name,
                    pattern = matchLithoPatternFromName(seed.lithologyName),
                    trueThickness = seed.thicknessMeters.coerceIn(30.0, 500.0),
                    trueDip = seed.trueDip.coerceIn(1.0, 89.0),
                    trueDipDir = seed.trueDipDir.coerceIn(0.0, 359.0)
                )
            }
        }
        activeMapSeedSummary = req.summary
        viewModel.consumePendingCrossSection()
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (activeMapSeedSummary != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Timeline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Profile Seeded from Map Line A–A'",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = activeMapSeedSummary ?: "",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (viewModel != null) {
                        FilledTonalButton(
                            onClick = { viewModel.navigateToTab(MainTab.Map) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Back to Map", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        // Hero Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f)
            ),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoGraph,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Geological Cross-Section Generator",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "Interactive structural profile based on section bearing, apparent dips, stratigraphy & faults",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 14.5.sp
                    )
                }
            }
        }

        // Section Setup Controls
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Section Line & Topography Setup",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = sectionAzimuthStr,
                        onValueChange = { sectionAzimuthStr = it },
                        label = { Text("Section Bearing (°)", fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = sectionLengthStr,
                        onValueChange = { sectionLengthStr = it },
                        label = { Text("Length (m)", fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = baseElevationStr,
                        onValueChange = { baseElevationStr = it },
                        label = { Text("Base Elev (m)", fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = maxElevationRelStr,
                        onValueChange = { maxElevationRelStr = it },
                        label = { Text("Rel. Relief (m)", fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                // Topo Type Selection
                Text(
                    text = "Ground Topography Form:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TopoProfileType.values().forEach { t ->
                        FilterChip(
                            selected = selectedTopoType == t,
                            onClick = { selectedTopoType = t },
                            label = { Text(t.enName, fontSize = 10.sp) },
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }
            }
        }

        // Live Interactive Canvas View
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )
                        Text(
                            text = "Live Geological Cross-Section",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = "Az: ${sectionAzimuth.toInt()}° | L: ${sectionLength.toInt()}m",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // The Canvas Renderer (High contrast crisp white in sunlight/light mode, deep slate in dark mode)
                val canvasContainerBg = if (isDark) Color(0xFF0F172A) else Color(0xFFFFFFFF)
                val canvasContainerBorder = if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .background(canvasContainerBg, RoundedCornerShape(12.dp))
                        .border(1.dp, canvasContainerBorder, RoundedCornerShape(12.dp))
                ) {
                    GeologicalCrossSectionCanvas(
                        sectionAzimuth = sectionAzimuth,
                        sectionLength = sectionLength,
                        baseElevation = baseElevation,
                        maxRelElevation = maxRelElevation,
                        topoType = selectedTopoType,
                        formations = formations,
                        fault = GeoFault(
                            enabled = hasFault,
                            faultName = "F-1",
                            positionRatio = 0.58f,
                            dipAngle = faultDip,
                            dipDirectionRight = faultDipRight,
                            verticalThrow = faultThrow
                        ),
                        isDark = isDark
                    )
                }

                // Legend row
                Text(
                    text = "Formation Legend & Apparent Dips:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    formations.forEachIndexed { idx, layer ->
                        val apparentDip = calculateApparentDip(layer.trueDip, layer.trueDipDir, sectionAzimuth)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(layer.pattern.color, RoundedCornerShape(3.dp))
                                )
                                Text(
                                    text = "${idx + 1}. ${layer.name}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "h=${layer.trueThickness.toInt()}m",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Dip: ${layer.trueDip.toInt()}° ➔ App: ${String.format(Locale.US, "%.1f°", apparentDip)}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fault Control Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Structural Fault in Section",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Switch(
                        checked = hasFault,
                        onCheckedChange = { hasFault = it }
                    )
                }

                if (hasFault) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = faultDipStr,
                            onValueChange = { faultDipStr = it },
                            label = { Text("Fault Dip (°)", fontSize = 10.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )

                        OutlinedTextField(
                            value = faultThrowStr,
                            onValueChange = { faultThrowStr = it },
                            label = { Text("Fault Throw (m)", fontSize = 10.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Fault Dip Direction:",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilterChip(
                            selected = !faultDipRight,
                            onClick = { faultDipRight = false },
                            label = { Text("Left (SW)", fontSize = 10.sp) },
                            shape = RoundedCornerShape(8.dp)
                        )
                        FilterChip(
                            selected = faultDipRight,
                            onClick = { faultDipRight = true },
                            label = { Text("Right (NE)", fontSize = 10.sp) },
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }
            }
        }

        // Layer Management Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Layer & Formation Manager",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Button(
                        onClick = {
                            newLayerName = ""
                            newLayerThickness = "100"
                            newLayerDip = "30"
                            newLayerDipDir = sectionAzimuthStr
                            showAddLayerDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Layer", fontSize = 11.sp)
                    }
                }

                formations.forEachIndexed { index, layer ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(layer.pattern.color, RoundedCornerShape(6.dp))
                            )
                            Column {
                                Text(
                                    text = layer.name,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${layer.pattern.enName} | h=${layer.trueThickness}m | Strike/Dip: ${layer.trueDipDir.toInt()}°/${layer.trueDip.toInt()}°",
                                    fontSize = 9.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (formations.size > 1) {
                                    formations = formations.filterIndexed { i, _ -> i != index }
                                }
                            },
                            enabled = formations.size > 1,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = if (formations.size > 1) MaterialTheme.colorScheme.error else Color.Gray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Action Buttons: Copy / Share Cross-Section Summary
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val sb = StringBuilder()
                    sb.append("=== GEOLOGICAL CROSS-SECTION REPORT ===\n")
                    sb.append("Section Azimuth: $sectionAzimuth°\n")
                    sb.append("Section Length: $sectionLength m\n")
                    sb.append("Base Elevation: $baseElevation m (Relief: $maxRelElevation m)\n")
                    sb.append("Topography Type: ${selectedTopoType.enName}\n")
                    if (hasFault) {
                        sb.append("Fault: F-1 (Dip: $faultDip°, Throw: $faultThrow m)\n")
                    }
                    sb.append("\n--- STRATIGRAPHIC UNITS ---\n")
                    formations.forEachIndexed { i, f ->
                        val appDip = calculateApparentDip(f.trueDip, f.trueDipDir, sectionAzimuth)
                        sb.append("${i + 1}. ${f.name} (${f.pattern.enName}): TrueThick=${f.trueThickness}m, TrueDip=${f.trueDip}°, DipDir=${f.trueDipDir}°, ApparentDip=${String.format(Locale.US, "%.1f°", appDip)}\n")
                    }
                    clipboardManager.setText(AnnotatedString(sb.toString()))
                    android.widget.Toast.makeText(context, "Cross-section data copied", android.widget.Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Section Summary", fontSize = 11.sp)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    // Full-Screen Add Formation Screen
    if (showAddLayerDialog) {
        BackHandler { showAddLayerDialog = false }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showAddLayerDialog = false },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Add Formation to Section",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = newLayerName,
                        onValueChange = { newLayerName = it },
                        label = { Text("Formation Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    Text("Lithology Pattern:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LithoPattern.values().forEach { lp ->
                            FilterChip(
                                selected = newLayerPattern == lp,
                                onClick = { newLayerPattern = lp },
                                label = { Text(lp.enName, fontSize = 11.sp) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = newLayerThickness,
                            onValueChange = { newLayerThickness = it },
                            label = { Text("True Thickness (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = newLayerDip,
                            onValueChange = { newLayerDip = it },
                            label = { Text("True Dip (°)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                    }

                    OutlinedTextField(
                        value = newLayerDipDir,
                        onValueChange = { newLayerDipDir = it },
                        label = { Text("True Dip Direction (°)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAddLayerDialog = false },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val th = newLayerThickness.toDoubleOrNull() ?: 80.0
                                val d = (newLayerDip.toDoubleOrNull() ?: 30.0).coerceIn(0.0, 90.0)
                                val dd = (newLayerDipDir.toDoubleOrNull() ?: 45.0).coerceIn(0.0, 360.0)
                                val nm = if (newLayerName.isBlank()) "${newLayerPattern.enName} Unit" else newLayerName

                                formations = formations + GeoFormationLayer(
                                    id = (formations.size + 1).toString(),
                                    name = nm,
                                    pattern = newLayerPattern,
                                    trueThickness = th,
                                    trueDip = d,
                                    trueDipDir = dd
                                )
                                showAddLayerDialog = false
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Add Layer", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
    }
}

// -------------------------------------------------------------
// Geological Cross-Section Canvas
// -------------------------------------------------------------

@Composable
fun GeologicalCrossSectionCanvas(
    sectionAzimuth: Double,
    sectionLength: Double,
    baseElevation: Double,
    maxRelElevation: Double,
    topoType: TopoProfileType,
    formations: List<GeoFormationLayer>,
    fault: GeoFault,
    isDark: Boolean = false
) {
    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
        val w = size.width
        val h = size.height

        val leftPad = 40f
        val rightPad = 25f
        val topPad = 35f
        val bottomPad = 30f

        val plotW = w - leftPad - rightPad
        val plotH = h - topPad - bottomPad

        // 1. Draw Background Grid & Elevation Axes
        val gridColor = if (isDark) Color(0xFF2C3240) else Color(0xFFCBD5E1)
        val axisTextColor = if (isDark) {
            android.graphics.Color.argb(200, 200, 210, 225)
        } else {
            android.graphics.Color.rgb(15, 23, 42)
        }
        val paint = android.graphics.Paint().apply {
            color = axisTextColor
            textSize = 22f
            isAntiAlias = true
        }

        // Draw horizontal elevation lines (4 grid ticks)
        for (i in 0..3) {
            val ratio = i / 3f
            val y = topPad + plotH * ratio
            val elev = (baseElevation + maxRelElevation * (1f - ratio)).toInt()

            drawLine(
                color = gridColor,
                start = Offset(leftPad, y),
                end = Offset(leftPad + plotW, y),
                strokeWidth = 1f
            )

            drawContext.canvas.nativeCanvas.drawText(
                "$elev m",
                5f,
                y + 7f,
                paint
            )
        }

        // Distance ticks on bottom
        for (i in 0..4) {
            val ratio = i / 4f
            val x = leftPad + plotW * ratio
            val dist = (sectionLength * ratio).toInt()

            drawLine(
                color = gridColor,
                start = Offset(x, topPad),
                end = Offset(x, topPad + plotH),
                strokeWidth = 1f
            )

            drawContext.canvas.nativeCanvas.drawText(
                "$dist m",
                x - 20f,
                topPad + plotH + 24f,
                paint
            )
        }

        // 2. Generate Topographic Surface Curve
        val topoPoints = mutableListOf<Offset>()
        val numSamples = 60
        for (i in 0..numSamples) {
            val r = i.toFloat() / numSamples
            val x = leftPad + plotW * r
            val topoNorm = getNormalizedTopo(r, topoType)
            // topoNorm in [0, 1] where 1 is highest peak
            val y = topPad + (1f - topoNorm) * (plotH * 0.45f)
            topoPoints.add(Offset(x, y))
        }

        // 3. Draw Stratigraphic Layers (Subsurface Bands)
        var cumulativeDepth = 0f
        val faultX = leftPad + plotW * fault.positionRatio

        formations.forEachIndexed { _, layer ->
            val apparentDip = calculateApparentDip(layer.trueDip, layer.trueDipDir, sectionAzimuth)
            val radAppDip = Math.toRadians(apparentDip)
            val dipSlope = tan(radAppDip).toFloat()

            val layerThicknessPx = (layer.trueThickness / (sectionLength * 0.5) * plotH).toFloat().coerceIn(18f, 65f)
            val startY1 = topPad + plotH * 0.45f + cumulativeDepth
            val startY2 = startY1 + layerThicknessPx

            // Build Layer 1 Polygon
            val layerPath = Path()
            // Follow top curve & project downwards with apparent dip
            for (p in topoPoints) {
                val dx = p.x - leftPad
                var dipOffset = dx * (dipSlope * 0.35f)
                if (apparentDip < 0) dipOffset = -dipOffset

                // Fault displacement offset
                if (fault.enabled && p.x > faultX) {
                    val throwPx = (fault.verticalThrow / 100.0 * 25.0).toFloat()
                    dipOffset += throwPx
                }

                val currentY = (startY1 + dipOffset).coerceIn(p.y, topPad + plotH)
                if (p.x == topoPoints.first().x) {
                    layerPath.moveTo(p.x, currentY)
                } else {
                    layerPath.lineTo(p.x, currentY)
                }
            }

            // Bottom line
            for (j in topoPoints.indices.reversed()) {
                val p = topoPoints[j]
                val dx = p.x - leftPad
                var dipOffset = dx * (dipSlope * 0.35f)
                if (apparentDip < 0) dipOffset = -dipOffset

                if (fault.enabled && p.x > faultX) {
                    val throwPx = (fault.verticalThrow / 100.0 * 25.0).toFloat()
                    dipOffset += throwPx
                }

                val currentY2 = (startY2 + dipOffset).coerceIn(p.y, topPad + plotH)
                layerPath.lineTo(p.x, currentY2)
            }
            layerPath.close()

            // Draw layer body with color & pattern
            drawPath(
                path = layerPath,
                color = layer.pattern.color.copy(alpha = 0.55f)
            )

            // Draw boundary line
            drawPath(
                path = layerPath,
                color = layer.pattern.color.copy(alpha = 0.9f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
            )

            cumulativeDepth += layerThicknessPx
        }

        // 4. Draw Fault Line if enabled
        if (fault.enabled) {
            val safeFaultDip = fault.dipAngle.coerceIn(5.0, 89.9)
            val faultRad = Math.toRadians(safeFaultDip)
            val tanVal = tan(faultRad).coerceAtLeast(0.05)
            val faultDx = (plotH * 0.7f / tanVal).toFloat().coerceIn(-plotW, plotW) * (if (fault.dipDirectionRight) 1 else -1)

            val faultTop = Offset(faultX, topPad)
            val faultBottom = Offset(faultX + faultDx, topPad + plotH)
            val faultColor = if (isDark) Color(0xFFFF5252) else Color(0xFFC62828)

            drawLine(
                color = faultColor,
                start = faultTop,
                end = faultBottom,
                strokeWidth = 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
            )

            // Fault Label
            val faultPaint = android.graphics.Paint().apply {
                color = if (isDark) android.graphics.Color.parseColor("#FF5252") else android.graphics.Color.parseColor("#C62828")
                textSize = 24f
                isFakeBoldText = true
                isAntiAlias = true
            }
            drawContext.canvas.nativeCanvas.drawText("Fault ${fault.faultName} (${fault.dipAngle.toInt()}°)", faultX - 10f, topPad - 8f, faultPaint)
        }

        // 5. Draw Ground Topographic Surface Line & Shading
        val groundPath = Path()
        groundPath.moveTo(topoPoints.first().x, topoPoints.first().y)
        for (i in 1 until topoPoints.size) {
            groundPath.lineTo(topoPoints[i].x, topoPoints[i].y)
        }

        // Draw ground stroke (High contrast Cobalt Blue in daylight, crisp Sky Blue in dark mode)
        val groundColor = if (isDark) Color(0xFF60A5FA) else Color(0xFF0D47A1)
        drawPath(
            path = groundPath,
            color = groundColor,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.5f)
        )

        // Draw Section End Directions (e.g. SW / NE)
        val dirPaint = android.graphics.Paint().apply {
            color = if (isDark) android.graphics.Color.parseColor("#60A5FA") else android.graphics.Color.parseColor("#0D47A1")
            textSize = 22f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val startDir = getCompassBearingLabel(sectionAzimuth + 180.0)
        val endDir = getCompassBearingLabel(sectionAzimuth)
        drawContext.canvas.nativeCanvas.drawText("A ($startDir)", leftPad, topPad - 10f, dirPaint)
        drawContext.canvas.nativeCanvas.drawText("A' ($endDir)", leftPad + plotW - 40f, topPad - 10f, dirPaint)
    }
}

// -------------------------------------------------------------
// Helper Calculations
// -------------------------------------------------------------

fun calculateApparentDip(trueDipDeg: Double, trueDipDirDeg: Double, sectionAzimuthDeg: Double): Double {
    val alphaTrue = Math.toRadians(trueDipDeg)
    val beta = Math.toRadians(abs(sectionAzimuthDeg - trueDipDirDeg))
    val tanApparent = tan(alphaTrue) * cos(beta)
    return Math.toDegrees(atan(abs(tanApparent)))
}

fun getNormalizedTopo(xNorm: Float, type: TopoProfileType): Float {
    return when (type) {
        TopoProfileType.HILL -> sin(xNorm * Math.PI.toFloat()).coerceIn(0f, 1f)
        TopoProfileType.VALLEY -> (1f - sin(xNorm * Math.PI.toFloat())).coerceIn(0f, 1f)
        TopoProfileType.SLOPE -> xNorm
        TopoProfileType.PLATEAU -> 0.75f
        TopoProfileType.ANTICLINE_LAND -> (sin(xNorm * Math.PI.toFloat() * 2f) * 0.4f + 0.5f).coerceIn(0f, 1f)
    }
}

fun getCompassBearingLabel(deg: Double): String {
    val d = (deg % 360.0 + 360.0) % 360.0
    return when {
        d in 337.5..360.0 || d in 0.0..22.5 -> "N"
        d in 22.5..67.5 -> "NE"
        d in 67.5..112.5 -> "E"
        d in 112.5..157.5 -> "SE"
        d in 157.5..202.5 -> "S"
        d in 202.5..247.5 -> "SW"
        d in 247.5..292.5 -> "W"
        else -> "NW"
    }
}
