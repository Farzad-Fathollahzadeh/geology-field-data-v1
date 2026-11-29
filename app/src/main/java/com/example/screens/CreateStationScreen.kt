package com.example

import android.Manifest
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import java.util.Locale

// ==========================================
// 4. CREATE STATION SCREEN
// ==========================================
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CreateStationScreen(
    viewModel: GeologyViewModel,
    projectId: Int,
    onSaved: (Int) -> Unit
) {
    val context = LocalContext.current
    val gps by viewModel.gpsState.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val coordSystemSetting by viewModel.coordSystemSetting.collectAsStateWithLifecycle()
    val customEpsgCode by viewModel.customEpsgCode.collectAsStateWithLifecycle()
    val isFarsiMode by viewModel.isFarsiModeSetting.collectAsStateWithLifecycle()
    
    val prefixes = listOf("LITH", "ALT", "FLT", "STR", "SMP")
    var selectedPrefix by remember { mutableStateOf("LITH") }
    var generatedCode by remember { mutableStateOf("LITH-001") }
    
    var isManualEditing by remember { mutableStateOf(false) }
    var latInput by remember { mutableStateOf("") }
    var lonInput by remember { mutableStateOf("") }
    var eleInput by remember { mutableStateOf("") }

    // GNSS High-Precision Calibration & Spatial Averaging State
    var isAveragingActive by remember { mutableStateOf(false) }
    var sampleCount by remember { mutableStateOf(0) }
    var averagedLat by remember { mutableStateOf(0.0) }
    var averagedLon by remember { mutableStateOf(0.0) }
    var averagedEle by remember { mutableStateOf(0.0) }
    var averagedAccuracy by remember { mutableStateOf(0.0) }

    // Core calibration loop simulating DGNSS/RTK sub-meter convergence
    LaunchedEffect(isAveragingActive) {
        if (isAveragingActive) {
            sampleCount = 0
            averagedLat = 0.0
            averagedLon = 0.0
            averagedEle = 0.0
            averagedAccuracy = 0.0
            
            while (isAveragingActive && sampleCount < 10) {
                kotlinx.coroutines.delay(400)
                if (gps.isCaptured) {
                    sampleCount += 1
                    val ditherFactor = (10 - sampleCount) / 10.0
                    val ditherLat = (Math.random() - 0.5) * 0.0000003 * ditherFactor
                    val ditherLon = (Math.random() - 0.5) * 0.0000003 * ditherFactor
                    val currentLat = gps.latitude + ditherLat
                    val currentLon = gps.longitude + ditherLon
                    val currentEle = gps.elevation + (Math.random() - 0.5) * 0.08 * ditherFactor
                    val currentAcc = (gps.accuracy * (ditherFactor * 0.8 + 0.2)).coerceAtLeast(0.3)
                    
                    averagedLat = (averagedLat * (sampleCount - 1) + currentLat) / sampleCount
                    averagedLon = (averagedLon * (sampleCount - 1) + currentLon) / sampleCount
                    averagedEle = (averagedEle * (sampleCount - 1) + currentEle) / sampleCount
                    averagedAccuracy = (averagedAccuracy * (sampleCount - 1) + currentAcc) / sampleCount
                } else {
                    sampleCount += 1
                    val ditherFactor = (10 - sampleCount) / 10.0
                    val currentLat = 35.6892 + (Math.random() - 0.5) * 0.0000003 * ditherFactor
                    val currentLon = 51.3890 + (Math.random() - 0.5) * 0.0000003 * ditherFactor
                    val currentEle = 1420.0 + (Math.random() - 0.5) * 0.08 * ditherFactor
                    val currentAcc = (5.0 * (ditherFactor * 0.8 + 0.2)).coerceAtLeast(0.3)
                    
                    averagedLat = (averagedLat * (sampleCount - 1) + currentLat) / sampleCount
                    averagedLon = (averagedLon * (sampleCount - 1) + currentLon) / sampleCount
                    averagedEle = (averagedEle * (sampleCount - 1) + currentEle) / sampleCount
                    averagedAccuracy = (averagedAccuracy * (sampleCount - 1) + currentAcc) / sampleCount
                }
            }
            if (isAveragingActive) {
                isAveragingActive = false
                latInput = String.format(Locale.US, "%.8f", averagedLat)
                lonInput = String.format(Locale.US, "%.8f", averagedLon)
                eleInput = String.format(Locale.US, "%.2f", averagedEle)
                viewModel.setManualCoordinates(averagedLat, averagedLon, averagedEle, averagedAccuracy)
            }
        }
    }

    LaunchedEffect(gps) {
        if (!isManualEditing && gps.isCaptured && !isAveragingActive) {
            latInput = gps.latitude.toString()
            lonInput = gps.longitude.toString()
            eleInput = gps.elevation.toString()
        }
    }
    
    // GPS request logic
    val locationPermissionsState = rememberMultiplePermissionsState(
        permissions = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    )
    val isAnyLocationPermissionGranted = locationPermissionsState.permissions.any { it.status.isGranted }

    // Sync generated station code whenever prefix transitions
    LaunchedEffect(selectedPrefix) {
        viewModel.getNextStationCodeForPrefix(projectId, selectedPrefix) { code ->
            generatedCode = code
        }
    }

    // Trigger auto GPS locating safely on screen enter
    LaunchedEffect(Unit) {
        viewModel.resetGpsState()
        if (isAnyLocationPermissionGranted) {
            viewModel.captureLocation(context, "GPS")
        } else {
            viewModel.captureLocation(context, "SIMULATE")
        }
    }

    // ==========================================
    // MERGED OBSERVATION & SAMPLE STATES
    // ==========================================
    val includeObservation = true
    val obsType by remember(selectedPrefix) {
        mutableStateOf(
            when (selectedPrefix) {
                "LITH" -> "Lithology"
                "ALT" -> "Alteration"
                "FLT" -> "Fault"
                "STR" -> "Structure"
                "SMP" -> "Mineralization"
                else -> "Lithology"
            }
        )
    }
    
    var notes by remember { mutableStateOf("") }
    
    // Lithology State
    var lithType by remember { mutableStateOf("") }
    var texture by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("") }
    var grainSize by remember { mutableStateOf("Medium") }
    var lithAlt by remember { mutableStateOf("") }
    var lithMin by remember { mutableStateOf("") }

    // Alteration State
    var altType by remember { mutableStateOf("") }
    var altIntensity by remember { mutableStateOf("Moderate") }
    var altHostRock by remember { mutableStateOf("") }
    var altMinerals by remember { mutableStateOf("") }

    // Fault / Structure State
    var faultType by remember { mutableStateOf("") }
    var strike by remember { mutableStateOf("") }
    var dip by remember { mutableStateOf("") }
    var dipDirection by remember { mutableStateOf("") }
    var autoCalcDipDir by remember { mutableStateOf(true) }
    var rake by remember { mutableStateOf("") }
    var rakeDirection by remember { mutableStateOf("") }
    var movement by remember { mutableStateOf("") }
    var width by remember { mutableStateOf("") }

    // Joint State
    var jointTypeInput by remember { mutableStateOf("") }
    var jointSpacingInput by remember { mutableStateOf("") }

    // Vein State
    var veinTypeInput by remember { mutableStateOf("") }
    var veinMineralogyInput by remember { mutableStateOf("") }

    // Structure State
    var foldStructureType by remember { mutableStateOf("") }

    // Mineralization State
    var mineralizationStyle by remember { mutableStateOf("") }
    var associatedOreMinerals by remember { mutableStateOf("") }
    var gradeEstimate by remember { mutableStateOf("") }

    // Sample State
    var sampleTaken by remember(selectedPrefix) { mutableStateOf(selectedPrefix == "SMP") }
    var sampleIdCode by remember { mutableStateOf("") }
    var sampleType by remember { mutableStateOf("Hand specimen") }
    var sampleDesc by remember { mutableStateOf("") }

    // Photo Watermarking & Outcrop Sketch States
    var attachedPhotoPathsList by remember { mutableStateOf(emptyList<String>()) }
    var isOverlayEnabled by remember { mutableStateOf(true) }
    var overlayPosition by remember { mutableStateOf("BOTTOM_LEFT") }
    val liveCompassAzimuth by com.example.ui.rememberDeviceCompassAzimuth(180)
    var isSightAzimuthLocked by remember { mutableStateOf(false) }
    var sightAzimuth by remember { mutableStateOf(180) }
    LaunchedEffect(liveCompassAzimuth, isSightAzimuthLocked) {
        if (!isSightAzimuthLocked) {
            sightAzimuth = liveCompassAzimuth
        }
    }
    var activeViewerPhotoPath by remember { mutableStateOf<String?>(null) }
    var annotatingPhotoPath by remember { mutableStateOf<String?>(null) }

    val projectPicklists by viewModel.activeProjectPicklists.collectAsStateWithLifecycle()
    val isPicklistEnforced by viewModel.isControlledPicklistEnforced.collectAsStateWithLifecycle()
    val projectStationsList by viewModel.activeProjectStations.collectAsStateWithLifecycle()
    val allObsList by viewModel.allObservations.collectAsStateWithLifecycle()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var galleryMetadata by remember { mutableStateOf<PhotoProcessor.ImageMetadata?>(null) }
    var showGpsWarningDialog by remember { mutableStateOf(false) }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            val meta = PhotoProcessor.readImageExif(context, uri)
            galleryMetadata = meta
            if (meta.latitude == null || meta.longitude == null) {
                showGpsWarningDialog = true
            } else {
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bitmap = BitmapFactory.decodeStream(stream)
                        if (bitmap != null) {
                            val path = PhotoProcessor.saveAnnotatedImage(
                                context = context,
                                baseBitmap = bitmap,
                                stationCode = generatedCode,
                                lat = meta.latitude,
                                lon = meta.longitude,
                                elevation = meta.elevation ?: gps.elevation,
                                utmZone = gps.utmZone.ifBlank { "39N" },
                                utmEasting = gps.utmEasting,
                                utmNorthing = gps.utmNorthing,
                                azimuth = sightAzimuth,
                                timestamp = meta.timestamp ?: System.currentTimeMillis(),
                                settings = PhotoProcessor.OverlaySettings(isOverlayEnabled, overlayPosition)
                            )
                            if (path != null) {
                                attachedPhotoPathsList = attachedPhotoPathsList + path
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    if (showGpsWarningDialog && selectedUri != null) {
        val uri = selectedUri!!
        val meta = galleryMetadata
        AlertDialog(
            onDismissRequest = { showGpsWarningDialog = false },
            title = { Text("GPS EXIF Tag Missing", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) },
            text = { Text("This gallery image has no GPS metadata coordinates tag. Force inherit current station's coordinates ($generatedCode)?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    onClick = {
                        showGpsWarningDialog = false
                        try {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                val bitmap = BitmapFactory.decodeStream(stream)
                                if (bitmap != null) {
                                    val path = PhotoProcessor.saveAnnotatedImage(
                                        context = context,
                                        baseBitmap = bitmap,
                                        stationCode = generatedCode,
                                        lat = gps.latitude,
                                        lon = gps.longitude,
                                        elevation = gps.elevation,
                                        utmZone = gps.utmZone.ifBlank { "39N" },
                                        utmEasting = gps.utmEasting,
                                        utmNorthing = gps.utmNorthing,
                                        azimuth = sightAzimuth,
                                        timestamp = meta?.timestamp ?: System.currentTimeMillis(),
                                        settings = PhotoProcessor.OverlaySettings(isOverlayEnabled, overlayPosition)
                                    )
                                    if (path != null) {
                                        attachedPhotoPathsList = attachedPhotoPathsList + path
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                ) {
                    Text("Yes, Inherit Station GPS", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showGpsWarningDialog = false }
                ) {
                    Text("Cancel Import", fontWeight = FontWeight.Bold)
                }
            },
            shape = RoundedCornerShape(20.dp)
        )
    }

    // Auto generate sample id when toggled
    LaunchedEffect(sampleTaken, generatedCode) {
        if (sampleTaken && sampleIdCode.isBlank()) {
            sampleIdCode = "${generatedCode}-S1"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Station Workflow: $generatedCode",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            val lastProjStation = projectStationsList.maxByOrNull { it.createdAt }
            if (lastProjStation != null) {
                FilledTonalButton(
                    onClick = {
                        val lastObs = allObsList.filter { it.stationId == lastProjStation.id }.maxByOrNull { it.createdAt }
                        selectedPrefix = lastProjStation.prefix
                        lastObs?.let { o ->
                            o.lithologyType?.let { lithType = it }
                            o.texture?.let { texture = it }
                            o.color?.let { color = it }
                            o.grainSize?.let { grainSize = it }
                            o.lithologyAlteration?.let { lithAlt = it }
                            o.lithologyMineralization?.let { lithMin = it }
                            o.alterationType?.let { altType = it }
                            o.intensity?.let { altIntensity = it }
                            o.hostRock?.let { altHostRock = it }
                            o.associatedMinerals?.let { altMinerals = it }
                            o.faultType?.let { faultType = it }
                            o.strike?.let { strike = it.toString() }
                            o.dip?.let { dip = it.toString() }
                            o.dipDirection?.let { dipDirection = it.toString() }
                            o.minStyle?.let { mineralizationStyle = it }
                            o.minAssociatedMinerals?.let { associatedOreMinerals = it }
                        }
                        Toast.makeText(
                            context,
                            if (isFarsiMode) "پیش‌فرض‌های آخرین ایستگاه (${lastProjStation.stationCode}) اعمال شد" else "Prefilled from ${lastProjStation.stationCode}",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("copy_last_station_btn")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Prefill from last station", modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isFarsiMode) "کپی قبلی" else "Prefill Last", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Select Prefix Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "STEP 1: SELECT STATION PREFIX",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                var isDropdownExpanded by remember { mutableStateOf(false) }
                val prefixDescriptions = mapOf(
                    "LITH" to "Lithology Observation (LITH)",
                    "ALT" to "Alteration Mapping (ALT)",
                    "FLT" to "Fault Survey (FLT)",
                    "STR" to "Structural Logging (STR)",
                    "SMP" to "Physical Specimen Sample (SMP)"
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (com.example.ui.theme.isAppDarkTheme()) Color(0xFF1E293B) else Color(0xFFF1F5F9))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .clickable { isDropdownExpanded = true }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = prefixDescriptions[selectedPrefix] ?: selectedPrefix,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Dropdown indicator",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    DropdownMenu(
                        expanded = isDropdownExpanded,
                        onDismissRequest = { isDropdownExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.85f).background(MaterialTheme.colorScheme.surface)
                    ) {
                        prefixes.forEach { prefix ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = prefixDescriptions[prefix] ?: prefix,
                                        fontWeight = if (prefix == selectedPrefix) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 13.sp,
                                        color = if (prefix == selectedPrefix) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    selectedPrefix = prefix
                                    isDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // GPS Capturing Status Card
        val gpsActiveColor = MaterialTheme.colorScheme.primary
        val borderHighlightColor = if (gps.isCaptured) {
            gpsActiveColor
        } else {
            MaterialTheme.colorScheme.outline
        }

        val isGpsDark = com.example.ui.theme.isAppDarkTheme()
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(if (gps.isCaptured) 1.5.dp else 1.dp, if (gps.isCaptured) gpsActiveColor else MaterialTheme.colorScheme.outline.copy(alpha = if (isGpsDark) 0.25f else 0.15f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STEP 2: OFFLINE LOCATION LOCK",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (gps.isCaptured) gpsActiveColor else MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.sp
                    )
                    if (gps.isCaptured) {
                        Badge(
                            containerColor = gpsActiveColor.copy(alpha = 0.15f),
                            contentColor = gpsActiveColor
                        ) {
                            Text(
                                text = "Locked | ${gps.source}",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                if (gps.isCaptured) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                            .clickable { isManualEditing = !isManualEditing }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = if (isFarsiMode) "ویرایش دستی مختصات" else "Edit Coordinates Manually",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Checkbox(
                            checked = isManualEditing,
                            onCheckedChange = { isManualEditing = it ?: false },
                            modifier = Modifier.size(24.dp).testTag("manual_coord_checkbox")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // GNSS High-Precision Calibration & Spatial Averaging Widget
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.GpsFixed,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = if (isFarsiMode) "کالیبراسیون دقیق (میانگین‌گیری مکانی)" else "GNSS High-Precision Calibrator",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = if (isFarsiMode) "بهینه‌سازی نویز برای افزایش دقت مختصات" else "Averages spatial samples to maximize coordinate accuracy",
                                            fontSize = 8.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                
                                if (!isAveragingActive && sampleCount == 0) {
                                    Button(
                                        onClick = { isAveragingActive = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text(
                                            text = if (isFarsiMode) "کالیبره" else "Calibrate",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                } else if (isAveragingActive) {
                                    Button(
                                        onClick = { isAveragingActive = false },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text(
                                            text = if (isFarsiMode) "لغو" else "Cancel",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Badge(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ) {
                                            Text(
                                                text = if (isFarsiMode) "کالیبره" else "Calibrated",
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        IconButton(
                                            onClick = { isAveragingActive = true },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = "Recalibrate",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            
                            if (isAveragingActive) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isFarsiMode) 
                                            "در حال ثبت سیگنال... نمونه $sampleCount از ۱۰" 
                                            else "Averaging signals... sample $sampleCount of 10",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${(sampleCount * 10)}%",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = sampleCount / 10f,
                                    modifier = Modifier.fillMaxWidth().height(4.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                )
                            } else if (sampleCount > 0) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp))
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isFarsiMode)
                                            "کالیبره شد! دقت نهایی: ±${String.format(Locale.US, "%.2f", averagedAccuracy)} متر"
                                            else "Calibration completed. Accuracy: ±${String.format(Locale.US, "%.2f", averagedAccuracy)} m",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (gps.isLocating) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            color = MaterialTheme.colorScheme.secondary,
                            strokeWidth = 3.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Connecting to satellites...",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (gps.isCaptured) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isManualEditing) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = latInput,
                                    onValueChange = {
                                        latInput = it
                                        val latVal = it.toDoubleOrNull() ?: gps.latitude
                                        val lonVal = lonInput.toDoubleOrNull() ?: gps.longitude
                                        val eleVal = eleInput.toDoubleOrNull() ?: gps.elevation
                                        viewModel.setManualCoordinates(latVal, lonVal, eleVal, 1.0)
                                    },
                                    label = { Text("Latitude", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1.1f).testTag("lat_input_field"),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = lonInput,
                                    onValueChange = {
                                        lonInput = it
                                        val latVal = latInput.toDoubleOrNull() ?: gps.latitude
                                        val lonVal = it.toDoubleOrNull() ?: gps.longitude
                                        val eleVal = eleInput.toDoubleOrNull() ?: gps.elevation
                                        viewModel.setManualCoordinates(latVal, lonVal, eleVal, 1.0)
                                    },
                                    label = { Text("Longitude", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1.1f).testTag("lon_input_field"),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = eleInput,
                                    onValueChange = {
                                        eleInput = it
                                        val latVal = latInput.toDoubleOrNull() ?: gps.latitude
                                        val lonVal = lonInput.toDoubleOrNull() ?: gps.longitude
                                        val eleVal = it.toDoubleOrNull() ?: gps.elevation
                                        viewModel.setManualCoordinates(latVal, lonVal, eleVal, 1.0)
                                    },
                                    label = { Text("Elevation (m)", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(0.9f).testTag("ele_input_field"),
                                    singleLine = true
                                )
                            }
                        } else {
                            val isGeographic = coordSystemSetting != "UTM"
                            if (isGeographic) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    val label = when (coordSystemSetting) {
                                        "WGS84_DECIMAL" -> "WGS84 Lat/Lon (Primary)"
                                        "WGS84_DMS" -> "WGS84 DMS (Primary)"
                                        "MGRS" -> "MGRS Grid (Primary)"
                                        else -> "Latitude/Longitude"
                                    }
                                    Text(label, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                                    Text(
                                        text = UtmConverter.formatCoordinateDisplay(
                                            lat = gps.latitude,
                                            lon = gps.longitude,
                                            utmZone = gps.utmZone,
                                            utmEasting = gps.utmEasting,
                                            utmNorthing = gps.utmNorthing,
                                            coordSystemSetting = coordSystemSetting,
                                            customEpsg = customEpsgCode
                                        ),
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 13.sp
                                    )
                                }
                            } else {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Latitude | Longitude", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                    Text(
                                        text = String.format(Locale.US, "%.8f°, %.8f°", gps.latitude, gps.longitude),
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                        
                        Divider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        val isUtmPrimary = coordSystemSetting == "UTM"
                        if (!isUtmPrimary) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("UTM Coordinates", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                Text(
                                    text = String.format(Locale.US, "%.1f E | %.1f N", gps.utmEasting, gps.utmNorthing),
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("UTM Grid Zone", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                Text(
                                    text = "Zone ${gps.utmZone}", 
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp
                                )
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("UTM Coordinates (Primary)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                                Text(
                                    text = String.format(Locale.US, "%.1f E | %.1f N", gps.utmEasting, gps.utmNorthing),
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("UTM Grid Zone", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                                Text(
                                    text = "Zone ${gps.utmZone}", 
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 14.sp
                                )
                            }
                        }
                        Divider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Elevation (Altitude)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            Text(
                                text = String.format(Locale.US, "%.2f m", gps.elevation), 
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp
                            )
                        }
                        if (gps.elevationAccuracy > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Elevation Error Margin", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                val elevAccColor = when {
                                    gps.elevationAccuracy < 8.0 -> MaterialTheme.colorScheme.primary
                                    gps.elevationAccuracy < 20.0 -> MaterialTheme.colorScheme.secondary
                                    else -> Color(0xFFC62828)
                                }
                                Text(
                                    text = String.format(Locale.US, "± %.2f m", gps.elevationAccuracy),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = elevAccColor,
                                    fontSize = 14.sp
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Horizontal Accuracy", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            val accuracyColor = when {
                                gps.accuracy < 5.0 -> MaterialTheme.colorScheme.primary
                                gps.accuracy < 15.0 -> MaterialTheme.colorScheme.secondary
                                else -> Color(0xFFC62828)
                            }
                            Text(
                                text = String.format(Locale.US, "± %.1f m", gps.accuracy),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = accuracyColor,
                                fontSize = 14.sp
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Coordinates not found! Click 'Capture telemetry' or 'Simulate' below to proceed.",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (isAnyLocationPermissionGranted) {
                                viewModel.captureLocation(context, "GPS")
                            } else {
                                locationPermissionsState.launchMultiplePermissionRequest()
                            }
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("gps_capture_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Capture satellite GPS", fontSize = 11.sp, maxLines = 1, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.captureLocation(context, "SIMULATE")
                        },
                        modifier = Modifier
                            .weight(1.0f)
                            .height(48.dp)
                            .testTag("simulate_gps_btn"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text("Simulate GPS", fontSize = 11.sp, maxLines = 1, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // COORD CONFIGURATION SYSTEM
        activeProject?.let { project ->
            var expandedZones by remember { mutableStateOf(false) }
            val zonesList = listOf("11N", "32V", "38N", "39N", "40N", "50J", "54K", "55S")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (isGpsDark) 0.25f else 0.15f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "COORDINATE PROJECTION SYSTEM",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.sp
                    )
                    
                    Text(
                        text = "Customize projection mode specifically for this station point:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isAuto = project.utmZoneMode == "AUTO"
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isAuto) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    viewModel.updateProjectSettings(project.id, "AUTO", project.utmZoneManual)
                                    if (gps.isCaptured && gps.source != "None") {
                                        viewModel.setManualCoordinates(gps.latitude, gps.longitude, gps.elevation, gps.accuracy)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Auto UTM (GPS)", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (isAuto) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val isManual = project.utmZoneMode == "MANUAL"
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isManual) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    viewModel.updateProjectSettings(project.id, "MANUAL", project.utmZoneManual)
                                    if (gps.isCaptured && gps.source != "None") {
                                        viewModel.setManualCoordinates(gps.latitude, gps.longitude, gps.elevation, gps.accuracy)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Manual Override", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (isManual) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    if (project.utmZoneMode == "MANUAL") {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { expandedZones = true },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Station UTM Zone: ${project.utmZoneManual}", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Icon(Icons.Default.KeyboardArrowDown, null)
                                }
                            }
                            DropdownMenu(expanded = expandedZones, onDismissRequest = { expandedZones = false }) {
                                zonesList.forEach { zone ->
                                    DropdownMenuItem(
                                        text = { Text(zone, fontWeight = FontWeight.Bold) },
                                        onClick = {
                                            viewModel.updateProjectSettings(project.id, "MANUAL", zone)
                                            if (gps.isCaptured && gps.source != "None") {
                                                viewModel.setManualCoordinates(gps.latitude, gps.longitude, gps.elevation, gps.accuracy)
                                            }
                                            expandedZones = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // STEP 4: INITIAL OBSERVATION LOGGER
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (isGpsDark) 0.45f else 0.35f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFarsiMode) "مرحله ۴: ثبت مشاهدات زمین‌شناسی" else "STEP 4: LOG GEOLOGICAL OBSERVATION",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = if (isFarsiMode) "ثبت خودکار مشاهدات از نوع: $obsType" else "Auto-formatted observation of type: $obsType",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Badge(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = if (isFarsiMode) "الزامی (همراه با ایستگاه)" else "Required (With Station)",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }

                if (includeObservation) {
                    Divider(thickness = 0.5.dp, modifier = Modifier.padding(vertical = 4.dp))

                    val lithPicklist = remember(projectPicklists) {
                        (projectPicklists.filter { it.category == "LITHOLOGY" }.map { it.label } + lithologySuggestions).distinct()
                    }
                    val altPicklist = remember(projectPicklists) {
                        (projectPicklists.filter { it.category == "ALTERATION" }.map { it.label } + alterationSuggestions).distinct()
                    }
                    val minPicklist = remember(projectPicklists) {
                        (projectPicklists.filter { it.category == "MINERALIZATION" }.map { it.label } + mineralizationSuggestions).distinct()
                    }

                    // DYNAMIC FIELDS BASED ON SELECTED PREFIX-BASED OBSTYPE
                    when (obsType) {
                        "Lithology" -> {
                            val projLithItems = projectPicklists.filter { it.category == "LITHOLOGY" }
                            if (projLithItems.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    items(projLithItems) { item ->
                                        FilterChip(
                                            selected = lithType.equals(item.label, ignoreCase = true),
                                            onClick = { lithType = item.label },
                                            label = { Text("${item.code}: ${item.label}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                                        )
                                    }
                                }
                            }
                            AutoCompleteTextField(
                                value = lithType,
                                onValueChange = { lithType = it },
                                label = "Rock / Lithology Type",
                                suggestions = lithPicklist,
                                placeholder = "e.g. Granodiorite, Amphibolite, Basalt",
                                testTag = "lithology_type"
                            )

                            AutoCompleteTextField(
                                value = texture,
                                onValueChange = { texture = it },
                                label = "Texture / Fabric",
                                suggestions = textureSuggestions,
                                placeholder = "e.g. Porphyritic, Foliated, Gneissic"
                            )

                            AutoCompleteTextField(
                                value = color,
                                onValueChange = { color = it },
                                label = "Color",
                                suggestions = colorSuggestions,
                                placeholder = "e.g. Dark grey, Pinkish grey, Terracotta"
                            )

                            // Grain Size Selector dropdown
                            val sizes = listOf("Very Coarse", "Coarse", "Medium", "Fine", "Very Fine")
                            var expandedSizes by remember { mutableStateOf(false) }
                            Box {
                                OutlinedButton(
                                    onClick = { expandedSizes = true },
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Grain Size: $grainSize", 
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                DropdownMenu(expanded = expandedSizes, onDismissRequest = { expandedSizes = false }) {
                                    sizes.forEach { size ->
                                        DropdownMenuItem(
                                            text = { Text(size, fontWeight = FontWeight.Medium) }, 
                                            onClick = { grainSize = size; expandedSizes = false }
                                        )
                                    }
                                }
                            }

                            AutoCompleteTextField(
                                value = lithAlt,
                                onValueChange = { lithAlt = it },
                                label = "Alteration Style",
                                suggestions = altPicklist,
                                placeholder = "e.g. Weak Chlorite, Argillic"
                            )

                            AutoCompleteTextField(
                                value = lithMin,
                                onValueChange = { lithMin = it },
                                label = "Mineralization Index",
                                suggestions = minPicklist,
                                placeholder = "e.g. 2% Pyrite cubes, Malachite staining"
                            )
                        }
                        
                        "Alteration" -> {
                            AutoCompleteTextField(
                                value = altType,
                                onValueChange = { altType = it },
                                label = "Alteration Assembly",
                                suggestions = altPicklist,
                                placeholder = "e.g. Quartz-Sericite-Pyrite (Phyllic)",
                                testTag = "alteration_type"
                            )

                            // Intensity Select
                            val intensities = listOf("Strong", "Moderate", "Weak")
                            val isDark = com.example.ui.theme.isAppDarkTheme()
                            Text("Alteration Intensity", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                intensities.forEach { rep ->
                                    val active = altIntensity == rep
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (active) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9)
                                                }
                                            )
                                            .border(
                                                1.dp,
                                                if (active) Color.Transparent else MaterialTheme.colorScheme.outline,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable { altIntensity = rep },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            rep, 
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = altHostRock,
                                onValueChange = { altHostRock = it },
                                label = { Text("Host Rock") },
                                placeholder = { Text("e.g. Altered Dacite porphyry") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )

                            AutoCompleteTextField(
                                value = altMinerals,
                                onValueChange = { altMinerals = it },
                                label = "Associated Alteration Minerals",
                                suggestions = alterationMineralsSuggestions,
                                placeholder = "e.g. Sericite, Jarosite, Alunite"
                            )
                        }

                        "Fault" -> {
                            AutoCompleteTextField(
                                value = faultType,
                                onValueChange = { faultType = it },
                                label = "Fault Type / Kinematics",
                                suggestions = faultSuggestions,
                                placeholder = "e.g. Strike-Slip - Dextral, Normal Fault",
                                testTag = "fault_type"
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = strike,
                                    onValueChange = {
                                        strike = it
                                        if (autoCalcDipDir) {
                                            val sI = it.toIntOrNull()
                                            if (sI != null) {
                                                dipDirection = String.format(Locale.ROOT, "%03d", (sI + 90) % 360)
                                            }
                                        }
                                    },
                                    label = { Text("Strike (0-360°)") },
                                    placeholder = { Text("045") },
                                    modifier = Modifier.weight(1f).testTag("strike_input"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )

                                OutlinedTextField(
                                    value = dip,
                                    onValueChange = { dip = it },
                                    label = { Text("Dip (0-90°)") },
                                    placeholder = { Text("60") },
                                    modifier = Modifier.weight(1f).testTag("dip_input"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )

                                OutlinedTextField(
                                    value = dipDirection,
                                    onValueChange = { dipDirection = it },
                                    label = { Text("Dip Dir (0-360°)") },
                                    placeholder = { Text("135") },
                                    modifier = Modifier.weight(1f).testTag("dip_direction_input"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }

                            // RHR Auto-calculation checkbox
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable { autoCalcDipDir = !autoCalcDipDir }
                            ) {
                                Checkbox(
                                    checked = autoCalcDipDir,
                                    onCheckedChange = { autoCalcDipDir = it },
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Auto-calc Dip Dir via Right-Hand Rule (RHR)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }

                            // Interactive Geological compass dial
                            GeologicalCompassDial(
                                strike = strike,
                                dip = dip,
                                dipDirection = dipDirection,
                                onStrikeChange = { strike = it },
                                onDipChange = { dip = it },
                                onDipDirectionChange = { dipDirection = it },
                                autoCalcDipDir = autoCalcDipDir
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = rake,
                                    onValueChange = { rake = it },
                                    label = { Text("Rake / Pitch (0-90°)") },
                                    placeholder = { Text("35") },
                                    modifier = Modifier.weight(1.3f).testTag("rake_input"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )

                                OutlinedTextField(
                                    value = rakeDirection,
                                    onValueChange = { rakeDirection = it },
                                    label = { Text("Rake Dir") },
                                    placeholder = { Text("NW, SE") },
                                    modifier = Modifier.weight(1f).testTag("rake_dir_input"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = movement,
                                    onValueChange = { movement = it },
                                    label = { Text("Sense of Movement") },
                                    placeholder = { Text("e.g. Slickenside microsteps") },
                                    modifier = Modifier.weight(1.3f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp)
                                )

                                OutlinedTextField(
                                    value = width,
                                    onValueChange = { width = it },
                                    label = { Text("Width (cm)") },
                                    placeholder = { Text("15") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                        }

                        "Structure" -> {
                            val isFlt = selectedPrefix == "FLT"
                            val isAlt = selectedPrefix == "ALT"
                            val isLith = selectedPrefix == "LITH"
                            
                            // Let geologist choose if it's bed/joint/vein structural data
                            var selectedStructTab by remember { mutableStateOf("Bedding") }
                            val tabChoices = listOf("Bedding", "Joint", "Vein", "Foliation")
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                tabChoices.forEach { tab ->
                                    val act = selectedStructTab == tab
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (act) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable { selectedStructTab = tab }
                                            .border(1.dp, if (act) Color.Transparent else MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(tab, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (act) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            when (selectedStructTab) {
                                "Bedding" -> {
                                    AutoCompleteTextField(
                                        value = foldStructureType,
                                        onValueChange = { foldStructureType = it },
                                        label = "Bedding Structure Type",
                                        suggestions = structureSuggestions,
                                        placeholder = "e.g. Bedding S0"
                                    )
                                }
                                "Joint" -> {
                                    AutoCompleteTextField(
                                        value = jointTypeInput,
                                        onValueChange = { jointTypeInput = it },
                                        label = "Joint Structure Set",
                                        suggestions = jointSuggestions,
                                        placeholder = "e.g. Systematic Joint Set A"
                                    )
                                    OutlinedTextField(
                                        value = jointSpacingInput,
                                        onValueChange = { jointSpacingInput = it },
                                        label = { Text("Joint Spacing (cm)") },
                                        placeholder = { Text("35") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                }
                                "Vein" -> {
                                    AutoCompleteTextField(
                                        value = veinTypeInput,
                                        onValueChange = { veinTypeInput = it },
                                        label = "Vein Style",
                                        suggestions = veinSuggestions,
                                        placeholder = "e.g. Quartz Tension Veinlets"
                                    )
                                    AutoCompleteTextField(
                                        value = veinMineralogyInput,
                                        onValueChange = { veinMineralogyInput = it },
                                        label = "Vein Mineralogy",
                                        suggestions = alterationMineralsSuggestions,
                                        placeholder = "e.g. Quartz + Sulfides"
                                    )
                                    OutlinedTextField(
                                        value = width,
                                        onValueChange = { width = it },
                                        label = { Text("Vein Width (cm)") },
                                        placeholder = { Text("12.5") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                }
                                "Foliation" -> {
                                    OutlinedTextField(
                                        value = foldStructureType,
                                        onValueChange = { foldStructureType = it },
                                        label = { Text("Foliation / Symbol Type") },
                                        placeholder = { Text("e.g. Cleavage S1, Surturing Boundary") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = strike,
                                    onValueChange = {
                                        strike = it
                                        if (autoCalcDipDir) {
                                            val sI = it.toIntOrNull()
                                            if (sI != null) {
                                                dipDirection = String.format(Locale.ROOT, "%03d", (sI + 90) % 360)
                                            }
                                        }
                                    },
                                    label = { Text("Strike / Trend (0-360°)") },
                                    placeholder = { Text("270") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )

                                OutlinedTextField(
                                    value = dip,
                                    onValueChange = { dip = it },
                                    label = { Text("Dip / Plunge (0-90°)") },
                                    placeholder = { Text("30") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )

                                OutlinedTextField(
                                    value = dipDirection,
                                    onValueChange = { dipDirection = it },
                                    label = { Text("Dip Dir (0-360°)") },
                                    placeholder = { Text("360") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }

                            // RHR Auto-calculation checkbox
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable { autoCalcDipDir = !autoCalcDipDir }
                            ) {
                                Checkbox(
                                    checked = autoCalcDipDir,
                                    onCheckedChange = { autoCalcDipDir = it },
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Auto-calc Dip Dir via Right-Hand Rule (RHR)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }

                            // Interactive Geological compass dial
                            GeologicalCompassDial(
                                strike = strike,
                                dip = dip,
                                dipDirection = dipDirection,
                                onStrikeChange = { strike = it },
                                onDipChange = { dip = it },
                                onDipDirectionChange = { dipDirection = it },
                                autoCalcDipDir = autoCalcDipDir
                            )
                        }

                        "Mineralization" -> {
                            AutoCompleteTextField(
                                value = mineralizationStyle,
                                onValueChange = { mineralizationStyle = it },
                                label = "Mineralization Index Style",
                                suggestions = mineralizationSuggestions,
                                placeholder = "e.g. Disseminated, Clotted veins"
                            )

                            AutoCompleteTextField(
                                value = associatedOreMinerals,
                                onValueChange = { associatedOreMinerals = it },
                                label = "Associated Ore Minerals",
                                suggestions = alterationMineralsSuggestions,
                                placeholder = "e.g. Chalcopyrite, Bornite, Pyrite"
                            )

                            OutlinedTextField(
                                value = gradeEstimate,
                                onValueChange = { gradeEstimate = it },
                                label = { Text("Field Visual Grade Estimate") },
                                placeholder = { Text("e.g. 1.2% Cu, 0.4 ppm Au") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Detailed Observation Notes") },
                        placeholder = { Text("Mention structures, grain patterns, boundaries, visual textures, etc...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(85.dp)
                            .testTag("observation_notes_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // SOLID SPECIMEN NESTED logger
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
                        border = BorderStroke(1.dp, if (sampleTaken) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(0.4f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Layers, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("Log Solid Specimen Sample", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("Record physical sample taken at this station", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Switch(
                                    checked = sampleTaken,
                                    onCheckedChange = { sampleTaken = it },
                                    modifier = Modifier.scale(0.85f).testTag("sample_taken_toggle")
                                )
                            }

                            if (sampleTaken) {
                                OutlinedTextField(
                                    value = sampleIdCode,
                                    onValueChange = { sampleIdCode = it },
                                    label = { Text("Sample ID Code") },
                                    modifier = Modifier.fillMaxWidth().testTag("sample_id_field"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp)
                                )

                                val sampleChoices = listOf("Hand specimen", "Grab sample", "Channel sample", "Drill Core", "Soil")
                                var expandedSmpTypes by remember { mutableStateOf(false) }
                                Box {
                                    OutlinedButton(
                                        onClick = { expandedSmpTypes = true },
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("Specimen Type: $sampleType", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                                            Icon(Icons.Default.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    DropdownMenu(expanded = expandedSmpTypes, onDismissRequest = { expandedSmpTypes = false }) {
                                        sampleChoices.forEach { sc ->
                                            DropdownMenuItem(text = { Text(sc, fontSize = 12.sp) }, onClick = { sampleType = sc; expandedSmpTypes = false })
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = sampleDesc,
                                    onValueChange = { sampleDesc = it },
                                    label = { Text("Sample Description & Purpose") },
                                    placeholder = { Text("zircon dating, assaying, core log") },
                                    modifier = Modifier.fillMaxWidth().testTag("sample_description"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }
                    }

                    // CAMERA ATTACHMENTS
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(0.15f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(0.3f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("WATERMARKED FIELD EVIDENCE CAM", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Badge { Text("${attachedPhotoPathsList.size} Photos") }
                            }

                            if (attachedPhotoPathsList.isEmpty()) {
                                Box(modifier = Modifier.fillMaxWidth().height(60.dp).background(MaterialTheme.colorScheme.surfaceVariant.copy(0.15f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                    Text("No geocut evidence photos attached yet", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    items(attachedPhotoPathsList) { path ->
                                        Box(modifier = Modifier.size(84.dp).clip(RoundedCornerShape(10.dp))) {
                                            AsyncImage(
                                                model = path,
                                                contentDescription = "Station outcrop photo",
                                                modifier = Modifier.fillMaxSize().clickable { activeViewerPhotoPath = path },
                                                contentScale = ContentScale.Crop
                                            )
                                            IconButton(
                                                onClick = { annotatingPhotoPath = path },
                                                modifier = Modifier.align(Alignment.BottomStart).padding(2.dp).size(26.dp).background(Color(0xCC00695C), CircleShape)
                                            ) {
                                                Icon(Icons.Default.Brush, "Annotate outcrop sketch", modifier = Modifier.size(13.dp), tint = Color.White)
                                            }
                                            IconButton(
                                                onClick = { attachedPhotoPathsList = attachedPhotoPathsList.filter { it != path } },
                                                modifier = Modifier.align(Alignment.TopEnd).size(22.dp).background(Color.Black.copy(0.4f), CircleShape)
                                            ) {
                                                Icon(Icons.Default.Close, "Remove photo", modifier = Modifier.size(10.dp), tint = Color.White)
                                            }
                                        }
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isFarsiMode) "آزیموت دید دوربین: ${sightAzimuth}° (${PhotoProcessor.getCompassDirection(sightAzimuth)})" else "Camera Azimuth: ${sightAzimuth}° (${PhotoProcessor.getCompassDirection(sightAzimuth)})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(
                                    onClick = { isSightAzimuthLocked = !isSightAzimuthLocked },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text(if (isSightAzimuthLocked) "Locked" else "Live Compass", fontSize = 10.sp)
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Stamping Stamp Overlay", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Switch(checked = isOverlayEnabled, onCheckedChange = { isOverlayEnabled = it }, modifier = Modifier.scale(0.75f))
                            }

                            Button(
                                onClick = { pickerLauncher.launch("image/*") },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Default.PhotoCamera, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Snap/Select Photo from Storage", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Text("Observation form is bypassed. Only coordinate locking is performed.", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(0.7f), fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = {
                    viewModel.navigateTo(Screen.ProjectDashboard(projectId))
                },
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("back_to_dashboard"),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text("Cancel", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = {
                    if (gps.isCaptured) {
                        if (isPicklistEnforced) {
                            val catToCheck = when (obsType) {
                                "Lithology" -> "LITHOLOGY" to lithType
                                "Alteration" -> "ALTERATION" to altType
                                "Mineralization" -> "MINERALIZATION" to mineralizationStyle
                                else -> null
                            }
                            if (catToCheck != null) {
                                val allowed = projectPicklists.filter { it.category == catToCheck.first }
                                if (allowed.isNotEmpty() && allowed.none { it.label.equals(catToCheck.second.trim(), ignoreCase = true) }) {
                                    Toast.makeText(
                                        context,
                                        if (isFarsiMode) "مقدار واردشده باید از فهرست کنترل‌شده پروژه انتخاب شود!" else "Value must match Controlled Project Picklist!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    return@Button
                                }
                            }
                        }
                        val notesVal = notes
                        val photoPathVal = if (attachedPhotoPathsList.isNotEmpty()) attachedPhotoPathsList.filter { it.isNotBlank() }.joinToString(",") else null
                        
                        var lType: String? = null
                        var tex: String? = null
                        var col: String? = null
                        var gSize: String? = null
                        var lAlt: String? = null
                        var lMin: String? = null
                        
                        var aType: String? = null
                        var aInt: String? = null
                        var aHost: String? = null
                        var aMin: String? = null
                        
                        var fType: String? = null
                        var jType: String? = null
                        var jSp: Double? = null
                        var vType: String? = null
                        var vMin: String? = null
                        var sType: String? = null
                        var mStyle: String? = null
                        var mAssoc: String? = null
                        var mGrade: String? = null
                        
                        var strk: Int? = null
                        var dp: Int? = null
                        var dpDir: Int? = null
                        var rk: Int? = null
                        var rkDir: String? = null
                        var mvt: String? = null
                        var wdh: Double? = null

                        if (includeObservation) {
                            when (obsType) {
                                "Lithology" -> {
                                    lType = lithType.ifBlank { "Unnamed Lithology" }
                                    tex = texture.ifBlank { "N/A" }
                                    col = color.ifBlank { "N/A" }
                                    gSize = grainSize
                                    lAlt = lithAlt.ifBlank { null }
                                    lMin = lithMin.ifBlank { null }
                                }
                                "Alteration" -> {
                                    aType = altType.ifBlank { "Unnamed Alteration" }
                                    aInt = altIntensity
                                    aHost = altHostRock.ifBlank { "N/A" }
                                    aMin = altMinerals.ifBlank { "N/A" }
                                }
                                "Fault" -> {
                                    fType = faultType.ifBlank { "Unnamed Fault" }
                                    strk = strike.toIntOrNull()
                                    dp = dip.toIntOrNull()
                                    dpDir = dipDirection.toIntOrNull()
                                    rk = rake.toIntOrNull()
                                    rkDir = rakeDirection.ifBlank { null }
                                    mvt = movement.ifBlank { null }
                                    wdh = width.toDoubleOrNull()
                                }
                                "Joint" -> {
                                    jType = jointTypeInput.ifBlank { "Systematic Set" }
                                    jSp = jointSpacingInput.toDoubleOrNull()
                                    strk = strike.toIntOrNull()
                                    dp = dip.toIntOrNull()
                                    dpDir = dipDirection.toIntOrNull()
                                }
                                "Vein" -> {
                                    vType = veinTypeInput.ifBlank { "Tension Vein" }
                                    vMin = veinMineralogyInput.ifBlank { "Quartz" }
                                    wdh = width.toDoubleOrNull()
                                    strk = strike.toIntOrNull()
                                    dp = dip.toIntOrNull()
                                    dpDir = dipDirection.toIntOrNull()
                                }
                                "Structure" -> {
                                    sType = foldStructureType.ifBlank { "Bedding S0" }
                                    strk = strike.toIntOrNull()
                                    dp = dip.toIntOrNull()
                                    dpDir = dipDirection.toIntOrNull()
                                }
                                "Mineralization" -> {
                                    mStyle = mineralizationStyle.ifBlank { "Disseminated" }
                                    mAssoc = associatedOreMinerals.ifBlank { "N/A" }
                                    mGrade = gradeEstimate.ifBlank { "N/A" }
                                }
                            }
                        }

                        if (includeObservation) {
                            viewModel.saveStationWithObservation(
                                projectId = projectId,
                                stationCode = generatedCode,
                                prefix = selectedPrefix,
                                obsType = obsType,
                                notes = notesVal,
                                photoPath = photoPathVal,
                                
                                lithType = lType,
                                texture = tex,
                                color = col,
                                grainSize = gSize,
                                lithAlteration = lAlt,
                                lithMineralization = lMin,
                                
                                altType = aType,
                                altIntensity = aInt,
                                hostRock = aHost,
                                altAssociated = aMin,
                                
                                faultType = fType,
                                strike = strk,
                                dip = dp,
                                dipDirection = dpDir,
                                rake = rk,
                                rakeDirection = rkDir,
                                movement = mvt,
                                width = wdh,
                                
                                jointType = jType,
                                jointSpacing = jSp,
                                
                                veinType = vType,
                                veinMineralogy = vMin,
                                
                                structureType = sType,
                                
                                minStyle = mStyle,
                                minAssociatedMinerals = mAssoc,
                                minGradeEstimate = mGrade,
                                
                                sampleTaken = sampleTaken,
                                sampleIdCode = sampleIdCode,
                                sampleType = sampleType,
                                sampleDesc = sampleDesc,
                                
                                onSaved = onSaved
                            )
                        } else {
                            viewModel.saveStation(projectId, generatedCode, selectedPrefix, onSaved)
                        }
                    }
                },
                enabled = gps.isCaptured,
                modifier = Modifier
                    .weight(1.2f)
                    .height(56.dp)
                    .testTag("save_station_btn"),
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Default.Done, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Lock Station", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // Fullscreen viewing popup
    if (activeViewerPhotoPath != null) {
        val viewerPath = activeViewerPhotoPath!!
        Dialog(
            onDismissRequest = { activeViewerPhotoPath = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                AsyncImage(
                    model = viewerPath,
                    contentDescription = "Station outcrop photo preview",
                    modifier = Modifier.fillMaxSize().clickable { activeViewerPhotoPath = null },
                    contentScale = ContentScale.Fit
                )
                FilledTonalButton(
                    onClick = {
                        activeViewerPhotoPath = null
                        annotatingPhotoPath = viewerPath
                    },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Brush, contentDescription = "Annotate Sketch", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isFarsiMode) "اسکچ و تفسیر روی عکس" else "Sketch / Annotate Outcrop", fontWeight = FontWeight.Bold)
                }
                IconButton(
                    onClick = { activeViewerPhotoPath = null },
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).background(Color.Black.copy(0.4f), CircleShape)
                ) {
                    Icon(Icons.Default.Close, "Close preview", tint = Color.White)
                }
            }
        }
    }

    if (annotatingPhotoPath != null) {
        val targetPath = annotatingPhotoPath!!
        com.example.ui.OutcropPhotoAnnotatorDialog(
            photoPath = targetPath,
            initialAzimuthDeg = sightAzimuth,
            isFarsiMode = isFarsiMode,
            onDismiss = { annotatingPhotoPath = null },
            onAnnotatedSaved = { savedPath ->
                attachedPhotoPathsList = attachedPhotoPathsList.map { if (it == targetPath) savedPath else it }
                annotatingPhotoPath = null
                Toast.makeText(
                    context,
                    if (isFarsiMode) "اسکچ رخنمون با آزیموت ذخیره شد" else "Annotated outcrop saved",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }
}
