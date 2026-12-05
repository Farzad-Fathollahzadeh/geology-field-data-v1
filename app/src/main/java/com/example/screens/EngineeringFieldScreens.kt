package com.example

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// -------------------------------------------------------------------------
// 2. BOREHOLE LOGGING TAB: DRILLING CORE RUN ENGINE & EXPORT
// -------------------------------------------------------------------------
data class CoreRunLog(
    val boreholeId: String,
    val runNo: Int,
    val fromDepth: Double,
    val toDepth: Double,
    val recoveryPercent: Double,
    val rqdPercent: Double,
    val description: String
)

@Composable
fun BoreholeLoggingContent() {
    val context = LocalContext.current
    var boreholeId by remember { mutableStateOf("BH26-01") }
    var runNo by remember { mutableStateOf("1") }
    var fromDepth by remember { mutableStateOf("0.0") }
    var toDepth by remember { mutableStateOf("3.5") }
    var recoveryPercent by remember { mutableStateOf("95") }
    var rqdPercent by remember { mutableStateOf("80") }
    var description by remember { mutableStateOf("Dark gray weathered silicate mica schist rock") }

    var expandedForm by remember { mutableStateOf(false) }

    var runsList by remember {
        mutableStateOf(
            listOf(
                CoreRunLog("BH26-01", 1, 0.0, 3.5, 98.0, 85.0, "Upper alluvial section and powdered schist with dusty gypsum veins"),
                CoreRunLog("BH26-01", 2, 3.5, 7.2, 94.0, 78.0, "Micaceous schist containing pyritized micro-veins"),
                CoreRunLog("BH26-02", 1, 0.0, 4.0, 91.0, 64.0, "Severely weathered basalt mass containing secondary calcite mineralization")
            )
        )
    }

    // Diagnostics calculate
    val totalDepth = if (runsList.isNotEmpty()) runsList.map { it.toDepth }.maxOrNull() ?: 0.0 else 0.0
    val avgRecovery = if (runsList.isNotEmpty()) runsList.map { it.recoveryPercent }.average() else 0.0
    val avgRqd = if (runsList.isNotEmpty()) runsList.map { it.rqdPercent }.average() else 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Stats HUD
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text("Max Borehole Depth", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${String.format(Locale.US, "%.2f", totalDepth)} m", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text("Avg Recovery (Rec)", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${String.format(Locale.US, "%.1f", avgRecovery)}%", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF15803D))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text("Avg Quality Factor (RQD)", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${String.format(Locale.US, "%.1f", avgRqd)}%", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E88E5))
                }
            }
        }

        // Toggle Form
        Button(
            onClick = { expandedForm = !expandedForm },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (expandedForm) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        ) {
            Text(if (expandedForm) "Close Logging Form" else "+ Log New Borehole Core Run", fontSize = 12.sp)
        }

        if (expandedForm) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = boreholeId,
                            onValueChange = { boreholeId = it },
                            label = { Text("Borehole ID", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = runNo,
                            onValueChange = { runNo = it },
                            label = { Text("Run Number", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = fromDepth,
                            onValueChange = { fromDepth = it },
                            label = { Text("From Depth (meters)", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = toDepth,
                            onValueChange = { toDepth = it },
                            label = { Text("To Depth (meters)", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = recoveryPercent,
                            onValueChange = { recoveryPercent = it },
                            label = { Text("Core Recovery (Rec %)", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = rqdPercent,
                            onValueChange = { rqdPercent = it },
                            label = { Text("Rock Quality Factor (RQD %)", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Core Lithology, Alteration & Structural Description", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val rNum = runNo.toIntOrNull() ?: 1
                            val fD = fromDepth.toDoubleOrNull() ?: 0.0
                            val tD = toDepth.toDoubleOrNull() ?: 0.0
                            val rec = recoveryPercent.toDoubleOrNull() ?: 100.0
                            val rqd = rqdPercent.toDoubleOrNull() ?: 100.0
                            if (tD <= fD) {
                                Toast.makeText(context, "Error: Final depth must be greater than start depth.", Toast.LENGTH_LONG).show()
                                return@Button
                            }
                            runsList = runsList + CoreRunLog(boreholeId, rNum, fD, tD, rec, rqd, description)
                            runNo = (rNum + 1).toString()
                            fromDepth = toDepth
                            toDepth = (tD + (tD - fD)).toString()
                            expandedForm = false
                            Toast.makeText(context, "Core run logged successfully in drill table!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Core Run and Add to Log Sheet", fontSize = 12.sp)
                    }
                }
            }
        }

        // Table List
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Logged Borehole Core Runs Sheet", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            
            IconButton(
                onClick = {
                    val csvString = StringBuilder()
                    csvString.append("Borehole_ID,Run_No,From_Depth_m,To_Depth_m,Recovery_Percent,RQD_Percent,Description\n")
                    runsList.forEach {
                        csvString.append("${it.boreholeId},${it.runNo},${it.fromDepth},${it.toDepth},${it.recoveryPercent},${it.rqdPercent},\"${it.description.replace("\"", "\"\"")}\"\n")
                    }
                    shareFileWithApps(context, "Borehole_Core_Logs.csv", "text/csv", csvString.toString())
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(imageVector = Icons.Default.Share, contentDescription = "Export Borehole Core Runs Sheet", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(runsList) { run ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Borehole: ${run.boreholeId} (Run ${run.runNo})", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            Text("${run.fromDepth}m to ${run.toDepth}m", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("Core Recovery Rec: ${run.recoveryPercent}%", fontSize = 11.sp, color = Color(0xFF15803D))
                            Text("Quality Factor RQD: ${run.rqdPercent}%", fontSize = 11.sp, color = Color(0xFF1E88E5))
                        }
                        Text("Lithology Description: ${run.description}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = { runsList = runsList.filter { it != run } },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("Delete Core Run Record", fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// 3. ROCK MECHANICS TAB: ACTIVE RMR BIENIAWSKI CALCULATOR STYLE
// -------------------------------------------------------------------------
data class RmrLogEntry(
    val location: String,
    val score: Int,
    val rockClass: String,
    val date: String
)

@Composable
fun RockMechanicsContent() {
    val context = LocalContext.current
    var locationName by remember { mutableStateOf("Copper Mine Northern Bench Trench") }
    
    // Sliders / Options ratings state
    var ucsIndex by remember { mutableStateOf(12) } // rating values: 15, 12, 7, 4, 1
    var rqdValue by remember { mutableStateOf(75f) } // rating slider
    var spacingIndex by remember { mutableStateOf(10) } // rating values: 20, 15, 10, 8, 5
    var jointConditionIndex by remember { mutableStateOf(25) } // rating values: 30, 25, 10, 0
    var groundwaterIndex by remember { mutableStateOf(15) } // rating values: 15, 10, 4, 0
    var adjustmentIndex by remember { mutableStateOf(0) } // rating values: 0, -2, -5, -10, -12

    // Computing RQD rating
    val rqdRating = when {
        rqdValue > 90f -> 20
        rqdValue > 75f -> 17
        rqdValue > 50f -> 13
        rqdValue > 25f -> 8
        else -> 3
    }

    // Computing Total rating
    val rmrScore = ucsIndex + rqdRating + spacingIndex + jointConditionIndex + groundwaterIndex + adjustmentIndex

    val (rockClass, rockDescription, rockAdvice) = when {
        rmrScore >= 81 -> Triple("Class I", "Very Good Rock", "Stand-up time: 20 years for 15m span | Cohesion: >400 kPa | Friction angle: >45°")
        rmrScore in 61..80 -> Triple("Class II", "Good Rock", "Stand-up time: 1 year for 10m span | Cohesion: 300-400 kPa | Friction angle: 35-45°")
        rmrScore in 41..60 -> Triple("Class III", "Fair Rock", "Stand-up time: 1 week for 5m span | Cohesion: 200-300 kPa | Friction angle: 25-35°")
        rmrScore in 21..40 -> Triple("Class IV", "Poor Rock", "Stand-up time: 10 hours for 2.5m span | Cohesion: 100-200 kPa | Friction angle: 15-25°")
        else -> Triple("Class V", "Very Poor Rock", "Stand-up time: 30 minutes for 1m span, immediate support | Cohesion: <100 kPa | Friction angle: <15°")
    }

    var savedLogs by remember {
        mutableStateOf(
            listOf(
                RmrLogEntry("High grade East Wall Shear Zone Fault", 38, "Class IV", "2026-06-04"),
                RmrLogEntry("West Portal Exploration Gallery Portal Tunnel Face", 72, "Class II", "2026-06-04")
            )
        )
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Output HUD Rmr score
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("RMR-89 Rock Mass Rating Classification Final Score", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                Text("$rmrScore Points", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(rockDescription, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                Text(rockAdvice, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f), lineHeight = 15.sp)
            }
        }

        // Location text
        OutlinedTextField(
            value = locationName,
            onValueChange = { locationName = it },
            label = { Text("Location tag / Shear Zone / Portal Wall / Mine Face", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth()
        )

        Text("Configure Rock Mass Geotechnical Parameters", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)

        // 1. UCS
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("1. Uniaxial Compressive Strength of Intact Rock (UCS)", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        Triple(">250 MPa (Very Hard)", 15, "15"),
                        Triple("100-250 (Hard)", 12, "12"),
                        Triple("50-100 (Medium)", 7, "7"),
                        Triple("<50 (Weak)", 4, "4")
                    ).forEach { (label, rat, scoreUcs) ->
                        FilterChip(
                            selected = ucsIndex == rat,
                            onClick = { ucsIndex = rat },
                            label = { Text("$scoreUcs | $label", fontSize = 8.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. RQD Slider
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("2. Rock Quality Designation (RQD)", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("${rqdValue.toInt()}% (Rating Score: $rqdRating)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = rqdValue,
                    onValueChange = { rqdValue = it },
                    valueRange = 0f..100f
                )
            }
        }

        // 3. Joints Spacing
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("3. Spacing of Discontinuities (Joint Spacing)", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        Triple(">2m (Very Wide)", 20, "20"),
                        Triple("0.6-2m (Wide)", 15, "15"),
                        Triple("200-600mm", 10, "10"),
                        Triple("<200mm (Close)", 5, "5")
                    ).forEach { (label, rat, scoreSp) ->
                        FilterChip(
                            selected = spacingIndex == rat,
                            onClick = { spacingIndex = rat },
                            label = { Text("$scoreSp | $label", fontSize = 8.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 4. Joints Condition
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("4. Condition of Discontinuities (Roughness & Infill)", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        Triple("Very Rough/Unweathered", 30, "30"),
                        Triple("Slightly Rough/<1mm Open", 25, "25"),
                        Triple("Slickensided/Glossy", 10, "10"),
                        Triple("Soft Clay Infill >5mm", 0, "0")
                    ).forEach { (label, rat, scoreJn) ->
                        FilterChip(
                            selected = jointConditionIndex == rat,
                            onClick = { jointConditionIndex = rat },
                            label = { Text("$scoreJn | $label", fontSize = 8.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 5. Groundwater State
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("5. Groundwater Inflow & Wetness State", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        Triple("Completely Dry", 15, "15"),
                        Triple("Damp / Minor Seepage", 10, "10"),
                        Triple("Under Flow Pressure", 4, "4"),
                        Triple("Heavy Gushing Inflow", 0, "0")
                    ).forEach { (label, rat, scoreGw) ->
                        FilterChip(
                            selected = groundwaterIndex == rat,
                            onClick = { groundwaterIndex = rat },
                            label = { Text("$scoreGw | $label", fontSize = 8.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 6. Joint Orientation
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("6. Tunnel/Drive Alignment Discontinuity Orientation Adjustment", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        Triple("Very Favorable", 0, "0"),
                        Triple("Favorable", -2, "-2"),
                        Triple("Fair / Medium", -5, "-5"),
                        Triple("Very Unfavorable", -12, "-12")
                    ).forEach { (label, rat, scoreAdj) ->
                        FilterChip(
                            selected = adjustmentIndex == rat,
                            onClick = { adjustmentIndex = rat },
                            label = { Text("$scoreAdj | $label", fontSize = 8.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Save & Export control
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    val dateToday = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                    savedLogs = savedLogs + RmrLogEntry(locationName, rmrScore, rockClass, dateToday)
                    Toast.makeText(context, "Rock Mass Geotechnical evaluation added to journal!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Log Rock Evaluation", fontSize = 11.sp)
            }

            Button(
                onClick = {
                    val csvString = StringBuilder()
                    csvString.append("Location,RMR_Score,Rock_Class,Evaluation_Date\n")
                    savedLogs.forEach {
                        csvString.append("\"${it.location.replace("\"", "\"\"")}\",${it.score},${it.rockClass},${it.date}\n")
                    }
                    shareFileWithApps(context, "Rock_Mass_Rating_Logs.csv", "text/csv", csvString.toString())
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) {
                Text("Export All to CSV", fontSize = 11.sp)
            }
        }

        HorizontalDivider()

        Text("Geotechnical Rock Mechanics Studies Journal", fontWeight = FontWeight.Bold, fontSize = 13.sp)

        // Local structural list display
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (savedLogs.isEmpty()) {
                    Text("No geotechnical studies logged in this session.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    savedLogs.forEach { log ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.location, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Text("Date of Study: ${log.date}", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (log.score > 60) Color(0xFF15803D).copy(alpha = 0.15f)
                                            else if (log.score > 40) Color(0xFFD97706).copy(alpha = 0.15f)
                                            else Color(0xFFC62828).copy(alpha = 0.15f)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${log.score} (${log.rockClass})",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = if (log.score > 60) Color(0xFF15803D)
                                                else if (log.score > 40) Color(0xFFD97706)
                                                else Color(0xFFC62828)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    }
                }
            }
        }
    }
}
