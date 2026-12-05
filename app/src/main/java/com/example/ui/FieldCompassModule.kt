package com.example.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.widget.Toast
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.CompassLogEntity
import com.example.GeologyViewModel
import com.example.Station
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

// -------------------------------------------------------------
// Geological Compass Notation Formats
// -------------------------------------------------------------

enum class CompassNotationFormat(val enName: String, val example: String) {
    DIP_DIPDIR("Dip / Dip Direction", "35° / 140°"),
    RHR_STRIKE_DIP("Strike / Dip (RHR)", "050° / 35° SE"),
    CLAR_NOTATION("Clar Format", "140° / 35°"),
    QUADRANT("Quadrant Format", "N 50° E, 35° SE")
}

// -------------------------------------------------------------
// Field Geological Compass & Clinometer Module (Room-Persisted)
// -------------------------------------------------------------

@Composable
fun FieldCompassModule(
    viewModel: GeologyViewModel? = null
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val persistedLogs by (viewModel?.compassLogs ?: remember { kotlinx.coroutines.flow.flowOf(emptyList<CompassLogEntity>()) })
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeProject by (viewModel?.activeProject ?: remember { kotlinx.coroutines.flow.flowOf(null) })
        .collectAsStateWithLifecycle(initialValue = null)
    val projectStations by (viewModel?.activeProjectStations ?: remember { kotlinx.coroutines.flow.flowOf(emptyList<Station>()) })
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeStation by (viewModel?.activeStation ?: remember { kotlinx.coroutines.flow.flowOf(null) })
        .collectAsStateWithLifecycle(initialValue = null)

    var fallbackLogs by remember { mutableStateOf(emptyList<CompassLogEntity>()) }
    val historyLogs = if (viewModel != null) persistedLogs else fallbackLogs

    // Sensor State
    var azimuthRaw by remember { mutableStateOf(45f) }
    var pitchRaw by remember { mutableStateOf(28f) }
    var rollRaw by remember { mutableStateOf(8f) }
    var isSensorAvailable by remember { mutableStateOf(false) }

    // Calibration & Options
    var magneticDeclinationStr by remember { mutableStateOf("+4.5") }
    var selectedNotation by remember { mutableStateOf(CompassNotationFormat.DIP_DIPDIR) }
    var structureType by remember { mutableStateOf("Bedding (S0)") }
    var formationTag by remember { mutableStateOf("Qom Fm.") }
    var readingNotes by remember { mutableStateOf("") }
    var selectedStationId by remember(projectStations, activeStation) {
        mutableStateOf(activeStation?.id ?: projectStations.firstOrNull()?.id)
    }
    var stationMenuExpanded by remember { mutableStateOf(false) }

    var isLocked by remember { mutableStateOf(false) }
    var lockedAzimuth by remember { mutableStateOf(0f) }
    var lockedDip by remember { mutableStateOf(0f) }
    var lockedDipDir by remember { mutableStateOf(0f) }

    // Register Android Sensors (with Accelerometer + Magnetometer fallback)
    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasMag = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null || isLocked) return

                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        val rotationMatrix = FloatArray(9)
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        val orientationAngles = FloatArray(3)
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)

                        azimuthRaw = (Math.toDegrees(orientationAngles[0].toDouble()).toFloat() + 360f) % 360f
                        pitchRaw = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
                        rollRaw = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
                        isSensorAvailable = true
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, minOf(event.values.size, 3))
                        hasGravity = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, minOf(event.values.size, 3))
                        hasMag = true
                    }
                }
                if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR && hasGravity && hasMag) {
                    val rot = FloatArray(9)
                    val inc = FloatArray(9)
                    if (SensorManager.getRotationMatrix(rot, inc, gravity, geomagnetic)) {
                        val orientationAngles = FloatArray(3)
                        SensorManager.getOrientation(rot, orientationAngles)
                        azimuthRaw = (Math.toDegrees(orientationAngles[0].toDouble()).toFloat() + 360f) % 360f
                        pitchRaw = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
                        rollRaw = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
                        isSensorAvailable = true
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (sensorManager != null) {
            if (rotationSensor != null) {
                sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            } else {
                if (accelSensor != null) sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                if (magSensor != null) sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    // Calculations with Declination
    val declination = magneticDeclinationStr.toFloatOrNull() ?: 0f
    val currentTrueAzimuth = (azimuthRaw + declination + 360f) % 360f
    val currentDipAngle = sqrt((pitchRaw.toDouble().pow(2) + rollRaw.toDouble().pow(2))).toFloat().coerceIn(0f, 90f)
    val currentDipDirection = (currentTrueAzimuth + 90f) % 360f

    val displayAzimuth = if (isLocked) lockedAzimuth else currentTrueAzimuth
    val displayDip = if (isLocked) lockedDip else currentDipAngle
    val displayDipDir = if (isLocked) lockedDipDir else currentDipDirection
    val displayStrike = (displayDipDir - 90f + 360f) % 360f

    val selectedStation = remember(projectStations, selectedStationId) {
        projectStations.firstOrNull { it.id == selectedStationId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            ),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Explore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Field Brunton & Clar Clino-Compass",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Live orientation sensors, spirit bubble level, RHR strike/dip conversion, and persistent Room logging",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 14.sp
                    )
                }
            }
        }

        val isDark = com.example.ui.theme.isAppDarkTheme()
        val cardBg = if (isDark) Color(0xFF1B2028) else Color(0xFFFFFFFF)
        val dialBg = if (isDark) Color(0xFF14181F) else Color(0xFFF8FAFC)
        val readoutBg = if (isDark) Color(0xFF262D38) else Color(0xFFF1F5F9)
        val rimBorder = if (isDark) Color(0xFF374151) else Color(0xFFCBD5E1)
        val activeColor = if (isDark) Color(0xFF60A5FA) else Color(0xFF0D47A1)
        val lockedColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
        val subLabelColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)

        // Live Digital Brunton Compass Canvas Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, if (isLocked) lockedColor else rimBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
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
                                .background(if (isLocked) lockedColor else activeColor, CircleShape)
                        )
                        Text(
                            text = when {
                                isLocked -> "READING LOCKED"
                                isSensorAvailable -> "LIVE CLINOMETER SENSOR"
                                else -> "SENSOR STANDBY (NO HARDWARE SENSOR)"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isLocked) lockedColor else activeColor
                        )
                    }

                    Surface(
                        color = if (isDark) Color(0xFF2B3442) else Color(0xFFD6E4FF),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Decl: $magneticDeclinationStr°",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color(0xFF93C5FD) else Color(0xFF0D47A1),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                // Compass Dial Canvas
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .clip(CircleShape)
                        .background(dialBg)
                        .border(3.dp, if (isDark) Color(0xFF475569) else Color(0xFF0F172A), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    BruntonCompassDialCanvas(
                        azimuth = displayAzimuth,
                        dip = displayDip,
                        pitch = pitchRaw,
                        roll = rollRaw,
                        isLocked = isLocked,
                        isDark = isDark,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Primary Digital Readings Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(readoutBg, RoundedCornerShape(12.dp))
                        .border(1.dp, rimBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("True Azimuth", fontSize = 10.sp, color = subLabelColor)
                        Text(
                            text = "${displayAzimuth.toInt()}°",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = if (isDark) Color(0xFF64B5F6) else Color(0xFF0D47A1)
                        )
                        Text(
                            text = getCompassBearingLabel(displayAzimuth.toDouble()),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color(0xFF93C5FD) else Color(0xFF1E3A8A)
                        )
                    }

                    HorizontalDivider(modifier = Modifier.height(36.dp).width(1.dp), color = rimBorder)

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Dip Angle", fontSize = 10.sp, color = subLabelColor)
                        Text(
                            text = "${displayDip.toInt()}°",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = if (isDark) Color(0xFFFF8A65) else Color(0xFFB45309)
                        )
                        Text("Plunge", fontSize = 10.sp, color = subLabelColor)
                    }

                    HorizontalDivider(modifier = Modifier.height(36.dp).width(1.dp), color = rimBorder)

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Dip Direction", fontSize = 10.sp, color = subLabelColor)
                        Text(
                            text = "${displayDipDir.toInt()}°",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = if (isDark) Color(0xFFF472B6) else Color(0xFF880E4F)
                        )
                        Text(
                            text = getCompassBearingLabel(displayDipDir.toDouble()),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color(0xFFF9A8D4) else Color(0xFF880E4F)
                        )
                    }
                }

                // Formatted Notation Preview
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val formattedNotation = when (selectedNotation) {
                        CompassNotationFormat.DIP_DIPDIR -> "${displayDip.toInt()}° / ${String.format(Locale.US, "%03d", displayDipDir.toInt())}°"
                        CompassNotationFormat.RHR_STRIKE_DIP -> "${String.format(Locale.US, "%03d", displayStrike.toInt())}° / ${displayDip.toInt()}° ${getCompassBearingLabel(displayDipDir.toDouble())}"
                        CompassNotationFormat.CLAR_NOTATION -> "${String.format(Locale.US, "%03d", displayDipDir.toInt())}° / ${displayDip.toInt()}°"
                        CompassNotationFormat.QUADRANT -> "Strike ${String.format(Locale.US, "%03d", displayStrike.toInt())}° (RHR), Dip ${displayDip.toInt()}° ${getCompassBearingLabel(displayDipDir.toDouble())}"
                    }
                    Text(
                        text = "${selectedNotation.enName}: $formattedNotation",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                // Lock / Unlock & Persistent Database Save Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (!isLocked) {
                                lockedAzimuth = currentTrueAzimuth
                                lockedDip = currentDipAngle
                                lockedDipDir = currentDipDirection
                                isLocked = true
                            } else {
                                isLocked = false
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("compass_hold_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLocked) Color(0xFFB45309) else MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isLocked) "Unlock Sensor" else "Hold Reading",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = {
                            if (viewModel != null) {
                                viewModel.saveCompassLog(
                                    azimuth = displayAzimuth,
                                    dipAngle = displayDip,
                                    dipDirection = displayDipDir,
                                    strikeRHR = displayStrike,
                                    structureType = structureType,
                                    formation = formationTag,
                                    declination = declination,
                                    notes = readingNotes,
                                    stationId = selectedStation?.id,
                                    stationCode = selectedStation?.stationCode
                                ) {
                                    Toast.makeText(context, "Saved permanently to Compass Journal", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                fallbackLogs = listOf(
                                    CompassLogEntity(
                                        azimuth = displayAzimuth,
                                        dipAngle = displayDip,
                                        dipDirection = displayDipDir,
                                        strikeRHR = displayStrike,
                                        structureType = structureType,
                                        formation = formationTag,
                                        declination = declination,
                                        notes = readingNotes
                                    )
                                ) + fallbackLogs
                                Toast.makeText(context, "Reading recorded", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("compass_save_log_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Log", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Direct Station Integration Card (Persistent Observation Export)
                if (viewModel != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (activeProject != null) "Link to Station in ${activeProject!!.name}" else "Link to Project Station",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (projectStations.isEmpty()) {
                                Text(
                                    text = "Select or create a station in the active project to save structural compass readings directly as station observations.",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { stationMenuExpanded = true },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = selectedStation?.let { "${it.stationCode} (${it.prefix})" } ?: "Select Target Station",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Choose Station")
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = stationMenuExpanded,
                                        onDismissRequest = { stationMenuExpanded = false }
                                    ) {
                                        projectStations.forEach { st ->
                                            DropdownMenuItem(
                                                text = { Text("${st.stationCode} (${String.format(Locale.US, "%.4f, %.4f", st.latitude, st.longitude)})", fontSize = 12.sp) },
                                                onClick = {
                                                    selectedStationId = st.id
                                                    stationMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        val st = selectedStation
                                        if (st != null) {
                                            viewModel.saveCompassReadingAsObservation(
                                                station = st,
                                                azimuth = displayAzimuth,
                                                dipAngle = displayDip,
                                                dipDirection = displayDipDir,
                                                strikeRHR = displayStrike,
                                                structureType = structureType,
                                                formation = formationTag,
                                                declination = declination,
                                                notes = readingNotes
                                            ) {
                                                Toast.makeText(
                                                    context,
                                                    "Saved ${displayStrike.toInt()}°/${displayDip.toInt()}° observation to ${st.stationCode}!",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    },
                                    enabled = selectedStation != null,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("compass_save_to_station_btn"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Save Reading as Observation to ${selectedStation?.stationCode ?: "Station"}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Structural Parameter Settings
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
                Text(
                    text = "Measurement Settings & Declination",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = magneticDeclinationStr,
                        onValueChange = { magneticDeclinationStr = it },
                        label = { Text("Magnetic Decl. (°)", fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = formationTag,
                        onValueChange = { formationTag = it },
                        label = { Text("Formation Unit", fontSize = 10.sp) },
                        modifier = Modifier.weight(1.3f),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )
                }

                OutlinedTextField(
                    value = readingNotes,
                    onValueChange = { readingNotes = it },
                    label = { Text("Field Note (Optional)", fontSize = 10.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp)
                )

                Text(
                    text = "Structural Feature Type:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )

                val structTypes = listOf(
                    "Bedding (S0)",
                    "Foliation (S1)",
                    "Joint Set",
                    "Fault Plane",
                    "Mineral Vein",
                    "Fold Axis"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    structTypes.forEach { st ->
                        FilterChip(
                            selected = structureType == st,
                            onClick = { structureType = st },
                            label = { Text(st, fontSize = 10.sp) },
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }

                Text(
                    text = "Notation Format:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CompassNotationFormat.entries.forEach { fmt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedNotation = fmt }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(
                                selected = selectedNotation == fmt,
                                onClick = { selectedNotation = fmt }
                            )
                            Column {
                                Text(
                                    text = fmt.enName,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selectedNotation == fmt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "e.g. ${fmt.example}",
                                    fontSize = 9.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Persistent Structural Log Table (Room DB)
        if (historyLogs.isNotEmpty()) {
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Persisted Compass Journal (${historyLogs.size})",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Stored permanently in SQLite on device",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    val sb = StringBuilder()
                                    sb.append("ID\tStation\tStructure\tFormation\tDip\tDipDir\tStrike_RHR\tDate\n")
                                    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                                    historyLogs.forEachIndexed { i, log ->
                                        sb.append("${i + 1}\t${log.stationCode ?: "-"}\t${log.structureType}\t${log.formation}\t${log.dipAngle.toInt()}\t${log.dipDirection.toInt()}\t${log.strikeRHR.toInt()}\t${sdf.format(Date(log.timestamp))}\n")
                                    }
                                    clipboardManager.setText(AnnotatedString(sb.toString()))
                                    Toast.makeText(context, "Compass logs copied to clipboard", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy TSV", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy TSV", fontSize = 10.sp)
                            }
                            if (viewModel != null) {
                                IconButton(
                                    onClick = {
                                        viewModel.clearCompassLogs()
                                        Toast.makeText(context, "Compass journal cleared", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Journal", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    historyLogs.forEachIndexed { index, log ->
                        val sdf = remember(log.timestamp) {
                            SimpleDateFormat("MMM dd HH:mm", Locale.US).format(Date(log.timestamp))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "${index + 1}. ${log.structureType}",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!log.stationCode.isNullOrBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = log.stationCode,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${log.formation} • $sdf | RHR ${log.strikeRHR.toInt()}°/${log.dipAngle.toInt()}°",
                                    fontSize = 9.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${log.dipAngle.toInt()}° / ${log.dipDirection.toInt()}°",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (viewModel != null) {
                                    IconButton(
                                        onClick = { viewModel.deleteCompassLog(log.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete log", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

// -------------------------------------------------------------
// Digital Compass Dial Canvas
// -------------------------------------------------------------

@Composable
fun BruntonCompassDialCanvas(
    azimuth: Float,
    @Suppress("UNUSED_PARAMETER") dip: Float,
    pitch: Float,
    roll: Float,
    @Suppress("UNUSED_PARAMETER") isLocked: Boolean,
    isDark: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w / 2f, h / 2f)
        val radius = w / 2f * 0.88f

        drawCircle(
            color = if (isDark) Color(0xFF475569) else Color(0xFFCBD5E1),
            radius = radius,
            center = center,
            style = Stroke(width = 4f)
        )

        for (deg in 0 until 360 step 10) {
            val rad = Math.toRadians(deg.toDouble() - azimuth - 90.0)
            val isMajor = deg % 30 == 0
            val tickLen = if (isMajor) 14f else 7f
            val start = Offset(
                (center.x + (radius - tickLen) * cos(rad)).toFloat(),
                (center.y + (radius - tickLen) * sin(rad)).toFloat()
            )
            val end = Offset(
                (center.x + radius * cos(rad)).toFloat(),
                (center.y + radius * sin(rad)).toFloat()
            )
            drawLine(
                color = if (deg == 0) Color(0xFFC62828) else (if (isDark) Color(0xFF94A3B8) else Color(0xFF334155)),
                start = start,
                end = end,
                strokeWidth = if (isMajor) 2.5f else 1.2f
            )
        }

        val cardinalPaint = android.graphics.Paint().apply {
            textSize = 28f
            isFakeBoldText = true
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }

        val cardinals = listOf(Pair("N", 0), Pair("E", 90), Pair("S", 180), Pair("W", 270))
        for ((label, deg) in cardinals) {
            val rad = Math.toRadians(deg.toDouble() - azimuth - 90.0)
            val textR = radius - 26f
            val tx = (center.x + textR * cos(rad)).toFloat()
            val ty = (center.y + textR * sin(rad) + 10f).toFloat()

            cardinalPaint.color = if (label == "N") {
                android.graphics.Color.parseColor("#C62828")
            } else if (isDark) {
                android.graphics.Color.parseColor("#ECEFF1")
            } else {
                android.graphics.Color.parseColor("#0F172A")
            }
            drawContext.canvas.nativeCanvas.drawText(label, tx, ty, cardinalPaint)
        }

        val maxBubbleRadius = radius * 0.4f
        val bubbleOffsetX = (roll / 45f * maxBubbleRadius).coerceIn(-maxBubbleRadius, maxBubbleRadius)
        val bubbleOffsetY = (pitch / 45f * maxBubbleRadius).coerceIn(-maxBubbleRadius, maxBubbleRadius)

        drawCircle(
            color = if (isDark) Color(0xFF475569) else Color(0xFF64748B),
            radius = radius * 0.35f,
            center = center,
            style = Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f))
        )
        drawCircle(
            color = if (isDark) Color(0xFF64748B) else Color(0xFF334155),
            radius = 16f,
            center = center,
            style = Stroke(width = 1.8f)
        )

        drawCircle(
            color = (if (isDark) Color(0xFFFBBF24) else Color(0xFF0D47A1)).copy(alpha = 0.85f),
            radius = 14f,
            center = Offset(center.x + bubbleOffsetX, center.y + bubbleOffsetY)
        )
        drawCircle(
            color = Color.White,
            radius = 3f,
            center = Offset(center.x + bubbleOffsetX - 3f, center.y + bubbleOffsetY - 3f)
        )

        val needlePath = Path().apply {
            moveTo(center.x, center.y - radius + 12f)
            lineTo(center.x - 10f, center.y - radius + 32f)
            lineTo(center.x + 10f, center.y - radius + 32f)
            close()
        }
        drawPath(path = needlePath, color = Color(0xFFC62828))

        val dipRad = Math.toRadians((azimuth + 90.0) - azimuth - 90.0)
        val dipEnd = Offset(
            (center.x + (radius * 0.7f) * cos(dipRad)).toFloat(),
            (center.y + (radius * 0.7f) * sin(dipRad)).toFloat()
        )
        drawLine(
            color = if (isDark) Color(0xFF60A5FA) else Color(0xFFB45309),
            start = center,
            end = dipEnd,
            strokeWidth = 3f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 4f), 0f)
        )
    }
}
