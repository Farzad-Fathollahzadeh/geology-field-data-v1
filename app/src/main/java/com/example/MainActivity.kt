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
            val isFarsiMode by viewModel.isFarsiModeSetting.collectAsStateWithLifecycle()
            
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
                val layoutDirection = if (isFarsiMode) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides customDensity,
                    androidx.compose.ui.platform.LocalLayoutDirection provides layoutDirection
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
            icon = Icons.Default.CompareArrows, // Shear sliding arrows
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
    val isFarsiMode by viewModel.isFarsiModeSetting.collectAsStateWithLifecycle()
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
                context.startService(intent)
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
    var showExportDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showSplash by remember { mutableStateOf(true) }

    val requestedTab by viewModel.requestedTab.collectAsStateWithLifecycle()
    LaunchedEffect(requestedTab) {
        val target = requestedTab
        if (target != null) {
            activeTab = target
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
        // System Back Button Navigation System (active under Mapping tab only)
        BackHandler(enabled = activeTab == MainTab.GeologicalMapping && currentScreen != Screen.ProjectList) {
            when (currentScreen) {
                is Screen.CreateProject -> viewModel.navigateTo(Screen.ProjectList)
                is Screen.ProjectDashboard -> viewModel.navigateTo(Screen.ProjectList)
                is Screen.CreateStation -> viewModel.navigateTo(Screen.ProjectDashboard(activeProject?.id ?: 0))
                is Screen.StationDetail -> viewModel.navigateTo(Screen.ProjectDashboard(activeProject?.id ?: 0))
                is Screen.AddObservation -> viewModel.navigateTo(Screen.StationDetail(activeStation?.id ?: 0))
                else -> viewModel.navigateTo(Screen.ProjectList)
            }
        }

        val mappingTitle = when (val screen = currentScreen) {
            is Screen.ProjectList -> "Geological Mapping Projects"
            is Screen.CreateProject -> "Create New Project"
            is Screen.ProjectDashboard -> activeProject?.name ?: "Active Project"
            is Screen.CreateStation -> "Add Survey Station"
            is Screen.StationDetail -> activeStation?.stationCode ?: "Station Details"
            is Screen.AddObservation -> "Log Field Observation"
        }

        val topBarTitle = when (activeTab) {
            MainTab.Home -> "Dashboard"
            MainTab.GeologicalMapping -> mappingTitle
            MainTab.BoreholeLogging -> "Borehole Core Logging"
            MainTab.RockMechanics -> "Rock Geotechnical Mechanics"
            MainTab.Stereonet -> if (isFarsiMode) "تحلیل استریونت دوبعدی" else "2D Kinematic Stereonet Analyser"
            MainTab.Map -> "Spatial Navigation Map"
            MainTab.Tools -> "Geotech Field Tools"
        }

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
                                if (activeProject != null) {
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
                            if (activeTab == MainTab.Home) {
                                // Settings button in Home's top-left corner as requested
                                IconButton(
                                    onClick = { showSettingsDialog = true },
                                    modifier = Modifier
                                        .testTag("settings_button")
                                        .padding(start = 8.dp)
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "Software Settings",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else if (activeTab == MainTab.GeologicalMapping && currentScreen != Screen.ProjectList) {
                                IconButton(
                                    onClick = {
                                        when (currentScreen) {
                                            is Screen.CreateProject -> viewModel.navigateTo(Screen.ProjectList)
                                            is Screen.ProjectDashboard -> viewModel.navigateTo(Screen.ProjectList)
                                            is Screen.CreateStation -> viewModel.navigateTo(Screen.ProjectDashboard(activeProject?.id ?: 0))
                                            is Screen.StationDetail -> viewModel.navigateTo(Screen.ProjectDashboard(activeProject?.id ?: 0))
                                            is Screen.AddObservation -> viewModel.navigateTo(Screen.StationDetail(activeStation?.id ?: 0))
                                            else -> viewModel.navigateTo(Screen.ProjectList)
                                        }
                                    },
                                    modifier = Modifier
                                        .testTag("back_button")
                                        .padding(start = 8.dp, end = 4.dp)
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowBack,
                                        contentDescription = "Go Back",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        actions = {
                            if (activeTab != MainTab.Home) {
                                IconButton(
                                    onClick = { showSettingsDialog = true },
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
                                        onClick = { showExportDialog = true },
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
                NavigationBar {
                    NavigationBarItem(
                        selected = activeTab == MainTab.Home,
                        onClick = { activeTab = MainTab.Home },
                        label = { Text("Home", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Home dashboard") }
                    )
                    // Consolidated Field Campaigns Tab (Mapping, Borehole, Rock Mechanics)
                    val isCampSelected = activeTab == MainTab.GeologicalMapping || 
                                         activeTab == MainTab.BoreholeLogging || 
                                         activeTab == MainTab.RockMechanics ||
                                         activeTab == MainTab.Stereonet
                    NavigationBarItem(
                        selected = isCampSelected,
                        onClick = { 
                            if (!isCampSelected) {
                                activeTab = MainTab.GeologicalMapping // Default to mapping log
                            }
                        },
                        label = { Text("Geology", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.Assignment, contentDescription = "Geology tasks") }
                    )
                    NavigationBarItem(
                        selected = activeTab == MainTab.Map,
                        onClick = { activeTab = MainTab.Map },
                        label = { Text("Map", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.Map, contentDescription = "Interactive grid map") }
                    )
                    NavigationBarItem(
                        selected = activeTab == MainTab.Tools,
                        onClick = { activeTab = MainTab.Tools },
                        label = { Text("Tools", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.Build, contentDescription = "Field tools and contact links") }
                    )
                }
            },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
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
                                MainTab.GeologicalMapping to (if (isFarsiMode) "برداشت ساختار" else "Joint Mapping"),
                                MainTab.BoreholeLogging to (if (isFarsiMode) "مغزه حفاری" else "Borehole Core"),
                                MainTab.RockMechanics to (if (isFarsiMode) "مهندسی توده سنگ" else "Rock Mass"),
                                MainTab.Stereonet to (if (isFarsiMode) "استریونت ۲بعدی" else "2D Stereonet")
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
                            onNavigateToTab = { activeTab = it }
                        )
                    }
                    MainTab.BoreholeLogging -> {
                        com.example.ui.BoreholeLoggingContent(
                            viewModel = viewModel,
                            onNavigateToTab = { activeTab = it }
                        )
                    }
                    MainTab.RockMechanics -> {
                        com.example.ui.RockMechanicsContent(
                            viewModel = viewModel,
                            onNavigateToTab = { activeTab = it }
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
                                    var showSampleTourFromList by remember { mutableStateOf(false) }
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
                                        onOpenSampleTour = { showSampleTourFromList = true },
                                        onLoadSampleProject = {
                                            viewModel.loadOrCreateSampleProject(context, forceReload = false) { res ->
                                                if (res != null) {
                                                    viewModel.navigateTo(Screen.ProjectDashboard(res.projectId))
                                                }
                                            }
                                        }
                                    )
                                    if (showSampleTourFromList) {
                                        com.example.screens.SampleProjectTourDialog(
                                            viewModel = viewModel,
                                            context = context,
                                            isFarsiMode = isFarsiMode,
                                            onNavigateToTab = { activeTab = it },
                                            onDismiss = { showSampleTourFromList = false }
                                        )
                                    }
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
                                        isFarsiMode = isFarsiMode,
                                        onShowOnMap = {
                                            activeStation?.let { st -> viewModel.openStationOnMap(st) }
                                        }
                                    )
                                }
                                is Screen.AddObservation -> {
                                    AddObservationScreen(
                                        station = activeStation,
                                        onSave = { type, notes, details, sampleTaken, sample ->
                                            val stId = activeStation?.id ?: 0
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
                                            viewModel.navigateTo(Screen.StationDetail(activeStation?.id ?: 0))
                                        },
                                        coordSystemSetting = coordSystemSetting,
                                        customEpsg = customEpsgCode,
                                        picklists = activeProjectPicklists,
                                        isPicklistEnforced = isControlledPicklistEnforced,
                                        isFarsiMode = isFarsiMode
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

        if (showSettingsDialog) {
            AlertDialog(
                onDismissRequest = { showSettingsDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "GeoField Settings & Data Hub",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                text = {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text(
                                text = "Appearance Settings (Outdoor Optimized):",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(2.dp))
                        }

                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Theme Setting Selectors
                                    Text(if (isFarsiMode) "پوسته برنامه:" else "App Theme:", fontWeight = FontWeight.Bold, fontSize = 10.5.sp)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf(
                                            "Light" to (if (isFarsiMode) "☀️ روشن" else "☀️ Light"),
                                            "Dark" to (if (isFarsiMode) "🌙 تاریک" else "🌙 Dark"),
                                            "HighContrast" to (if (isFarsiMode) "🔆 صحرا" else "🔆 Sunlight"),
                                            "Silver" to (if (isFarsiMode) "🔘 نقره‌ای" else "🔘 Silver")
                                        ).forEach { (themeId, label) ->
                                            val isSelected = themeSetting == themeId
                                            Button(
                                                onClick = { viewModel.setThemeSetting(themeId) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                ),
                                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
                                                modifier = Modifier.weight(1f).height(30.dp),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(label, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))

                                    // Font Size Setting Selectors
                                    Text(if (isFarsiMode) "اندازه قلم:" else "Font Size:", fontWeight = FontWeight.Bold, fontSize = 10.5.sp)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf(
                                            "Standard" to (if (isFarsiMode) "استاندارد" else "Standard"),
                                            "Large" to (if (isFarsiMode) "بزرگ" else "Large"),
                                            "Huge" to (if (isFarsiMode) "خیلی بزرگ" else "Huge")
                                        ).forEach { (sizeId, label) ->
                                            val isSelected = fontSizeSetting == sizeId
                                            Button(
                                                onClick = { viewModel.setFontSizeSetting(sizeId) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                ),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                                modifier = Modifier.weight(1f).height(30.dp),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))

                                    // Coordinate System Selectors
                                    Text(
                                        text = if (isFarsiMode) "سیستم نمایش مختصات:" else "Display Coordinate System:",
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    // GPS Battery / Accuracy settings selector
                                    Text(
                                        text = if (isFarsiMode) "بهینه‌ساز باتری GPS / نرخ فواصل:" else "GPS Battery Save & Accuracy Mode:",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf(
                                            "BatterySaver" to (if (isFarsiMode) "🔋 مـوفر باتری" else "🔋 Saver"),
                                            "Balanced" to (if (isFarsiMode) "⚖️ مـتـعادل" else "⚖️ Balanced"),
                                            "UltraPrecise" to (if (isFarsiMode) "⚡ فوق‌دقیق" else "⚡ Precise")
                                        ).forEach { (modeId, label) ->
                                            val isSelected = gpsIntervalSetting == modeId
                                            Button(
                                                onClick = { viewModel.setGpsIntervalSetting(modeId, context) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                ),
                                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
                                                modifier = Modifier.weight(1f).height(30.dp),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(label, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Text(
                                        text = when (gpsIntervalSetting) {
                                            "BatterySaver" -> if (isFarsiMode) "عمر باتری حداکثر (بروزرسانی هر ۱۰ ثانیه). مناسب پیاده‌روی طولانی." else "Max Battery Life (10s updates). Perfect for long hikes."
                                            "UltraPrecise" -> if (isFarsiMode) "دقت فوق‌العاده بالا (بروزرسانی هر ۱ ثانیه). مصرف شدید باتری." else "High Accuracy (1s updates). Stronger battery draw."
                                            else -> if (isFarsiMode) "تعادل عالی (بروزرسانی هر ۲.۵ ثانیه با فیلتر فاصله). پیشنهادی." else "Optimal Balance (2.5s updates + distance filters). Recommended."
                                        },
                                        fontSize = 8.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))

                                    // Advanced GPS Accuracy & Smoothing Settings
                                    Text(
                                        text = if (isFarsiMode) "تنظیمات پیشرفته دقت و هموارسازی مسیر:" else "Advanced GPS Precision & Smoothing:",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    // Kalman Smoothing Switch
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isFarsiMode) "هموارسازی کالمن (کاهش نوسانات)" else "Kalman Filter Smoothing",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            )
                                            Text(
                                                text = if (isFarsiMode) "حذف جهش‌های ناگهانی و نویز موقعیت GPS" else "Removes jitter and smooths location tracking",
                                                fontSize = 8.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = isKalmanSmoothingEnabled,
                                            onCheckedChange = { viewModel.setKalmanSmoothingEnabled(it) },
                                            modifier = Modifier.scale(0.8f)
                                        )
                                    }

                                    // Accuracy Limit Slider
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (isFarsiMode) "حداکثر خطای مجاز سیگنال (دقت):" else "Max Signal Error Limit:",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${gpsAccuracyLimit.toInt()} m",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Slider(
                                            value = gpsAccuracyLimit,
                                            onValueChange = { viewModel.setGpsAccuracyLimit(it) },
                                            valueRange = 5f..50f,
                                            modifier = Modifier.height(24.dp)
                                        )
                                        Text(
                                            text = if (isFarsiMode) "نقاط با خطای بیشتر از این مقدار ذخیره نمی‌شوند" else "Coordinates with worse accuracy than this will be filtered out",
                                            fontSize = 7.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))

                                    // Min Displacement Slider
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (isFarsiMode) "حداقل فاصله جابجایی برای ثبت:" else "Min Displacement Filter:",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${String.format(Locale.US, "%.1f", gpsMinDisplacement)} m",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Slider(
                                            value = gpsMinDisplacement,
                                            onValueChange = { viewModel.setGpsMinDisplacement(it) },
                                            valueRange = 0.5f..10.0f,
                                            modifier = Modifier.height(24.dp)
                                        )
                                        Text(
                                            text = if (isFarsiMode) "جلوگیری از انباشت نویز موقعیت در حالت ایستاده" else "Prevents static GPS drift buildup when stationary",
                                            fontSize = 7.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    // Coordinate System Selectors
                                    Text(
                                        text = if (isFarsiMode) "سیستم نمایش مختصات:" else "Display Coordinate System:",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val coordOptions = listOf(
                                            "WGS84_DECIMAL" to (if (isFarsiMode) "WGS84" else "WGS84"),
                                            "UTM" to (if (isFarsiMode) "UTM" else "UTM"),
                                            "MGRS" to (if (isFarsiMode) "MGRS" else "MGRS"),
                                            "WEB_MERCATOR" to (if (isFarsiMode) "وب مرکاتور" else "Web Mercator"),
                                            "CUSTOM_EPSG" to (if (isFarsiMode) "EPSG سفارشی" else "Custom EPSG")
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
                                                    modifier = Modifier.size(32.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = label,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                        if (coordSystemSetting == "CUSTOM_EPSG") {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            OutlinedTextField(
                                                value = customEpsgCode,
                                                onValueChange = { viewModel.setCustomEpsgCode(it) },
                                                label = { Text(if (isFarsiMode) "کد EPSG" else "Custom EPSG Code") },
                                                placeholder = { Text("e.g. 32639") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Divider()
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Database Maintenance & Demo Seeder:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Load extensive exploratory and hypothetical demo data to test and master core logging drills, geological mappings, fault lines, and porphyry mineralization scenarios:",
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = {
                                            viewModel.seedDemoDataset(context)
                                            showSettingsDialog = false
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.fillMaxWidth().height(36.dp),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Seed Exploratory Demo Dataset", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }

                        item {
                            Divider()
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Export & Share Hub:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(2.dp))
                        }

                        if (projectList.isEmpty()) {
                            item {
                                Text("No projects found to export or share.", fontSize = 10.sp, color = Color.Gray)
                            }
                        } else {
                            items(projectList) { proj ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(text = proj.name, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        Text(text = "Last Saved: ${proj.date ?: ""}", fontSize = 9.sp, color = Color.Gray)

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            // Excel XLS
                                            Button(
                                                onClick = { viewModel.exportProjectData(context, proj.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F)),
                                                modifier = Modifier.weight(1f).height(28.dp),
                                                contentPadding = PaddingValues(horizontal = 2.dp),
                                                shape = RoundedCornerShape(3.dp)
                                            ) {
                                                Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(10.dp), tint = Color.White)
                                                Spacer(Modifier.width(2.dp))
                                                Text("Excel", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                            // PDF Report
                                            Button(
                                                onClick = { viewModel.exportPdfReport(context, proj.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                                                modifier = Modifier.weight(1f).height(28.dp),
                                                contentPadding = PaddingValues(horizontal = 2.dp),
                                                shape = RoundedCornerShape(3.dp)
                                            ) {
                                                Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(10.dp), tint = Color.White)
                                                Spacer(Modifier.width(2.dp))
                                                Text("PDF", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                            // CSV
                                            Button(
                                                onClick = { viewModel.exportCsv(context, proj.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100)),
                                                modifier = Modifier.weight(1f).height(28.dp),
                                                contentPadding = PaddingValues(horizontal = 2.dp),
                                                shape = RoundedCornerShape(3.dp)
                                            ) {
                                                Icon(Icons.Default.List, contentDescription = null, modifier = Modifier.size(10.dp), tint = Color.White)
                                                Spacer(Modifier.width(2.dp))
                                                Text("CSV", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                            // ZIP Package
                                            Button(
                                                onClick = { viewModel.exportProjectZip(context, proj.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                                                modifier = Modifier.weight(1f).height(28.dp),
                                                contentPadding = PaddingValues(horizontal = 2.dp),
                                                shape = RoundedCornerShape(3.dp)
                                            ) {
                                                Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(10.dp), tint = Color.White)
                                                Spacer(Modifier.width(2.dp))
                                                Text("ZIP", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            // KML GIS
                                            Button(
                                                onClick = { viewModel.exportKml(context, proj.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE91E63)),
                                                modifier = Modifier.weight(1f).height(28.dp),
                                                contentPadding = PaddingValues(horizontal = 2.dp),
                                                shape = RoundedCornerShape(3.dp)
                                            ) {
                                                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(10.dp), tint = Color.White)
                                                Spacer(Modifier.width(2.dp))
                                                Text("KML Map", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                            // KMZ GIS Pack
                                            Button(
                                                onClick = { viewModel.exportKmz(context, proj.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9C27B0)),
                                                modifier = Modifier.weight(1f).height(28.dp),
                                                contentPadding = PaddingValues(horizontal = 2.dp),
                                                shape = RoundedCornerShape(3.dp)
                                            ) {
                                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(10.dp), tint = Color.White)
                                                Spacer(Modifier.width(2.dp))
                                                Text("KMZ (Orients + Photos)", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            // AGS Engineering Geotechnical Format
                                            Button(
                                                onClick = { viewModel.exportProjectAgs(context, proj.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D47A1)),
                                                modifier = Modifier.weight(1f).height(28.dp),
                                                contentPadding = PaddingValues(horizontal = 2.dp),
                                                shape = RoundedCornerShape(3.dp)
                                            ) {
                                                Icon(Icons.Default.Schema, contentDescription = null, modifier = Modifier.size(10.dp), tint = Color.White)
                                                Spacer(Modifier.width(2.dp))
                                                Text("AGS v4 Format", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                            // Surpac/Leapfrog 3D modeling CSV zip
                                            Button(
                                                onClick = { viewModel.exportProjectSurpacCsv(context, proj.id) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7E57C2)),
                                                modifier = Modifier.weight(1f).height(28.dp),
                                                contentPadding = PaddingValues(horizontal = 2.dp),
                                                shape = RoundedCornerShape(3.dp)
                                            ) {
                                                Icon(Icons.Default.Dashboard, contentDescription = null, modifier = Modifier.size(10.dp), tint = Color.White)
                                                Spacer(Modifier.width(2.dp))
                                                Text("Leapfrog 3D CSV", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Divider()
                            Spacer(Modifier.height(2.dp))
                            Button(
                                onClick = {
                                    showSettingsDialog = false
                                    viewModel.loadOrCreateSampleProject(context, forceReload = true) { res ->
                                        if (res != null) {
                                            Toast.makeText(
                                                context,
                                                if (isFarsiMode) "پروژه نمونه کامل سونگون (۶ ایستگاه، گمانه، RMR و استریونت) بارگذاری شد!"
                                                else "Full Sungun Sample Project (6 stations, borehole, RMR, stereonet) loaded!",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                            ) {
                                Text(
                                    text = if (isFarsiMode) "بارگذاری مجدد پروژه نمونه کامل سونگون" else "Reload Full Sungun Sample Project",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        item {
                            Spacer(Modifier.height(2.dp))
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text("Project Sponsor & Developer: Farzad Fathollahzadeh", fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                    Text("GeoField Mine Observation Platform", fontSize = 9.sp)
                                    Text("Developed June 2026 (v3.2.0 • Offline GIS)", fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSettingsDialog = false }) {
                        Text("Close", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }


        if (showExportDialog) {
            val activeProjId = activeProject?.id
            if (activeProjId != null) {
                AlertDialog(
                    onDismissRequest = { showExportDialog = false },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Export Project Datasets",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(
                                text = "Choose the format to export your field data. All datasets are packaged offline and shared directly from internal storage.",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            
                            // Option 1: Excel Workbook
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showExportDialog = false
                                        viewModel.exportProjectData(context, activeProjId)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.TableChart,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Excel Workbook (.xlsx)",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Multi-sheet spreadsheet format with structural tables.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Option 2: Complete GIS ZIP Package
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showExportDialog = false
                                        viewModel.exportProjectZip(context, activeProjId)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Archive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Complete GIS ZIP Package",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Field-to-Office QGIS/ArcGIS bundle: GeoJSON, KML, relational CSV tables, annotated & raw photos, and QGIS import guide.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Option 3: KML GIS Map
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showExportDialog = false
                                        viewModel.exportKml(context, activeProjId)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Map,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "KML GIS Vector Map File",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Standard KML file with styled geological points categorized by lithology. Compatible with Google Earth and QGIS.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Option 4: KMZ Map Pack (With Photos)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showExportDialog = false
                                        viewModel.exportKmz(context, activeProjId)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoLibrary,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "KMZ Interactive Tour Map Package",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Rich KMZ archive containing complete styled database and embedded field/sample photos inside popup markers.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Option 5: AGS v4 Format
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showExportDialog = false
                                        viewModel.exportProjectAgs(context, activeProjId)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schema,
                                        contentDescription = null,
                                        tint = Color(0xFF0D47A1),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "AGS v4 Geotechnical Transfer (.ags)",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "International industry-standard format for transferring ground investigation / borehole and laboratory data.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Option 6: Leapfrog 3D Modeling Tables
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showExportDialog = false
                                        viewModel.exportProjectSurpacCsv(context, activeProjId)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Dashboard,
                                        contentDescription = null,
                                        tint = Color(0xFF7E57C2),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Leapfrog / Surpac 3D Import Tables (.zip)",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Generates perfectly formatted Collar and Interval CSV tables for rapid import into 3D modeling programs.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { showExportDialog = false }) {
                            Text("CLOSE", fontWeight = FontWeight.Bold)
                        }
                    },
                    shape = RoundedCornerShape(20.dp)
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
                    Icon(imageVector = Icons.Default.Send, contentDescription = "Telegram", modifier = Modifier.size(11.dp), tint = Color.White)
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
