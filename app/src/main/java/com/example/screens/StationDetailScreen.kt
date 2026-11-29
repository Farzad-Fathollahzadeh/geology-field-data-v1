package com.example

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ==========================================
// 5. STATION DETAIL SCREEN
// ==========================================
@Composable
fun StationDetailScreen(
    station: Station?,
    observations: List<Observation>,
    onUpdateObservation: (Observation) -> Unit,
    onAddObservationClick: () -> Unit,
    onDeleteObservation: (Int) -> Unit,
    onUpdateStation: (Station) -> Unit,
    coordSystemSetting: String = "UTM",
    customEpsg: String = "32639",
    isFarsiMode: Boolean = false,
    onShowOnMap: (() -> Unit)? = null
) {
    if (station == null) return

    val dateStr = if (isFarsiMode) {
        com.example.PersianDateHelper.getPersianDateString(station.createdAt)
    } else {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(station.createdAt))
    }
    var showEditStationDialog by remember { mutableStateOf(false) }
    var inspectingObsPhoto by remember { mutableStateOf<Pair<Observation, String>?>(null) }

    var showEditObsDialog by remember { mutableStateOf(false) }
    var editingObservation by remember { mutableStateOf<Observation?>(null) }
    var editObsNotes by remember { mutableStateOf("") }
    
    // Lithology-specific fields
    var editLithType by remember { mutableStateOf("") }
    var editLithTexture by remember { mutableStateOf("") }
    var editLithColor by remember { mutableStateOf("") }
    var editLithGrain by remember { mutableStateOf("") }

    // Alteration-specific fields
    var editAltType by remember { mutableStateOf("") }
    var editAltIntensity by remember { mutableStateOf("") }
    var editAltHost by remember { mutableStateOf("") }

    // Fault-specific fields
    var editFaultType by remember { mutableStateOf("") }
    var editFaultStrike by remember { mutableStateOf("") }
    var editFaultDip by remember { mutableStateOf("") }

    // Joint-specific fields
    var editJointType by remember { mutableStateOf("") }
    var editJointSpacing by remember { mutableStateOf("") }

    // Vein-specific fields
    var editVeinType by remember { mutableStateOf("") }
    var editVeinMineralogy by remember { mutableStateOf("") }
    var editVeinWidth by remember { mutableStateOf("") }

    // Structure-specific fields
    var editStructureType by remember { mutableStateOf("") }

    // Mineralization-specific fields
    var editMinStyle by remember { mutableStateOf("") }
    var editMinAssociatedMinerals by remember { mutableStateOf("") }
    var editMinGradeEstimate by remember { mutableStateOf("") }

    // Generic attitude elements for editing structures
    var editStrike by remember { mutableStateOf("") }
    var editDip by remember { mutableStateOf("") }
    var editDipDirection by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Station details plaque (High contrast minimal Apple card theme)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = station.stationCode,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = { showEditStationDialog = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit coordinates",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    val accuracyColor = when {
                        station.accuracy < 5.0 -> MaterialTheme.colorScheme.primary
                        station.accuracy < 15.0 -> MaterialTheme.colorScheme.secondary
                        else -> Color(0xFFC62828)
                    }
                    Badge(
                        containerColor = accuracyColor.copy(alpha = 0.15f),
                        contentColor = accuracyColor
                    ) {
                        Text(
                            text = "Accuracy ±${String.format(Locale.US, "%.1f m", station.accuracy)}",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            color = accuracyColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1.3f)) {
                        Text(
                            text = when (coordSystemSetting) {
                                "WGS84_DECIMAL" -> "WGS84 DECIMAL"
                                "WGS84_DMS" -> "WGS84 DMS COORDS"
                                "MGRS" -> "MGRS GRID LOCATOR"
                                else -> "UTM COORDINATES"
                            },
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.Bold, 
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = UtmConverter.formatCoordinateDisplay(
                                lat = station.latitude,
                                lon = station.longitude,
                                utmZone = station.utmZone,
                                utmEasting = station.utmEasting,
                                utmNorthing = station.utmNorthing,
                                coordSystemSetting = coordSystemSetting,
                                customEpsg = customEpsg
                            ),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "ELEVATION & DATE", 
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.Bold, 
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${String.format(Locale.US, "%.1f m", station.elevation)} a.s.l.\n$dateStr",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            fontFamily = FontFamily.SansSerif,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(14.dp))
                Divider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = if (coordSystemSetting == "UTM") {
                        "WGS84 Lat/Lon: ${String.format(Locale.US, "%.8f, %.8f", station.latitude, station.longitude)}"
                    } else {
                        "UTM Grid Zone: ${station.utmZone} • Easting: ${String.format(Locale.US, "%.1f m", station.utmEasting)} • Northing: ${String.format(Locale.US, "%.1f m", station.utmNorthing)}"
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )

                if (onShowOnMap != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = onShowOnMap,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("station_show_on_map_btn"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFarsiMode) "نمایش و مسیریابی این ایستگاه روی نقشه" else "Show & Navigate on Map",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (showEditStationDialog) {
                    var codeEdit by remember { mutableStateOf(station.stationCode) }
                    var latEdit by remember { mutableStateOf(station.latitude.toString()) }
                    var lonEdit by remember { mutableStateOf(station.longitude.toString()) }
                    var elevEdit by remember { mutableStateOf(station.elevation.toString()) }
                    var zoneEdit by remember { mutableStateOf(station.utmZone) }
                    var eastEdit by remember { mutableStateOf(station.utmEasting.toString()) }
                    var northEdit by remember { mutableStateOf(station.utmNorthing.toString()) }

                    AlertDialog(
                        onDismissRequest = { showEditStationDialog = false },
                        title = { Text("Edit Survey Station", fontWeight = FontWeight.Bold) },
                        text = {
                            Column(
                                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = codeEdit,
                                    onValueChange = { codeEdit = it },
                                    label = { Text("Station Code") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = latEdit,
                                    onValueChange = { latEdit = it },
                                    label = { Text("Latitude (WGS84)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = lonEdit,
                                    onValueChange = { lonEdit = it },
                                    label = { Text("Longitude (WGS84)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = elevEdit,
                                    onValueChange = { elevEdit = it },
                                    label = { Text("Elevation (m)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = zoneEdit,
                                    onValueChange = { zoneEdit = it },
                                    label = { Text("UTM Zone") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = eastEdit,
                                    onValueChange = { eastEdit = it },
                                    label = { Text("UTM Easting") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = northEdit,
                                    onValueChange = { northEdit = it },
                                    label = { Text("UTM Northing") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val finalLat = latEdit.toDoubleOrNull() ?: station.latitude
                                    val finalLon = lonEdit.toDoubleOrNull() ?: station.longitude
                                    val finalElev = elevEdit.toDoubleOrNull() ?: station.elevation
                                    val finalEast = eastEdit.toDoubleOrNull() ?: station.utmEasting
                                    val finalNorth = northEdit.toDoubleOrNull() ?: station.utmNorthing
                                    
                                    val updated = station.copy(
                                        stationCode = codeEdit,
                                        latitude = finalLat,
                                        longitude = finalLon,
                                        elevation = finalElev,
                                        utmEasting = finalEast,
                                        utmNorthing = finalNorth,
                                        utmZone = zoneEdit
                                    )
                                    onUpdateStation(updated)
                                    showEditStationDialog = false
                                }
                            ) {
                                Text("Save Changes")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showEditStationDialog = false }) {
                                Text("Cancel")
                            }
                        }
                    )
                }
            }
        }

        Text(
            text = "GEOLOGICAL OBSERVATIONS LOCK",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
        )

        if (observations.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Book,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No Observations Captured",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Log Lithologies, Fault structures, and rock samples taken at this station.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(observations) { obs ->
                    val isDark = com.example.ui.theme.isAppDarkTheme()
                    val info = getGeologyTypeInfo(obs.observationType)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(info.color.copy(alpha = 0.12f))
                                    .border(1.dp, info.color.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = info.icon,
                                    contentDescription = info.name,
                                    tint = info.color,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = info.name.uppercase(Locale.getDefault()),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = info.color,
                                            letterSpacing = 1.sp
                                        )
                                        Text(
                                            text = info.persianName,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Light,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { 
                                                editingObservation = obs
                                                editObsNotes = obs.notes ?: ""
                                                editLithType = obs.lithologyType ?: ""
                                                editLithTexture = obs.texture ?: ""
                                                editLithColor = obs.color ?: ""
                                                editLithGrain = obs.grainSize ?: ""
                                                editAltType = obs.alterationType ?: ""
                                                editAltIntensity = obs.intensity ?: ""
                                                editAltHost = obs.hostRock ?: ""
                                                editFaultType = obs.faultType ?: ""
                                                editFaultStrike = obs.strike?.toString() ?: ""
                                                editFaultDip = obs.dip?.toString() ?: ""

                                                // Joint properties initialization
                                                editJointType = obs.jointType ?: ""
                                                editJointSpacing = obs.jointSpacing?.toString() ?: ""

                                                // Vein properties initialization
                                                editVeinType = obs.veinType ?: ""
                                                editVeinMineralogy = obs.veinMineralogy ?: ""
                                                editVeinWidth = obs.width?.toString() ?: ""

                                                // Structure properties initialization
                                                editStructureType = obs.structureType ?: ""

                                                // Mineralization properties initialization
                                                editMinStyle = obs.minStyle ?: ""
                                                editMinAssociatedMinerals = obs.minAssociatedMinerals ?: ""
                                                editMinGradeEstimate = obs.minGradeEstimate ?: ""

                                                // General attitudes initialization
                                                editStrike = obs.strike?.toString() ?: ""
                                                editDip = obs.dip?.toString() ?: ""
                                                editDipDirection = obs.dipDirection?.toString() ?: ""

                                                showEditObsDialog = true
                                            },
                                            modifier = Modifier.size(24.dp).testTag("edit_observation_item_btn")
                                        ) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "Edit entry",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = { onDeleteObservation(obs.id) },
                                            modifier = Modifier.size(24.dp).testTag("delete_observation_item_btn")
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Delete entry",
                                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                when (obs.observationType) {
                                    "Lithology" -> {
                                        Text(
                                            text = "${obs.lithologyType ?: "Unnamed rock"}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${obs.grainSize ?: "N/A"}-grained | Texture: ${obs.texture ?: "N/A"} | Color: ${obs.color ?: "N/A"}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    "Alteration" -> {
                                        Text(
                                            text = "${obs.alterationType ?: "Alteration style"}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Intensity: ${obs.intensity ?: "Moderate"} | Host rock: ${obs.hostRock ?: "N/A"}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    "Fault" -> {
                                        Text(
                                            text = "${obs.faultType ?: "Fault Structure"}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Attitude: Strike ${obs.strike ?: 0}° / Dip ${obs.dip ?: 0}° Dir ${obs.dipDirection ?: 0}°",
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    "Joint" -> {
                                        Text(
                                            text = "${obs.jointType ?: "Joint Fracture Set"}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Spacing: ${obs.jointSpacing?.let { "${it} cm" } ?: "N/A"} | Attitude: Strike ${obs.strike ?: 0}° / Dip ${obs.dip ?: 0}° Dir ${obs.dipDirection ?: 0}°",
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    "Vein" -> {
                                        Text(
                                            text = "${obs.veinType ?: "Hydrothermal Vein"}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Mineralogy: ${obs.veinMineralogy ?: "Quartz"} | Width: ${obs.width?.let { "${it} cm" } ?: "N/A"} | Attitude: Strike ${obs.strike ?: 0}° / Dip ${obs.dip ?: 0}°",
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    "Structure" -> {
                                        Text(
                                            text = "${obs.structureType ?: "Structural Symbol"}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Attitude: Strike ${obs.strike ?: 0}° / Dip ${obs.dip ?: 0}° Dir ${obs.dipDirection ?: 0}°",
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    "Mineralization" -> {
                                        Text(
                                            text = "${obs.minStyle ?: "Ore Mineralization"}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Ore Minerals: ${obs.minAssociatedMinerals ?: "N/A"} | Est. Grade: ${obs.minGradeEstimate ?: "N/A"}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = obs.observationType,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                if (!obs.notes.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "NOTES: ${obs.notes}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontStyle = FontStyle.Italic,
                                        maxLines = 2
                                    )
                                }

                                val photoPathsList = obs.photoPath?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
                                if (photoPathsList.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    ) {
                                        items(photoPathsList) { path ->
                                            Card(
                                                modifier = Modifier
                                                    .size(64.dp)
                                                    .clickable { inspectingObsPhoto = obs to path },
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                                            ) {
                                                Box(modifier = Modifier.fillMaxSize()) {
                                                    AsyncImage(
                                                        model = path,
                                                        contentDescription = "Tap to annotate outcrop photo",
                                                        modifier = Modifier.fillMaxSize(),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomEnd)
                                                            .padding(3.dp)
                                                            .size(18.dp)
                                                            .background(Color.Black.copy(0.65f), CircleShape),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Default.Brush, contentDescription = "Sketch on photo", tint = Color(0xFF00E5FF), modifier = Modifier.size(11.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showEditObsDialog && editingObservation != null) {
            val type = editingObservation!!.observationType
            AlertDialog(
                onDismissRequest = { showEditObsDialog = false },
                title = { Text("Edit $type Observation", fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = editObsNotes,
                            onValueChange = { editObsNotes = it },
                            label = { Text("Field Notes") },
                            modifier = Modifier.fillMaxWidth().testTag("edit_obs_notes")
                        )

                        if (type == "Lithology") {
                            OutlinedTextField(
                                value = editLithType,
                                onValueChange = { editLithType = it },
                                label = { Text("Rock Type / Lithology") },
                                modifier = Modifier.fillMaxWidth().testTag("edit_lith_type")
                            )
                            OutlinedTextField(
                                value = editLithTexture,
                                onValueChange = { editLithTexture = it },
                                label = { Text("Texture") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editLithGrain,
                                onValueChange = { editLithGrain = it },
                                label = { Text("Grain Size") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editLithColor,
                                onValueChange = { editLithColor = it },
                                label = { Text("Color") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (type == "Alteration") {
                            OutlinedTextField(
                                value = editAltType,
                                onValueChange = { editAltType = it },
                                label = { Text("Alteration Style / Minerals") },
                                modifier = Modifier.fillMaxWidth().testTag("edit_alt_type")
                            )
                            OutlinedTextField(
                                value = editAltIntensity,
                                onValueChange = { editAltIntensity = it },
                                label = { Text("Intensity (e.g. Strong)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editAltHost,
                                onValueChange = { editAltHost = it },
                                label = { Text("Host Rock") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (type == "Fault") {
                            OutlinedTextField(
                                value = editFaultType,
                                onValueChange = { editFaultType = it },
                                label = { Text("Fault Type / Kinematics") },
                                modifier = Modifier.fillMaxWidth().testTag("edit_fault_type")
                            )
                            OutlinedTextField(
                                value = editStrike,
                                onValueChange = { editStrike = it },
                                label = { Text("Strike Direction (°)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editDip,
                                onValueChange = { editDip = it },
                                label = { Text("Dip Angle (°)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editDipDirection,
                                onValueChange = { editDipDirection = it },
                                label = { Text("Dip Direction (°)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (type == "Joint") {
                            OutlinedTextField(
                                value = editJointType,
                                onValueChange = { editJointType = it },
                                label = { Text("Joint Structure Type") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editJointSpacing,
                                onValueChange = { editJointSpacing = it },
                                label = { Text("Spacing (cm)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editStrike,
                                onValueChange = { editStrike = it },
                                label = { Text("Strike Direction (°)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editDip,
                                onValueChange = { editDip = it },
                                label = { Text("Dip Angle (°)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (type == "Vein") {
                            OutlinedTextField(
                                value = editVeinType,
                                onValueChange = { editVeinType = it },
                                label = { Text("Vein Style") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editVeinMineralogy,
                                onValueChange = { editVeinMineralogy = it },
                                label = { Text("Vein Mineralogy") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editVeinWidth,
                                onValueChange = { editVeinWidth = it },
                                label = { Text("Width (cm)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editStrike,
                                onValueChange = { editStrike = it },
                                label = { Text("Strike Direction (°)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editDip,
                                onValueChange = { editDip = it },
                                label = { Text("Dip Angle (°)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (type == "Structure") {
                            OutlinedTextField(
                                value = editStructureType,
                                onValueChange = { editStructureType = it },
                                label = { Text("Structural Symbol Type") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editStrike,
                                onValueChange = { editStrike = it },
                                label = { Text("Strike / Trend (°)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editDip,
                                onValueChange = { editDip = it },
                                label = { Text("Dip / Plunge (°)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (type == "Mineralization") {
                            OutlinedTextField(
                                value = editMinStyle,
                                onValueChange = { editMinStyle = it },
                                label = { Text("Mineralization Index Style") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editMinAssociatedMinerals,
                                onValueChange = { editMinAssociatedMinerals = it },
                                label = { Text("Associated Ore Minerals") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editMinGradeEstimate,
                                onValueChange = { editMinGradeEstimate = it },
                                label = { Text("Field Grade Estimate") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val base = editingObservation
                            if (base != null) {
                                val updated = base.copy(
                                    notes = editObsNotes.ifBlank { null },
                                    lithologyType = if (type == "Lithology") editLithType else base.lithologyType,
                                    texture = if (type == "Lithology") editLithTexture else base.texture,
                                    color = if (type == "Lithology") editLithColor else base.color,
                                    grainSize = if (type == "Lithology") editLithGrain else base.grainSize,
                                    alterationType = if (type == "Alteration") editAltType else base.alterationType,
                                    intensity = if (type == "Alteration") editAltIntensity else base.intensity,
                                    hostRock = if (type == "Alteration") editAltHost else base.hostRock,
                                    faultType = if (type == "Fault") editFaultType else base.faultType,
                                    strike = if (type == "Fault" || type == "Joint" || type == "Vein" || type == "Structure") editStrike.toIntOrNull() else base.strike,
                                    dip = if (type == "Fault" || type == "Joint" || type == "Vein" || type == "Structure") editDip.toIntOrNull() else base.dip,
                                    dipDirection = if (type == "Fault" || type == "Joint" || type == "Vein" || type == "Structure") editDipDirection.toIntOrNull() else base.dipDirection,
                                    jointType = if (type == "Joint") editJointType else base.jointType,
                                    jointSpacing = if (type == "Joint") editJointSpacing.toDoubleOrNull() else base.jointSpacing,
                                    veinType = if (type == "Vein") editVeinType else base.veinType,
                                    veinMineralogy = if (type == "Vein") editVeinMineralogy else base.veinMineralogy,
                                    width = if (type == "Vein") editVeinWidth.toDoubleOrNull() else base.width,
                                    structureType = if (type == "Structure") editStructureType else base.structureType,
                                    minStyle = if (type == "Mineralization") editMinStyle else base.minStyle,
                                    minAssociatedMinerals = if (type == "Mineralization") editMinAssociatedMinerals else base.minAssociatedMinerals,
                                    minGradeEstimate = if (type == "Mineralization") editMinGradeEstimate else base.minGradeEstimate
                                )
                                onUpdateObservation(updated)
                                showEditObsDialog = false
                            }
                        },
                        modifier = Modifier.testTag("save_obs_edit_btn")
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEditObsDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }

    if (inspectingObsPhoto != null) {
        val (targetObs, targetPath) = inspectingObsPhoto!!
        com.example.ui.OutcropPhotoAnnotatorDialog(
            photoPath = targetPath,
            initialAzimuthDeg = 180,
            isFarsiMode = isFarsiMode,
            onDismiss = { inspectingObsPhoto = null },
            onAnnotatedSaved = { savedPath ->
                val updatedPaths = (targetObs.photoPath?.split(",")?.filter { it.isNotBlank() } ?: emptyList())
                    .map { if (it == targetPath) savedPath else it }
                    .joinToString(",")
                onUpdateObservation(targetObs.copy(photoPath = updatedPaths))
                inspectingObsPhoto = null
            }
        )
    }
}
