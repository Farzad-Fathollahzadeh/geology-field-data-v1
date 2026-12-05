package com.example

import android.Manifest
import androidx.compose.ui.text.style.TextAlign
import android.widget.Toast
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.ToolsContent
import com.google.accompanist.permissions.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.viewinterop.AndroidView

// ----------------- AUTOCOMPLETE PRESETS GLOBAL CONSTANTS -----------------
val lithologySuggestions = listOf("Basalt", "Andesite", "Granite", "Tuff", "Diorite", "Limestone", "Schist", "Sandstone", "Shale", "Dacite", "Rhyolite", "Gabbro")
val textureSuggestions = listOf("Porphyritic", "Aphanitic", "Phaneritic", "Glassy", "Foliated", "Massive", "Granular", "Brecciated")
val colorSuggestions = listOf("Dark Gray", "Light Gray", "Earthy Brown", "Terracotta Red", "Pale Green", "Cream White", "Jet Black")
val alterationSuggestions = listOf("Argillic", "Phyllic", "Potassic", "Propylitic", "Silicification", "Sericitization", "Carbonatization")
val alterationMineralsSuggestions = listOf("Quartz", "Sericite", "Chlorite", "Calcite", "Pyrite", "Chalcopyrite", "Epidote", "Kaolinite")
val faultSuggestions = listOf("Normal Fault", "Reverse Fault", "Thrust Fault", "Strike-Slip - Dextral", "Strike-Slip - Sinistral", "Shear Zone")
val jointSuggestions = listOf("Systematic Joint Set", "Nonsystematic Fractures", "Columnar Jointing")
val veinSuggestions = listOf("Quartz-Veinlet", "Stockwork Veinlets", "Massive Quartz Vein", "Brecciated Vein")
val structureSuggestions = listOf("Bedding (S0)", "Foliation (S1)", "Cleavage", "Fold Axis")
val mineralizationSuggestions = listOf("Disseminated", "Massive Sulfide", "Stockwork", "Supergene Enrichment")

