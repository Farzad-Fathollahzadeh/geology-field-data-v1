package com.example

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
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
import androidx.compose.ui.graphics.Brush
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
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AddObservationScreen(
    station: Station?,
    onSave: (String, String, Map<String, Any?>, Boolean, Map<String, String>?) -> Unit,
    onCancel: () -> Unit,
    coordSystemSetting: String = "UTM",
    customEpsg: String = "32639",
    picklists: List<ProjectPicklistEntity> = emptyList(),
    isPicklistEnforced: Boolean = false
) {
    val stationCode = station?.stationCode ?: "SMP-001"
    var obsType by remember { mutableStateOf("Lithology") }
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
    var sampleTaken by remember { mutableStateOf(false) }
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

    val context = LocalContext.current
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
                // GPS EXIF missing, trigger warning confirmation dialog
                showGpsWarningDialog = true
            } else {
                // GPS EXIF present, use it!
                try {
                    val bitmap = PhotoProcessor.decodeSampledBitmap(context, uri, maxDimension = 2048)
                    if (bitmap != null) {
                        val path = PhotoProcessor.saveAnnotatedImage(
                            context = context,
                            baseBitmap = bitmap,
                            stationCode = stationCode,
                            lat = meta.latitude,
                            lon = meta.longitude,
                            elevation = meta.elevation ?: station?.elevation ?: 350.0,
                            utmZone = station?.utmZone ?: "39N",
                            utmEasting = station?.utmEasting ?: 500000.0,
                            utmNorthing = station?.utmNorthing ?: 10000000.0,
                            azimuth = sightAzimuth,
                            timestamp = meta.timestamp ?: System.currentTimeMillis(),
                            settings = PhotoProcessor.OverlaySettings(isOverlayEnabled, overlayPosition)
                        )
                        bitmap.recycle()
                        if (path != null) {
                            attachedPhotoPathsList = attachedPhotoPathsList + path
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
            text = { Text("This gallery image has no GPS metadata coordinates tag. Force inherit current station's coordinates (${stationCode})?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    onClick = {
                        showGpsWarningDialog = false
                        try {
                            val bitmap = PhotoProcessor.decodeSampledBitmap(context, uri, maxDimension = 2048)
                            if (bitmap != null) {
                                val path = PhotoProcessor.saveAnnotatedImage(
                                    context = context,
                                    baseBitmap = bitmap,
                                    stationCode = stationCode,
                                    lat = station?.latitude ?: 0.0,
                                    lon = station?.longitude ?: 0.0,
                                    elevation = station?.elevation ?: 0.0,
                                    utmZone = station?.utmZone ?: "39N",
                                    utmEasting = station?.utmEasting ?: 0.0,
                                    utmNorthing = station?.utmNorthing ?: 0.0,
                                    azimuth = sightAzimuth,
                                    timestamp = meta?.timestamp ?: System.currentTimeMillis(),
                                    settings = PhotoProcessor.OverlaySettings(isOverlayEnabled, overlayPosition)
                                )
                                bitmap.recycle()
                                if (path != null) {
                                    attachedPhotoPathsList = attachedPhotoPathsList + path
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
    LaunchedEffect(sampleTaken) {
        if (sampleTaken && sampleIdCode.isBlank()) {
            sampleIdCode = "${stationCode}-S1"
        }
    }

    val obsTypes = listOf("Lithology", "Alteration", "Fault", "Joint", "Vein", "Structure", "Mineralization")

    val openPhotoAnnotator = com.example.ui.LocalOpenPhotoAnnotator.current

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Field Observation Logger",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Select Observation type Dropdown
        var expandedTypes by remember { mutableStateOf(false) }
        Box(modifier = Modifier.fillMaxWidth()) {
            val currentTypeInfo = getGeologyTypeInfo(obsType)
            OutlinedButton(
                onClick = { expandedTypes = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("obs_type_dropdown_btn"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, currentTypeInfo.color)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(currentTypeInfo.icon, null, tint = currentTypeInfo.color, modifier = Modifier.size(22.dp))
                        Text(
                            text = "${obsType.uppercase(Locale.getDefault())} (${currentTypeInfo.persianName.substringBefore(" (")})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = currentTypeInfo.color,
                            letterSpacing = 0.5.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown, 
                        contentDescription = null,
                        tint = currentTypeInfo.color
                    )
                }
            }
            DropdownMenu(
                expanded = expandedTypes,
                onDismissRequest = { expandedTypes = false },
                modifier = Modifier.fillMaxWidth(0.9f)
            ) {
                obsTypes.forEach { type ->
                    val typeInfo = getGeologyTypeInfo(type)
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(typeInfo.icon, null, tint = typeInfo.color, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(typeInfo.name, fontWeight = FontWeight.Bold, color = typeInfo.color, fontSize = 13.sp)
                                    Text(typeInfo.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(0.7f))
                                }
                            }
                        },
                        onClick = {
                            obsType = type
                            expandedTypes = false
                        }
                    )
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

        // --- DYNAMIC FIELDS ---
        when (obsType) {
            "Lithology" -> {
                Text("LITHOLOGY DESCRIPTION FORM", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, letterSpacing = 1.sp)
                
                // Rock presets quick selector row (merged with Controlled Project Picklist)
                val projLithLabels = picklists.filter { it.category == "LITHOLOGY" }.map { it.label }
                val mergedLithSuggestions = remember(projLithLabels) { (projLithLabels + lithologySuggestions).distinct() }
                val rockPresets = if (projLithLabels.isNotEmpty()) projLithLabels.take(4) else listOf("Granite", "Basalt", "Sandstone", "Shale")
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rockPresets) { rock ->
                        AssistChip(
                            onClick = { lithType = rock },
                            label = { Text(rock, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("rock_preset_$rock")
                        )
                    }
                }

                AutoCompleteTextField(
                    value = lithType,
                    onValueChange = { lithType = it },
                    label = "Rock / Lithology Type",
                    suggestions = mergedLithSuggestions,
                    placeholder = "e.g. Granodiorite, Amphibolite",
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
                    placeholder = "e.g. Grey-pink, Dark green"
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
                    suggestions = alterationSuggestions,
                    placeholder = "e.g. Potassic, Propylitic, Weak Chlorite"
                )

                AutoCompleteTextField(
                    value = lithMin,
                    onValueChange = { lithMin = it },
                    label = "Mineralization Index",
                    suggestions = alterationMineralsSuggestions,
                    placeholder = "e.g. 2% Pyrite cubes, trace Chalcopyrite"
                )

                // Grain Size Reference Assist Panel (Pocket Guide)
                var showGrainSizeGuide by remember { mutableStateOf(false) }
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { showGrainSizeGuide = !showGrainSizeGuide },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp).animateContentSize()) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Text("Grain Size Pocket Guide (Wentworth Scale)", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            Icon(
                                imageVector = if (showGrainSizeGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (showGrainSizeGuide) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Standard Petrographic Grain Size Scale (Wentworth System):",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            val scales = listOf(
                                "Very Coarse ➔ > 2 mm (Gravel & Cobbles)",
                                "Coarse ➔ 1 mm - 2 mm (Coarse Sandstone)",
                                "Medium ➔ 0.25 mm - 0.5 mm",
                                "Fine ➔ 0.1 mm - 0.25 mm (Silt & Fine Sandstone)",
                                "Very Fine ➔ < 0.06 mm (Clay & Mud)"
                            )
                            scales.forEach { scale ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(vertical = 2.dp)
                                ) {
                                    Box(modifier = Modifier.size(4.dp).background(MaterialTheme.colorScheme.secondary, CircleShape).clip(CircleShape))
                                    Text(scale, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            "Alteration" -> {
                Text("ALTERATION ZONE FORM", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, letterSpacing = 1.sp)

                AutoCompleteTextField(
                    value = altType,
                    onValueChange = { altType = it },
                    label = "Alteration Assembly",
                    suggestions = alterationSuggestions,
                    placeholder = "e.g. Quartz-Sericite-Pyrite (Phyllic)",
                    testTag = "alteration_type"
                )

                // Intensity
                val intensities = listOf("Strong", "Moderate", "Weak")
                val isDark = com.example.ui.theme.isAppDarkTheme()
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

                AutoCompleteTextField(
                    value = altHostRock,
                    onValueChange = { altHostRock = it },
                    label = "Host Rock",
                    suggestions = lithologySuggestions,
                    placeholder = "e.g. Altered Dacite porphyry"
                )

                AutoCompleteTextField(
                    value = altMinerals,
                    onValueChange = { altMinerals = it },
                    label = "Associated Alteration Minerals",
                    suggestions = alterationMineralsSuggestions,
                    placeholder = "e.g. Alunite, Kaolinite, Gypsum"
                )
            }
            "Fault" -> {
                Text("FAULT & SHEAR ZONE MEASUREMENTS", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, letterSpacing = 1.sp)
                
                val faultPresets = listOf("Normal", "Reverse", "Strike-Slip", "Thrust", "Shear Zone")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    faultPresets.take(3).forEach { ft ->
                        AssistChip(
                            onClick = { faultType = ft },
                            label = { Text(ft, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }

                AutoCompleteTextField(
                    value = faultType,
                    onValueChange = { faultType = it },
                    label = "Fault Type / Kinematics",
                    suggestions = faultSuggestions,
                    placeholder = "e.g. Dextral Strike-Slip, Low-angle Thrust",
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
                        placeholder = { Text("e.g. Sinistral, Slickenside") },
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
            "Joint" -> {
                Text("GEOLOGICAL JOINT & FRACTURE FORM", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, letterSpacing = 1.sp)
                
                val jointPresets = listOf("Systematic", "Columnar", "Tension Gash", "Conjugate")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    jointPresets.forEach { jt ->
                        AssistChip(
                            onClick = { jointTypeInput = jt },
                            label = { Text(jt, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }

                AutoCompleteTextField(
                    value = jointTypeInput,
                    onValueChange = { jointTypeInput = it },
                    label = "Joint Structure / Set Type",
                    suggestions = jointSuggestions,
                    placeholder = "e.g. Regional Systematic Joint Set A"
                )

                OutlinedTextField(
                    value = jointSpacingInput,
                    onValueChange = { jointSpacingInput = it },
                    label = { Text("Joint Spacing (cm)") },
                    placeholder = { Text("e.g. 45") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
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
                        placeholder = { Text("090") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    OutlinedTextField(
                        value = dip,
                        onValueChange = { dip = it },
                        label = { Text("Dip (0-90°)") },
                        placeholder = { Text("85") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    OutlinedTextField(
                        value = dipDirection,
                        onValueChange = { dipDirection = it },
                        label = { Text("Dip Dir (0-360°)") },
                        placeholder = { Text("180") },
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
            "Vein" -> {
                Text("HYDROTHERMAL VEIN DESCRIPTION", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, letterSpacing = 1.sp)
                
                val veinPresets = listOf("Stockwork", "Saddle Reef", "Sheeted", "Brecciated")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    veinPresets.forEach { vt ->
                        AssistChip(
                            onClick = { veinTypeInput = vt },
                            label = { Text(vt, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }

                AutoCompleteTextField(
                    value = veinTypeInput,
                    onValueChange = { veinTypeInput = it },
                    label = "Vein Style",
                    suggestions = veinSuggestions,
                    placeholder = "e.g. Tension Veinlet, Massive Quartz Reef"
                )

                AutoCompleteTextField(
                    value = veinMineralogyInput,
                    onValueChange = { veinMineralogyInput = it },
                    label = "Vein Mineralogy",
                    suggestions = alterationMineralsSuggestions,
                    placeholder = "e.g. Quartz + Fluorite + Chalcopyrite"
                )

                OutlinedTextField(
                    value = width,
                    onValueChange = { width = it },
                    label = { Text("Vein Width (cm)") },
                    placeholder = { Text("e.g. 12.5") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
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
                        placeholder = { Text("120") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    OutlinedTextField(
                        value = dip,
                        onValueChange = { dip = it },
                        label = { Text("Dip (0-90°)") },
                        placeholder = { Text("45") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    OutlinedTextField(
                        value = dipDirection,
                        onValueChange = { dipDirection = it },
                        label = { Text("Dip Dir (0-360°)") },
                        placeholder = { Text("210") },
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
            "Structure" -> {
                Text("STRUCTURAL & BEDDING SYMBOLS FORM", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, letterSpacing = 1.sp)
                
                val structPresets = listOf("Bedding (S0)", "Foliation (S1)", "Cleavage", "Fold Axis")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    structPresets.take(3).forEach { st ->
                        AssistChip(
                            onClick = { foldStructureType = st },
                            label = { Text(st, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }

                AutoCompleteTextField(
                    value = foldStructureType,
                    onValueChange = { foldStructureType = it },
                    label = "Structural Symbol Type",
                    suggestions = structureSuggestions,
                    placeholder = "e.g. Bedding S0, Fold Hinge Plunge"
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
                        label = { Text("Strike / Trend (0-360°)") },
                        placeholder = { Text("310") },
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
                        label = { Text("Dip Dir / Plunge Dir (0-360°)") },
                        placeholder = { Text("040") },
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
                Text("MINERALIZATION ORE DEPOSIT FORM", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, letterSpacing = 1.sp)
                
                val minPresets = listOf("Disseminated", "Massive Sulfide", "Stockwork", "Supergene")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    minPresets.forEach { mt ->
                        AssistChip(
                            onClick = { mineralizationStyle = mt },
                            label = { Text(mt, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }

                AutoCompleteTextField(
                    value = mineralizationStyle,
                    onValueChange = { mineralizationStyle = it },
                    label = "Mineralization Index Style",
                    suggestions = mineralizationSuggestions,
                    placeholder = "e.g. Disseminated Chalcopyrite in potassic zone"
                )

                AutoCompleteTextField(
                    value = associatedOreMinerals,
                    onValueChange = { associatedOreMinerals = it },
                    label = "Associated Ore Minerals",
                    suggestions = alterationMineralsSuggestions,
                    placeholder = "e.g. Pyrite, Chalcopyrite, Bornite, Malachite"
                )

                OutlinedTextField(
                    value = gradeEstimate,
                    onValueChange = { gradeEstimate = it },
                    label = { Text("Field Visual Grade Estimate") },
                    placeholder = { Text("e.g. 1.5% Cu, Trace Au") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            }
            else -> {
                Text("GENERAL FIELD DISCOVERY FORM", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, letterSpacing = 1.sp)
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Findings Description") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Detailed Observation Notes") },
            placeholder = { Text("Mention grain shapes, relative age relationships, structural features, etc...") },
            modifier = Modifier
                .fillMaxWidth()
                .height(95.dp)
                .testTag("observation_notes_input"),
            shape = RoundedCornerShape(12.dp)
        )

        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

        // ==========================================
        // SAMPLE LOGGING NESTED SYSTEM
        // ==========================================
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(1.dp, if (sampleTaken) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Layers, 
                            contentDescription = null, 
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Log Solid Specimen Sample", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text("Record physical rock sample at this node", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = sampleTaken,
                        onCheckedChange = { sampleTaken = it },
                        modifier = Modifier.testTag("sample_taken_toggle")
                    )
                }

                if (sampleTaken) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = sampleIdCode,
                            onValueChange = { sampleIdCode = it },
                            label = { Text("Sample ID Code") },
                            placeholder = { Text("e.g. DZ-014-A") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sample_id_field"),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )

                        // Sample Type Choices
                        val sampleTypes = listOf("Hand specimen", "Grab sample", "Channel sample", "Drill Core", "Soil")
                        var expandedSampleTypes by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(
                                onClick = { expandedSampleTypes = true },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Specimen Type: $sampleType", 
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            DropdownMenu(expanded = expandedSampleTypes, onDismissRequest = { expandedSampleTypes = false }) {
                                sampleTypes.forEach { type ->
                                    DropdownMenuItem(
                                        text = { Text(type, fontWeight = FontWeight.Medium) }, 
                                        onClick = { sampleType = type; expandedSampleTypes = false }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = sampleDesc,
                            onValueChange = { sampleDesc = it },
                            label = { Text("Sample Description & Purpose") },
                            placeholder = { Text("e.g. Geochronology zircon, assaying, thin section slice") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sample_description"),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }
        }

        // ----------------- PHOTO CLUTTER MANAGER -----------------
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "VISUAL FIELD EVIDENCE LOTS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.sp
                    )
                    Badge(containerColor = MaterialTheme.colorScheme.primary.copy(0.1f), contentColor = MaterialTheme.colorScheme.primary) {
                        Text("${attachedPhotoPathsList.size} Photos", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }

                if (attachedPhotoPathsList.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().height(100.dp).background(MaterialTheme.colorScheme.surfaceVariant.copy(0.3f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.PhotoCamera, null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(0.5f))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("No geo-referenced photos added yet", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(attachedPhotoPathsList) { path ->
                            Box(modifier = Modifier.size(100.dp).clip(RoundedCornerShape(12.dp))) {
                                AsyncImage(
                                    model = path,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize().clickable { activeViewerPhotoPath = path },
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier.fillMaxSize().background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(0.6f))
                                        )
                                    )
                                )
                                IconButton(
                                    onClick = { annotatingPhotoPath = path },
                                    modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).size(28.dp).background(Color(0xCC00695C), CircleShape)
                                ) {
                                    Icon(Icons.Default.Brush, "Annotate outcrop sketch", modifier = Modifier.size(14.dp), tint = Color.White)
                                }
                                IconButton(
                                    onClick = { attachedPhotoPathsList = attachedPhotoPathsList.filter { it != path } },
                                    modifier = Modifier.align(Alignment.TopEnd).size(28.dp).background(Color.Black.copy(0.4f), CircleShape)
                                ) {
                                    Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp), tint = Color.White)
                                }
                                Text(
                                    "STATION PHOTO",
                                    fontSize = 8.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Sighting Azimuth dial slider + Live Compass Sync
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Sighting Azimuth", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${sightAzimuth}° (${com.example.PhotoProcessor.getCompassDirection(sightAzimuth)})", fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            TextButton(
                                onClick = {
                                    isSightAzimuthLocked = false
                                    sightAzimuth = liveCompassAzimuth
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Icon(Icons.Default.Explore, contentDescription = "Sync compass", modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(2.dp))
                                Text(if (isSightAzimuthLocked) "Sync" else "Live", fontSize = 10.sp)
                            }
                        }
                    }
                    Slider(
                        value = sightAzimuth.toFloat(),
                        onValueChange = {
                            isSightAzimuthLocked = true
                            sightAzimuth = it.toInt()
                        },
                        valueRange = 0f..360f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Settings controls
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Watermark Stamp Overlay", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Switch(checked = isOverlayEnabled, onCheckedChange = { isOverlayEnabled = it }, modifier = Modifier.scale(0.8f))
                    }
                    
                    if (isOverlayEnabled) {
                        var expandedPos by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { expandedPos = true }, modifier = Modifier.height(36.dp), shape = RoundedCornerShape(8.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text("Position: $overlayPosition", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            DropdownMenu(expanded = expandedPos, onDismissRequest = { expandedPos = false }) {
                                listOf("BOTTOM_LEFT", "BOTTOM_RIGHT", "TOP_LEFT", "TOP_RIGHT").forEach { pos ->
                                    DropdownMenuItem(text = { Text(pos, fontSize = 12.sp) }, onClick = { overlayPosition = pos; expandedPos = false })
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = { pickerLauncher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Select Photo from Phone Storage", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("cancel_observation_btn"),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text("Cancel", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = {
                    if (isPicklistEnforced) {
                        val checkPair = when (obsType) {
                            "Lithology" -> "LITHOLOGY" to lithType
                            "Alteration" -> "ALTERATION" to altType
                            "Mineralization" -> "MINERALIZATION" to mineralizationStyle
                            else -> null
                        }
                        if (checkPair != null) {
                            val allowed = picklists.filter { it.category == checkPair.first }
                            if (allowed.isNotEmpty() && allowed.none { it.label.equals(checkPair.second.trim(), ignoreCase = true) }) {
                                Toast.makeText(
                                    context,
                                    "Value must match Controlled Project Picklist!",
                                    Toast.LENGTH_LONG
                                ).show()
                                return@Button
                            }
                        }
                    }
                    val mapDetails = mutableMapOf<String, Any?>()
                    mapDetails["photoPath"] = if (attachedPhotoPathsList.isNotEmpty()) attachedPhotoPathsList.filter { it.isNotBlank() }.joinToString(",") else null
                    
                    when (obsType) {
                        "Lithology" -> {
                            mapDetails["lithologyType"] = lithType.ifBlank { "Unnamed Lithology" }
                            mapDetails["texture"] = texture.ifBlank { "N/A" }
                            mapDetails["color"] = color.ifBlank { "N/A" }
                            mapDetails["grainSize"] = grainSize
                            mapDetails["lithologyAlteration"] = lithAlt.ifBlank { null }
                            mapDetails["lithologyMineralization"] = lithMin.ifBlank { null }
                        }
                        "Alteration" -> {
                            mapDetails["alterationType"] = altType.ifBlank { "Unnamed Alteration" }
                            mapDetails["alterationIntensity"] = altIntensity
                            mapDetails["alterationHostRock"] = altHostRock.ifBlank { "N/A" }
                            mapDetails["alterationMinerals"] = altMinerals.ifBlank { "N/A" }
                        }
                        "Fault" -> {
                            mapDetails["faultType"] = faultType.ifBlank { "Unnamed Fault" }
                            mapDetails["strike"] = strike.toIntOrNull()
                            mapDetails["dip"] = dip.toIntOrNull()
                            mapDetails["dipDirection"] = dipDirection.toIntOrNull()
                            mapDetails["rake"] = rake.toIntOrNull()
                            mapDetails["rakeDirection"] = rakeDirection.ifBlank { null }
                            mapDetails["movement"] = movement.ifBlank { null }
                            mapDetails["width"] = width.toDoubleOrNull()
                        }
                        "Joint" -> {
                            mapDetails["jointType"] = jointTypeInput.ifBlank { "Systematic Set" }
                            mapDetails["jointSpacing"] = jointSpacingInput.toDoubleOrNull()
                            mapDetails["strike"] = strike.toIntOrNull()
                            mapDetails["dip"] = dip.toIntOrNull()
                            mapDetails["dipDirection"] = dipDirection.toIntOrNull()
                        }
                        "Vein" -> {
                            mapDetails["veinType"] = veinTypeInput.ifBlank { "Tension Vein" }
                            mapDetails["veinMineralogy"] = veinMineralogyInput.ifBlank { "Quartz" }
                            mapDetails["width"] = width.toDoubleOrNull()
                            mapDetails["strike"] = strike.toIntOrNull()
                            mapDetails["dip"] = dip.toIntOrNull()
                            mapDetails["dipDirection"] = dipDirection.toIntOrNull()
                        }
                        "Structure" -> {
                            mapDetails["structureType"] = foldStructureType.ifBlank { "Bedding S0" }
                            mapDetails["strike"] = strike.toIntOrNull()
                            mapDetails["dip"] = dip.toIntOrNull()
                            mapDetails["dipDirection"] = dipDirection.toIntOrNull()
                        }
                        "Mineralization" -> {
                            mapDetails["minStyle"] = mineralizationStyle.ifBlank { "Disseminated" }
                            mapDetails["minAssociatedMinerals"] = associatedOreMinerals.ifBlank { "N/A" }
                            mapDetails["minGradeEstimate"] = gradeEstimate.ifBlank { "N/A" }
                        }
                        else -> {
                            mapDetails["faultType"] = obsType
                            mapDetails["strike"] = strike.toIntOrNull()
                            mapDetails["dip"] = dip.toIntOrNull()
                            mapDetails["dipDirection"] = dipDirection.toIntOrNull()
                        }
                    }

                    val sampleMap = if (sampleTaken) {
                        mapOf(
                            "sampleCode" to sampleIdCode,
                            "sampleType" to sampleType,
                            "sampleDesc" to sampleDesc
                        )
                    } else null

                    onSave(obsType, notes, mapDetails, sampleTaken, sampleMap)
                },
                modifier = Modifier
                    .weight(1.3f)
                    .height(56.dp)
                    .testTag("save_observation_btn"),
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Default.Done, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Observation", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // Geotagged Fullscreen Photo Viewer (dedicated overlay screen with BackHandler)
    if (activeViewerPhotoPath != null) {
        BackHandler { activeViewerPhotoPath = null }
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AsyncImage(
                    model = activeViewerPhotoPath,
                    contentDescription = "Geotagged Station Evidence Photo",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 200.dp),
                    contentScale = ContentScale.Fit
                )

                // HUD Overlay Dismiss header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 40.dp, start = 16.dp, end = 16.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "VISUAL INSPECTION SYSTEM",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.6f),
                        letterSpacing = 1.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(
                            onClick = {
                                val target = activeViewerPhotoPath
                                activeViewerPhotoPath = null
                                annotatingPhotoPath = target
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(Icons.Default.Brush, contentDescription = "Sketch outcrop", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sketch", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = { activeViewerPhotoPath = null },
                            modifier = Modifier.background(Color.Black.copy(0.40f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close viewer",
                                tint = Color.White
                            )
                        }
                    }
                }

                // BOTTOM METADATA HUD PANEL
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "DEC COMPILING TELEMETRY STAMP",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(0.5f))
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("STATION NODE", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(stationCode, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("TRUE PLANE SIGHT", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${sightAzimuth}° ${PhotoProcessor.getCompassDirection(sightAzimuth)}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFB020), fontFamily = FontFamily.Monospace)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("WGS84 COORDINATES", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    if (station != null) {
                                        UtmConverter.formatCoordinateDisplay(
                                            lat = station.latitude,
                                            lon = station.longitude,
                                            utmZone = station.utmZone,
                                            utmEasting = station.utmEasting,
                                            utmNorthing = station.utmNorthing,
                                            coordSystemSetting = if (coordSystemSetting == "UTM") "WGS84_DECIMAL" else coordSystemSetting,
                                            customEpsg = customEpsg
                                        )
                                    } else {
                                        "N/A"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = if (coordSystemSetting != "UTM") FontWeight.Bold else FontWeight.Medium,
                                    color = if (coordSystemSetting != "UTM") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("UTM PROJECTION COORDINATES", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "z${station?.utmZone ?: "39N"} ${String.format(Locale.US, "%.1f E", station?.utmEasting ?: 0.0)}",
                                    fontSize = 13.sp,
                                    fontWeight = if (coordSystemSetting == "UTM") FontWeight.Bold else FontWeight.Medium,
                                    color = if (coordSystemSetting == "UTM") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("ALTITUDE (ELEVATION)", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${String.format(Locale.US, "%.1f m", station?.elevation ?: 0.0)} a.s.l.",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("IMAGE TIMECODE EXIF", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(station?.createdAt ?: System.currentTimeMillis())),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(annotatingPhotoPath) {
        val targetPath = annotatingPhotoPath ?: return@LaunchedEffect
        val opener = openPhotoAnnotator
        if (opener != null) {
            opener(
                com.example.ui.PhotoAnnotationSession(
                    photoPath = targetPath,
                    initialAzimuthDeg = sightAzimuth,
                    onDismiss = { annotatingPhotoPath = null },
                    onAnnotatedSaved = { savedPath ->
                        attachedPhotoPathsList = attachedPhotoPathsList.map { if (it == targetPath) savedPath else it }
                        annotatingPhotoPath = null
                    }
                )
            )
            annotatingPhotoPath = null
        }
    }
    } // End Root Box
}
