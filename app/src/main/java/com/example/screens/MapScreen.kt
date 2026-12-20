package com.example

import android.Manifest
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.google.accompanist.permissions.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(
    com.google.accompanist.permissions.ExperimentalPermissionsApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)
@Composable
fun MapContent(viewModel: GeologyViewModel) {
    val context = LocalContext.current
    val projectStations by viewModel.activeProjectStations.collectAsStateWithLifecycle()
    val allStationsList by viewModel.allStations.collectAsStateWithLifecycle()
    val savedTracks by viewModel.tracks.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val coordSystemSetting by viewModel.coordSystemSetting.collectAsStateWithLifecycle()
    val customEpsgCode by viewModel.customEpsgCode.collectAsStateWithLifecycle()
    val allObservationsList by viewModel.allObservations.collectAsStateWithLifecycle()
    val importedFeaturesList by viewModel.importedFeatures.collectAsStateWithLifecycle()
    val calibratedMaps by viewModel.calibratedMaps.collectAsStateWithLifecycle()
    val activeMbtilesMap by viewModel.activeMbtilesMap.collectAsStateWithLifecycle()
    var showUserMapImportCenter by remember { mutableStateOf(false) }
    val openPhotoAnnotator = com.example.ui.LocalOpenPhotoAnnotator.current

    val requestOpenUserMapImport by viewModel.requestOpenUserMapImport.collectAsStateWithLifecycle()
    LaunchedEffect(requestOpenUserMapImport) {
        if (requestOpenUserMapImport) {
            showUserMapImportCenter = true
            viewModel.clearOpenUserMapCenterRequest()
        }
    }

    val customTileUrl by viewModel.customTileUrl.collectAsStateWithLifecycle()
    val customTileLabel by viewModel.customTileLabel.collectAsStateWithLifecycle()
    val useCustomTile by viewModel.useCustomTile.collectAsStateWithLifecycle()
    val sasCustomSources by viewModel.sasCustomSources.collectAsStateWithLifecycle()
    val activeSasSourceId by viewModel.activeSasSourceId.collectAsStateWithLifecycle()
    val activeSasOverlayIds by viewModel.activeSasOverlayIds.collectAsStateWithLifecycle()
    val sasOverlayOpacity by viewModel.sasOverlayOpacity.collectAsStateWithLifecycle()
    val sasCacheStats by viewModel.sasCacheStats.collectAsStateWithLifecycle()
    val sasDownloadProgress by viewModel.sasDownloadProgress.collectAsStateWithLifecycle()

    val stationsToShow = if (projectStations.isNotEmpty()) projectStations else allStationsList
    var zoomLevel by remember { mutableStateOf(14) } // 3 to 21, default 14
    var hasInternetNow by remember { mutableStateOf(isInternetAvailable(context)) }
    var userForcedOffline by remember { mutableStateOf(false) }
    var mapMode by remember { mutableStateOf(MapMode.ONLINE) }

    DisposableEffect(context) {
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            private fun refreshStatus() {
                mainHandler.post { hasInternetNow = isInternetAvailable(appContext) }
            }
            override fun onAvailable(network: android.net.Network) { refreshStatus() }
            override fun onLost(network: android.net.Network) { refreshStatus() }
            override fun onCapabilitiesChanged(network: android.net.Network, caps: android.net.NetworkCapabilities) { refreshStatus() }
        }
        try {
            cm?.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {}
        onDispose {
            try { cm?.unregisterNetworkCallback(callback) } catch (_: Exception) {}
        }
    }

    LaunchedEffect(hasInternetNow, userForcedOffline) {
        mapMode = if (userForcedOffline) MapMode.OFFLINE else MapMode.ONLINE
    }

    var mapLayer by remember { mutableStateOf(MapLayerProvider.GOOGLE_ROADMAP) }
    var mapboxTokenInput by remember { mutableStateOf("") }
    
    // UI Panel Panels states
    var activeMapPanel by remember { mutableStateOf<MapPanel?>(null) }
    val isMapLayerPanelVisible = activeMapPanel == MapPanel.LAYERS
    val isSurveyorPanelVisible = activeMapPanel == MapPanel.SURVEYOR
    val isSettingsPanelVisible = activeMapPanel == MapPanel.SETTINGS
    val isJournalPanelVisible = activeMapPanel == MapPanel.JOURNAL
    val isStructuralPanelVisible = activeMapPanel == MapPanel.STRUCTURES
    val isGisToolboxOpen = activeMapPanel == MapPanel.TOOLBOX
    val isDrawingContactMode = activeMapPanel == MapPanel.DRAW_CONTACT
    var isAddPointDialogVisible by remember { mutableStateOf(false) }
    val themeSetting by viewModel.themeSetting.collectAsStateWithLifecycle()
    val isSystemDark = themeSetting == "Dark"
    var isOutdoorMode by remember(themeSetting) { mutableStateOf(themeSetting != "Dark") }
    var showSimulator by remember { mutableStateOf(false) }
    var showStationsOverlay by remember { mutableStateOf(true) }
    var showSymbolsOverlay by remember { mutableStateOf(true) }
    var showContactsOverlay by remember { mutableStateOf(true) }
    var showTracksOverlay by remember { mutableStateOf(true) }
    val activeProjectSoilSamples by viewModel.activeProjectSoilGridSamples.collectAsStateWithLifecycle()
    val activeTargetRanking by viewModel.activeTargetRanking.collectAsStateWithLifecycle()
    val showSoilGridOnMap by viewModel.showSoilGridOnMap.collectAsStateWithLifecycle()
    val showTargetPriorityRingsOnMap by viewModel.showTargetPriorityRingsOnMap.collectAsStateWithLifecycle()
    val activeProjectBoreholes by viewModel.activeProjectBoreholes.collectAsStateWithLifecycle()
    val activeProjectCoreRuns by viewModel.activeProjectCoreRuns.collectAsStateWithLifecycle()
    val allSamplesList by viewModel.allSamples.collectAsStateWithLifecycle()
    val compassLogsList by viewModel.compassLogs.collectAsStateWithLifecycle()
    val activeProjectRockMechanics by viewModel.activeProjectRockMechanics.collectAsStateWithLifecycle()
    val showBoreholesOnMap by viewModel.showBoreholesOnMap.collectAsStateWithLifecycle()
    val showSamplesOnMap by viewModel.showSamplesOnMap.collectAsStateWithLifecycle()
    val showCompassLogsOnMap by viewModel.showCompassLogsOnMap.collectAsStateWithLifecycle()
    val showRockMechOnMap by viewModel.showRockMechOnMap.collectAsStateWithLifecycle()
    val mapBoreholeOverlays = remember(activeProjectBoreholes, activeProjectCoreRuns) {
        buildMapBoreholeOverlays(activeProjectBoreholes, activeProjectCoreRuns)
    }
    val mapSampleOverlays = remember(allSamplesList, allObservationsList, stationsToShow) {
        buildMapSampleOverlays(allSamplesList, allObservationsList, stationsToShow)
    }
    val mapCompassOverlays = remember(compassLogsList, stationsToShow, activeProject?.id) {
        buildMapCompassOverlays(compassLogsList, stationsToShow, activeProject?.id)
    }
    val mapRockMechOverlays = remember(activeProjectRockMechanics, stationsToShow, activeProjectBoreholes) {
        buildMapRockMechOverlays(activeProjectRockMechanics, stationsToShow, activeProjectBoreholes)
    }
    val pendingSoilNavTarget by viewModel.pendingSoilNavTarget.collectAsStateWithLifecycle()
    var simWalkStepSize by remember { mutableStateOf(20f) }
    var shareTrackTarget by remember { mutableStateOf<Track?>(null) }
    var showFormatSelectDialog by remember { mutableStateOf(false) }
    var sectionAnchor by remember { mutableStateOf<MapCoordinate?>(null) }
    var inspectedStation by remember { mutableStateOf<Station?>(null) }
    var annotatingInspectorPhoto by remember { mutableStateOf<Pair<Observation, String>?>(null) }
    val isGloveFieldMode by viewModel.isGloveFieldModeSetting.collectAsStateWithLifecycle()

    // GNSS values & custom settings
    var satelliteCount by remember { mutableStateOf(16) }
    var gpsAccuracy by remember { mutableStateOf(1.8) }
    var lockGpsCenter by remember { mutableStateOf(true) }
    var isAutoWalkEnabled by remember { mutableStateOf(false) }
    var isRtkPhasedBoosterEnabled by remember { mutableStateOf(true) } // Enable by default to give impressive live jitter immediately
    var rtkLatJitter by remember { mutableStateOf(0.0) }
    var rtkLonJitter by remember { mutableStateOf(0.0) }

    val isKalmanSmoothingEnabled by viewModel.isKalmanSmoothingEnabled.collectAsStateWithLifecycle()
    var isDeviceGpsEnabled by remember { mutableStateOf(true) }
    var showBackgroundLocationRationaleDialog by remember { mutableStateOf(false) }

    // Periodically check if GPS is enabled on physical smartphone
    LaunchedEffect(Unit) {
        while (true) {
            isDeviceGpsEnabled = try {
                val locationManager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager
                locationManager?.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ?: true
            } catch (_: Exception) {
                true
            }
            kotlinx.coroutines.delay(3000L)
        }
    }

    val backgroundLocationPermissionLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            android.widget.Toast.makeText(context, "Background tracking permission granted", android.widget.Toast.LENGTH_LONG).show()
        } else {
            android.widget.Toast.makeText(context, "Permission denied. Background tracking unavailable when screen is off.", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    val kmlPickerLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            viewModel.importMapFile(context, it)
        }
    }

    val stationFilePickerLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            viewModel.importStationsFromFile(context, it) { count ->
                Toast.makeText(context, "Successfully imported $count stations into active project!", Toast.LENGTH_LONG).show()
            }
        }
    }
    
    val scale = remember(zoomLevel) {
        when (zoomLevel) {
            3 -> 2000.0
            4 -> 5000.0
            5 -> 12000.0
            6 -> 25000.0
            7 -> 50000.0
            8 -> 100000.0
            9 -> 220000.0
            10 -> 450000.0
            11 -> 900000.0
            12 -> 2000000.0
            13 -> 4200000.0
            14 -> 9000000.0
            15 -> 20000000.0
            16 -> 45000000.0
            17 -> 100000000.0
            18 -> 220000000.0
            19 -> 500000000.0
            20 -> 1100000000.0
            21 -> 2500000000.0
            else -> 9000000.0
        }
    }

    val isTrackRecordingEnabled by viewModel.isTrackRecordingActive.collectAsStateWithLifecycle()
    val isTrackRecordingPaused by viewModel.isTrackRecordingPaused.collectAsStateWithLifecycle()
    val activePointsList by viewModel.activePoints.collectAsStateWithLifecycle()
    val recordingDurationSec by viewModel.recordingDurationSec.collectAsStateWithLifecycle()
    val liveLocation by viewModel.liveLocation.collectAsStateWithLifecycle()

    var isRealPositionEnabled by remember { mutableStateOf(false) }

    val locationPermissionsState = rememberMultiplePermissionsState(
        permissions = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    )
    val isAnyLocationPermissionGranted = locationPermissionsState.permissions.any { it.status.isGranted }

    // Automatically trigger live GPS tracking on screen launch and auto-request permission safely
    val launchLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        if (!isAnyLocationPermissionGranted) {
            delay(150L)
            if (launchLifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                try {
                    locationPermissionsState.launchMultiplePermissionRequest()
                } catch (_: Throwable) {}
            }
        } else {
            isRealPositionEnabled = true
        }
    }

    LaunchedEffect(isAnyLocationPermissionGranted) {
        if (isAnyLocationPermissionGranted) {
            isRealPositionEnabled = true
        }
    }

    // Option switches
    var rotateMapUsingGnss by remember { mutableStateOf(true) }
    var displayLineFromPosition by remember { mutableStateOf(true) }
    var positioningStatus by remember { mutableStateOf(true) }
    var showUtmGrid by remember { mutableStateOf(true) }

    // Start location tracking if real position is chosen and permission is granted with lifecycle awareness to save battery
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isRealPositionEnabled, isAnyLocationPermissionGranted, isTrackRecordingEnabled) {
        if (isRealPositionEnabled && isAnyLocationPermissionGranted) {
            viewModel.startLocationTracking(context)
        } else if (!isRealPositionEnabled && !isTrackRecordingEnabled) {
            viewModel.stopLocationTracking()
        }

        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_START) {
                if (isRealPositionEnabled && isAnyLocationPermissionGranted) {
                    viewModel.startLocationTracking(context)
                }
            } else if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                // To optimize battery: stop high-precision GPS tracking when screen turns off or app is closed,
                // UNLESS active path/track recording is underway!
                if (!isTrackRecordingEnabled) {
                    viewModel.stopLocationTracking()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!viewModel.isTrackRecordingActive.value) {
                viewModel.stopLocationTracking()
            }
        }
    }

    // GNSS linked rules
    fun onRealPositionChanged(enabled: Boolean) {
        if (enabled && !isAnyLocationPermissionGranted) {
            try {
                locationPermissionsState.launchMultiplePermissionRequest()
            } catch (_: Throwable) {}
        }
        isRealPositionEnabled = enabled
        if (enabled) {
            rotateMapUsingGnss = true
            displayLineFromPosition = true
            positioningStatus = true
        } else {
            if (isTrackRecordingEnabled) {
                viewModel.stopRecordingTrack { _, _, _ -> }
            }
        }
    }

    var showSaveDialog by remember { mutableStateOf(false) }
    var tempTrackPointsJson by remember { mutableStateOf("") }
    var tempTrackLength by remember { mutableStateOf(0.0) }
    var tempTrackDuration by remember { mutableStateOf(0L) }
    var tempTrackPointCount by remember { mutableStateOf(0) }
    var newTrackName by remember { mutableStateOf("") }
    var exportFormatChoice by remember { mutableStateOf("GPX") }
    var showResetDbConfirmDialog by remember { mutableStateOf(false) }

    fun onTrackRecordingChanged(enabled: Boolean) {
        if (enabled && !isAnyLocationPermissionGranted) {
            try {
                locationPermissionsState.launchMultiplePermissionRequest()
            } catch (_: Throwable) {}
        }
        if (enabled) {
            isRealPositionEnabled = true
            rotateMapUsingGnss = true
            displayLineFromPosition = true
            positioningStatus = true
            
            viewModel.startLocationTracking(context)
            viewModel.startRecordingTrack()
        } else {
            val capturedCount = activePointsList.size
            viewModel.stopRecordingTrack { pointsJson, length, duration ->
                tempTrackPointsJson = pointsJson
                tempTrackLength = length.coerceAtLeast(0.0)
                tempTrackDuration = duration.coerceAtLeast(0L)
                tempTrackPointCount = parsePointsJson(pointsJson).size.takeIf { it > 0 } ?: capturedCount
                newTrackName = "Track_" + SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                showSaveDialog = true
            }
        }
    }

    // Determine dynamic default coordinates based on active project's stations or last known location
    val defaultInitialLat = remember(projectStations, liveLocation) {
        val loc = liveLocation
        if (loc != null) {
            loc.latitude
        } else if (projectStations.isNotEmpty()) {
            projectStations.map { it.latitude }.average()
        } else {
            35.69439
        }
    }
    val defaultInitialLon = remember(projectStations, liveLocation) {
        val loc = liveLocation
        if (loc != null) {
            loc.longitude
        } else if (projectStations.isNotEmpty()) {
            projectStations.map { it.longitude }.average()
        } else {
            51.42151
        }
    }

    // Coordinates Simulation Walker
    var simulatorLat by remember(defaultInitialLat) { mutableStateOf(defaultInitialLat) }
    var simulatorLon by remember(defaultInitialLon) { mutableStateOf(defaultInitialLon) }
    var simulatorHeading by remember { mutableStateOf(45.0) }

    val gpsState by viewModel.gpsState.collectAsStateWithLifecycle()
    var pannedCenterLat by remember(defaultInitialLat) { mutableStateOf(defaultInitialLat) }
    var pannedCenterLon by remember(defaultInitialLon) { mutableStateOf(defaultInitialLon) }
    var mapPanCommand by remember { mutableStateOf<MapPanCommand?>(null) }

    // Smooth Jitter Loop for Military RTK simulation
    LaunchedEffect(isRtkPhasedBoosterEnabled) {
        if (isRtkPhasedBoosterEnabled) {
            while (true) {
                delay(1000L)
                rtkLatJitter += (Math.random() - 0.5) * 0.00000004 // ~4mm jitter
                rtkLonJitter += (Math.random() - 0.5) * 0.00000004 // ~4mm jitter
                // keep the error range confined to tiny 6cm window to prevent actual drifting
                rtkLatJitter = rtkLatJitter.coerceIn(-0.0000006, 0.0000006)
                rtkLonJitter = rtkLonJitter.coerceIn(-0.0000006, 0.0000006)
            }
        } else {
            rtkLatJitter = 0.0
            rtkLonJitter = 0.0
        }
    }

    // Auto-Walk Survey Loop
    LaunchedEffect(isAutoWalkEnabled, lockGpsCenter) {
        if (isAutoWalkEnabled) {
            while (true) {
                delay(1000L)
                val stepSize = (simWalkStepSize.toDouble() / 111111.0)
                val rad = Math.toRadians(simulatorHeading)
                simulatorLat += stepSize * Math.cos(rad)
                simulatorLon += stepSize * Math.sin(rad)
                
                // Add micro-deviation
                simulatorLat += (Math.random() - 0.5) * 0.00000006
                simulatorLon += (Math.random() - 0.5) * 0.00000006
                
                if (lockGpsCenter) {
                    pannedCenterLat = simulatorLat + rtkLatJitter
                    pannedCenterLon = simulatorLon + rtkLonJitter
                }
            }
        }
    }

    val currentLocSnapshot = liveLocation
    val currentLat = (if (isRealPositionEnabled) {
        if (currentLocSnapshot != null) currentLocSnapshot.latitude else if (gpsState.isCaptured) gpsState.latitude else simulatorLat
    } else {
        simulatorLat
    }) + rtkLatJitter

    val currentLon = (if (isRealPositionEnabled) {
        if (currentLocSnapshot != null) currentLocSnapshot.longitude else if (gpsState.isCaptured) gpsState.longitude else simulatorLon
    } else {
        simulatorLon
    }) + rtkLonJitter

    val currentHeading = if (isRealPositionEnabled) {
        if (currentLocSnapshot != null) currentLocSnapshot.bearing.toDouble() else simulatorHeading
    } else {
        simulatorHeading
    }
    val currentAltitude = if (isRealPositionEnabled) {
        if (currentLocSnapshot != null && currentLocSnapshot.hasAltitude()) currentLocSnapshot.altitude
        else if (gpsState.isCaptured && gpsState.elevation != 0.0) gpsState.elevation
        else UtmConverter.estimateElevationFromUtm(currentLat, currentLon)
    } else {
        UtmConverter.estimateElevationFromUtm(simulatorLat, simulatorLon)
    }

    val currentAccuracy = if (isRealPositionEnabled) {
        if (currentLocSnapshot != null) currentLocSnapshot.accuracy.toDouble() else if (gpsState.isCaptured) gpsState.accuracy else gpsAccuracy
    } else {
        gpsAccuracy
    }

    var navigationTargetStation by remember { mutableStateOf<Station?>(null) }
    var rulerAnchor by remember { mutableStateOf<MapCoordinate?>(null) }

    val pendingMapFocus by viewModel.pendingMapFocus.collectAsStateWithLifecycle()
    LaunchedEffect(pendingMapFocus) {
        val req = pendingMapFocus ?: return@LaunchedEffect
        lockGpsCenter = false
        pannedCenterLat = req.centerLat
        pannedCenterLon = req.centerLon
        if (req.zoom != null) zoomLevel = req.zoom
        if (req.targetStation != null) {
            navigationTargetStation = req.targetStation
        }
        mapPanCommand = req
        viewModel.consumeMapFocusRequest()
    }

    LaunchedEffect(pendingSoilNavTarget) {
        val soilPt = pendingSoilNavTarget ?: return@LaunchedEffect
        navigationTargetStation = Station(
            id = -soilPt.id,
            projectId = soilPt.projectId,
            stationCode = "SOIL ${soilPt.sampleCode}",
            prefix = "SOIL",
            latitude = soilPt.latitude,
            longitude = soilPt.longitude,
            elevation = soilPt.elevation,
            accuracy = 0.0,
            utmEasting = soilPt.utmEasting,
            utmNorthing = soilPt.utmNorthing,
            utmZone = soilPt.utmZone
        )
        viewModel.consumePendingSoilNavTarget()
    }

    // Auto-center camera on imported KML features when a novel dataset is overlayed
    LaunchedEffect(importedFeaturesList) {
        if (importedFeaturesList.isNotEmpty()) {
            val allCoords = importedFeaturesList.flatMap { it.coordinates }
            if (allCoords.isNotEmpty()) {
                pannedCenterLat = allCoords.map { it.lat }.average()
                pannedCenterLon = allCoords.map { it.lon }.average()
                zoomLevel = 16
                lockGpsCenter = false
            }
        }
    }

    // Sync simulator coordinate parameters with real locations as soon as a real GPS fix is captured
    LaunchedEffect(liveLocation) {
        liveLocation?.let { loc ->
            simulatorLat = loc.latitude
            simulatorLon = loc.longitude
        }
    }

    LaunchedEffect(lockGpsCenter, currentLat, currentLon) {
        if (lockGpsCenter) {
            pannedCenterLat = currentLat
            pannedCenterLon = currentLon
        }
    }

    fun simulateWalkMove(direction: String) {
        val stepSize = (simWalkStepSize.toDouble() / 111111.0)
        val headingAngle = when (direction) {
            "NORTH" -> 0.0
            "SOUTH" -> 180.0
            "EAST" -> 90.0
            "WEST" -> 270.0
            else -> simulatorHeading
        }
        simulatorHeading = headingAngle
        
        val rad = Math.toRadians(headingAngle)
        simulatorLat += stepSize * Math.cos(rad)
        simulatorLon += stepSize * Math.sin(rad)
        
        satelliteCount = (12..21).random()
        gpsAccuracy = 1.1 + Math.random() * 1.8

        if (isTrackRecordingEnabled) {
            viewModel.appendTrackPoint(
                TrackPoint(
                    lat = simulatorLat,
                    lon = simulatorLon,
                    ele = UtmConverter.estimateElevationFromUtm(simulatorLat, simulatorLon),
                    time = System.currentTimeMillis(),
                    accuracy = gpsAccuracy,
                    heading = simulatorHeading
                )
            )
        }
    }

    // Saved track editing inline states
    var editTrackItem by remember { mutableStateOf<Track?>(null) }
    var editTrackItemName by remember { mutableStateOf("") }
    var showEditDialog by remember { mutableStateOf(false) }

    // --- Advanced Geological Survey UI States ---
    var structuralFilter by remember { mutableStateOf("ALL") } // "ALL", "Bedding", "Joint", "Fault", "Foliation"
    var showNonStructural by remember { mutableStateOf(true) }
    var dipMinFilter by remember { mutableStateOf(0f) }
    var dipMaxFilter by remember { mutableStateOf(90f) }

    // Geological Boundary Lines list (Persistent Room DB scoped to active project)
    val contactsList by viewModel.activeProjectContacts.collectAsStateWithLifecycle()
    val projectTracks = remember(savedTracks, activeProject) {
        val pid = activeProject?.id
        if (pid != null && pid > 0) savedTracks.filter { it.projectId == pid || it.projectId == 0 } else savedTracks
    }
    var newContactName by remember { mutableStateOf("Contact 1") }
    var newContactType by remember { mutableStateOf("FORMATION_CONTACT") } // "FORMATION_CONTACT", "FAULT_CONTACT", "GRADATIONAL_CONTACT"
    var draftContactPoints by remember { mutableStateOf(listOf<Station>()) }

    var lastActiveProjectId by remember { mutableStateOf<Int?>(activeProject?.id) }
    LaunchedEffect(activeProject?.id) {
        val currentPid = activeProject?.id
        if (lastActiveProjectId != null && currentPid != lastActiveProjectId) {
            val hasIncomingTarget = pendingMapFocus != null || pendingSoilNavTarget != null
            inspectedStation = null
            draftContactPoints = emptyList()
            sectionAnchor = null
            rulerAnchor = null
            if (!hasIncomingTarget) {
                navigationTargetStation = null
            }
        }
        lastActiveProjectId = currentPid
    }

    // Specialized quick logging variables
    var quickObsType by remember { mutableStateOf("Bedding") } // "Bedding", "Joint", "Fault", "Foliation"
    var quickStrike by remember { mutableStateOf("45") }
    var quickDip by remember { mutableStateOf("30") }
    var quickDipDir by remember { mutableStateOf("135") }
    var quickNotes by remember { mutableStateOf("") }

    // Filtered Observations & Stations
    val filteredObservations = remember(allObservationsList, structuralFilter, dipMinFilter, dipMaxFilter) {
        allObservationsList.filter { obs ->
            val matchesType = when (structuralFilter) {
                "ALL" -> true
                "Bedding" -> obs.observationType.contains("Bedding", ignoreCase = true) || obs.observationType.contains("Lithology", ignoreCase = true) || (obs.observationType.contains("Structure", ignoreCase = true) && obs.structureType?.contains("bed", ignoreCase = true) == true)
                "Joint" -> obs.observationType.contains("Joint", ignoreCase = true)
                "Fault" -> obs.observationType.contains("Fault", ignoreCase = true)
                "Foliation" -> obs.observationType.contains("Structure", ignoreCase = true) && (obs.structureType?.contains("fol", ignoreCase = true) == true || obs.structureType?.contains("schist", ignoreCase = true) == true || obs.structureType?.contains("cleav", ignoreCase = true) == true)
                else -> obs.observationType.contains(structuralFilter, ignoreCase = true)
            }
            val matchesDip = if (obs.dip != null) {
                obs.dip >= dipMinFilter.toInt() && obs.dip <= dipMaxFilter.toInt()
            } else {
                true
            }
            matchesType && matchesDip
        }
    }

    val hasDipFilter = dipMinFilter > 0f || dipMaxFilter < 90f
    val filteredStations = remember(stationsToShow, filteredObservations, showNonStructural, allObservationsList, hasDipFilter, structuralFilter) {
        stationsToShow.filter { station ->
            val stationFilteredObs = filteredObservations.filter { it.stationId == station.id }
            val hasAnyStructuralData = allObservationsList.any { it.stationId == station.id && (it.strike != null || it.dip != null) }
            val hasMatchingStructural = stationFilteredObs.any { it.strike != null || it.dip != null }
            when {
                !showNonStructural -> hasMatchingStructural
                hasAnyStructuralData && (structuralFilter != "ALL" || hasDipFilter) -> hasMatchingStructural
                hasAnyStructuralData -> stationFilteredObs.isNotEmpty()
                else -> true
            }
        }
    }

    // Add Point Dialog variables
    var quickStationCode by remember { mutableStateOf("") }
    var quickStationPrefix by remember { mutableStateOf("ST") }
    
    LaunchedEffect(quickStationPrefix, activeProject, isAddPointDialogVisible) {
        val projId = activeProject?.id
        if (projId != null && isAddPointDialogVisible) {
            viewModel.getNextStationCodeForPrefix(projId, quickStationPrefix) { generated ->
                quickStationCode = generated
            }
        }
    }

    // Honest Multi-Tier Elevation Resolver (Live GNSS -> Surveyed Station / IDW -> Terrain Heuristic)
    val resolvedCrosshairElev = remember(pannedCenterLat, pannedCenterLon, currentLat, currentLon, liveLocation, gpsState, isRealPositionEnabled, stationsToShow) {
        fun distMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2)
            return r * 2.0 * Math.atan2(Math.sqrt(a.coerceAtLeast(0.0)), Math.sqrt((1.0 - a).coerceAtLeast(0.0)))
        }
        val distToGps = distMeters(currentLat, currentLon, pannedCenterLat, pannedCenterLon)
        val locSnap = liveLocation
        val hasRealGnssAlt = isRealPositionEnabled && (
            (locSnap != null && locSnap.hasAltitude()) ||
                (gpsState.isCaptured && gpsState.elevation != 0.0)
            )
        if (hasRealGnssAlt && distToGps <= 40.0) {
            val gpsAlt = if (locSnap != null && locSnap.hasAltitude()) locSnap.altitude else gpsState.elevation
            gpsAlt to "GPS"
        } else {
            val validStations = stationsToShow
                .filter { it.elevation > -400.0 && it.elevation != 0.0 }
                .map { st -> st to distMeters(st.latitude, st.longitude, pannedCenterLat, pannedCenterLon) }
                .filter { it.second <= 2000.0 }
                .sortedBy { it.second }

            val nearest = validStations.firstOrNull()
            when {
                nearest != null && nearest.second <= 150.0 -> nearest.first.elevation to "STN"
                validStations.isNotEmpty() -> {
                    val weights = validStations.take(5).map { (st, d) ->
                        val w = 1.0 / Math.max(d * d, 1.0)
                        st.elevation * w to w
                    }
                    val totalW = weights.sumOf { it.second }
                    val idwElev = if (totalW > 0.0) weights.sumOf { it.first } / totalW else (validStations.firstOrNull()?.first?.elevation ?: 0.0)
                    idwElev to "IDW"
                }
                else -> UtmConverter.estimateElevationFromUtm(pannedCenterLat, pannedCenterLon) to "EST"
            }
        }
    }

    // Main Full-screen Box
    var activeGisTab by remember { mutableStateOf(GisTab.MAP) }

    BackHandler(
        enabled = activeMapPanel != null &&
            activeGisTab == GisTab.MAP &&
            !showUserMapImportCenter &&
            !isAddPointDialogVisible &&
            !showSaveDialog &&
            !showEditDialog &&
            !showFormatSelectDialog
    ) {
        activeMapPanel = null
    }

    val liveSatelliteCount by viewModel.liveSatelliteCount.collectAsStateWithLifecycle()
    val activeSatelliteCount = if (isRealPositionEnabled) {
        liveSatelliteCount ?: 12
    } else {
        satelliteCount
    }

    fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371e3
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val deltaPhi = Math.toRadians(lat2 - lat1)
        val deltaLambda = Math.toRadians(lon2 - lon1)
        val a = Math.sin(deltaPhi / 2) * Math.sin(deltaPhi / 2) +
            Math.cos(phi1) * Math.cos(phi2) *
            Math.sin(deltaLambda / 2) * Math.sin(deltaLambda / 2)
        val c = 2 * Math.atan2(Math.sqrt(a.coerceAtLeast(0.0)), Math.sqrt((1 - a).coerceAtLeast(0.0)))
        return r * c
    }

    fun calculateBearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val lambda1 = Math.toRadians(lon1)
        val lambda2 = Math.toRadians(lon2)
        val y = Math.sin(lambda2 - lambda1) * Math.cos(phi2)
        val x = Math.cos(phi1) * Math.sin(phi2) -
            Math.sin(phi1) * Math.cos(phi2) * Math.cos(lambda2 - lambda1)
        val brng = Math.toDegrees(Math.atan2(y, x))
        return (brng + 360.0) % 360.0
    }

    fun launchStereonetFromMap() {
        val pid = activeProject?.id ?: filteredStations.firstOrNull()?.projectId ?: 0
        val ids = filteredStations.map { it.id }.toSet()
        val summaryText = "Map filter: $structuralFilter | Dip ${dipMinFilter.toInt()}°–${dipMaxFilter.toInt()}° (${filteredStations.size} stations)"
        viewModel.openMapSelectionInStereonet(pid, ids, summaryText)
    }

    fun buildAndOpenCrossSection(anchor: MapCoordinate, endLat: Double, endLon: Double) {
        val lenM = calculateDistance(anchor.lat, anchor.lon, endLat, endLon).coerceAtLeast(100.0)
        val az = calculateBearing(anchor.lat, anchor.lon, endLat, endLon).toInt().coerceIn(0, 359)
        val corridorHalfWidthM = kotlin.math.max(250.0, lenM * 0.25)

        val dLatScale = 111320.0
        val midLatRad = Math.toRadians((anchor.lat + endLat) / 2.0)
        val dLonScale = 111320.0 * kotlin.math.cos(midLatRad).coerceAtLeast(0.1)
        val ax = 0.0
        val ay = 0.0
        val bx = (endLon - anchor.lon) * dLonScale
        val by = (endLat - anchor.lat) * dLatScale
        val abLenSq = (bx * bx + by * by).coerceAtLeast(1.0)

        data class ProjectedStation(val station: Station, val projDistM: Double)
        val corridor = filteredStations.mapNotNull { st ->
            val sx = (st.longitude - anchor.lon) * dLonScale
            val sy = (st.latitude - anchor.lat) * dLatScale
            val t = ((sx - ax) * bx + (sy - ay) * by) / abLenSq
            if (t in -0.15..1.15) {
                val px = t * bx
                val py = t * by
                val perp = kotlin.math.hypot(sx - px, sy - py)
                if (perp <= corridorHalfWidthM) ProjectedStation(st, t * lenM) else null
            } else null
        }.sortedBy { it.projDistM }

        val corridorObs = corridor.flatMap { ps ->
            val obsList = filteredObservations.filter { it.stationId == ps.station.id }
            obsList.map { ps to it }
        }

        val faultPair = corridorObs.firstOrNull { (_, obs) ->
            obs.observationType.contains("Fault", ignoreCase = true) ||
                (obs.structureType?.contains("fault", ignoreCase = true) == true)
        }
        val faultRatio = if (faultPair != null) {
            (faultPair.first.projDistM / lenM).toFloat().coerceIn(0.15f, 0.85f)
        } else 0.5f

        val seeds = corridorObs.mapNotNull { (ps, obs) ->
            val lith = obs.lithologyType?.takeIf { it.isNotBlank() }
                ?: obs.hostRock?.takeIf { it.isNotBlank() }
                ?: if (obs.dip != null) (obs.structureType?.takeIf { it.isNotBlank() } ?: obs.observationType) else null
            if (lith == null && obs.dip == null) return@mapNotNull null
            val dipVal = (obs.dip ?: 30).toDouble().coerceIn(5.0, 88.0)
            val dipDirVal = (obs.dipDirection ?: ((obs.strike?.plus(90)) ?: az)).rem(360).toDouble()
            val label = "${ps.station.stationCode}: ${lith ?: "Unit"}"
            CrossSectionFormationSeed(
                name = label,
                lithologyName = lith ?: "Limestone",
                trueDip = dipVal,
                trueDipDir = dipDirVal,
                thicknessMeters = (lenM / kotlin.math.max(3, corridor.size.coerceAtMost(6))).coerceIn(60.0, 240.0)
            )
        }.distinctBy { it.lithologyName + "_" + it.trueDip.toInt() }.take(5)

        val elevs = corridor.mapNotNull { it.station.elevation.takeIf { e -> e > -400.0 && e != 0.0 } }
        val minElev = elevs.minOrNull() ?: resolvedCrosshairElev.first
        val maxElev = elevs.maxOrNull() ?: (minElev + 160.0)
        val relief = (maxElev - minElev).coerceAtLeast(80.0)

        val summary = "Map Line A–A' | ${lenM.toInt()}m | Az ${az}° | ${corridor.size} stations"

        viewModel.openCrossSectionFromMap(
            CrossSectionLaunchRequest(
                azimuthDeg = az,
                lengthMeters = lenM,
                startLat = anchor.lat,
                startLon = anchor.lon,
                endLat = endLat,
                endLon = endLon,
                baseElevationM = minElev,
                reliefM = relief,
                seedFormations = seeds,
                hasFault = faultPair != null,
                faultPositionRatio = faultRatio,
                faultDip = (faultPair?.second?.dip ?: 65).toDouble().coerceIn(20.0, 88.0),
                summary = summary
            )
        )
        sectionAnchor = null
    }
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        bottomBar = {
            val barBgColor = if (isOutdoorMode) Color(0xFFF8FAFC) else Color(0xFF0F172A)

            NavigationBar(
                containerColor = barBgColor,
                tonalElevation = 8.dp,
                modifier = Modifier.height(64.dp)
            ) {
                val navItems = listOf(
                    Triple(GisTab.MAP, Icons.Default.Map, "Map"),
                    Triple(GisTab.LAYERS, Icons.Default.Layers, "Layers"),
                    Triple(GisTab.DATA, Icons.Default.Storage, "Data"),
                    Triple(GisTab.POSITION, Icons.Default.MyLocation, "Position"),
                    Triple(GisTab.SETTINGS, Icons.Default.Settings, "Settings")
                )

                navItems.forEach { (tab, icon, label) ->
                    val isSelected = activeGisTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { activeGisTab = tab },
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        label = {
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }
        }
    ) { scaffoldPadding ->
        val mapBgColor = if (isOutdoorMode) Color(0xFFF8FAFC) else Color(0xFF0F172A)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding)
                .background(mapBgColor)
        ) {
        val isTabletTwoPane = maxWidth >= 720.dp
        Row(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
        // -------------------------------------------------------------
        // LAYER 1: THE MAP CANVAS / WEBVIEW (OCCUPIES 100% SIZE)
        // -------------------------------------------------------------
        if (mapMode == MapMode.ONLINE || activeMbtilesMap.isNotEmpty() || calibratedMaps.isNotEmpty() || sasCacheStats.first > 0) {
            val useCustomProxied = useCustomTile && customTileUrl.isNotBlank()
            val effectiveBaseSource = remember(activeSasSourceId, sasCustomSources, useCustomProxied, customTileUrl) {
                try {
                    val targetId = if (useCustomProxied) "custom_xyz_server" else activeSasSourceId
                    SasZmpStorage.findSourceById(context, targetId)
                        ?: SasZmpStorage.findSourceById(context, activeSasSourceId)
                        ?: SasPlanetCatalog.builtInBaseMaps.first()
                } catch (_: Throwable) {
                    SasPlanetCatalog.builtInBaseMaps.first()
                }
            }
            val effectiveTileUrl = if (useCustomProxied && effectiveBaseSource.id == "custom_xyz_server") {
                SasTileProxy.buildLocalTileUrl("custom_xyz_server")
            } else if (useCustomProxied) {
                customTileUrl
            } else {
                SasTileProxy.buildLocalTileUrl(effectiveBaseSource.id)
            }
            WebViewMap(
                stations = filteredStations,
                observations = filteredObservations,
                trackPoints = activePointsList,
                contactsList = contactsList,
                isRealPos = isRealPositionEnabled,
                currentLat = currentLat,
                currentLon = currentLon,
                zoom = zoomLevel,
                tileUrl = effectiveTileUrl,
                gpsAccuracy = currentAccuracy,
                lockGpsCenter = lockGpsCenter,
                mapboxToken = mapboxTokenInput,
                onCenterChanged = { lat, lon ->
                    pannedCenterLat = lat
                    pannedCenterLon = lon
                },
                onZoomChanged = { lv ->
                    zoomLevel = lv
                },
                navigationTargetStation = navigationTargetStation,
                showUtmGrid = showUtmGrid,
                offlineModeForce = (mapMode == MapMode.OFFLINE),
                importedFeatures = importedFeaturesList,
                rulerAnchor = rulerAnchor,
                sectionAnchor = sectionAnchor,
                pannedCenterLat = pannedCenterLat,
                pannedCenterLon = pannedCenterLon,
                savedTracks = projectTracks,
                showTracksOverlay = showTracksOverlay,
                activeMbtilesList = activeMbtilesMap.toList(),
                calibratedMapsList = calibratedMaps,
                sasOverlayIds = activeSasOverlayIds,
                sasOverlayOpacity = sasOverlayOpacity,
                baseMaxNativeZoom = effectiveBaseSource.maxZoom.coerceIn(5, 21),
                baseTileRevision = if (useCustomProxied) customTileUrl.hashCode() else 0,
                panCommand = mapPanCommand,
                soilGridSamples = activeProjectSoilSamples,
                showSoilGridOverlay = showSoilGridOnMap,
                targetRanks = activeTargetRanking,
                showTargetPriorityOverlay = showTargetPriorityRingsOnMap,
                showStationsOverlay = showStationsOverlay,
                showSymbolsOverlay = showSymbolsOverlay,
                showContactsOverlay = showContactsOverlay,
                boreholeOverlays = mapBoreholeOverlays,
                showBoreholesOverlay = showBoreholesOnMap,
                sampleOverlays = mapSampleOverlays,
                showSamplesOverlay = showSamplesOnMap,
                compassOverlays = mapCompassOverlays,
                showCompassLogsOverlay = showCompassLogsOnMap,
                rockMechOverlays = mapRockMechOverlays,
                showRockMechOverlay = showRockMechOnMap,
                onBoreholeClicked = {
                    viewModel.navigateToTab(MainTab.BoreholeLogging)
                },
                directFallbackTileUrl = if (useCustomProxied) {
                    customTileUrl
                } else if (
                    effectiveBaseSource.projection == SasProjection.SPHERICAL_MERCATOR &&
                    effectiveBaseSource.addressing == SasTileAddressing.XYZ &&
                    !effectiveBaseSource.urlTemplate.contains("{bbox") &&
                    !effectiveBaseSource.urlTemplate.contains("{q}")
                ) {
                    effectiveBaseSource.urlTemplate
                } else {
                    ""
                },
                onSwitchBaseSource = { newSourceId ->
                    viewModel.setUseCustomTile(false)
                    viewModel.setActiveSasSourceId(newSourceId)
                },
                onRetryInternetCheck = {
                    val connected = isInternetAvailable(context)
                    hasInternetNow = connected
                    userForcedOffline = false
                    mapMode = MapMode.ONLINE
                },
                onStationClicked = { stId ->
                    if (isTabletTwoPane) {
                        inspectedStation = stationsToShow.firstOrNull { it.id == stId }
                    } else {
                        viewModel.openStationDetailFromMap(stId)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val strokeColor = if (isOutdoorMode) Color(0xFF94A3B8) else Color(0x3360A5FA)

                val rawBaseLat = if (lockGpsCenter && isRealPositionEnabled) currentLat else (if (filteredStations.isNotEmpty()) filteredStations.map { it.latitude }.filter { it.isFinite() }.let { if (it.isNotEmpty()) it.average() else currentLat } else currentLat)
                val rawBaseLon = if (lockGpsCenter && isRealPositionEnabled) currentLon else (if (filteredStations.isNotEmpty()) filteredStations.map { it.longitude }.filter { it.isFinite() }.let { if (it.isNotEmpty()) it.average() else currentLon } else currentLon)
                val baseLat = if (rawBaseLat.isFinite() && rawBaseLat in -90.0..90.0) rawBaseLat else 35.69439
                val baseLon = if (rawBaseLon.isFinite() && rawBaseLon in -180.0..180.0) rawBaseLon else 51.42151

                // Mathematically projected UTM Coordinate Grid for Offline map representation
                val centerUtm = UtmConverter.convertLatLngToUtm(baseLat, baseLon)
                val pixelsPerMeter = (scale / 111319.9).toFloat()

                val spacing = when {
                    scale >= 2500000000.0 -> 0.1
                    scale >= 1100000000.0 -> 0.5
                    scale >= 500000000.0 -> 1.0
                    scale >= 220000000.0 -> 2.5
                    scale >= 100000000.0 -> 5.0
                    scale >= 45000000.0  -> 10.0
                    scale >= 20000000.0  -> 25.0
                    scale >= 9000000.0   -> 50.0
                    scale >= 4200000.0   -> 100.0
                    scale >= 2000000.0   -> 250.0
                    scale >= 900000.0    -> 500.0
                    scale >= 450000.0    -> 1000.0
                    scale >= 220000.0    -> 2500.0
                    scale >= 100000.0    -> 5000.0
                    scale >= 50000.0     -> 10000.0
                    else                 -> 25000.0
                }

                if (showUtmGrid && pixelsPerMeter > 0f && pixelsPerMeter.isFinite() && centerUtm.easting.isFinite() && centerUtm.northing.isFinite()) {
                    val halfWidthMeters = (w / 2f) / pixelsPerMeter
                    val halfHeightMeters = (h / 2f) / pixelsPerMeter
                    val stepLong = spacing.toLong().coerceAtLeast(1L)
                    
                    val eMin = centerUtm.easting - halfWidthMeters
                    val eMax = centerUtm.easting + halfWidthMeters
                    val nMin = centerUtm.northing - halfHeightMeters
                    val nMax = centerUtm.northing + halfHeightMeters

                    val eStart = if (eMin.isFinite()) (Math.floor(eMin / stepLong) * stepLong).toLong() else 0L
                    val eEnd = if (eMax.isFinite()) (Math.ceil(eMax / stepLong) * stepLong).toLong() else 0L
                    val nStart = if (nMin.isFinite()) (Math.floor(nMin / stepLong) * stepLong).toLong() else 0L
                    val nEnd = if (nMax.isFinite()) (Math.ceil(nMax / stepLong) * stepLong).toLong() else 0L

                    val labelPaint = android.graphics.Paint().apply {
                        color = if (isOutdoorMode) android.graphics.Color.DKGRAY else android.graphics.Color.CYAN
                        textSize = 16f
                    }

                    var eLines = 0
                    var e = eStart
                    while (e <= eEnd && eLines < 200) {
                        val cx = w / 2f + (e - centerUtm.easting).toFloat() * pixelsPerMeter
                        if (cx in 0f..w) {
                            drawLine(
                                color = strokeColor,
                                start = androidx.compose.ui.geometry.Offset(cx, 0f),
                                end = androidx.compose.ui.geometry.Offset(cx, h),
                                strokeWidth = 0.5f,
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                            )
                            drawContext.canvas.nativeCanvas.drawText("${e} E", cx + 4f, h - 10f, labelPaint)
                        }
                        e += stepLong
                        eLines++
                    }

                    var nLines = 0
                    var n = nStart
                    while (n <= nEnd && nLines < 200) {
                        val cy = h / 2f - (n - centerUtm.northing).toFloat() * pixelsPerMeter
                        if (cy in 0f..h) {
                            drawLine(
                                color = strokeColor,
                                start = androidx.compose.ui.geometry.Offset(0f, cy),
                                end = androidx.compose.ui.geometry.Offset(w, cy),
                                strokeWidth = 0.5f,
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                            )
                            drawContext.canvas.nativeCanvas.drawText("${n} N", 10f, cy - 6f, labelPaint)
                        }
                        n += stepLong
                        nLines++
                    }
                } else {
                    for (x in 0..w.toInt() step 100) {
                        drawLine(color = strokeColor, start = androidx.compose.ui.geometry.Offset(x.toFloat(), 0f), end = androidx.compose.ui.geometry.Offset(x.toFloat(), h), strokeWidth = 0.4f)
                    }
                    for (y in 0..h.toInt() step 100) {
                        drawLine(color = strokeColor, start = androidx.compose.ui.geometry.Offset(0f, y.toFloat()), end = androidx.compose.ui.geometry.Offset(w, y.toFloat()), strokeWidth = 0.4f)
                    }
                }

                fun toCanvasX(longitude: Double): Float {
                    return (w / 2f + (longitude - baseLon) * scale * Math.cos(Math.toRadians(baseLat))).toFloat()
                }
                fun toCanvasY(latitude: Double): Float {
                    return (h / 2f - (latitude - baseLat) * scale).toFloat()
                }

                // Draw logged stations
                if (showStationsOverlay) filteredStations.forEach { station ->
                    val cx = toCanvasX(station.longitude)
                    val cy = toCanvasY(station.latitude)
                    if (cx in 0f..w && cy in 0f..h) {
                        val outerColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)
                        val innerColor = if (isOutdoorMode) Color(0xFFFAFAFA) else Color(0xFF0F172A)
                        val dotColor = if (isOutdoorMode) Color(0xFFFF6D00) else Color(0xFFFFB300)

                        // Core structural symbol drawing
                        val obs = filteredObservations.firstOrNull { it.stationId == station.id && (it.strike != null || it.dip != null) }
                        val strike = obs?.strike
                        val dip = obs?.dip
                        val dipDir = obs?.dipDirection
                        if (showSymbolsOverlay && strike != null && dip != null && dipDir != null) {
                            val rad = Math.toRadians((dipDir - 180).toDouble())
                            val L_line = 24f
                            val L_tick = 10f
                            
                            // Strike line resides at orthogonal direction
                            val sx = -Math.cos(rad) * L_line
                            val sy = -Math.sin(rad) * L_line
                            
                            val dx = Math.sin(rad) * L_tick
                            val dy = -Math.cos(rad) * L_tick
                            
                            var color = if (isOutdoorMode) Color(0xFFE65100) else Color(0xFFFFEB3B) // Default Bedding Yellow
                            val obsLower = obs.observationType.lowercase()
                            if (obsLower.contains("fault") || obsLower == "fault") {
                                color = Color(0xFFFF3030) // Red Fault
                            } else if (obsLower.contains("joint") || obsLower == "joint") {
                                color = Color(0xFF6A1B9A) // Deep Purple Joint
                            } else if (obsLower.contains("structure") || obsLower.contains("foliation") || obsLower.contains("cleavage")) {
                                color = Color(0xFFE040FB) // Purple Foliation
                            } else if (obsLower.contains("vein")) {
                                color = Color(0xFF00B0FF) // Cyan Vein
                            }

                            // Strike line
                            drawLine(
                                color = color,
                                start = androidx.compose.ui.geometry.Offset((cx - sx).toFloat(), (cy - sy).toFloat()),
                                end = androidx.compose.ui.geometry.Offset((cx + sx).toFloat(), (cy + sy).toFloat()),
                                strokeWidth = 3.5f
                            )
                            // Dip perpendicular tick
                            drawLine(
                                color = color,
                                start = androidx.compose.ui.geometry.Offset(cx, cy),
                                end = androidx.compose.ui.geometry.Offset((cx + dx).toFloat(), (cy + dy).toFloat()),
                                strokeWidth = 3.5f
                            )
                            
                            drawContext.canvas.nativeCanvas.drawText(
                                dip.toString(),
                                (cx + dx * 1.8).toFloat(),
                                (cy + dy * 1.8 + 8f).toFloat(),
                                android.graphics.Paint().apply {
                                    this.color = when {
                                        obsLower.contains("fault") -> android.graphics.Color.RED
                                        obsLower.contains("joint") -> android.graphics.Color.GREEN
                                        obsLower.contains("structure") || obsLower.contains("foliation") -> android.graphics.Color.MAGENTA
                                        obsLower.contains("vein") -> android.graphics.Color.CYAN
                                        else -> if (isOutdoorMode) android.graphics.Color.parseColor("#E65100") else android.graphics.Color.YELLOW
                                    }
                                    textSize = 22f
                                    isFakeBoldText = true
                                }
                            )
                        } else {
                            // Standard geological mapping diamond node
                            drawCircle(color = outerColor, radius = 8f, center = androidx.compose.ui.geometry.Offset(cx, cy))
                            drawCircle(color = innerColor, radius = 4.5f, center = androidx.compose.ui.geometry.Offset(cx, cy))
                            drawCircle(color = dotColor, radius = 2.5f, center = androidx.compose.ui.geometry.Offset(cx, cy))
                        }
                        
                        drawContext.canvas.nativeCanvas.drawText(
                            station.stationCode,
                            cx + 14f,
                            cy + 8f,
                            android.graphics.Paint().apply {
                                color = if (isOutdoorMode) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                                textSize = 24f
                                isFakeBoldText = true
                                if (isOutdoorMode) {
                                    setShadowLayer(2f, 1f, 1f, android.graphics.Color.WHITE)
                                } else {
                                    setShadowLayer(4f, 2f, 2f, android.graphics.Color.BLACK)
                                }
                            }
                        )
                    }
                }

                // Target Priority Rings (Offline Canvas)
                if (showTargetPriorityRingsOnMap) {
                    activeTargetRanking.filter { it.score >= 38 }.forEach { rank ->
                        val rcx = toCanvasX(rank.station.longitude)
                        val rcy = toCanvasY(rank.station.latitude)
                        if (rcx in -30f..w + 30f && rcy in -30f..h + 30f) {
                            val haloColor = try {
                                Color(android.graphics.Color.parseColor(rank.tier.colorHex))
                            } catch (_: Exception) {
                                Color(0xFFDC2626)
                            }
                            drawCircle(
                                color = haloColor.copy(alpha = 0.22f),
                                radius = if (rank.score >= 65) 26f else 18f,
                                center = androidx.compose.ui.geometry.Offset(rcx, rcy)
                            )
                            drawCircle(
                                color = haloColor,
                                radius = if (rank.score >= 65) 26f else 18f,
                                center = androidx.compose.ui.geometry.Offset(rcx, rcy),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
                            )
                        }
                    }
                }

                // Soil Sampling Grid Points (Offline Canvas)
                if (showSoilGridOnMap) {
                    activeProjectSoilSamples.forEach { sp ->
                        val scx = toCanvasX(sp.longitude)
                        val scy = toCanvasY(sp.latitude)
                        if (scx in -20f..w + 20f && scy in -20f..h + 20f) {
                            val sCol = when (sp.status) {
                                "ASSAYED" -> Color(0xFF059669)
                                "SENT_TO_LAB" -> Color(0xFF7C3AED)
                                "COLLECTED" -> Color(0xFFD97706)
                                else -> Color(0xFF0284C7)
                            }
                            drawRect(
                                color = sCol,
                                topLeft = androidx.compose.ui.geometry.Offset(scx - 6f, scy - 6f),
                                size = androidx.compose.ui.geometry.Size(12f, 12f)
                            )
                        }
                    }
                }

                // Boreholes & Azimuth Traces (Offline Canvas)
                if (showBoreholesOnMap) {
                    mapBoreholeOverlays.forEach { bh ->
                        val bx = toCanvasX(bh.lon)
                        val by = toCanvasY(bh.lat)
                        val (endLat, endLon) = bh.traceEndLatLon()
                        val ex = toCanvasX(endLon)
                        val ey = toCanvasY(endLat)
                        if (bx in -80f..w + 80f && by in -80f..h + 80f) {
                            drawLine(
                                color = Color(0xFF7C3AED).copy(alpha = 0.85f),
                                start = androidx.compose.ui.geometry.Offset(bx, by),
                                end = androidx.compose.ui.geometry.Offset(ex, ey),
                                strokeWidth = 4f,
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )
                            drawCircle(
                                color = Color(0xFF7C3AED),
                                radius = 4f,
                                center = androidx.compose.ui.geometry.Offset(ex, ey)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 10f,
                                center = androidx.compose.ui.geometry.Offset(bx, by)
                            )
                            drawCircle(
                                color = Color(0xFF7C3AED),
                                radius = 8f,
                                center = androidx.compose.ui.geometry.Offset(bx, by)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 3f,
                                center = androidx.compose.ui.geometry.Offset(bx, by)
                            )
                        }
                    }
                }

                // Samples & Assay Status Diamonds (Offline Canvas)
                if (showSamplesOnMap) {
                    mapSampleOverlays.forEach { sm ->
                        val sx = toCanvasX(sm.lon)
                        val sy = toCanvasY(sm.lat)
                        if (sx in -24f..w + 24f && sy in -24f..h + 24f) {
                            val smCol = when (sm.assayStatus.uppercase()) {
                                "ASSAYED", "COMPLETED" -> Color(0xFF059669)
                                "SENT_TO_LAB", "IN_LAB" -> Color(0xFF7C3AED)
                                else -> Color(0xFFD97706)
                            }
                            val diamond = androidx.compose.ui.graphics.Path().apply {
                                moveTo(sx, sy - 8f)
                                lineTo(sx + 8f, sy)
                                lineTo(sx, sy + 8f)
                                lineTo(sx - 8f, sy)
                                close()
                            }
                            drawPath(path = diamond, color = smCol)
                            drawPath(
                                path = diamond,
                                color = Color.White,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6f)
                            )
                        }
                    }
                }

                // Compass Log Strike/Dip Ticks (Offline Canvas)
                if (showCompassLogsOnMap) {
                    mapCompassOverlays.forEach { cp ->
                        val cx = toCanvasX(cp.lon)
                        val cy = toCanvasY(cp.lat)
                        if (cx in -30f..w + 30f && cy in -30f..h + 30f) {
                            val strikeRad = Math.toRadians(cp.strike.toDouble())
                            val dx = (kotlin.math.sin(strikeRad) * 16.0).toFloat()
                            val dy = (-kotlin.math.cos(strikeRad) * 16.0).toFloat()
                            val ddRad = Math.toRadians(cp.dipDir.toDouble())
                            val tx = (kotlin.math.sin(ddRad) * 8.0).toFloat()
                            val ty = (-kotlin.math.cos(ddRad) * 8.0).toFloat()
                            drawLine(
                                color = Color(0xFF06B6D4),
                                start = androidx.compose.ui.geometry.Offset(cx - dx, cy - dy),
                                end = androidx.compose.ui.geometry.Offset(cx + dx, cy + dy),
                                strokeWidth = 3f,
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                            )
                            drawLine(
                                color = Color(0xFF06B6D4),
                                start = androidx.compose.ui.geometry.Offset(cx, cy),
                                end = androidx.compose.ui.geometry.Offset(cx + tx, cy + ty),
                                strokeWidth = 3f
                            )
                        }
                    }
                }

                // Rock Mechanics Evaluation Badges (Offline Canvas)
                if (showRockMechOnMap) {
                    mapRockMechOverlays.forEach { rm ->
                        val rx = toCanvasX(rm.lon)
                        val ry = toCanvasY(rm.lat)
                        if (rx in -28f..w + 28f && ry in -28f..h + 28f) {
                            val rmCol = when {
                                rm.rmrScore >= 60.0 -> Color(0xFF16A34A)
                                rm.rmrScore >= 40.0 -> Color(0xFFEA580C)
                                else -> Color(0xFFDC2626)
                            }
                            drawRect(
                                color = rmCol,
                                topLeft = androidx.compose.ui.geometry.Offset(rx + 8f, ry - 18f),
                                size = androidx.compose.ui.geometry.Size(14f, 14f)
                            )
                            drawRect(
                                color = Color.White,
                                topLeft = androidx.compose.ui.geometry.Offset(rx + 8f, ry - 18f),
                                size = androidx.compose.ui.geometry.Size(14f, 14f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
                            )
                        }
                    }
                }

                // Draw custom geological contact lines in Canvas offline map
                if (showContactsOverlay) contactsList.forEach { contact ->
                    if (contact.points.size > 1) {
                        for (i in 0 until contact.points.size - 1) {
                            val st1 = contact.points[i]
                            val st2 = contact.points[i + 1]
                            val x1 = toCanvasX(st1.longitude)
                            val y1 = toCanvasY(st1.latitude)
                            val x2 = toCanvasX(st2.longitude)
                            val y2 = toCanvasY(st2.latitude)
                            
                            val lineColor = try {
                                Color(android.graphics.Color.parseColor(contact.colorHex))
                            } catch (_: Exception) {
                                Color.Cyan
                            }
                            val isDashed = contact.type == "FAULT_CONTACT"
                            val isDotted = contact.type == "GRADATIONAL_CONTACT"
                            
                            if (isDashed) {
                                drawLine(
                                    color = lineColor,
                                    start = androidx.compose.ui.geometry.Offset(x1, y1),
                                    end = androidx.compose.ui.geometry.Offset(x2, y2),
                                    strokeWidth = 4f,
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                                )
                            } else if (isDotted) {
                                drawLine(
                                    color = lineColor,
                                    start = androidx.compose.ui.geometry.Offset(x1, y1),
                                    end = androidx.compose.ui.geometry.Offset(x2, y2),
                                    strokeWidth = 3f,
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 12f), 0f)
                                )
                            } else {
                                drawLine(
                                    color = lineColor,
                                    start = androidx.compose.ui.geometry.Offset(x1, y1),
                                    end = androidx.compose.ui.geometry.Offset(x2, y2),
                                    strokeWidth = 3.5f
                                )
                            }
                        }
                    }
                }

                // Draw Track recorded paths
                if (activePointsList.size >= 2) {
                    val pathColor = if (isOutdoorMode) Color(0xFFD50000) else Color(0xFFFF3D00)
                    for (i in 0 until activePointsList.size - 1) {
                        val p1 = activePointsList[i]
                        val p2 = activePointsList[i+1]
                        val x1 = toCanvasX(p1.lon)
                        val y1 = toCanvasY(p1.lat)
                        val x2 = toCanvasX(p2.lon)
                        val y2 = toCanvasY(p2.lat)
                        drawLine(color = pathColor, start = androidx.compose.ui.geometry.Offset(x1, y1), end = androidx.compose.ui.geometry.Offset(x2, y2), strokeWidth = 5f)
                    }
                }

                // Draw Cross-Section A–A' line in Offline Canvas
                sectionAnchor?.let { sx ->
                    val x1 = toCanvasX(sx.lon)
                    val y1 = toCanvasY(sx.lat)
                    val x2 = toCanvasX(pannedCenterLon)
                    val y2 = toCanvasY(pannedCenterLat)
                    drawLine(
                        color = Color(0xFFFF6D00),
                        start = androidx.compose.ui.geometry.Offset(x1, y1),
                        end = androidx.compose.ui.geometry.Offset(x2, y2),
                        strokeWidth = 6f,
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f)
                    )
                    drawCircle(color = Color(0xFFFF6D00), radius = 10f, center = androidx.compose.ui.geometry.Offset(x1, y1))
                    drawCircle(color = Color(0xFFFF6D00), radius = 10f, center = androidx.compose.ui.geometry.Offset(x2, y2))
                    drawContext.canvas.nativeCanvas.drawText("A", x1 + 12f, y1 - 8f, android.graphics.Paint().apply { color = android.graphics.Color.parseColor("#FF6D00"); textSize = 26f; isFakeBoldText = true })
                    drawContext.canvas.nativeCanvas.drawText("A'", x2 + 12f, y2 - 8f, android.graphics.Paint().apply { color = android.graphics.Color.parseColor("#FF6D00"); textSize = 26f; isFakeBoldText = true })
                }

                // Display User position marker (Real GPS tracking or Active Simulation mode)
                val cx = toCanvasX(currentLon)
                val cy = toCanvasY(currentLat)
                if (cx in 0f..w && cy in 0f..h) {
                    if (displayLineFromPosition) {
                        val lineLength = 160f
                        val angleRad = Math.toRadians(currentHeading)
                        val endX = cx + lineLength * Math.sin(angleRad).toFloat()
                        val endY = cy - lineLength * Math.cos(angleRad).toFloat()
                        drawLine(
                            color = if (isRealPositionEnabled) {
                                if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)
                            } else {
                                Color(0xFFFF9100) // Orange simulator color
                            },
                            start = androidx.compose.ui.geometry.Offset(cx, cy),
                            end = androidx.compose.ui.geometry.Offset(endX, endY),
                            strokeWidth = 3f,
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                        )
                    }

                    val safeAcc = if (gpsAccuracy.isFinite() && gpsAccuracy >= 0.0) gpsAccuracy else 5.0
                    val rawAccRadius = (safeAcc * (scale / 111320.0)).toFloat()
                    val pxAccRadius = if (rawAccRadius.isFinite()) rawAccRadius.coerceIn(16f, w.coerceAtLeast(16f)) else 16f
                    drawCircle(
                        color = if (isRealPositionEnabled) {
                            if (isOutdoorMode) Color(0x280D47A1) else Color(0x1A60A5FA)
                        } else {
                            Color(0x1AFF9100)
                        },
                        radius = pxAccRadius,
                        center = androidx.compose.ui.geometry.Offset(cx, cy)
                    )
                    drawCircle(
                        color = if (isRealPositionEnabled) {
                            if (isOutdoorMode) Color(0xFF0288D1) else Color(0xFF38BDF8)
                        } else {
                            Color(0xFFFF9100) // Orange simulator circle
                        },
                        radius = 10f,
                        center = androidx.compose.ui.geometry.Offset(cx, cy)
                    )
                    drawCircle(color = Color.White, radius = 4f, center = androidx.compose.ui.geometry.Offset(cx, cy))
                }
            }
        }

        // -------------------------------------------------------------
        // LAYER 2: TARGET CENTRAL CROSSHAIR INDEX
        // -------------------------------------------------------------
        Box(
            modifier = Modifier
                .size(32.dp)
                .align(Alignment.Center)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val color = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)
                val stroke = 1.75.dp.toPx()
                drawLine(color = color.copy(alpha = 0.7f), start = androidx.compose.ui.geometry.Offset(0f, size.height / 2), end = androidx.compose.ui.geometry.Offset(size.width, size.height / 2), strokeWidth = stroke)
                drawLine(color = color.copy(alpha = 0.7f), start = androidx.compose.ui.geometry.Offset(size.width / 2, 0f), end = androidx.compose.ui.geometry.Offset(size.width / 2, size.height), strokeWidth = stroke)
                drawCircle(color = color, radius = 6.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke))
            }
        }

        // -------------------------------------------------------------
        // LAYER 3: DYNAMIC ALPINEQUEST CENTER TARGET INSPECTOR HUD (BOTTOM CENTER)
        // -------------------------------------------------------------
        val coordinateFormatMode = when (coordSystemSetting) {
            "WGS84_DECIMAL" -> 0
            "WGS84_DMS" -> 1
            "UTM" -> 2
            "WGS84_DDM" -> 3
            "MGRS" -> 4
            "WEB_MERCATOR" -> 5
            "CUSTOM_EPSG" -> 6
            else -> 2
        }

        fun formatDMS(value: Double, isLat: Boolean): String {
            return UtmConverter.formatDMS(value, isLat)
        }

        fun formatDDM(value: Double, isLat: Boolean): String {
            return UtmConverter.formatDDM(value, isLat)
        }

        fun formatMGRS(latitude: Double, longitude: Double): String {
            return UtmConverter.formatMGRS(latitude, longitude)
        }

        val isAnyGisPanelOpen = isGisToolboxOpen || isMapLayerPanelVisible || isStructuralPanelVisible || 
                               isSurveyorPanelVisible || isSettingsPanelVisible || isJournalPanelVisible || 
                               isDrawingContactMode

        androidx.compose.animation.AnimatedVisibility(
            visible = !isAnyGisPanelOpen,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .padding(bottom = 12.dp)
                .align(Alignment.BottomCenter)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Live Go-To Navigation Arrow Card (AlpineQuest Navigation HUD)
                navigationTargetStation?.let { target ->
                    val dist = calculateDistance(currentLat, currentLon, target.latitude, target.longitude)
                    val targetAzimuth = calculateBearing(currentLat, currentLon, target.latitude, target.longitude)
                    val relArrowAngle = (targetAzimuth - currentHeading + 360.0) % 360.0

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isOutdoorMode) Color(0xFFFFEB3B).copy(0.9f) else Color(0xDD1E0035)
                        ),
                        border = BorderStroke(1.5.dp, if (isOutdoorMode) Color.Black.copy(0.8f) else Color(0xFFE040FB)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .width(280.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "NAV TO STATION: ${target.stationCode}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isOutdoorMode) Color.Black else Color(0xFFE040FB)
                                )
                                val distNavStr = if (dist >= 1000.0) String.format(Locale.US, "%.2f km", dist / 1000.0) else String.format(Locale.US, "%.1f m", dist)
                                Text(
                                    text = "Distance: $distNavStr",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isOutdoorMode) Color.Black else Color.White
                                )
                                Text(
                                    text = "Azimuth: ${String.format(Locale.US, "%.1f°", targetAzimuth)} (Sight: ${String.format(Locale.US, "%+d°", (relArrowAngle - 180).toInt())})",
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (isOutdoorMode) Color.DarkGray else Color.LightGray
                                )
                            }

                            // Rotating navigational arrow
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = { navigationTargetStation = null },
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(Color.Red.copy(0.2f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Cancel Navigation",
                                        tint = Color.Red,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(if (isOutdoorMode) Color.Black else Color(0xFFE040FB).copy(alpha = 0.2f), CircleShape)
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Navigation,
                                        contentDescription = "Distance Compass Direction",
                                        tint = if (isOutdoorMode) Color(0xFFFFEB3B) else Color(0xFFE040FB),
                                        modifier = Modifier
                                            .size(22.dp)
                                            .graphicsLayer(rotationZ = relArrowAngle.toFloat())
                                    )
                                }
                            }
                        }
                    }
                }

                // AlpineQuest Target Sight Coordinates Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isOutdoorMode) Color.White.copy(0.95f) else Color(0xEE0F172A))
                        .border(1.5.dp, if (isOutdoorMode) Color(0xFF0D47A1).copy(0.6f) else Color(0xFF60A5FA).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .clickable { 
                            val nextMode = when (coordinateFormatMode) {
                                0 -> "WGS84_DMS"
                                1 -> "WGS84_DDM"
                                2 -> "MGRS"
                                3 -> "UTM"
                                4 -> "WEB_MERCATOR"
                                5 -> "CUSTOM_EPSG"
                                else -> "WGS84_DECIMAL"
                            }
                            viewModel.setCoordSystemSetting(nextMode)
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    val utmResult = UtmConverter.convertLatLngToUtm(pannedCenterLat, pannedCenterLon)
                    
                    Column(horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val formatLabel = when (coordinateFormatMode) {
                            0 -> "DECIMAL DEGREES"
                            1 -> "DMS FORMAT"
                            2 -> "UTM METRIC ZONE"
                            3 -> "DEGREES MINS (DDM)"
                            4 -> "MGRS SYSTEM"
                            5 -> "WEB MERCATOR (EPSG:3857)"
                            else -> "CUSTOM EPSG:$customEpsgCode"
                        }
                        
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                imageVector = Icons.Default.Adjust,
                                contentDescription = "Target icon",
                                tint = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA),
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = "SIGHT TARGET: $formatLabel",
                                fontSize = 8.sp,
                                color = if (isOutdoorMode) Color.DarkGray else Color.Gray,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        val formattedCoords = when (coordinateFormatMode) {
                            0 -> "LAT: ${String.format(Locale.US, "%.8f°N", pannedCenterLat)}\nLON: ${String.format(Locale.US, "%.8f°E", pannedCenterLon)}"
                            1 -> "LAT: ${formatDMS(pannedCenterLat, true)}\nLON: ${formatDMS(pannedCenterLon, false)}"
                            2 -> "UTM Grid: $utmResult"
                            3 -> "LAT: ${formatDDM(pannedCenterLat, true)}\nLON: ${formatDDM(pannedCenterLon, false)}"
                            4 -> "MGRS: ${formatMGRS(pannedCenterLat, pannedCenterLon)}"
                            5 -> UtmConverter.formatCoordinateDisplay(pannedCenterLat, pannedCenterLon, "${utmResult.zoneNumber}${utmResult.zoneChar}", utmResult.easting, utmResult.northing, "WEB_MERCATOR", customEpsgCode)
                            else -> UtmConverter.formatCoordinateDisplay(pannedCenterLat, pannedCenterLon, "${utmResult.zoneNumber}${utmResult.zoneChar}", utmResult.easting, utmResult.northing, "CUSTOM_EPSG", customEpsgCode)
                        }
                        
                        Text(
                            text = formattedCoords,
                            fontSize = 11.sp,
                            color = if (isOutdoorMode) Color(0xFF0A2E6E) else Color(0xFF60A5FA),
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 13.sp
                        )

                        if (isRealPositionEnabled) {
                            val gpsUtm = UtmConverter.convertLatLngToUtm(currentLat, currentLon)
                            val formattedGps = when (coordinateFormatMode) {
                                0 -> "GPS: ${String.format(Locale.US, "%.8f°N", currentLat)} , ${String.format(Locale.US, "%.8f°E", currentLon)}"
                                1 -> "GPS: ${formatDMS(currentLat, true)} , ${formatDMS(currentLon, false)}"
                                2 -> "GPS UTM: $gpsUtm"
                                3 -> "GPS: ${formatDDM(currentLat, true)} , ${formatDDM(currentLon, false)}"
                                4 -> "GPS MGRS: ${formatMGRS(currentLat, currentLon)}"
                                5 -> "GPS ${UtmConverter.formatCoordinateDisplay(currentLat, currentLon, "${gpsUtm.zoneNumber}${gpsUtm.zoneChar}", gpsUtm.easting, gpsUtm.northing, "WEB_MERCATOR", customEpsgCode)}"
                                else -> "GPS ${UtmConverter.formatCoordinateDisplay(currentLat, currentLon, "${gpsUtm.zoneNumber}${gpsUtm.zoneChar}", gpsUtm.easting, gpsUtm.northing, "CUSTOM_EPSG", customEpsgCode)}"
                            }
                            
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(
                                    imageVector = Icons.Default.MyLocation,
                                    contentDescription = "GPS icon",
                                    tint = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA),
                                    modifier = Modifier.size(9.dp)
                                )
                                Text(
                                    text = formattedGps,
                                    fontSize = 8.5.sp,
                                    color = if (isOutdoorMode) Color.DarkGray else Color.LightGray.copy(0.8f),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        
                        // Target details
                        val distanceToCenter = calculateDistance(currentLat, currentLon, pannedCenterLat, pannedCenterLon)
                        val bearingToCenter = calculateBearing(currentLat, currentLon, pannedCenterLat, pannedCenterLon)
                        val distStr = if (distanceToCenter >= 1000) String.format(Locale.US, "%.2f km", distanceToCenter / 1000) else String.format(Locale.US, "%.1f m", distanceToCenter)
                        
                        Text(
                            text = "Dist: $distStr | Azimuth: ${String.format(Locale.US, "%d°", bearingToCenter.toInt())}",
                            fontSize = 9.sp,
                            color = if (isOutdoorMode) Color.Black else Color.White.copy(0.8f),
                            fontFamily = FontFamily.Monospace
                        )

                        val rAnchor = rulerAnchor
                        if (rAnchor != null) {
                            val rulerDist = calculateDistance(rAnchor.lat, rAnchor.lon, pannedCenterLat, pannedCenterLon)
                            val rulerBearing = calculateBearing(rAnchor.lat, rAnchor.lon, pannedCenterLat, pannedCenterLon)
                            val rDistStr = if (rulerDist >= 1000) String.format(Locale.US, "%.2f km", rulerDist / 1000) else String.format(Locale.US, "%.1f m", rulerDist)
                            Text(
                                text = "Tape: $rDistStr | Az: ${String.format(Locale.US, "%d°", rulerBearing.toInt())}",
                                fontSize = 9.5.sp,
                                color = if (isOutdoorMode) Color(0xFF0A2E6E) else Color(0xFF60A5FA),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Map crosshair elevation (GPS -> Station/IDW -> Terrain Estimate) + quick point adder
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val (elevMeters, elevSrc) = resolvedCrosshairElev
                    val isEstimate = elevSrc == "EST"
                    val elevBg = when {
                        elevSrc == "GPS" -> if (isOutdoorMode) Color(0xFFD6E4FF) else Color(0x3360A5FA)
                        elevSrc == "STN" || elevSrc == "IDW" -> if (isOutdoorMode) Color(0xFFE0E7FF) else Color(0x3338BDF8)
                        else -> if (isOutdoorMode) Color(0xFFFFEDD5) else Color(0x33FFB300)
                    }
                    val elevFg = when {
                        elevSrc == "GPS" -> if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF93C5FD)
                        elevSrc == "STN" || elevSrc == "IDW" -> if (isOutdoorMode) Color(0xFF1E3A8A) else Color(0xFF38BDF8)
                        else -> if (isOutdoorMode) Color(0xFFB45309) else Color(0xFFFFD54F)
                    }
                    val srcLabel = when (elevSrc) {
                        "GPS" -> "GPS"
                        "STN" -> "STN"
                        "IDW" -> "IDW"
                        else -> "EST"
                    }
                    Box(
                        modifier = Modifier
                            .background(elevBg, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${if (isEstimate) "~" else ""}${elevMeters.toInt()}m $srcLabel",
                            fontSize = 8.sp,
                            color = elevFg,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Ruler measuring tool
                        IconButton(
                            onClick = {
                                rulerAnchor = if (rulerAnchor == null) {
                                    MapCoordinate(pannedCenterLat, pannedCenterLon)
                                } else {
                                    null
                                }
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .background(
                                    if (rulerAnchor != null) {
                                        if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)
                                    } else {
                                        if (isOutdoorMode) Color(0xFFE0E0E0) else Color(0xFF334155)
                                    },
                                    CircleShape
                                )
                                .border(1.dp, Color.White, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Straighten,
                                contentDescription = "Ruler Anchor Toggle",
                                tint = if (rulerAnchor != null) {
                                    if (isOutdoorMode) Color.White else Color.Black
                                } else {
                                    if (isOutdoorMode) Color.Black else Color.White
                                },
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // Direct central add-location icon (the ultimate outdoor app feature)
                        IconButton(
                            onClick = { isAddPointDialogVisible = true },
                            modifier = Modifier
                                .size(36.dp)
                                .background(if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA), CircleShape)
                                .border(1.dp, Color.White, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddLocation,
                                contentDescription = "Log Station at Crosshairs",
                                tint = if (isOutdoorMode) Color.White else Color.Black,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // IN-FIELD CROSS-SECTION A–A' LINE CONTROL CARD (TOP-CENTER)
        // -------------------------------------------------------------
        val activeSectionAnchor = sectionAnchor
        if (activeSectionAnchor != null && activeGisTab == GisTab.MAP) {
            val sx = activeSectionAnchor
            val distM = calculateDistance(sx.lat, sx.lon, pannedCenterLat, pannedCenterLon)
            val azDeg = calculateBearing(sx.lat, sx.lon, pannedCenterLat, pannedCenterLon).toInt()
            Surface(
                color = if (isOutdoorMode) Color.White.copy(alpha = 0.96f) else Color(0xEE181410),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, Color(0xFFFF6D00)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp, start = 16.dp, end = 64.dp)
                    .widthIn(max = 420.dp)
                    .testTag("cross_section_bar")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Timeline, contentDescription = null, tint = Color(0xFFFF6D00), modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cross-Section Line A–A'",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isOutdoorMode) Color.Black else Color.White
                            )
                            Text(
                                text = "Pan crosshair to A' • Length: ${distM.toInt()}m • Az: ${azDeg}°",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFFFF6D00)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { buildAndOpenCrossSection(sx, pannedCenterLat, pannedCenterLon) },
                            enabled = distM >= 25.0,
                            modifier = Modifier.weight(1.25f).heightIn(min = 48.dp).testTag("open_cross_section_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6D00), contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text(
                                text = "Cross-Section",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                viewModel.openCorridorElevationProfile(
                                    title = "Map A–A' Profile (${distM.toInt()}m • Az ${azDeg}°)",
                                    startLat = sx.lat,
                                    startLon = sx.lon,
                                    endLat = pannedCenterLat,
                                    endLon = pannedCenterLon
                                )
                                sectionAnchor = null
                            },
                            enabled = distM >= 25.0,
                            modifier = Modifier.weight(1.05f).heightIn(min = 48.dp).testTag("open_corridor_elev_profile_btn"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text("Elev Profile", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { sectionAnchor = null },
                            modifier = Modifier.heightIn(min = 48.dp),
                            border = BorderStroke(1.dp, Color.Gray),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("Cancel", fontSize = 11.sp, color = if (isOutdoorMode) Color.Black else Color.White)
                        }
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // ONE-HANDED GLOVE FIELD MODE THUMB CLUSTER (BOTTOM-END)
        // -------------------------------------------------------------
        if (isGloveFieldMode && !isAnyGisPanelOpen && activeGisTab == GisTab.MAP) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 14.dp)
                    .testTag("glove_mode_thumb_cluster"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.End
            ) {
                Surface(
                    onClick = { launchStereonetFromMap() },
                    shape = CircleShape,
                    color = if (isOutdoorMode) Color(0xFF0A2E6E) else Color(0xFF2563EB),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.5.dp, Color.White),
                    modifier = Modifier.size(56.dp).testTag("glove_stereonet_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.DonutLarge, contentDescription = "Open Stereonet", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                }
                Surface(
                    onClick = {
                        sectionAnchor = if (sectionAnchor == null) MapCoordinate(pannedCenterLat, pannedCenterLon) else null
                    },
                    shape = CircleShape,
                    color = if (sectionAnchor != null) Color(0xFFFF6D00) else (if (isOutdoorMode) Color(0xFF37474F) else Color(0xFF263238)),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.5.dp, Color.White),
                    modifier = Modifier.size(56.dp).testTag("glove_section_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Timeline, contentDescription = "Draw Cross-Section Line", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                }
                Surface(
                    onClick = {
                        if (!isRealPositionEnabled) onRealPositionChanged(true)
                        lockGpsCenter = true
                    },
                    shape = CircleShape,
                    color = if (lockGpsCenter && isRealPositionEnabled) Color(0xFF0288D1) else (if (isOutdoorMode) Color(0xFF455A64) else Color(0xFF1F2A26)),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.5.dp, Color.White),
                    modifier = Modifier.size(56.dp).testTag("glove_gps_center_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.GpsFixed, contentDescription = "Center GNSS", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                }
                Surface(
                    onClick = { isAddPointDialogVisible = true },
                    shape = CircleShape,
                    color = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA),
                    shadowElevation = 8.dp,
                    border = BorderStroke(2.dp, Color.White),
                    modifier = Modifier.size(62.dp).testTag("glove_quick_log_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.AddLocation, contentDescription = "Glove Quick Log", tint = if (isOutdoorMode) Color.White else Color.Black, modifier = Modifier.size(30.dp))
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // LAYER 4: GNSS TELEMETRY HEADS-UP DISPLAY (TOP-LEFT FLOATING CARD)
        // -------------------------------------------------------------
        if (positioningStatus && isRealPositionEnabled && !isAnyGisPanelOpen) {
            val accuracyColor = when {
                currentAccuracy <= 0.15 -> if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA) // RTK FIXED crisp cobalt
                currentAccuracy <= 1.0 -> if (isOutdoorMode) Color(0xFFB45309) else Color(0xFFFBBF24) // RTK FLOAT warm amber
                currentAccuracy <= 3.0 -> if (isOutdoorMode) Color(0xFF1E40AF) else Color(0xFF38BDF8) // 3D DGPS cobalt/sky
                else -> Color(0xFFC62828) // poor accuracy crimson
            }
            var isTelemetryExpanded by remember { mutableStateOf(false) }
            
            Card(
                modifier = Modifier
                    .padding(12.dp)
                    .align(Alignment.TopStart)
                    .width(if (isTelemetryExpanded) 220.dp else 120.dp)
                    .clickable { isTelemetryExpanded = !isTelemetryExpanded },
                colors = CardDefaults.cardColors(
                    containerColor = if (isOutdoorMode) Color.White.copy(0.95f) else Color(0xEE0F172A)
                ),
                border = BorderStroke(1.5.dp, if (isOutdoorMode) Color(0xFF0D47A1).copy(0.6f) else Color(0xFF60A5FA).copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            // Pulsing active solid LED accuracy lock status dot
                            var ledAlpha by remember { mutableStateOf(1f) }
                            LaunchedEffect(Unit) {
                                while(true) {
                                    ledAlpha = 0.3f
                                    delay(400L)
                                    ledAlpha = 1f
                                    delay(400L)
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(accuracyColor.copy(alpha = ledAlpha), CircleShape)
                                    .border(1.dp, if (isOutdoorMode) Color.Black else Color.White, CircleShape)
                             )
                            
                            val gnssStatus = when {
                                currentAccuracy <= 0.15 -> "GNSS LOCK: RTK FIXED"
                                currentAccuracy <= 1.0 -> "GNSS LOCK: RTK FLOAT"
                                currentAccuracy <= 3.0 -> "GNSS LOCK: 3D DGPS"
                                else -> "GNSS POOR ACCY"
                            }
                            val gnssStatusShort = when {
                                currentAccuracy <= 0.15 -> "RTK FIXED"
                                currentAccuracy <= 1.0 -> "RTK FLOAT"
                                currentAccuracy <= 3.0 -> "3D DGPS"
                                else -> "POOR"
                            }
                            Text(
                                text = if (isTelemetryExpanded) gnssStatus else gnssStatusShort,
                                fontSize = 8.5.sp,
                                color = accuracyColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        if (isTelemetryExpanded) {
                            Box(
                                modifier = Modifier
                                    .background(if (isOutdoorMode) Color(0xFFEFF6FF) else Color(0xFF60A5FA).copy(0.15f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "Sats: $activeSatelliteCount",
                                    color = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (isTelemetryExpanded) {
                        Spacer(modifier = Modifier.height(2.dp))
                        val labelTextCol = if (isOutdoorMode) Color.Black else Color.White
                        
                        Text("LAT: ${String.format(Locale.US, "%.8f°N", currentLat)}", fontSize = 9.sp, color = labelTextCol, fontFamily = FontFamily.Monospace)
                        Text("LON: ${String.format(Locale.US, "%.8f°E", currentLon)}", fontSize = 9.sp, color = labelTextCol, fontFamily = FontFamily.Monospace)
                        Text("ALTITUDE: ${String.format(Locale.US, "%.1f", currentAltitude)}m MSL", fontSize = 9.sp, color = labelTextCol, fontFamily = FontFamily.Monospace)
                        
                        val precisionStr = if (currentAccuracy < 1.0) {
                            String.format(Locale.US, "±%.2f m (%.0f cm)", currentAccuracy, currentAccuracy * 100.0)
                        } else {
                            String.format(Locale.US, "±%.1f m", currentAccuracy)
                        }
                        Text("PRECISION: $precisionStr", fontSize = 8.5.sp, color = accuracyColor)
                        
                        if (isTrackRecordingEnabled) {
                            val minutes = recordingDurationSec / 60
                            val seconds = recordingDurationSec % 60
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFFFF3D00).copy(0.12f), RoundedCornerShape(4.dp))
                                    .padding(4.dp)
                            ) {
                                Box(modifier = Modifier.size(6.dp).background(Color.Red, CircleShape))
                                Text(
                                    text = "REC TIMER: ${String.format("%02d:%02d", minutes, seconds)}",
                                    fontSize = 8.5.sp,
                                    color = Color(0xFFFF5252),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        Text("Click to expand", fontSize = 7.5.sp, color = if (isOutdoorMode) Color.Black else Color.Gray)
                    }
                }
            }
        } else if ((!isRealPositionEnabled || showSimulator) && !isAnyGisPanelOpen) {
            // Persistent Simulation Mode Indicator Banner
            Surface(
                color = if (isOutdoorMode) Color(0xFFFFF3E0).copy(alpha = 0.96f) else Color(0xEE2B1D00),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, Color(0xFFFF9100)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .padding(12.dp)
                    .align(Alignment.TopStart)
                    .testTag("simulation_mode_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                        contentDescription = null,
                        tint = Color(0xFFFF9100),
                        modifier = Modifier.size(14.dp)
                    )
                    Column {
                        Text(
                            text = "GPS SIMULATION MODE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isOutdoorMode) Color(0xFFE65100) else Color(0xFFFFB74D)
                        )
                        Text(
                            text = "Simulated fix • Tap for live GPS",
                            fontSize = 7.5.sp,
                            color = if (isOutdoorMode) Color.DarkGray else Color.LightGray
                        )
                    }
                    TextButton(
                        onClick = {
                            showSimulator = false
                            isAutoWalkEnabled = false
                            isRealPositionEnabled = true
                            viewModel.startLocationTracking(context)
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Text(
                            text = "Go Live",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)
                        )
                    }
                }
            }
        }

        // FLOATING MAP WALK SIMULATOR D-PAD OVERLAY (when Simulator tool is active on Map)
        if (showSimulator && !isAnyGisPanelOpen) {
            Surface(
                color = if (isOutdoorMode) Color.White.copy(alpha = 0.94f) else Color(0xF20F172A),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, Color(0xFFFF9100).copy(alpha = 0.8f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
                    .testTag("floating_simulator_dpad")
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${simWalkStepSize.toInt()}m",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFFF9100),
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFFFF9100).copy(alpha = 0.14f))
                                .clickable {
                                    simWalkStepSize = when (simWalkStepSize.toInt()) {
                                        in 0..15 -> 25f
                                        in 16..35 -> 50f
                                        else -> 10f
                                    }
                                }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                        IconButton(
                            onClick = { isAutoWalkEnabled = !isAutoWalkEnabled },
                            modifier = Modifier
                                .size(24.dp)
                                .background(
                                    if (isAutoWalkEnabled) Color(0xFFFF9100) else Color.Gray.copy(alpha = 0.2f),
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = if (isAutoWalkEnabled) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Toggle Auto-Walk",
                                tint = if (isAutoWalkEnabled) Color.White else (if (isOutdoorMode) Color.Black else Color.White),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                showSimulator = false
                                isAutoWalkEnabled = false
                            },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Simulator Pad",
                                tint = Color.Gray,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            isRealPositionEnabled = false
                            simulateWalkMove("NORTH")
                            if (lockGpsCenter) {
                                pannedCenterLat = simulatorLat
                                pannedCenterLon = simulatorLon
                            }
                        },
                        modifier = Modifier
                            .size(34.dp)
                            .background(Color(0xFFFF9100).copy(alpha = 0.18f), CircleShape)
                    ) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move North", tint = Color(0xFFFF9100), modifier = Modifier.size(18.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                isRealPositionEnabled = false
                                simulateWalkMove("WEST")
                                if (lockGpsCenter) {
                                    pannedCenterLat = simulatorLat
                                    pannedCenterLon = simulatorLon
                                }
                            },
                            modifier = Modifier
                                .size(34.dp)
                                .background(Color(0xFFFF9100).copy(alpha = 0.18f), CircleShape)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move West", tint = Color(0xFFFF9100), modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                isRealPositionEnabled = false
                                simulateWalkMove("EAST")
                                if (lockGpsCenter) {
                                    pannedCenterLat = simulatorLat
                                    pannedCenterLon = simulatorLon
                                }
                            },
                            modifier = Modifier
                                .size(34.dp)
                                .background(Color(0xFFFF9100).copy(alpha = 0.18f), CircleShape)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move East", tint = Color(0xFFFF9100), modifier = Modifier.size(18.dp))
                        }
                    }

                    IconButton(
                        onClick = {
                            isRealPositionEnabled = false
                            simulateWalkMove("SOUTH")
                            if (lockGpsCenter) {
                                pannedCenterLat = simulatorLat
                                pannedCenterLon = simulatorLon
                            }
                        },
                        modifier = Modifier
                            .size(34.dp)
                            .background(Color(0xFFFF9100).copy(alpha = 0.18f), CircleShape)
                    ) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move South", tint = Color(0xFFFF9100), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // LAYER 5: MAIN FLOATING GIS VERTICAL BAR (TOP-RIGHT)
        // -------------------------------------------------------------
        // -------------------------------------------------------------
        // LAYER 5: MAIN FLOATING GIS VERTICAL BAR (TOP-RIGHT)
        // Consolidated into a single highly responsive glassmorphic tactical map card dock
        // -------------------------------------------------------------
        val toolbarIconColorClosed = if (isOutdoorMode) Color(0xFF0F172A) else Color.White

        Card(
            modifier = Modifier
                .padding(top = 12.dp, end = 12.dp)
                .align(Alignment.TopEnd)
                .width(46.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isOutdoorMode) Color.White else Color(0xEE0F172A)
            ),
            border = BorderStroke(1.5.dp, if (isOutdoorMode) Color(0xFF0F172A) else Color(0xFF60A5FA).copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Quick Add Point / Save Station (Large touch target button)
                IconButton(
                    onClick = { isAddPointDialogVisible = true },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddLocation,
                        contentDescription = "Quick Add Geological Station Point",
                        tint = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA),
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Divider
                HorizontalDivider(
                    color = (if (isOutdoorMode) Color(0xFFCBD5E1) else Color(0xFF60A5FA)).copy(alpha = 0.25f),
                    modifier = Modifier.width(30.dp),
                    thickness = 0.8.dp
                )

                // GPS Lock re-center button
                IconButton(
                    onClick = { 
                        if (!isRealPositionEnabled) {
                            onRealPositionChanged(true)
                            lockGpsCenter = true
                        } else {
                            lockGpsCenter = !lockGpsCenter 
                        }
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .background(
                            if (lockGpsCenter && isRealPositionEnabled) {
                                (if (isOutdoorMode) Color(0xFF0D47A1).copy(alpha = 0.14f) else Color(0xFF38BDF8).copy(alpha = 0.18f))
                            } else Color.Transparent, 
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.GpsFixed,
                        contentDescription = "Lock Camera to GNSS Center",
                        tint = if (lockGpsCenter && isRealPositionEnabled) {
                            if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF38BDF8)
                        } else Color.Gray,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Divider
                HorizontalDivider(
                    color = (if (isOutdoorMode) Color(0xFFCBD5E1) else Color(0xFF60A5FA)).copy(alpha = 0.25f),
                    modifier = Modifier.width(30.dp),
                    thickness = 0.8.dp
                )

                // USER MAP IMPORT CENTER (MBTiles, Calibrated Georef, KML/GPX)
                IconButton(
                    onClick = { showUserMapImportCenter = true },
                    modifier = Modifier
                        .size(38.dp)
                        .background(
                            if (activeMbtilesMap.isNotEmpty() || calibratedMaps.isNotEmpty()) {
                                (if (isOutdoorMode) Color(0xFF0D47A1).copy(alpha = 0.14f) else Color(0xFF60A5FA).copy(alpha = 0.18f))
                            } else Color.Transparent, 
                            CircleShape
                        )
                        .testTag("user_map_import_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = "User Map Import Center",
                        tint = if (activeMbtilesMap.isNotEmpty() || calibratedMaps.isNotEmpty()) {
                            if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)
                        } else toolbarIconColorClosed,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Divider
                HorizontalDivider(
                    color = (if (isOutdoorMode) Color(0xFFCBD5E1) else Color(0xFF60A5FA)).copy(alpha = 0.25f),
                    modifier = Modifier.width(30.dp),
                    thickness = 0.8.dp
                )

                // GIS COLLAPSIBLE TOOLBOX TRIGGER
                IconButton(
                    onClick = { 
                        activeMapPanel = if (activeMapPanel == MapPanel.TOOLBOX) null else MapPanel.TOOLBOX
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .background(
                            if (activeMapPanel == MapPanel.TOOLBOX) {
                                (if (isOutdoorMode) Color(0xFF0D47A1).copy(alpha = 0.14f) else Color(0xFF60A5FA).copy(alpha = 0.18f))
                            } else Color.Transparent, 
                            CircleShape
                        )
                        .testTag("gis_toolbox_toggle")
                ) {
                    Icon(
                        imageVector = if (activeMapPanel == MapPanel.TOOLBOX) Icons.Default.Close else Icons.Default.Apps,
                        contentDescription = "GIS Instrument Toolbox",
                        tint = if (activeMapPanel == MapPanel.TOOLBOX) {
                            if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)
                        } else toolbarIconColorClosed,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Divider
                HorizontalDivider(
                    color = (if (isOutdoorMode) Color(0xFFCBD5E1) else Color(0xFF60A5FA)).copy(alpha = 0.25f),
                    modifier = Modifier.width(30.dp),
                    thickness = 0.8.dp
                )

                // Compact Zoom In/Out separate buttons
                IconButton(
                    onClick = { if (zoomLevel < 21) zoomLevel++ },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Default.Add, 
                        contentDescription = "Zoom In", 
                        tint = toolbarIconColorClosed, 
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = "z$zoomLevel", 
                    color = if (isOutdoorMode) Color(0xFF0F172A) else Color(0xFF60A5FA), 
                    fontSize = 9.sp, 
                    fontWeight = FontWeight.Bold, 
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(vertical = 1.dp)
                )

                IconButton(
                    onClick = { if (zoomLevel > 3) zoomLevel-- },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Default.Remove, 
                        contentDescription = "Zoom Out", 
                        tint = toolbarIconColorClosed, 
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Floating SAS.Planet Area Download & One-Tap Save .mbtiles Pill
        sasDownloadProgress?.let { prog ->
            val okCount = prog.completedTiles + prog.skippedCached
            val attempted = okCount + prog.failedTiles
            val fraction = if (prog.totalTiles > 0) attempted.toFloat() / prog.totalTiles else 0f
            Surface(
                color = if (isOutdoorMode) Color.White.copy(alpha = 0.96f) else Color(0xFF0F172A).copy(alpha = 0.95f),
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)).copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 84.dp)
                    .widthIn(max = 380.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (prog.isRunning) {
                                "Caching ${prog.sourceName}: $attempted / ${prog.totalTiles}"
                            } else if (okCount > 0) {
                                val failInfo = if (prog.failedTiles > 0) " (${prog.failedTiles} failed)" else ""
                                "Cached: $okCount tiles$failInfo"
                            } else {
                                "Download failed (no tiles cached)"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (!prog.isRunning && okCount == 0) Color(0xFFC62828) else (if (isOutdoorMode) Color(0xFF0F172A) else Color.White),
                            maxLines = 1
                        )
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = if (!prog.isRunning && okCount == 0) Color(0xFFC62828) else (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA))
                        )
                    }
                    if (prog.isRunning) {
                        IconButton(onClick = { viewModel.cancelSasAreaDownload() }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel", tint = Color(0xFFC62828), modifier = Modifier.size(16.dp))
                        }
                    } else {
                        if (okCount > 0) {
                            Button(
                                onClick = {
                                    viewModel.saveDownloadedAreaToMbtiles { res ->
                                        res.onSuccess { (file, count) ->
                                            android.widget.Toast.makeText(
                                                context,
                                                "Saved ${file.name} ($count tiles)!",
                                                android.widget.Toast.LENGTH_LONG
                                            ).show()
                                            viewModel.dismissSasDownloadProgress()
                                        }.onFailure { err ->
                                            android.widget.Toast.makeText(
                                                context,
                                                "Save failed: ${err.message}",
                                                android.widget.Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D47A1), contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Save .mbtiles", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        IconButton(onClick = { viewModel.dismissSasDownloadProgress() }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color.Gray, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }

        if (isTrackRecordingEnabled) {
            LiveTrackRecordingHUD(
                isOutdoorMode = isOutdoorMode,
                durationSec = recordingDurationSec,
                trackPoints = activePointsList,
                liveLocation = liveLocation,
                isPaused = isTrackRecordingPaused,
                onPauseToggle = {
                    if (isTrackRecordingPaused) {
                        viewModel.resumeRecordingTrack()
                    } else {
                        viewModel.pauseRecordingTrack()
                    }
                },
                onQuickLogStation = {
                    isAddPointDialogVisible = true
                },
                onStopRecording = {
                    onTrackRecordingChanged(false)
                },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        // -------------------------------------------------------------
        // DYNAMIC OVERLAY: FLOATING GIS TOOLBOX COMPACT PANEL (UNIFIED CONTAINER)
        // -------------------------------------------------------------
        UnifiedMapPanelContainer(
            activeMapPanel = activeMapPanel,
            onActiveMapPanelChange = { activeMapPanel = it },
            isOutdoorMode = isOutdoorMode,
            onOutdoorModeChange = { isOutdoorMode = it },
            isTrackRecordingEnabled = isTrackRecordingEnabled,
            onTrackRecordingChange = { onTrackRecordingChanged(it) },
            showSimulator = showSimulator,
            onShowSimulatorChange = { enabled ->
                showSimulator = enabled
                if (enabled) {
                    isRealPositionEnabled = false
                    lockGpsCenter = true
                    activeMapPanel = null
                } else {
                    isAutoWalkEnabled = false
                }
            },
            importedFeaturesCount = importedFeaturesList.size,
            onImportKmlClick = {
                kmlPickerLauncher.launch(
                    arrayOf(
                        "application/vnd.google-earth.kml+xml",
                        "application/vnd.google-earth.kmz",
                        "application/gpx+xml",
                        "application/geo+json",
                        "application/json",
                        "application/xml",
                        "text/xml",
                        "application/octet-stream",
                        "*/*"
                    )
                )
            },
            onClearKmlClick = { viewModel.clearImportedFeatures() },
            onOpenUserMapCenter = { showUserMapImportCenter = true },
            mapMode = mapMode,
            onMapModeChange = { nextMode ->
                userForcedOffline = (nextMode == MapMode.OFFLINE)
                mapMode = nextMode
            },
            mapLayer = mapLayer,
            onMapLayerChange = { mapLayer = it },
            activeSasSourceId = activeSasSourceId,
            onSasSourceChange = { id ->
                viewModel.setUseCustomTile(false)
                viewModel.setActiveSasSourceId(id)
            },
            sasCustomSources = sasCustomSources,
            activeSasOverlayIds = activeSasOverlayIds,
            onToggleSasOverlay = { id -> viewModel.toggleSasOverlay(id) },
            sasOverlayOpacity = sasOverlayOpacity,
            onSasOverlayOpacityChange = { op -> viewModel.setSasOverlayOpacity(op) },
            onQuickCacheArea = {
                viewModel.startSasAreaDownload(currentLat, currentLon, 3.0, 11, 15)
                android.widget.Toast.makeText(
                    context,
                    "Caching 3km area offline...",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            },
            showUtmGrid = showUtmGrid,
            onShowUtmGridChange = { showUtmGrid = it },
            currentLat = currentLat,
            currentLon = currentLon,
            stationsToShow = stationsToShow,
            filteredStations = filteredStations,
            allObservationsList = allObservationsList,
            navigationTargetStation = navigationTargetStation,
            onNavigationTargetStationChange = { navigationTargetStation = it },
            onLocateStation = { s ->
                pannedCenterLat = s.latitude
                pannedCenterLon = s.longitude
                lockGpsCenter = false
                mapPanCommand = MapPanCommand(
                    seq = System.nanoTime(),
                    centerLat = s.latitude,
                    centerLon = s.longitude,
                    zoom = 17
                )
            },
            onDeleteStation = { s -> 
                activeProject?.id?.let { projId ->
                    viewModel.deleteStation(s.id, projId)
                }
            },
            mapboxTokenInput = mapboxTokenInput,
            onMapboxTokenInputChange = { mapboxTokenInput = it },
            gpsAccuracy = gpsAccuracy,
            onGpsAccuracyChange = { gpsAccuracy = it },
            satelliteCount = satelliteCount,
            onSatelliteCountChange = { satelliteCount = it },
            savedTracks = projectTracks,
            onDeleteTrack = { t ->
                viewModel.deleteTrack(t.id)
            },
            onEditTrack = { t ->
                editTrackItem = t
                editTrackItemName = t.name
                showEditDialog = true
            },
            onShareTrack = { t ->
                shareTrackTarget = t
                showFormatSelectDialog = true
            },
            exportFormatChoice = exportFormatChoice,
            onExportFormatChoiceChange = { exportFormatChoice = it },
            structuralFilter = structuralFilter,
            onStructuralFilterChange = { structuralFilter = it },
            showNonStructural = showNonStructural,
            onShowNonStructuralChange = { showNonStructural = it },
            dipMinFilter = dipMinFilter,
            dipMaxFilter = dipMaxFilter,
            onDipRangeChange = { range ->
                dipMinFilter = range.start
                dipMaxFilter = range.endInclusive
            },
            contactsList = contactsList,
            onContactsListChange = { /* managed via Room */ },
            onSaveContact = { name, type, pts, colorHex ->
                viewModel.saveGeologicalContact(name, type, pts, colorHex) { ok ->
                    if (!ok) {
                        android.widget.Toast.makeText(
                            context,
                            "Select or create a project first!",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onDeleteContact = { contact ->
                viewModel.deleteGeologicalContact(contact.id)
            },
            onLocateContact = { contact ->
                if (contact.points.isNotEmpty()) {
                    val minLat = contact.points.minOf { it.latitude }
                    val maxLat = contact.points.maxOf { it.latitude }
                    val minLon = contact.points.minOf { it.longitude }
                    val maxLon = contact.points.maxOf { it.longitude }
                    val midLat = (minLat + maxLat) / 2.0
                    val midLon = (minLon + maxLon) / 2.0
                    lockGpsCenter = false
                    pannedCenterLat = midLat
                    pannedCenterLon = midLon
                    mapPanCommand = MapPanCommand(
                        seq = System.nanoTime(),
                        centerLat = midLat,
                        centerLon = midLon,
                        south = minLat - 0.002,
                        west = minLon - 0.002,
                        north = maxLat + 0.002,
                        east = maxLon + 0.002
                    )
                }
            },
            onOpenStationDetail = { st ->
                viewModel.openStationDetailFromMap(st.id)
            },
            isRealPositionEnabled = isRealPositionEnabled,
            onRealPositionChanged = { onRealPositionChanged(it) },
            showStationsOverlay = showStationsOverlay,
            onShowStationsOverlayChange = { showStationsOverlay = it },
            showSymbolsOverlay = showSymbolsOverlay,
            onShowSymbolsOverlayChange = { showSymbolsOverlay = it },
            showContactsOverlay = showContactsOverlay,
            onShowContactsOverlayChange = { showContactsOverlay = it },
            showTracksOverlay = showTracksOverlay,
            onShowTracksOverlayChange = { showTracksOverlay = it },
            isKalmanSmoothingEnabled = isKalmanSmoothingEnabled,
            onKalmanSmoothingChange = { viewModel.setKalmanSmoothingEnabled(it) },
            onNavigateToSurveyTarget = { targetLat, targetLon ->
                lockGpsCenter = false
                pannedCenterLat = targetLat
                pannedCenterLon = targetLon
                mapPanCommand = MapPanCommand(
                    seq = System.nanoTime(),
                    centerLat = targetLat,
                    centerLon = targetLon,
                    zoom = zoomLevel.coerceAtLeast(15)
                )
            },
            onPlotInStereonet = { launchStereonetFromMap() },
            isCrossSectionMode = sectionAnchor != null,
            onToggleCrossSectionMode = {
                sectionAnchor = if (sectionAnchor == null) {
                    MapCoordinate(pannedCenterLat, pannedCenterLon)
                } else {
                    null
                }
            },
            isGloveFieldMode = isGloveFieldMode,
            onToggleGloveFieldMode = { viewModel.setGloveFieldModeSetting(!isGloveFieldMode) },
            showSoilGridOverlay = showSoilGridOnMap,
            onShowSoilGridOverlayChange = { viewModel.setShowSoilGridOnMap(it) },
            showTargetPriorityOverlay = showTargetPriorityRingsOnMap,
            onShowTargetPriorityOverlayChange = { viewModel.setShowTargetPriorityRingsOnMap(it) },
            onOpenSoilGrid = { viewModel.openToolTab(14) },
            onOpenExplorationHub = { viewModel.openToolTab(13) },
            onPlotTrackProfile = { tr -> viewModel.openTrackElevationProfile(tr) },
            showBoreholesOverlay = showBoreholesOnMap,
            onShowBoreholesOverlayChange = { viewModel.setShowBoreholesOnMap(it) },
            boreholeCount = mapBoreholeOverlays.size,
            showSamplesOverlay = showSamplesOnMap,
            onShowSamplesOverlayChange = { viewModel.setShowSamplesOnMap(it) },
            sampleCount = mapSampleOverlays.size,
            showCompassLogsOverlay = showCompassLogsOnMap,
            onShowCompassLogsOverlayChange = { viewModel.setShowCompassLogsOnMap(it) },
            compassLogCount = mapCompassOverlays.size,
            showRockMechOverlay = showRockMechOnMap,
            onShowRockMechOverlayChange = { viewModel.setShowRockMechOnMap(it) },
            rockMechCount = mapRockMechOverlays.size
        )

        // -------------------------------------------------------------
        // BACKGROUND ACCURACY RATIONALE DIALOG
        // -------------------------------------------------------------
        if (showBackgroundLocationRationaleDialog) {
            AlertDialog(
                onDismissRequest = { showBackgroundLocationRationaleDialog = false },
                title = {
                    Text(
                        text = "Background Tracking Permission",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = if (isOutdoorMode) Color(0xFF0F172A) else Color.White
                    )
                },
                text = {
                    Text(
                        text = "To capture maximum accuracy paths while walking with your screen locked or using other tools, please set Location permission to 'Allow all the time' in system settings.\n\nTap Confirm & Go to open permission settings.",
                        fontSize = 12.sp,
                        color = if (isOutdoorMode) Color(0xFF334155) else Color(0xFFCBD5E1)
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showBackgroundLocationRationaleDialog = false
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                try {
                                    backgroundLocationPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                                } catch (e: Exception) {
                                    try {
                                        val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.fromParts("package", context.packageName, null)
                                        }
                                        context.startActivity(intent)
                                    } catch (ex: Exception) {}
                                }
                            }
                        }
                    ) {
                        Text(
                            text = "Confirm & Go",
                            fontWeight = FontWeight.Bold,
                            color = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showBackgroundLocationRationaleDialog = false }) {
                        Text(
                            text = "Cancel",
                            color = Color.Gray
                        )
                    }
                },
                containerColor = if (isOutdoorMode) Color.White else Color(0xFF1E293B)
            )
        }

        // -------------------------------------------------------------
        // IMMERSIVE ACTIVE TAB PANEL OVERLAY
        // -------------------------------------------------------------
        if (activeGisTab != GisTab.MAP) {
            BackHandler { activeGisTab = GisTab.MAP }
            val overlayBgColor = if (isOutdoorMode) Color(0xFFF8FAFC) else Color(0xFF0F172A)
            val overlayCardColor = if (isOutdoorMode) Color.White else Color(0xFF1E293B)
            val overlayTextColor = if (isOutdoorMode) Color(0xFF0F172A) else Color(0xFFF8FAFC)
            val accentColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)
            val accentBtnContent = if (isOutdoorMode) Color.White else Color(0xFF0F172A)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(overlayBgColor)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (activeGisTab) {
                            GisTab.LAYERS -> "GIS Map Layers Catalog"
                            GisTab.DATA -> "Geo-Spatial Geological Records"
                            GisTab.POSITION -> "Active GNSS & Telemetry Core"
                            GisTab.SETTINGS -> "GIS Map Parameters & Settings"
                            GisTab.MAP -> "GIS Interactive Map Module"
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    IconButton(
                        onClick = { activeGisTab = GisTab.MAP },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close overlay",
                            tint = overlayTextColor.copy(alpha = 0.6f)
                        )
                    }
                }

                HorizontalDivider(color = overlayTextColor.copy(alpha = 0.1f))

                when (activeGisTab) {
                    GisTab.MAP -> {}
                    GisTab.LAYERS -> {
                        // MAP CORE ENGINE MODE
                        Card(
                            colors = CardDefaults.cardColors(containerColor = overlayCardColor),
                            border = BorderStroke(1.dp, overlayTextColor.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("MAP CORE ENGINE MODE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Map Provider Mode", color = overlayTextColor, fontSize = 14.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                userForcedOffline = false
                                                mapMode = MapMode.ONLINE
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (mapMode == MapMode.ONLINE) accentColor else overlayTextColor.copy(alpha = 0.1f),
                                                contentColor = if (mapMode == MapMode.ONLINE) accentBtnContent else overlayTextColor
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Text("ONLINE Tiles", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Button(
                                            onClick = {
                                                userForcedOffline = true
                                                mapMode = MapMode.OFFLINE
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (mapMode == MapMode.OFFLINE) accentColor else overlayTextColor.copy(alpha = 0.1f),
                                                contentColor = if (mapMode == MapMode.OFFLINE) accentBtnContent else overlayTextColor
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Text("OFFLINE Canvas", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        // LAYERS CHECKLISTS
                        Card(
                            colors = CardDefaults.cardColors(containerColor = overlayCardColor),
                            border = BorderStroke(1.dp, overlayTextColor.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("GEO HYDRONIC OVERLAY LAYERS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)

                                val layerToggles = listOf(
                                    Triple("Coordinate Grid Lines", showUtmGrid, { showUtmGrid = !showUtmGrid }),
                                    Triple("Geological Stations (Markers)", showStationsOverlay, { showStationsOverlay = !showStationsOverlay }),
                                    Triple("Structural Symbols Layer", showSymbolsOverlay, { showSymbolsOverlay = !showSymbolsOverlay }),
                                    Triple("Geological Contact Faults Layer", showContactsOverlay, { showContactsOverlay = !showContactsOverlay }),
                                    Triple("Survey Track Paths Layer", showTracksOverlay, { showTracksOverlay = !showTracksOverlay }),
                                    Triple("Soil Grid Sampling (${activeProjectSoilSamples.size})", showSoilGridOnMap, { viewModel.setShowSoilGridOnMap(!showSoilGridOnMap) }),
                                    Triple("Target Priority Halos (${activeTargetRanking.size})", showTargetPriorityRingsOnMap, { viewModel.setShowTargetPriorityRingsOnMap(!showTargetPriorityRingsOnMap) }),
                                    Triple("Boreholes & Traces (${mapBoreholeOverlays.size})", showBoreholesOnMap, { viewModel.setShowBoreholesOnMap(!showBoreholesOnMap) }),
                                    Triple("Samples & Assays (${mapSampleOverlays.size})", showSamplesOnMap, { viewModel.setShowSamplesOnMap(!showSamplesOnMap) }),
                                    Triple("Compass Log Readings (${mapCompassOverlays.size})", showCompassLogsOnMap, { viewModel.setShowCompassLogsOnMap(!showCompassLogsOnMap) }),
                                    Triple("Rock Mechanics RMR/GSI (${mapRockMechOverlays.size})", showRockMechOnMap, { viewModel.setShowRockMechOnMap(!showRockMechOnMap) })
                                )

                                layerToggles.forEach { (label, checked, onToggle) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(label, color = overlayTextColor, fontSize = 14.sp)
                                        Switch(
                                            checked = checked,
                                            onCheckedChange = { onToggle() },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = accentColor
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // BASE MAP & OVERLAY SOURCES (Synced with SAS.Planet Catalog & Map Toolbox)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = overlayCardColor),
                            border = BorderStroke(1.dp, overlayTextColor.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("BASE MAP SOURCE (SAS.PLANET CATALOG)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
                                val allBaseSources = sasCustomSources.filter { !it.isOverlay } + SasPlanetCatalog.builtInBaseMaps
                                allBaseSources.forEach { src ->
                                    val isSelected = !useCustomTile && activeSasSourceId == src.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable {
                                                viewModel.setUseCustomTile(false)
                                                viewModel.setActiveSasSourceId(src.id)
                                            }
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(src.name, color = overlayTextColor, fontSize = 13.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                                            Text("${src.category} • Zoom ${src.minZoom}–${src.maxZoom}", color = overlayTextColor.copy(alpha = 0.55f), fontSize = 10.sp)
                                        }
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = {
                                                viewModel.setUseCustomTile(false)
                                                viewModel.setActiveSasSourceId(src.id)
                                            },
                                            colors = RadioButtonDefaults.colors(selectedColor = accentColor)
                                        )
                                    }
                                }
                                HorizontalDivider(color = overlayTextColor.copy(alpha = 0.1f))
                                Text("TRANSPARENT OVERLAYS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentColor)
                                val overlaySources = sasCustomSources.filter { it.isOverlay } + SasPlanetCatalog.builtInOverlays
                                overlaySources.forEach { ov ->
                                    val checked = activeSasOverlayIds.contains(ov.id)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable { viewModel.toggleSasOverlay(ov.id) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(ov.name, color = overlayTextColor, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { viewModel.toggleSasOverlay(ov.id) },
                                            colors = CheckboxDefaults.colors(checkedColor = accentColor)
                                        )
                                    }
                                }
                                if (activeSasOverlayIds.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("Overlay Opacity", fontSize = 11.sp, color = overlayTextColor.copy(alpha = 0.7f))
                                        Slider(
                                            value = sasOverlayOpacity,
                                            onValueChange = { viewModel.setSasOverlayOpacity(it) },
                                            valueRange = 0.15f..1.0f,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // CUSTOM XYZ TILE SERVER CARD
                        Card(
                            colors = CardDefaults.cardColors(containerColor = overlayCardColor),
                            border = BorderStroke(1.dp, overlayTextColor.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("CUSTOM XYZ TILE SERVER", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentColor, letterSpacing = 1.sp)
                                        Text("Override standard maps with custom online layers", fontSize = 10.sp, color = overlayTextColor.copy(alpha = 0.6f))
                                    }
                                    Switch(
                                        checked = useCustomTile,
                                        onCheckedChange = { viewModel.setUseCustomTile(it) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = accentColor, checkedTrackColor = accentColor.copy(0.4f))
                                    )
                                }
                                
                                AnimatedVisibility(visible = useCustomTile) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Format pattern: use {z}, {x}, {y} parameters (and optionally {s} or API keys)", fontSize = 10.sp, color = overlayTextColor.copy(0.5f))
                                        
                                        OutlinedTextField(
                                            value = customTileLabel,
                                            onValueChange = { viewModel.setCustomTileLabel(it) },
                                            label = { Text("Map Layer Name", fontSize = 10.sp) },
                                            placeholder = { Text("e.g. My Geological Map Grid") },
                                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = overlayTextColor),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                unfocusedBorderColor = overlayTextColor.copy(alpha = 0.3f),
                                                focusedBorderColor = accentColor,
                                                unfocusedLabelColor = overlayTextColor.copy(alpha = 0.4f),
                                                focusedLabelColor = accentColor
                                            )
                                        )

                                        OutlinedTextField(
                                            value = customTileUrl,
                                            onValueChange = { viewModel.setCustomTileUrl(it) },
                                            label = { Text("XYZ Tile Server URL", fontSize = 10.sp) },
                                            placeholder = { Text("https://{s}.tile.opentopomap.org/{z}/{x}/{y}.png") },
                                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = overlayTextColor, fontFamily = FontFamily.Monospace),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                unfocusedBorderColor = overlayTextColor.copy(alpha = 0.3f),
                                                focusedBorderColor = accentColor,
                                                unfocusedLabelColor = overlayTextColor.copy(alpha = 0.4f),
                                                focusedLabelColor = accentColor
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    GisTab.DATA -> {
                        // DATA ACTIONS CARD
                        Card(
                            colors = CardDefaults.cardColors(containerColor = overlayCardColor),
                            border = BorderStroke(1.dp, overlayTextColor.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("BULK SHAPE IMPORT & SEED DATA", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
                                Button(
                                    onClick = {
                                        viewModel.seedDemoDataset(context)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = accentBtnContent),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Seed Professional GIS Demonstration Dataset", fontWeight = FontWeight.Bold)
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                
                                HorizontalDivider(color = overlayTextColor.copy(alpha = 0.1f), thickness = 1.dp)

                                Spacer(modifier = Modifier.height(4.dp))

                                Text("DATABASE STATION IMPORT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentColor)
                                Text("Import geological points & structures directly from mobile storage. Decodes CSV (must contain Lat, Lon headers), GPX Waypoints, GeoJSON, or standard KML.", fontSize = 10.sp, color = overlayTextColor.copy(alpha = 0.6f))
                                
                                Button(
                                    onClick = {
                                        stationFilePickerLauncher.launch(
                                            arrayOf(
                                                "text/comma-separated-values",
                                                "text/plain",
                                                "application/json",
                                                "application/geo+json",
                                                "application/octet-stream",
                                                "*/*"
                                            )
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF1E3A8A),
                                        contentColor = if (isOutdoorMode) Color.White else accentColor
                                    ),
                                    border = BorderStroke(1.dp, accentColor.copy(0.4f)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    androidx.compose.material3.Icon(
                                        imageVector = Icons.Default.CloudUpload,
                                        contentDescription = "Import Stations Button",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Import Stations (CSV / GPX / GeoJSON)", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // SURVEY PATH TRACKS LIST
                        Card(
                            colors = CardDefaults.cardColors(containerColor = overlayCardColor),
                            border = BorderStroke(1.dp, overlayTextColor.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("SURVEY FIELD PATHS RECORDS (${projectTracks.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
                                if (projectTracks.isEmpty()) {
                                    Text("No recorded tracks found for this project.", fontSize = 12.sp, color = overlayTextColor.copy(alpha = 0.5f))
                                } else {
                                    projectTracks.forEach { track ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(overlayTextColor.copy(alpha = 0.04f), RoundedCornerShape(6.dp))
                                                .padding(8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(track.name, color = overlayTextColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                Text("L: ${String.format(Locale.US, "%.0f", track.lengthMeters)} m | D: ${track.durationSeconds} s", fontSize = 10.sp, color = overlayTextColor.copy(alpha = 0.5f))
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { viewModel.openTrackElevationProfile(track) }
                                                ) {
                                                    Icon(Icons.Default.Terrain, contentDescription = "Track Elevation Profile", tint = Color(0xFF059669), modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(
                                                    onClick = {
                                                        editTrackItem = track
                                                        editTrackItemName = track.name
                                                        showEditDialog = true
                                                    }
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit name & style", tint = accentColor, modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(
                                                    onClick = {
                                                        shareTrackTarget = track
                                                        showFormatSelectDialog = true
                                                    }
                                                ) {
                                                    Icon(Icons.Default.Share, contentDescription = "Share", tint = accentColor, modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(
                                                    onClick = {
                                                        viewModel.deleteTrack(track.id)
                                                        Toast.makeText(context, "Track deleted", Toast.LENGTH_SHORT).show()
                                                    }
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFC62828), modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // CAPTURED STATIONS SUMMARY
                        Card(
                            colors = CardDefaults.cardColors(containerColor = overlayCardColor),
                            border = BorderStroke(1.dp, overlayTextColor.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("FIELD GEOLOGICAL STATIONS LIST (${filteredStations.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
                                if (filteredStations.isEmpty()) {
                                    Text("No stations marked in this project yet.", fontSize = 12.sp, color = overlayTextColor.copy(alpha = 0.5f))
                                } else {
                                    filteredStations.forEach { station ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(overlayTextColor.copy(alpha = 0.04f), RoundedCornerShape(6.dp))
                                                .padding(8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Station ${station.stationCode}", color = overlayTextColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                Text("LAT: ${String.format(Locale.US, "%.6f", station.latitude)} | LON: ${String.format(Locale.US, "%.6f", station.longitude)}", fontSize = 10.sp, color = overlayTextColor.copy(alpha = 0.5f))
                                            }
                                            Button(
                                                onClick = {
                                                    navigationTargetStation = station
                                                    lockGpsCenter = false
                                                    pannedCenterLat = station.latitude
                                                    pannedCenterLon = station.longitude
                                                    mapPanCommand = MapPanCommand(
                                                        seq = System.nanoTime(),
                                                        centerLat = station.latitude,
                                                        centerLon = station.longitude,
                                                        zoom = 17
                                                    )
                                                    activeGisTab = GisTab.MAP
                                                    Toast.makeText(context, "Navigating to: ${station.stationCode}", Toast.LENGTH_SHORT).show()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = accentBtnContent),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Navigate", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GisTab.POSITION -> {
                        // SATELLITES TELEMETRY DIAGNOSTICS CARD
                        Card(
                            colors = CardDefaults.cardColors(containerColor = overlayCardColor),
                            border = BorderStroke(1.dp, overlayTextColor.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("GNSS SATELLITES METRIC LOCK DIAGNOSTIC", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
                                
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceAround,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("LOCK STATUS", fontSize = 10.sp, color = overlayTextColor.copy(alpha = 0.5f))
                                        Text(if (activeSatelliteCount >= 8) "3D GNSS LOCK" else "SPS 2D LOCK", color = if (activeSatelliteCount >= 8) (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)) else (if (isOutdoorMode) Color(0xFFB45309) else Color(0xFFFBBF24)), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("SATELLITES", fontSize = 10.sp, color = overlayTextColor.copy(alpha = 0.5f))
                                        Text("$activeSatelliteCount Active", color = overlayTextColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("EST HORIZ ACCY", fontSize = 10.sp, color = overlayTextColor.copy(alpha = 0.5f))
                                        Text("±${String.format(Locale.US, "%.1f", currentAccuracy)} m", color = overlayTextColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Text(
                                    text = "✓ Sub-meter WGS84 ellipsoid coordinate processing enabled across field projections.",
                                    fontSize = 8.5.sp,
                                    color = if (isOutdoorMode) Color(0xFF334155) else Color(0xFFCBD5E1)
                                )

                                HorizontalDivider(color = overlayTextColor.copy(alpha = 0.05f))

                                // Satellites Grid Simulator graphic
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(100.dp)
                                        .background(overlayTextColor.copy(alpha = 0.02f), RoundedCornerShape(8.dp))
                                        .border(1.dp, overlayTextColor.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        // Draw 8 mock bar channels representing signal strengths
                                        val signals = listOf(45, 42, 38, 48, 50, 32, 28, 41)
                                        signals.forEachIndexed { i, snr ->
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("CH$i", fontSize = 8.sp, color = overlayTextColor.copy(alpha = 0.5f))
                                                Box(
                                                    modifier = Modifier
                                                        .width(12.dp)
                                                        .height((snr * 1.2).dp)
                                                        .background(if (snr > 35) (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)) else (if (isOutdoorMode) Color(0xFFD97706) else Color(0xFFFBBF24)), RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                                )
                                                Text("$snr", fontSize = 8.sp, color = overlayTextColor, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ERGONOMIC SIMULATED WALK D-PAD CONTROLLERS SCREEN
                        Card(
                            colors = CardDefaults.cardColors(containerColor = overlayCardColor),
                            border = BorderStroke(1.dp, overlayTextColor.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("WALK SIMULATOR CONTROLS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
                                
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Enable GPS Simulator", color = overlayTextColor, fontSize = 14.sp)
                                    Switch(
                                        checked = showSimulator,
                                        onCheckedChange = { enabled ->
                                            showSimulator = enabled
                                            if (enabled) isRealPositionEnabled = false else isAutoWalkEnabled = false
                                        },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor)
                                    )
                                }

                                if (showSimulator) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Auto-Walk / Continuous Survey", color = overlayTextColor, fontSize = 14.sp)
                                            Text("Continues tracking path automatically every second", color = overlayTextColor.copy(alpha = 0.5f), fontSize = 10.sp)
                                        }
                                        Switch(
                                            checked = isAutoWalkEnabled,
                                            onCheckedChange = { isAutoWalkEnabled = it },
                                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor)
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("RTK Carrier-Phase Smoothing", color = overlayTextColor, fontSize = 14.sp)
                                            Text("Sub-centimeter microscopic carrier-phase smoothing", color = overlayTextColor.copy(alpha = 0.5f), fontSize = 10.sp)
                                        }
                                        Switch(
                                            checked = isRtkPhasedBoosterEnabled,
                                            onCheckedChange = { isRtkPhasedBoosterEnabled = it },
                                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor)
                                        )
                                    }
                                }

                                if (showSimulator) {
                                    // D-PAD
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(top = 12.dp)
                                    ) {
                                        Row(horizontalArrangement = Arrangement.Center) {
                                            IconButton(
                                                onClick = { simulateWalkMove("NORTH") },
                                                modifier = Modifier.size(50.dp).background(overlayTextColor.copy(alpha = 0.1f), CircleShape)
                                            ) {
                                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "North", tint = accentColor)
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { simulateWalkMove("WEST") },
                                                modifier = Modifier.size(50.dp).background(overlayTextColor.copy(alpha = 0.1f), CircleShape)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "West", tint = accentColor)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(50.dp)
                                                    .background(accentColor.copy(alpha = 0.1f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("WALK", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            IconButton(
                                                onClick = { simulateWalkMove("EAST") },
                                                modifier = Modifier.size(50.dp).background(overlayTextColor.copy(alpha = 0.1f), CircleShape)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "East", tint = accentColor)
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.Center) {
                                            IconButton(
                                                onClick = { simulateWalkMove("SOUTH") },
                                                modifier = Modifier.size(50.dp).background(overlayTextColor.copy(alpha = 0.1f), CircleShape)
                                            ) {
                                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "South", tint = accentColor)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GisTab.SETTINGS -> {
                        // SETTINGS CARD
                        Card(
                            colors = CardDefaults.cardColors(containerColor = overlayCardColor),
                            border = BorderStroke(1.dp, overlayTextColor.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text(
                                    text = "COORDINATE & SYSTEM CONTROLS",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )

                                // Coordinate System Selector on Map
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Default Map Coordinate System:",
                                        color = overlayTextColor,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val coordOptions = listOf(
                                        "WGS84_DECIMAL" to "WGS84 Decimal",
                                        "WGS84_DMS" to "WGS84 DMS",
                                        "WGS84_DDM" to "WGS84 DDM",
                                        "UTM" to "UTM",
                                        "MGRS" to "MGRS",
                                        "WEB_MERCATOR" to "Web Mercator (EPSG:3857)",
                                        "CUSTOM_EPSG" to "Custom EPSG"
                                    )
                                    coordOptions.forEach { (coordId, label) ->
                                        val isSelected = coordSystemSetting == coordId
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { viewModel.setCoordSystemSetting(coordId) }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = isSelected,
                                                onClick = { viewModel.setCoordSystemSetting(coordId) },
                                                colors = RadioButtonDefaults.colors(
                                                    selectedColor = accentColor,
                                                    unselectedColor = overlayTextColor.copy(alpha = 0.5f)
                                                ),
                                                modifier = Modifier.size(32.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = label,
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) accentColor else overlayTextColor
                                            )
                                        }
                                    }
                                    if (coordSystemSetting == "CUSTOM_EPSG") {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Custom EPSG Code:",
                                            color = overlayTextColor,
                                            fontSize = 11.sp
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        OutlinedTextField(
                                            value = customEpsgCode,
                                            onValueChange = { viewModel.setCustomEpsgCode(it) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = accentColor,
                                                unfocusedBorderColor = overlayTextColor.copy(alpha = 0.3f),
                                                focusedLabelColor = accentColor,
                                                unfocusedLabelColor = overlayTextColor.copy(alpha = 0.5f),
                                                focusedTextColor = overlayTextColor,
                                                unfocusedTextColor = overlayTextColor
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                HorizontalDivider(color = overlayTextColor.copy(alpha = 0.05f))

                                // Outdoor mode
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Outdoor Sunlight HighLegibility Contrast", color = overlayTextColor, fontSize = 14.sp)
                                        Text("Boosts contrast for direct sunlight fieldwork", color = overlayTextColor.copy(alpha = 0.5f), fontSize = 10.sp)
                                    }
                                    Switch(
                                        checked = isOutdoorMode,
                                        onCheckedChange = { isOutdoorMode = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor)
                                    )
                                }

                                HorizontalDivider(color = overlayTextColor.copy(alpha = 0.05f))

                                // Real GPS mode vs Simulated GPS Mode
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Real Satellite GPS Device", color = overlayTextColor, fontSize = 14.sp)
                                        Text("If false, switches to highly reliable mock location tracker", color = overlayTextColor.copy(alpha = 0.5f), fontSize = 10.sp)
                                    }
                                    Switch(
                                        checked = isRealPositionEnabled,
                                        onCheckedChange = { onRealPositionChanged(it) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor)
                                    )
                                }

                                HorizontalDivider(color = overlayTextColor.copy(alpha = 0.05f))

                                // Simulator walk speed
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Simulator Step Interval Pace", color = overlayTextColor, fontSize = 14.sp)
                                        Text("${simWalkStepSize.toInt()} meters", color = accentColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Slider(
                                        value = simWalkStepSize,
                                        onValueChange = { simWalkStepSize = it },
                                        valueRange = 2f..100f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = accentColor,
                                            activeTrackColor = accentColor
                                        )
                                    )
                                }
                            }
                        }

                        // ACTIONS
                        Card(
                            colors = CardDefaults.cardColors(containerColor = overlayCardColor),
                            border = BorderStroke(1.dp, overlayTextColor.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("DATABASE MAIN MAINTENANCE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Red)
                                Button(
                                    onClick = { showResetDbConfirmDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red, contentColor = Color.White),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text("Reset Core Local Databases", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (showResetDbConfirmDialog) {
                            AlertDialog(
                                onDismissRequest = { showResetDbConfirmDialog = false },
                                title = { Text("Reset Local Database?", fontWeight = FontWeight.Bold) },
                                text = { Text("This permanently deletes all projects, stations, observations, contacts, and saved tracks from this device.") },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            showResetDbConfirmDialog = false
                                            viewModel.clearAllData()
                                            Toast.makeText(context, "Full spatial database reset completed!", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Text("Delete All", color = Color.Red, fontWeight = FontWeight.Bold)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showResetDbConfirmDialog = false }) {
                                        Text("Cancel")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        } // End left map Box

        // -------------------------------------------------------------
        // ADAPTIVE TWO-PANE TABLET STATION INSPECTOR (>= 720dp)
        // -------------------------------------------------------------
        if (isTabletTwoPane && activeGisTab == GisTab.MAP) {
            val paneBg = if (isOutdoorMode) Color(0xFFF8FAFC) else Color(0xFF0F172A)
            val paneCardBg = if (isOutdoorMode) Color.White else Color(0xFF1E293B)
            val paneText = if (isOutdoorMode) Color(0xFF0F172A) else Color(0xFFF8FAFC)
            val paneAccent = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)
            Surface(
                modifier = Modifier
                    .width(340.dp)
                    .fillMaxHeight()
                    .testTag("tablet_two_pane_inspector"),
                color = paneBg,
                tonalElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tablet Field Inspector",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = paneAccent
                            )
                            Text(
                                text = activeProject?.name ?: "All Projects",
                                fontSize = 11.sp,
                                color = paneText.copy(alpha = 0.7f),
                                maxLines = 1
                            )
                        }
                        if (inspectedStation != null) {
                            IconButton(onClick = { inspectedStation = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Back to station list", tint = paneText)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { launchStereonetFromMap() },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = paneAccent, contentColor = if (isOutdoorMode) Color.White else Color(0xFF0F172A)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.DonutLarge, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Stereonet", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                sectionAnchor = if (sectionAnchor == null) MapCoordinate(pannedCenterLat, pannedCenterLon) else null
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            border = BorderStroke(1.dp, Color(0xFFFF6D00)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Timeline, contentDescription = null, tint = Color(0xFFFF6D00), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Section", fontSize = 11.sp, color = Color(0xFFFF6D00), fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = paneText.copy(alpha = 0.12f))

                    val selected = inspectedStation
                    if (selected != null) {
                        val stObs = allObservationsList.filter { it.stationId == selected.id }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = paneCardBg),
                                border = BorderStroke(1.dp, paneAccent.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(selected.stationCode, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = paneText)
                                    val utm = UtmConverter.convertLatLngToUtm(selected.latitude, selected.longitude)
                                    Text(
                                        text = "${utm.zoneNumber}${utm.zoneChar} ${utm.easting.toInt()}E ${utm.northing.toInt()}N",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = paneAccent
                                    )
                                    Text(
                                        text = "Elevation: ${selected.elevation.toInt()} m",
                                        fontSize = 11.sp,
                                        color = paneText.copy(alpha = 0.75f)
                                    )
                                    val stSampleCount = mapSampleOverlays.count {
                                        it.stationCode.equals(selected.stationCode, ignoreCase = true)
                                    }
                                    val stCompassCount = mapCompassOverlays.count {
                                        it.stationId == selected.id || it.stationCode.equals(selected.stationCode, ignoreCase = true)
                                    }
                                    val stRockMech = mapRockMechOverlays.firstOrNull {
                                        it.locationName.equals(selected.stationCode, ignoreCase = true) ||
                                            (selected.stationCode.length >= 2 && it.locationName.contains(selected.stationCode, ignoreCase = true))
                                    }
                                    if (stSampleCount > 0 || stCompassCount > 0 || stRockMech != null) {
                                        Spacer(Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (stSampleCount > 0) {
                                                Surface(
                                                    color = Color(0xFF059669).copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "Samples: $stSampleCount",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFF059669),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (stCompassCount > 0) {
                                                Surface(
                                                    color = Color(0xFF06B6D4).copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "Compass: $stCompassCount",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFF0891B2),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (stRockMech != null) {
                                                val rmColor = when {
                                                    stRockMech.rmrScore >= 60.0 -> Color(0xFF16A34A)
                                                    stRockMech.rmrScore >= 40.0 -> Color(0xFFEA580C)
                                                    else -> Color(0xFFDC2626)
                                                }
                                                Surface(
                                                    color = rmColor.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    val rmLabel = if (stRockMech.evaluationType.contains("GSI", ignoreCase = true) && stRockMech.gsi > 0.0) {
                                                        "GSI ${stRockMech.gsi.toInt()}"
                                                    } else {
                                                        "RMR ${stRockMech.rmrScore.toInt()}"
                                                    }
                                                    Text(
                                                        text = rmLabel,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = rmColor,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            stObs.forEach { obs ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = paneCardBg),
                                    border = BorderStroke(0.8.dp, paneText.copy(alpha = 0.12f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = obs.lithologyType?.takeIf { it.isNotBlank() }
                                                ?: obs.structureType?.takeIf { it.isNotBlank() }
                                                ?: obs.observationType,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = paneText
                                        )
                                        if (obs.strike != null || obs.dip != null) {
                                            Text(
                                                text = "Strike ${obs.strike ?: "-"}° | Dip ${obs.dip ?: "-"}° → ${obs.dipDirection ?: "-"}°",
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = paneAccent
                                            )
                                        }
                                        if (!obs.notes.isNullOrBlank()) {
                                            Text(obs.notes, fontSize = 11.sp, color = paneText.copy(alpha = 0.8f), maxLines = 3)
                                        }
                                        val obsPhotos = obs.photoPath?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
                                        if (obsPhotos.isNotEmpty()) {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                items(obsPhotos) { p ->
                                                    Box(
                                                        modifier = Modifier
                                                            .size(64.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable { annotatingInspectorPhoto = obs to p }
                                                    ) {
                                                        AsyncImage(
                                                            model = p,
                                                            contentDescription = "Annotate outcrop photo",
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.BottomEnd)
                                                                .padding(3.dp)
                                                                .size(18.dp)
                                                                .background(Color.Black.copy(0.7f), CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(Icons.Default.Brush, contentDescription = "Sketch", tint = Color(0xFF60A5FA), modifier = Modifier.size(11.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { navigationTargetStation = selected },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Navigate", fontSize = 11.sp, color = paneText)
                            }
                            Button(
                                onClick = { viewModel.openStationDetailFromMap(selected.id) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = paneAccent, contentColor = if (isOutdoorMode) Color.White else Color(0xFF0F172A)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Full Detail", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Text(
                            text = "Tap a station on map or below (${filteredStations.size}):",
                            fontSize = 11.sp,
                            color = paneText.copy(alpha = 0.75f)
                        )
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filteredStations, key = { it.id }) { st ->
                                Card(
                                    onClick = {
                                        inspectedStation = st
                                        lockGpsCenter = false
                                        pannedCenterLat = st.latitude
                                        pannedCenterLon = st.longitude
                                        mapPanCommand = MapPanCommand(seq = System.nanoTime(), centerLat = st.latitude, centerLon = st.longitude, zoom = 17)
                                    },
                                    colors = CardDefaults.cardColors(containerColor = paneCardBg),
                                    border = BorderStroke(0.8.dp, paneText.copy(alpha = 0.1f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(st.stationCode, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = paneText)
                                            val firstStruct = filteredObservations.firstOrNull { it.stationId == st.id && (it.strike != null || it.dip != null) }
                                            if (firstStruct != null) {
                                                Text(
                                                    text = "${firstStruct.strike ?: "-"}/${firstStruct.dip ?: "-"} → ${firstStruct.dipDirection ?: "-"}°",
                                                    fontSize = 10.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = paneAccent
                                                )
                                            }
                                        }
                                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = paneText.copy(alpha = 0.5f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        } // End Two-Pane Row

        LaunchedEffect(annotatingInspectorPhoto) {
            val (obs, path) = annotatingInspectorPhoto ?: return@LaunchedEffect
            val opener = openPhotoAnnotator
            if (opener != null) {
                opener(
                    com.example.ui.PhotoAnnotationSession(
                        photoPath = path,
                        initialAzimuthDeg = 180,
                        onDismiss = { annotatingInspectorPhoto = null },
                        onAnnotatedSaved = { savedPath ->
                            val updatedPaths = (obs.photoPath?.split(",")?.filter { it.isNotBlank() } ?: emptyList())
                                .map { if (it == path) savedPath else it }
                                .joinToString(",")
                            viewModel.updateObservationPhotoPath(obs.id, updatedPaths)
                            annotatingInspectorPhoto = null
                        }
                    )
                )
                annotatingInspectorPhoto = null
            }
        }
        } // End BoxWithConstraints
    } // End Scaffold

    val fsBg = if (isOutdoorMode) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val fsCardBg = if (isOutdoorMode) Color.White else Color(0xFF1E293B)
    val fsText = if (isOutdoorMode) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val fsMuted = if (isOutdoorMode) Color(0xFF475569) else Color(0xFF94A3B8)
    val fsAccent = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)
    val fsBtnText = if (isOutdoorMode) Color.White else Color(0xFF0F172A)

    // -------------------------------------------------------------
    // FULL-SCREEN: USER MAP IMPORT & CALIBRATION CENTER
    // -------------------------------------------------------------
    if (showUserMapImportCenter) {
        BackHandler { showUserMapImportCenter = false }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = fsBg
        ) {
            com.example.ui.UserMapImportCenterSheet(
                viewModel = viewModel,
                onDismiss = { showUserMapImportCenter = false },
                isOutdoorMode = isOutdoorMode,
                mapCenterLat = if (pannedCenterLat != 0.0) pannedCenterLat else currentLat,
                mapCenterLon = if (pannedCenterLon != 0.0) pannedCenterLon else currentLon,
                onZoomToCoordinates = { lat, lon, zoom ->
                    pannedCenterLat = lat
                    pannedCenterLon = lon
                    lockGpsCenter = false
                    zoomLevel = zoom
                    mapPanCommand = MapPanCommand(
                        seq = System.nanoTime(),
                        centerLat = lat,
                        centerLon = lon,
                        zoom = zoom
                    )
                },
                onZoomToBounds = { south, west, north, east ->
                    val midLat = (south + north) / 2.0
                    val midLon = (west + east) / 2.0
                    pannedCenterLat = midLat
                    pannedCenterLon = midLon
                    lockGpsCenter = false
                    mapPanCommand = MapPanCommand(
                        seq = System.nanoTime(),
                        centerLat = midLat,
                        centerLon = midLon,
                        south = south,
                        west = west,
                        north = north,
                        east = east
                    )
                }
            )
        }
    }

    // -------------------------------------------------------------
    // FULL-SCREEN: QUICK-LOG GEOLOGICAL STATION
    // -------------------------------------------------------------
    if (isAddPointDialogVisible) {
        BackHandler { isAddPointDialogVisible = false }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = fsBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
            ) {
                Surface(color = fsCardBg, tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { isAddPointDialogVisible = false },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Map", tint = fsText)
                        }
                        Icon(Icons.Default.AddLocation, contentDescription = null, tint = fsAccent)
                        Text(
                            text = "Quick-Log Geological Station",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = fsText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                HorizontalDivider(color = fsText.copy(alpha = 0.1f))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val activeProj = activeProject
                    if (activeProj == null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = fsCardBg),
                            border = BorderStroke(1.dp, Color(0xFFC62828))
                        ) {
                            Text(
                                text = "No active project! Please select or create a project in the Projects tab first.",
                                fontSize = 13.sp,
                                color = Color(0xFFC62828),
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Log new station at current sight target coordinates in project '${activeProj.name}'",
                            fontSize = 12.sp,
                            color = fsMuted
                        )
                        Card(
                            colors = CardDefaults.cardColors(containerColor = fsCardBg),
                            border = BorderStroke(1.dp, fsAccent.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val utmResultCoord = UtmConverter.convertLatLngToUtm(pannedCenterLat, pannedCenterLon)
                                Text(
                                    text = "Sight target: ${String.format(Locale.US, "%.8f", pannedCenterLat)}°N , ${String.format(Locale.US, "%.8f", pannedCenterLon)}°E",
                                    fontSize = 12.sp,
                                    color = fsAccent,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "UTM Zone: $utmResultCoord",
                                    fontSize = 11.sp,
                                    color = fsMuted,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = quickStationPrefix,
                                onValueChange = { quickStationPrefix = it },
                                label = { Text("Prefix") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = fsText),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = fsAccent, unfocusedBorderColor = fsMuted)
                            )
                            OutlinedTextField(
                                value = quickStationCode,
                                onValueChange = { quickStationCode = it },
                                label = { Text("Station Code") },
                                singleLine = true,
                                modifier = Modifier.weight(2f),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = fsText),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = fsAccent, unfocusedBorderColor = fsMuted)
                            )
                        }

                        HorizontalDivider(color = fsText.copy(alpha = 0.1f))

                        var quickAutoRhr by remember { mutableStateOf(true) }
                        val lastStructuralObs = remember(filteredStations, allObservationsList) {
                            val latestStIds = filteredStations.sortedByDescending { it.id }.map { it.id }
                            latestStIds.firstNotNullOfOrNull { sid ->
                                allObservationsList.lastOrNull { it.stationId == sid && (it.strike != null || it.dip != null) }
                            } ?: allObservationsList.lastOrNull { it.strike != null || it.dip != null }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Structural Feature",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = fsText
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (lastStructuralObs != null) {
                                    AssistChip(
                                        onClick = {
                                            quickObsType = when {
                                                lastStructuralObs.observationType.contains("Fault", ignoreCase = true) -> "Fault"
                                                lastStructuralObs.observationType.contains("Joint", ignoreCase = true) -> "Joint"
                                                lastStructuralObs.structureType?.contains("fol", ignoreCase = true) == true -> "Foliation"
                                                else -> "Bedding"
                                            }
                                            lastStructuralObs.strike?.let { s ->
                                                quickStrike = s.toString()
                                                if (quickAutoRhr) {
                                                    quickDipDir = String.format(Locale.ROOT, "%03d", (s + 90) % 360)
                                                }
                                            }
                                            lastStructuralObs.dip?.let { quickDip = it.toString() }
                                            if (!quickAutoRhr || lastStructuralObs.strike == null) {
                                                lastStructuralObs.dipDirection?.let { quickDipDir = it.toString() }
                                            }
                                            if (quickNotes.isBlank() && !lastStructuralObs.notes.isNullOrBlank()) {
                                                quickNotes = lastStructuralObs.notes
                                            }
                                        },
                                        label = { Text("Prefill Last", fontSize = 11.sp) },
                                        leadingIcon = { Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(14.dp)) },
                                        modifier = Modifier.heightIn(min = 36.dp).testTag("quick_log_prefill_btn")
                                    )
                                }
                                FilterChip(
                                    selected = quickAutoRhr,
                                    onClick = {
                                        quickAutoRhr = !quickAutoRhr
                                        if (quickAutoRhr) {
                                            quickStrike.toIntOrNull()?.let { s ->
                                                quickDipDir = String.format(Locale.ROOT, "%03d", ((s % 360) + 360 + 90) % 360)
                                            }
                                        }
                                    },
                                    label = { Text("RHR +90°", fontSize = 11.sp) },
                                    modifier = Modifier.heightIn(min = 36.dp)
                                )
                            }
                        }

                        val quickTypes = listOf(
                            "None" to "None (Station Only)",
                            "Bedding" to "Bedding",
                            "Joint" to "Joint",
                            "Fault" to "Fault",
                            "Foliation" to "Foliation"
                        )
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(quickTypes) { (keyVal, labelVal) ->
                                val active = quickObsType == keyVal
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) fsAccent else fsCardBg)
                                        .border(1.dp, if (active) fsAccent else fsText.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                        .clickable { quickObsType = keyVal }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = labelVal,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) fsBtnText else fsText
                                    )
                                }
                            }
                        }

                        if (quickObsType != "None") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = quickStrike,
                                    onValueChange = { newVal ->
                                        quickStrike = newVal
                                        if (quickAutoRhr) {
                                            newVal.toIntOrNull()?.let { s ->
                                                quickDipDir = String.format(Locale.ROOT, "%03d", ((s % 360) + 360 + 90) % 360)
                                            }
                                        }
                                    },
                                    label = { Text("Strike (°)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = fsText),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = fsAccent)
                                )
                                OutlinedTextField(
                                    value = quickDip,
                                    onValueChange = { quickDip = it },
                                    label = { Text("Dip (°)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = fsText),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = fsAccent)
                                )
                                OutlinedTextField(
                                    value = quickDipDir,
                                    onValueChange = { quickDipDir = it },
                                    label = { Text("Dip Dir (°)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = fsText),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = fsAccent)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = quickNotes,
                            onValueChange = { quickNotes = it },
                            placeholder = { Text("Field notes, lithological unit, rock textures...", color = fsMuted) },
                            label = { Text("Field Notes") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = fsText),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = fsAccent)
                        )
                    }
                }

                Surface(color = fsCardBg, tonalElevation = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { isAddPointDialogVisible = false },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", color = fsText)
                        }
                        val activeProj = activeProject
                        if (activeProj != null) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.setManualCoordinates(pannedCenterLat, pannedCenterLon, resolvedCrosshairElev.first, currentAccuracy)
                                    viewModel.navigateTo(Screen.CreateStation(activeProj.id))
                                    viewModel.navigateToTab(MainTab.GeologicalMapping)
                                    isAddPointDialogVisible = false
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Full Form", fontWeight = FontWeight.Bold, color = fsAccent)
                            }
                            Button(
                                onClick = {
                                    val finalStationCode = quickStationCode.trim()
                                    if (finalStationCode.isBlank()) {
                                        Toast.makeText(context, "Enter a station code first", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    val strikeInt = if (quickObsType == "None") null else quickStrike.trim().toIntOrNull()?.let { ((it % 360) + 360) % 360 }
                                    val dipInt = if (quickObsType == "None") null else quickDip.trim().toIntOrNull()
                                    val dipDirInt = if (quickObsType == "None") null else quickDipDir.trim().toIntOrNull()?.let { ((it % 360) + 360) % 360 }
                                    if (quickObsType != "None" && dipInt != null && dipInt !in 0..90) {
                                        Toast.makeText(context, "Dip must be between 0° and 90°", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    val savedNotes = quickNotes
                                    viewModel.setManualCoordinates(pannedCenterLat, pannedCenterLon, resolvedCrosshairElev.first, currentAccuracy)
                                    if (quickObsType == "None") {
                                        viewModel.saveStation(activeProj.id, finalStationCode, quickStationPrefix) {
                                            quickNotes = ""
                                            isAddPointDialogVisible = false
                                            Toast.makeText(context, "Logged $finalStationCode successfully!", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        viewModel.saveStationWithObservation(
                                            projectId = activeProj.id,
                                            stationCode = finalStationCode,
                                            prefix = quickStationPrefix,
                                            obsType = if (quickObsType == "Fault") "Fault" else if (quickObsType == "Joint") "Joint" else "Structure",
                                            notes = savedNotes,
                                            photoPath = null,
                                            strike = strikeInt,
                                            dip = dipInt,
                                            dipDirection = dipDirInt,
                                            faultType = if (quickObsType == "Fault") "Fault Line/Dip Slip" else null,
                                            jointType = if (quickObsType == "Joint") "Joint Set" else null,
                                            structureType = if (quickObsType == "Foliation") "Foliation" else if (quickObsType == "Bedding") "Bedding" else null,
                                            onSaved = {
                                                quickNotes = ""
                                                isAddPointDialogVisible = false
                                                Toast.makeText(context, "Logged $finalStationCode with $quickObsType orientation!", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1.2f).heightIn(min = 48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = fsAccent, contentColor = fsBtnText)
                            ) {
                                Text("Quick Save", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------
    // FULL-SCREEN: SAVE RECORDED TRACK PATH
    // -------------------------------------------------------------
    if (showSaveDialog) {
        BackHandler { showSaveDialog = false }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = fsBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
            ) {
                Surface(color = fsCardBg, tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = { showSaveDialog = false }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close", tint = fsText)
                        }
                        Icon(Icons.Default.Route, contentDescription = null, tint = fsAccent)
                        Text(
                            text = "Save Recorded Track Path",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = fsText
                        )
                    }
                }
                HorizontalDivider(color = fsText.copy(alpha = 0.1f))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "The GPS field path was logged successfully. Specify a track name to save it to the database journal.",
                        fontSize = 13.sp,
                        color = fsMuted
                    )
                    Card(
                        colors = CardDefaults.cardColors(containerColor = fsCardBg),
                        border = BorderStroke(1.dp, fsAccent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Estimated Length: ${tempTrackLength.toInt()} meters", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fsAccent)
                            Text("Duration: ${tempTrackDuration / 60}m ${tempTrackDuration % 60}s", fontSize = 12.sp, color = fsText)
                            Text("Captured Track Points: $tempTrackPointCount positions", fontSize = 12.sp, color = fsMuted)
                        }
                    }
                    OutlinedTextField(
                        value = newTrackName,
                        onValueChange = { newTrackName = it },
                        label = { Text("Track Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = fsText),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = fsAccent)
                    )
                }

                Surface(color = fsCardBg, tonalElevation = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showSaveDialog = false },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", color = fsText)
                        }
                        Button(
                            onClick = {
                                val finalTrackName = newTrackName.trim().ifBlank { "Track_" + SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date()) }
                                viewModel.saveTrack(finalTrackName, tempTrackPointsJson, tempTrackLength, tempTrackDuration)
                                showSaveDialog = false
                                Toast.makeText(context, "Track logged successfully as $finalTrackName", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1.5f).heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = fsAccent, contentColor = fsBtnText)
                        ) {
                            Text("Save to Database", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------
    // FULL-SCREEN: EDIT TRACK & MAP STYLE
    // -------------------------------------------------------------
    val activeEditTrack = editTrackItem
    if (showEditDialog && activeEditTrack != null) {
        val targetTrack = activeEditTrack
        var editColorHex by remember(targetTrack.id) { mutableStateOf(targetTrack.colorHex) }
        var editStrokeWidth by remember(targetTrack.id) { mutableStateOf(targetTrack.strokeWidth.coerceIn(1f, 12f)) }
        val trackColorChoices = listOf(
            "#ff3d00" to Color(0xFFFF3D00),
            "#0d47a1" to Color(0xFF0D47A1),
            "#0284c7" to Color(0xFF0284C7),
            "#15803d" to Color(0xFF15803D),
            "#eab308" to Color(0xFFEAB308),
            "#e11d48" to Color(0xFFE11D48)
        )
        BackHandler { showEditDialog = false }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = fsBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
            ) {
                Surface(color = fsCardBg, tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = { showEditDialog = false }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close", tint = fsText)
                        }
                        Icon(Icons.Default.Edit, contentDescription = null, tint = fsAccent)
                        Text("Edit Track & Map Style", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = fsText)
                    }
                }
                HorizontalDivider(color = fsText.copy(alpha = 0.1f))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Card(colors = CardDefaults.cardColors(containerColor = fsCardBg)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Length: ${targetTrack.lengthMeters.toInt()} m", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fsAccent)
                            Text("Duration: ${targetTrack.durationSeconds / 60}m ${targetTrack.durationSeconds % 60}s", fontSize = 12.sp, color = fsMuted)
                        }
                    }

                    OutlinedTextField(
                        value = editTrackItemName,
                        onValueChange = { editTrackItemName = it },
                        label = { Text("Track Name") },
                        singleLine = true,
                        textStyle = TextStyle(color = fsText, fontSize = 14.sp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = fsAccent, unfocusedBorderColor = fsMuted),
                        modifier = Modifier.fillMaxWidth().testTag("edit_track_name_input")
                    )

                    Text("Track Color on Map", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fsText)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        trackColorChoices.forEach { (hex, swatch) ->
                            val isSel = editColorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(swatch, CircleShape)
                                    .border(
                                        width = if (isSel) 3.dp else 1.dp,
                                        color = if (isSel) fsText else Color.Gray.copy(alpha = 0.4f),
                                        shape = CircleShape
                                    )
                                    .clickable { editColorHex = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSel) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected color",
                                        tint = if (hex == "#eab308") Color.Black else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Stroke Width", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fsText)
                        Text("${String.format(Locale.US, "%.1f", editStrokeWidth)} px", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fsAccent)
                    }
                    Slider(
                        value = editStrokeWidth,
                        onValueChange = { editStrokeWidth = it },
                        valueRange = 1f..12f,
                        colors = SliderDefaults.colors(thumbColor = fsAccent, activeTrackColor = fsAccent)
                    )
                }

                Surface(color = fsCardBg, tonalElevation = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showEditDialog = false },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", color = fsText)
                        }
                        Button(
                            onClick = {
                                val finalName = editTrackItemName.trim().ifBlank { targetTrack.name }
                                viewModel.updateTrackStyling(targetTrack.id, finalName, editColorHex, editStrokeWidth)
                                showEditDialog = false
                                Toast.makeText(context, "Track name & styling saved!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = fsAccent, contentColor = fsBtnText),
                            modifier = Modifier.weight(1.5f).heightIn(min = 48.dp).testTag("save_track_style_btn")
                        ) {
                            Text("Save Changes", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------
    // FULL-SCREEN: TRACK SETTINGS & EXPORT
    // -------------------------------------------------------------
    val activeShareTrack = shareTrackTarget
    if (showFormatSelectDialog && activeShareTrack != null) {
        val track = activeShareTrack
        var editName by remember(track) { mutableStateOf(track.name) }
        var selectedColorHex by remember(track) { mutableStateOf(track.colorHex) }
        var selectedStrokeWidth by remember(track) { mutableStateOf(track.strokeWidth.coerceIn(1f, 12f)) }
        var selectedFormat by remember { mutableStateOf("GPX") }
        val colorChoices = listOf(
            "#ff3d00" to Color(0xFFFF3D00),
            "#0d47a1" to Color(0xFF0D47A1),
            "#0284c7" to Color(0xFF0284C7),
            "#15803d" to Color(0xFF15803D),
            "#eab308" to Color(0xFFEAB308),
            "#e11d48" to Color(0xFFE11D48)
        )
        BackHandler { showFormatSelectDialog = false }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = fsBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
            ) {
                Surface(color = fsCardBg, tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = { showFormatSelectDialog = false }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close", tint = fsText)
                        }
                        Icon(Icons.Default.SettingsInputAntenna, contentDescription = null, tint = fsAccent)
                        Text("Track Settings & Export", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = fsText)
                    }
                }
                HorizontalDivider(color = fsText.copy(alpha = 0.1f))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Card(colors = CardDefaults.cardColors(containerColor = fsCardBg)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Length: ${track.lengthMeters.toInt()} meters", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fsAccent)
                            Text("Duration: ${track.durationSeconds / 60}m ${track.durationSeconds % 60}s", fontSize = 12.sp, color = fsMuted)
                        }
                    }

                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Track Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = fsAccent, unfocusedBorderColor = fsMuted),
                        textStyle = TextStyle(fontSize = 14.sp, color = fsText),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Select Line Color on Map", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fsText)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        colorChoices.forEach { (hex, uiColor) ->
                            val isColorSelected = selectedColorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(uiColor, CircleShape)
                                    .border(
                                        width = if (isColorSelected) 3.dp else 1.dp,
                                        color = if (isColorSelected) fsText else Color.Gray.copy(alpha = 0.4f),
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColorHex = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isColorSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected color",
                                        tint = if (hex == "#eab308") Color.Black else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Line Thickness", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fsText)
                        Text("${String.format(Locale.US, "%.1f", selectedStrokeWidth)} px", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fsAccent)
                    }
                    Slider(
                        value = selectedStrokeWidth,
                        onValueChange = { selectedStrokeWidth = it },
                        valueRange = 1f..12f,
                        colors = SliderDefaults.colors(thumbColor = fsAccent, activeTrackColor = fsAccent)
                    )

                    OutlinedButton(
                        onClick = {
                            val finalName = editName.trim().ifBlank { track.name }
                            editName = finalName
                            viewModel.updateTrackStyling(track.id, finalName, selectedColorHex, selectedStrokeWidth)
                            Toast.makeText(context, "Track style changes saved to DB", Toast.LENGTH_SHORT).show()
                        },
                        border = BorderStroke(1.dp, fsAccent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Save Styling & Name", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = fsAccent)
                    }

                    HorizontalDivider(color = fsText.copy(alpha = 0.1f))

                    Text("Export Layout Format", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fsText)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("GPX", "KML", "KMZ", "GeoJSON", "TXT").forEach { format ->
                            val isFormatSelected = selectedFormat == format
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isFormatSelected) fsAccent else fsCardBg)
                                    .border(1.dp, if (isFormatSelected) fsAccent else fsText.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                    .clickable { selectedFormat = format },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = format,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFormatSelected) fsBtnText else fsText
                                )
                            }
                        }
                    }
                }

                Surface(color = fsCardBg, tonalElevation = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showFormatSelectDialog = false },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", color = fsText)
                        }
                        Button(
                            onClick = {
                                val parsedPoints = parsePointsJson(track.pointsJson)
                                if (parsedPoints.isEmpty()) {
                                    Toast.makeText(context, "No points in track to export", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                val safeBaseName = editName.trim().ifBlank { track.name }.replace(Regex("[^A-Za-z0-9._-]"), "_")
                                when (selectedFormat) {
                                    "GPX" -> shareFileWithApps(context, "$safeBaseName.gpx", "application/gpx+xml", generateGpxString(editName.trim().ifBlank { track.name }, parsedPoints))
                                    "KML" -> shareFileWithApps(context, "$safeBaseName.kml", "application/vnd.google-earth.kml+xml", generateKmlString(editName.trim().ifBlank { track.name }, parsedPoints))
                                    "KMZ" -> shareKmzFileWithApps(context, "$safeBaseName.kmz", generateKmlString(editName.trim().ifBlank { track.name }, parsedPoints))
                                    "GeoJSON" -> shareFileWithApps(context, "$safeBaseName.geojson", "application/geo+json", generateGeoJsonString(editName.trim().ifBlank { track.name }, parsedPoints))
                                    "TXT" -> shareFileWithApps(context, "$safeBaseName.txt", "text/plain", generateTxtString(editName.trim().ifBlank { track.name }, parsedPoints, track.lengthMeters, track.durationSeconds))
                                }
                                showFormatSelectDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = fsAccent, contentColor = fsBtnText),
                            modifier = Modifier.weight(1.5f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share & Export", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
    } // End Root Box
}