class MainActivity : ComponentActivity() {
    private val viewModel: GeologyViewModel by viewModels {
        val app = application as GeologyApplication
        GeologyViewModelFactory(app, app.dao)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeSetting by viewModel.themeSetting.collectAsStateWithLifecycle()
            val fontSizeSetting by viewModel.fontSizeSetting.collectAsStateWithLifecycle()
            
            MyApplicationTheme(themeSetting = themeSetting) {
                val currentDensity = androidx.compose.ui.platform.LocalDensity.current
                val scaleMultiplier = when (fontSizeSetting) {
                    "Large" -> 1.2f
                    "Huge" -> 1.4f
                    else -> 1.0f
                }
                val customDensity = remember(currentDensity, scaleMultiplier) {
                    androidx.compose.ui.unit.Density(
                        density = currentDensity.density,
                        fontScale = currentDensity.fontScale * scaleMultiplier
                    )
                }
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides customDensity,
                    androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
                ) {
                    val backgroundColor = MaterialTheme.colorScheme.background

                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("app_surface"),
                        color = backgroundColor
                    ) {
                        MainScreenContent(
                            viewModel = viewModel,
                            isDarkTheme = (themeSetting == "Dark"),
                            onToggleTheme = {
                                val nextStyle = when (themeSetting) {
                                    "Light" -> "HighContrast"
                                    "HighContrast" -> "Silver"
                                    "Silver" -> "Dark"
                                    else -> "Light"
                                }
                                viewModel.setThemeSetting(nextStyle)
                            }
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// GEOLOGY SECTION BRANDING REPRESENTATIONS
// ==========================================
data class GeologyTypeInfo(
    val name: String,
    val persianName: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val color: Color,
    val description: String
)

fun getGeologyTypeInfo(type: String): GeologyTypeInfo {
    return when (type.lowercase(Locale.ROOT).trim()) {
        "lithology" -> GeologyTypeInfo(
            name = "Lithology",
            persianName = "Lithology",
            icon = Icons.Default.Terrain,
            color = Color(0xFF8D6E63), // Clay/Slate Brown (Earthy rock)
            description = "Rock type, texture, color, and grain size details"
        )
        "alteration" -> GeologyTypeInfo(
            name = "Alteration",
            persianName = "Alteration",
            icon = Icons.Default.Waves, // Wavey alteration patterns
            color = Color(0xFFEF6C00), // Hydrothermal terracotta orange
            description = "Intensity, hydrothermal style, and associated minerals"
        )
        "fault" -> GeologyTypeInfo(
            name = "Fault",
            persianName = "Fault Structure",
            icon = Icons.AutoMirrored.Filled.CompareArrows, // Shear sliding arrows
            color = Color(0xFFD32F2F), // Tension fracture active red
            description = "Attitude (strike, dip), kinematics, slip, and zone width"
        )
        "joint" -> GeologyTypeInfo(
            name = "Joint",
            persianName = "Joint Set",
            icon = Icons.Default.GridOn, // Fracture joint grid pattern
            color = Color(0xFF455A64), // Basalt slate dark blue-grey
            description = "Spacing (cm), fracture type, and joint set attitude"
        )
        "vein" -> GeologyTypeInfo(
            name = "Vein",
            persianName = "Hydrothermal Vein",
            icon = Icons.Default.Bolt, // High-energy mineral veins
            color = Color(0xFFFFB300), // Quartz/Gold Vein Yellow
            description = "Mineral assemblages, width, and style of vein systems"
        )
        "structure" -> GeologyTypeInfo(
            name = "Structure",
            persianName = "Structural Bedding",
            icon = Icons.Default.Menu, // Planar layering horizontal lines
            color = Color(0xFF0D47A1), // Structural Cobalt Blue
            description = "Bedding structural attitude (strike, dip, cleavage)"
        )
        "mineralization" -> GeologyTypeInfo(
            name = "Mineralization",
            persianName = "Mineralization",
            icon = Icons.Default.Diamond, // Precious ore minerals
            color = Color(0xFFFF8F00), // Bronze/gold metallic kani
            description = "Visual ore minerals, style (disseminated/massive), and grade"
        )
        else -> GeologyTypeInfo(
            name = type,
            persianName = type,
            icon = Icons.Default.Layers,
            color = Color(0xFF78909C),
            description = "Geological field survey mapping observations"
        )
    }
}

// MainTab moved to ViewModel.kt (package com.example)

private fun getScreenDepth(screen: Screen): Int {
    return when (screen) {
        is Screen.ProjectList -> 0
        is Screen.CreateProject -> 1
        is Screen.ProjectDashboard -> 1
        is Screen.CreateStation -> 2
        is Screen.StationDetail -> 2
        is Screen.ProjectPicklists -> 2
        is Screen.ExportProject -> 2
        is Screen.AddObservation -> 3
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun MainScreenContent(
    viewModel: GeologyViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val stations by viewModel.activeProjectStations.collectAsStateWithLifecycle()
    val activeStation by viewModel.activeStation.collectAsStateWithLifecycle()
    val observations by viewModel.activeStationObservations.collectAsStateWithLifecycle()
    val projectList by viewModel.projects.collectAsStateWithLifecycle()
    val themeSetting by viewModel.themeSetting.collectAsStateWithLifecycle()
    val fontSizeSetting by viewModel.fontSizeSetting.collectAsStateWithLifecycle()
    val coordSystemSetting by viewModel.coordSystemSetting.collectAsStateWithLifecycle()
    val customEpsgCode by viewModel.customEpsgCode.collectAsStateWithLifecycle()
    val gpsIntervalSetting by viewModel.gpsIntervalSetting.collectAsStateWithLifecycle()
    val gpsAccuracyLimit by viewModel.gpsAccuracyLimit.collectAsStateWithLifecycle()
    val gpsMinDisplacement by viewModel.gpsMinDisplacement.collectAsStateWithLifecycle()
    val isKalmanSmoothingEnabled by viewModel.isKalmanSmoothingEnabled.collectAsStateWithLifecycle()

    val utmBackgroundCoord by UtmBackgroundService.utmString.collectAsStateWithLifecycle()

    val rootLocationPermissionsState = rememberMultiplePermissionsState(
        permissions = listOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        )
    )
    val isRootLocationPermitted = rootLocationPermissionsState.permissions.any { it.status.isGranted }

    LaunchedEffect(isRootLocationPermitted) {
        if (isRootLocationPermitted) {
            try {
                val intent = Intent(context, UtmBackgroundService::class.java)
                androidx.core.content.ContextCompat.startForegroundService(context, intent)
            } catch (t: Throwable) {
                t.printStackTrace()
            }
        }
    }

    // Global Stats flows
    val allStations by viewModel.allStations.collectAsStateWithLifecycle()
    val allObservationsByState by viewModel.allObservations.collectAsStateWithLifecycle()
    val allSamplesByState by viewModel.allSamples.collectAsStateWithLifecycle()
    val activeProjectPicklists by viewModel.activeProjectPicklists.collectAsStateWithLifecycle()
    val isControlledPicklistEnforced by viewModel.isControlledPicklistEnforced.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(MainTab.Home) }
    var previousTab by remember { mutableStateOf(MainTab.Home) }
    var activePhotoAnnotation by remember { mutableStateOf<com.example.ui.PhotoAnnotationSession?>(null) }
    var showSplash by remember { mutableStateOf(true) }

    fun openTab(target: MainTab) {
        if (activeTab != target) {
            if (target == MainTab.SampleTour || target == MainTab.Settings) {
                if (activeTab != MainTab.SampleTour && activeTab != MainTab.Settings) {
                    previousTab = activeTab
                }
            }
            activeTab = target
        }
    }

    val requestedTab by viewModel.requestedTab.collectAsStateWithLifecycle()
    LaunchedEffect(requestedTab) {
        val target = requestedTab
        if (target != null) {
            openTab(target)
            viewModel.consumeTabNavigationRequest()
        }
    }

    LaunchedEffect(Unit) {
        delay(450) // Crisp, lightning-fast boot sequence for optimal user response
        showSplash = false
    }

    if (showSplash) {
        GeoFieldSplashScreen()
    } else {
        // System Back Button Navigation System
        BackHandler(enabled = activeTab == MainTab.SampleTour || activeTab == MainTab.Settings) {
            activeTab = previousTab
        }
        BackHandler(enabled = activeTab == MainTab.GeologicalMapping && currentScreen != Screen.ProjectList) {
            when (val screen = currentScreen) {
                is Screen.CreateProject -> viewModel.navigateTo(Screen.ProjectList)
                is Screen.ProjectDashboard -> viewModel.navigateTo(Screen.ProjectList)
                is Screen.CreateStation -> viewModel.navigateTo(Screen.ProjectDashboard(activeProject?.id ?: screen.projectId))
                is Screen.StationDetail -> viewModel.navigateTo(Screen.ProjectDashboard(activeProject?.id ?: 0))
                is Screen.ProjectPicklists -> viewModel.navigateTo(Screen.ProjectDashboard(screen.projectId))
                is Screen.ExportProject -> viewModel.navigateTo(Screen.ProjectDashboard(screen.projectId))
                is Screen.AddObservation -> viewModel.navigateTo(Screen.StationDetail(activeStation?.id ?: screen.stationId))
                else -> viewModel.navigateTo(Screen.ProjectList)
            }
        }
        BackHandler(
            enabled = activeTab != MainTab.Home &&
                activeTab != MainTab.SampleTour &&
                activeTab != MainTab.Settings &&
                !(activeTab == MainTab.GeologicalMapping && currentScreen != Screen.ProjectList)
        ) {
            activeTab = MainTab.Home
        }

        val mappingTitle = when (currentScreen) {
            is Screen.ProjectList -> "Geological Mapping Projects"
            is Screen.CreateProject -> "Create New Project"
            is Screen.ProjectDashboard -> activeProject?.name ?: "Active Project"
            is Screen.CreateStation -> "Add Survey Station"
            is Screen.StationDetail -> activeStation?.stationCode ?: "Station Details"
            is Screen.ProjectPicklists -> "Controlled Picklists"
            is Screen.ExportProject -> "Export Project Datasets"
            is Screen.AddObservation -> "Log Field Observation"
        }

        val topBarTitle = when (activeTab) {
            MainTab.Home -> "Dashboard"
            MainTab.GeologicalMapping -> mappingTitle
            MainTab.BoreholeLogging -> "Borehole Core Logging"
            MainTab.RockMechanics -> "Rock Geotechnical Mechanics"
            MainTab.Stereonet -> "2D Kinematic Stereonet Analyser"
            MainTab.Map -> "Spatial Navigation Map"
            MainTab.Tools -> "Geotech Field Tools"
            MainTab.SampleTour -> "Sample Project Guide"
            MainTab.Settings -> "Settings & Data Hub"
        }

        CompositionLocalProvider(
            com.example.ui.LocalOpenPhotoAnnotator provides { session ->
                activePhotoAnnotation = session
            }
        ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp
            val isCampSelected = activeTab == MainTab.GeologicalMapping ||
                                 activeTab == MainTab.BoreholeLogging ||
                                 activeTab == MainTab.RockMechanics ||
                                 activeTab == MainTab.Stereonet

            Scaffold(
                topBar = {
                    Column {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(
                                        text = topBarTitle,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    if (activeProject != null && activeTab != MainTab.Settings) {
                                        Text(
                                            text = activeProject?.name ?: "",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            },
                            navigationIcon = {
                                if (activeTab == MainTab.SampleTour || activeTab == MainTab.Settings) {
                                    IconButton(
                                        onClick = { activeTab = previousTab },
                                        modifier = Modifier
                                            .testTag("back_button")
                                            .padding(start = 4.dp)
                                            .size(48.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(MaterialTheme.colorScheme.secondaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Go Back",
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                } else if (activeTab == MainTab.Home) {
                                    // Settings button in Home's top-left corner
                                    IconButton(
                                        onClick = { openTab(MainTab.Settings) },
                                        modifier = Modifier
                                            .testTag("settings_button")
                                            .padding(start = 4.dp)
                                            .size(48.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Settings,
                                                contentDescription = "Software Settings",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                } else if (activeTab == MainTab.GeologicalMapping && currentScreen != Screen.ProjectList) {
                                    IconButton(
                                        onClick = {
                                            when (val screen = currentScreen) {
                                                is Screen.CreateProject -> viewModel.navigateTo(Screen.ProjectList)
                                                is Screen.ProjectDashboard -> viewModel.navigateTo(Screen.ProjectList)
                                                is Screen.CreateStation -> viewModel.navigateTo(Screen.ProjectDashboard(activeProject?.id ?: screen.projectId))
                                                is Screen.StationDetail -> viewModel.navigateTo(Screen.ProjectDashboard(activeProject?.id ?: 0))
                                                is Screen.ProjectPicklists -> viewModel.navigateTo(Screen.ProjectDashboard(screen.projectId))
                                                is Screen.ExportProject -> viewModel.navigateTo(Screen.ProjectDashboard(screen.projectId))
                                                is Screen.AddObservation -> viewModel.navigateTo(Screen.StationDetail(activeStation?.id ?: screen.stationId))
                                                else -> viewModel.navigateTo(Screen.ProjectList)
                                            }
                                        },
                                        modifier = Modifier
                                            .testTag("back_button")
                                            .padding(start = 4.dp)
                                            .size(48.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(MaterialTheme.colorScheme.secondaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Go Back",
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            },
                            actions = {
                                if (activeTab != MainTab.SampleTour) {
                                    IconButton(
                                        onClick = { openTab(MainTab.SampleTour) },
                                        modifier = Modifier.testTag("topbar_sample_tour_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = "Sample Project Guide",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (activeTab != MainTab.Home && activeTab != MainTab.Settings) {
                                    IconButton(
                                        onClick = { openTab(MainTab.Settings) },
                                        modifier = Modifier.testTag("settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = "Settings"
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onToggleTheme,
                                    modifier = Modifier.testTag("theme_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = "Day/Night theme"
                                    )
                                }
                                if (activeTab == MainTab.GeologicalMapping && currentScreen is Screen.ProjectDashboard) {
                                    val activeProjId = activeProject?.id
                                    if (activeProjId != null) {
                                        IconButton(
                                            onClick = { viewModel.navigateTo(Screen.ExportProject(activeProjId)) },
                                            modifier = Modifier.testTag("export_button")
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = "Export GIS")
                                        }
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                titleContentColor = MaterialTheme.colorScheme.onBackground
                            )
                        )
                    }
                },
                bottomBar = {
                    if (!useNavigationRail && activeTab != MainTab.SampleTour && activeTab != MainTab.Settings) {
                        NavigationBar {
                            NavigationBarItem(
                                selected = activeTab == MainTab.Home,
                                onClick = { openTab(MainTab.Home) },
                                label = { Text("Home", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                icon = { Icon(Icons.Default.Home, contentDescription = "Home dashboard") }
                            )
                            NavigationBarItem(
                                selected = isCampSelected,
                                onClick = {
                                    if (!isCampSelected) {
                                        openTab(MainTab.GeologicalMapping)
                                    }
                                },
                                label = { Text("Geology", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                icon = { Icon(Icons.AutoMirrored.Filled.Assignment, contentDescription = "Geology tasks") }
                            )
                            NavigationBarItem(
                                selected = activeTab == MainTab.Map,
                                onClick = { openTab(MainTab.Map) },
                                label = { Text("Map", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                icon = { Icon(Icons.Default.Map, contentDescription = "Interactive grid map") }
                            )
                            NavigationBarItem(
                                selected = activeTab == MainTab.Tools,
                                onClick = { openTab(MainTab.Tools) },
                                label = { Text("Tools", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                icon = { Icon(Icons.Default.Build, contentDescription = "Field tools and contact links") }
                            )
                        }
                    }
                },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail && activeTab != MainTab.SampleTour && activeTab != MainTab.Settings) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Spacer(Modifier.height(8.dp))
                            NavigationRailItem(
                                selected = activeTab == MainTab.Home,
                                onClick = { openTab(MainTab.Home) },
                                label = { Text("Home", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                icon = { Icon(Icons.Default.Home, contentDescription = "Home dashboard") }
                            )
                            NavigationRailItem(
                                selected = isCampSelected,
                                onClick = {
                                    if (!isCampSelected) {
                                        openTab(MainTab.GeologicalMapping)
                                    }
                                },
                                label = { Text("Geology", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                icon = { Icon(Icons.AutoMirrored.Filled.Assignment, contentDescription = "Geology tasks") }
                            )
                            NavigationRailItem(
                                selected = activeTab == MainTab.Map,
                                onClick = { openTab(MainTab.Map) },
                                label = { Text("Map", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                icon = { Icon(Icons.Default.Map, contentDescription = "Interactive grid map") }
                            )
                            NavigationRailItem(
                                selected = activeTab == MainTab.Tools,
                                onClick = { openTab(MainTab.Tools) },
                                label = { Text("Tools", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                icon = { Icon(Icons.Default.Build, contentDescription = "Field tools and contact links") }
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                // Workspace Switcher Row: Only show at high-level (not in deep detail/creation forms)
                val isCampaign = activeTab == MainTab.GeologicalMapping || 
                                  activeTab == MainTab.BoreholeLogging || 
                                  activeTab == MainTab.RockMechanics ||
                                  activeTab == MainTab.Stereonet
                val isTopLevel = if (activeTab == MainTab.GeologicalMapping) {
                    currentScreen is Screen.ProjectList || currentScreen is Screen.ProjectDashboard
                } else {
                    true
                }

                if (isCampaign && isTopLevel) {
                    Surface(
                        tonalElevation = 4.dp,
                        shadowElevation = 2.dp,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                MainTab.GeologicalMapping to "Joint Mapping",
                                MainTab.BoreholeLogging to "Borehole Core",
                                MainTab.RockMechanics to "Rock Mass",
                                MainTab.Stereonet to "2D Stereonet"
                            ).forEach { (tab, label) ->
                                val isSelected = activeTab == tab
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                        .clickable { activeTab = tab }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                    MainTab.Home -> {
                        HomeDashboardContent(
                            projectsCount = projectList.size,
                            stationsCount = allStations.size,
                            observationsCount = allObservationsByState.size,
                            samplesCount = allSamplesByState.size,
                            allObservations = allObservationsByState,
                            viewModel = viewModel,
                            context = context,
                            onNavigateToTab = { openTab(it) }
                        )
                    }
                    MainTab.SampleTour -> {
                        com.example.screens.SampleProjectTourScreen(
                            viewModel = viewModel,
                            context = context,
                            onNavigateToTab = { openTab(it) },
                            onDismiss = { activeTab = previousTab }
                        )
                    }
                    MainTab.Settings -> {
                        com.example.screens.SettingsHubScreen(
                            viewModel = viewModel,
                            projectList = projectList,
                            context = context,
                            onNavigateToTab = { openTab(it) },
                            onBack = { activeTab = previousTab }
                        )
                    }
                    MainTab.BoreholeLogging -> {
                        com.example.ui.BoreholeLoggingContent(
                            viewModel = viewModel,
                            onNavigateToTab = { openTab(it) }
                        )
                    }
                    MainTab.RockMechanics -> {
                        com.example.ui.RockMechanicsContent(
                            viewModel = viewModel,
                            onNavigateToTab = { openTab(it) }
                        )
                    }
                    MainTab.Stereonet -> {
                        com.example.ui.StereonetScreen(viewModel)
                    }
                    MainTab.Map -> {
                        MapContent(viewModel)
                    }
                    MainTab.Tools -> {
                        ToolsContent(viewModel)
                    }
                    MainTab.GeologicalMapping -> {
                        AnimatedContent(
                            targetState = currentScreen,
                            transitionSpec = {
                                val initialDepth = getScreenDepth(initialState)
                                val targetDepth = getScreenDepth(targetState)
                                if (targetDepth >= initialDepth) {
                                    (slideInHorizontally { width -> width } + fadeIn()).togetherWith(
                                        slideOutHorizontally { width -> -width } + fadeOut()
                                    )
                                } else {
                                    (slideInHorizontally { width -> -width } + fadeIn()).togetherWith(
                                        slideOutHorizontally { width -> width } + fadeOut()
                                    )
                                }
                            },
                            label = "ScreenTransition"
                        ) { screen ->
                            when (screen) {
                                is Screen.ProjectList -> {
                                    ProjectListScreen(
                                        projects = projectList,
                                        onSelectProject = {
                                            viewModel.setActiveProject(it.id)
                                            viewModel.navigateTo(Screen.ProjectDashboard(it.id))
                                        },
                                        onCreateClick = {
                                            viewModel.navigateTo(Screen.CreateProject)
                                        },
                                        onDeleteClick = {
                                            viewModel.deleteProject(it)
                                        },
                                        onOpenSampleTour = { openTab(MainTab.SampleTour) },
                                        onLoadSampleProject = {
                                            viewModel.loadOrCreateSampleProject(context, forceReload = false) { res ->
                                                if (res != null) {
                                                    viewModel.navigateTo(Screen.ProjectDashboard(res.projectId))
                                                }
                                            }
                                        }
                                    )
                                }
                                is Screen.CreateProject -> {
                                    CreateProjectScreen(
                                        onSave = { name, desc, date, mode, zone ->
                                            viewModel.createProject(name, desc, date, mode, zone)
                                        },
                                        onCancel = {
                                            viewModel.navigateTo(Screen.ProjectList)
                                        }
                                    )
                                }
                                is Screen.ProjectDashboard -> {
                                    ProjectDashboardScreen(
                                        project = activeProject,
                                        stations = stations,
                                        viewModel = viewModel,
                                        onAddStationClick = {
                                            viewModel.navigateTo(Screen.CreateStation(activeProject?.id ?: 0))
                                        },
                                        onStationSelect = {
                                            viewModel.setActiveStation(it.id)
                                            viewModel.navigateTo(Screen.StationDetail(it.id))
                                        },
                                        onNavigateToTab = { activeTab = it },
                                        onShowStationOnMap = { st -> viewModel.openStationOnMap(st) },
                                        onShowProjectOnMap = {
                                            viewModel.openProjectOnMap(activeProject?.id ?: 0, stations)
                                        }
                                    )
                                }
                                is Screen.CreateStation -> {
                                    CreateStationScreen(
                                        viewModel = viewModel,
                                        projectId = screen.projectId,
                                        onSaved = { stationId ->
                                            viewModel.navigateTo(Screen.StationDetail(stationId))
                                        }
                                    )
                                }
                                is Screen.StationDetail -> {
                                    StationDetailScreen(
                                        station = activeStation,
                                        observations = observations,
                                        onUpdateObservation = {
                                            viewModel.updateObservation(it)
                                        },
                                        onAddObservationClick = {
                                            viewModel.navigateTo(Screen.AddObservation(activeStation?.id ?: 0))
                                        },
                                        onDeleteObservation = {
                                            viewModel.deleteObservation(it)
                                        },
                                        onUpdateStation = {
                                            viewModel.updateStation(it)
                                        },
                                        coordSystemSetting = coordSystemSetting,
                                        customEpsg = customEpsgCode,
                                        onShowOnMap = {
                                            activeStation?.let { st -> viewModel.openStationOnMap(st) }
                                        }
                                    )
                                }
                                is Screen.ProjectPicklists -> {
                                    com.example.ui.ProjectPicklistsScreen(
                                        projectId = screen.projectId,
                                        projectName = activeProject?.name ?: "",
                                        viewModel = viewModel,
                                        onBack = { viewModel.navigateTo(Screen.ProjectDashboard(screen.projectId)) }
                                    )
                                }
                                is Screen.ExportProject -> {
                                    com.example.screens.ExportProjectScreen(
                                        project = activeProject,
                                        viewModel = viewModel,
                                        context = context,
                                        onBack = { viewModel.navigateTo(Screen.ProjectDashboard(screen.projectId)) }
                                    )
                                }
                                is Screen.AddObservation -> {
                                    AddObservationScreen(
                                        station = activeStation,
                                        onSave = { type, notes, details, sampleTaken, sample ->
                                            val stId = activeStation?.id ?: screen.stationId
                                            viewModel.saveObservation(
                                                stationId = stId,
                                                obsType = type,
                                                notes = notes,
                                                photoPath = details["photoPath"] as? String,
                                                
                                                // Lithology
                                                lithType = details["lithologyType"] as? String,
                                                texture = details["texture"] as? String,
                                                color = details["color"] as? String,
                                                grainSize = details["grainSize"] as? String,
                                                lithAlteration = details["lithologyAlteration"] as? String,
                                                lithMineralization = details["lithologyMineralization"] as? String,

                                                // Alteration
                                                altType = details["alterationType"] as? String,
                                                altIntensity = details["alterationIntensity"] as? String,
                                                hostRock = details["alterationHostRock"] as? String,
                                                altAssociated = details["alterationMinerals"] as? String,

                                                // Fault / Structures
                                                faultType = details["faultType"] as? String,
                                                strike = details["strike"] as? Int,
                                                dip = details["dip"] as? Int,
                                                dipDirection = details["dipDirection"] as? Int,
                                                rake = details["rake"] as? Int,
                                                rakeDirection = details["rakeDirection"] as? String,
                                                movement = details["movement"] as? String,
                                                width = details["width"] as? Double,

                                                // Joint
                                                jointType = details["jointType"] as? String,
                                                jointSpacing = details["jointSpacing"] as? Double,

                                                // Vein
                                                veinType = details["veinType"] as? String,
                                                veinMineralogy = details["veinMineralogy"] as? String,

                                                // Structure
                                                structureType = details["structureType"] as? String,

                                                // Mineralization
                                                minStyle = details["minStyle"] as? String,
                                                minAssociatedMinerals = details["minAssociatedMinerals"] as? String,
                                                minGradeEstimate = details["minGradeEstimate"] as? String,

                                                // Linked Sample Taken
                                                sampleTaken = sampleTaken,
                                                sampleIdCode = sample?.get("sampleCode") ?: "",
                                                sampleType = sample?.get("sampleType") ?: "Hand specimen",
                                                sampleDesc = sample?.get("sampleDesc") ?: "",
                                                samplePhotoPath = sample?.get("samplePhoto") ?: ""
                                            ) {
                                                viewModel.navigateTo(Screen.StationDetail(stId))
                                            }
                                        },
                                        onCancel = {
                                            viewModel.navigateTo(Screen.StationDetail(activeStation?.id ?: screen.stationId))
                                        },
                                        coordSystemSetting = coordSystemSetting,
                                        customEpsg = customEpsgCode,
                                        picklists = activeProjectPicklists,
                                        isPicklistEnforced = isControlledPicklistEnforced
                                    )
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

        val currentPhotoSession = activePhotoAnnotation
        if (currentPhotoSession != null) {
            BackHandler {
                val onDismissCallback = currentPhotoSession.onDismiss
                activePhotoAnnotation = null
                onDismissCallback()
            }
            com.example.ui.OutcropPhotoAnnotatorScreen(
                photoPath = currentPhotoSession.photoPath,
                initialAzimuthDeg = currentPhotoSession.initialAzimuthDeg,
                onDismiss = {
                    val onDismissCallback = currentPhotoSession.onDismiss
                    activePhotoAnnotation = null
                    onDismissCallback()
                },
                onAnnotatedSaved = { savedPath ->
                    val onSavedCallback = currentPhotoSession.onAnnotatedSaved
                    activePhotoAnnotation = null
                    onSavedCallback(savedPath)
                }
            )
        }
        }
    }
}

@Composable
fun GeoFieldSplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Apple-styled minimal geo tool instrument badge
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.White)
                    .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.app_logo),
                    contentDescription = "GeoField Pro Logo",
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(20.dp)),
                    contentScale = ContentScale.Fit
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "GeoField",
                style = MaterialTheme.typography.titleLarge,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "GEOLOGICAL FIELD INSTRUMENT",
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Spacer(modifier = Modifier.height(40.dp))
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(24.dp)
            )
        }
        
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "OFFLINE-FIRST FIELD DATA LOGGER • v3.1.1",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp
            )
        }
    }
}

// ==========================================
// DEVELOPER SOCIAL & COMMUNITY PANEL PANEL
// ==========================================
@Composable
fun DeveloperSocialPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "GeoField / ",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "PROJECT GEOFIELD PRO COMMUNITY",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            Text(
                text = "Developer: Farzad Fathollazadeh (farzad-f)",
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                fontWeight = FontWeight.Medium
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Telegram button
                Button(
                    onClick = { openBrowserLink(context, "https://t.me/geofieldpro") },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0088CC),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "Telegram", modifier = Modifier.size(11.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Telegram", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                
                // GitHub button
                Button(
                    onClick = { openBrowserLink(context, "https://github.com/farzad-f") },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF24292E),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Language, contentDescription = "GitHub", modifier = Modifier.size(11.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("GitHub", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                
                // LinkedIn button
                Button(
                    onClick = { openBrowserLink(context, "https://www.linkedin.com/in/farzadff") },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0077B5),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Person, contentDescription = "LinkedIn", modifier = Modifier.size(11.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("LinkedIn", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
