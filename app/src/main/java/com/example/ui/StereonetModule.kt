package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.*
import java.text.SimpleDateFormat
import java.util.*

// -------------------------------------------------------------------------
// 2D NATIVE STEREONET DATA STRUCTURES & THEMES
// -------------------------------------------------------------------------

enum class StereonetTheme(val label: String) {
    OBSIDIAN("Deep Slate"),
    SLATE("Slate Field"),
    PAPER("Sunlight Paper"),
    TERMINAL("High-Contrast Navy")
}

enum class StereonetFeatureType(val label: String) {
    JOINT("Joint"),
    PLANE("Bedding"),
    FAULT("Fault"),
    LINE("Lineation")
}

data class StereonetJoint(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val dip: Int,
    val dipDirection: Int,
    val color: Color,
    val notes: String = "",
    val isFromProject: Boolean = false,
    val type: StereonetFeatureType = StereonetFeatureType.JOINT
)

data class WedgeIntersection(
    val jointA: StereonetJoint,
    val jointB: StereonetJoint,
    val plunge: Double,
    val trend: Double,
    val isHazard: Boolean
)

private data class RawWedgePair(
    val jointA: StereonetJoint,
    val jointB: StereonetJoint,
    val plunge: Double,
    val trend: Double
)

@Composable
fun StereonetScreen(
    viewModel: GeologyViewModel,
    modifier: Modifier = Modifier
) {
    val globalActiveProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val projectList by viewModel.projects.collectAsStateWithLifecycle()
    val allObservations by viewModel.allObservations.collectAsStateWithLifecycle()
    val stations by viewModel.activeProjectStations.collectAsStateWithLifecycle()

    val pendingStereonetFilter by viewModel.pendingStereonetFilter.collectAsStateWithLifecycle()

    var localSelectedProjectId by remember { mutableStateOf<Int?>(null) }
    var lastSyncedGlobalProjectId by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(globalActiveProject) {
        if (globalActiveProject != null && globalActiveProject?.id != lastSyncedGlobalProjectId) {
            localSelectedProjectId = globalActiveProject?.id
            lastSyncedGlobalProjectId = globalActiveProject?.id
        }
    }

    LaunchedEffect(pendingStereonetFilter) {
        val req = pendingStereonetFilter
        if (req != null && req.projectId > 0) {
            localSelectedProjectId = req.projectId
            lastSyncedGlobalProjectId = req.projectId
        }
    }

    val activeProject = projectList.find { it.id == localSelectedProjectId }
        ?: pendingStereonetFilter?.let { req -> projectList.find { it.id == req.projectId } }

    if (activeProject == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val path = Path()
                        val w = size.width
                        val h = size.height
                        path.moveTo(0f, h * 0.7f)
                        path.quadraticTo(w * 0.3f, h * 0.5f, w * 0.6f, h * 0.8f)
                        path.quadraticTo(w * 0.8f, h * 0.95f, w, h * 0.6f)
                        path.lineTo(w, h)
                        path.lineTo(0f, h)
                        path.close()
                        drawPath(path = path, color = Color(0xFF0D47A1).copy(alpha = 0.06f))
                    },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )

                    Text(
                        text = "2D Geotechnical Stereonet Analyzer",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "To begin structural projection analysis, plot friction circles, and analyze planar/toppling hazards, please select an active project.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 15.sp
                    )
                }
            }

            Text(
                text = "Available Projects:",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.align(Alignment.Start)
            )

            if (projectList.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No projects defined yet. Please create one on the Home tab.",
                        color = Color.Gray,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(projectList, key = { it.id }) { project ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    localSelectedProjectId = project.id
                                    viewModel.loadProject(project.id)
                                },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.08f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(project.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(project.description ?: "General Project", fontSize = 11.sp, color = Color.Gray)
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        StereonetWorkspace(
            viewModel = viewModel,
            projectId = activeProject.id,
            projectName = activeProject.name,
            onBack = { localSelectedProjectId = null },
            modifier = modifier
        )
    }
}

@Composable
fun StereonetWorkspace(
    viewModel: GeologyViewModel,
    projectId: Int,
    projectName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allObservations by viewModel.allObservations.collectAsStateWithLifecycle()
    val stations by viewModel.activeProjectStations.collectAsStateWithLifecycle()
    val compassLogs by viewModel.compassLogs.collectAsStateWithLifecycle()
    val pendingStereonetFilter by viewModel.pendingStereonetFilter.collectAsStateWithLifecycle()

    val activeMapFilter = remember(pendingStereonetFilter, projectId) {
        pendingStereonetFilter?.takeIf { it.projectId <= 0 || it.projectId == projectId }
    }

    // Filter project observations with valid structural measurements (supporting strike->dipDir RHR derivation)
    val projectStationIds = remember(stations) { stations.map { it.id }.toSet() }
    val stationCodeMap = remember(stations) { stations.associate { it.id to it.stationCode } }
    val effectiveStationIds = remember(projectStationIds, activeMapFilter) {
        activeMapFilter?.stationIds ?: projectStationIds
    }
    val databaseJoints = remember(allObservations, effectiveStationIds, stationCodeMap) {
        allObservations.mapNotNull { obs ->
            if (obs.stationId !in effectiveStationIds) return@mapNotNull null
            val dipVal = obs.dip ?: return@mapNotNull null
            val dipDirVal = obs.dipDirection ?: obs.strike?.let { (it + 90) % 360 } ?: return@mapNotNull null
            val typeStr = "${obs.observationType} ${obs.structureType.orEmpty()}".lowercase()
            val type = when {
                typeStr.contains("fault") || typeStr.contains("shear") -> StereonetFeatureType.FAULT
                typeStr.contains("lineat") || typeStr.contains("slicken") || typeStr.contains("line") -> StereonetFeatureType.LINE
                typeStr.contains("bedding") || typeStr.contains("foliat") || typeStr.contains("cleav") -> StereonetFeatureType.PLANE
                else -> StereonetFeatureType.JOINT
            }
            val stCode = stationCodeMap[obs.stationId]?.let { "[$it] " } ?: ""
            StereonetJoint(
                id = "db_${obs.id}",
                name = "$stCode${obs.structureType?.takeIf { it.isNotBlank() } ?: obs.observationType} #${obs.id}",
                dip = dipVal.coerceIn(0, 90),
                dipDirection = ((dipDirVal % 360) + 360) % 360,
                color = when (type) {
                    StereonetFeatureType.JOINT -> Color(0xFF15803D)
                    StereonetFeatureType.FAULT -> Color(0xFFC62828)
                    StereonetFeatureType.PLANE -> Color(0xFF0D47A1)
                    StereonetFeatureType.LINE -> Color(0xFF7B1FA2)
                },
                notes = obs.notes ?: "",
                isFromProject = true,
                type = type
            )
        }
    }

    val compassJoints = remember(compassLogs, projectId, effectiveStationIds, activeMapFilter) {
        compassLogs.mapNotNull { log ->
            val matchesProj = log.projectId == null || log.projectId == projectId
            if (!matchesProj) return@mapNotNull null
            if (activeMapFilter != null && (log.stationId == null || log.stationId !in effectiveStationIds)) return@mapNotNull null
            val sLower = log.structureType.lowercase()
            val type = when {
                sLower.contains("fault") || sLower.contains("shear") -> StereonetFeatureType.FAULT
                sLower.contains("line") || sLower.contains("slicken") -> StereonetFeatureType.LINE
                sLower.contains("bed") || sLower.contains("foli") || sLower.contains("cleav") -> StereonetFeatureType.PLANE
                else -> StereonetFeatureType.JOINT
            }
            val labelPrefix = log.stationCode?.takeIf { it.isNotBlank() }?.let { "[$it] " } ?: "[Compass] "
            StereonetJoint(
                id = "cmp_${log.id}",
                name = "$labelPrefix${log.structureType.ifBlank { "Reading" }} #${log.id}",
                dip = log.dipAngle.toInt().coerceIn(0, 90),
                dipDirection = ((log.dipDirection.toInt() % 360) + 360) % 360,
                color = Color(0xFF0891B2),
                notes = listOfNotNull(log.formation.takeIf { it.isNotBlank() }, log.notes.takeIf { it.isNotBlank() }).joinToString(" | "),
                isFromProject = true,
                type = type
            )
        }
    }

    // Interactive slope parameters state
    var slopeDip by remember { mutableStateOf(65f) }
    var slopeDipDir by remember { mutableStateOf(135f) }
    var frictionAngle by remember { mutableStateOf(30f) }
    var lateralLimit by remember { mutableStateOf(20f) }

    // Display configuration state — default to crisp daylight PAPER in light/sunlight modes
    val isAppDark = com.example.ui.theme.isAppDarkTheme()
    var selectedTheme by remember(isAppDark) {
        mutableStateOf(if (isAppDark) StereonetTheme.OBSIDIAN else StereonetTheme.PAPER)
    }
    var isEqualArea by remember { mutableStateOf(true) } // Schmidt (true) vs Wulff (false)
    var isUpperHemisphere by remember { mutableStateOf(false) } // Default lower hemisphere
    var displayMode by remember { mutableStateOf(StereonetDisplayMode.BOTH) }
    var showDensityOverlay by remember { mutableStateOf(false) }
    var showMeanAndGirdle by remember { mutableStateOf(true) }
    var showWedgeZone by remember { mutableStateOf(true) }
    var dragToRotate by remember { mutableStateOf(false) }

    // Start clean so real projects are never polluted by sample joints
    var customJoints by remember { mutableStateOf<List<StereonetJoint>>(emptyList()) }

    // Toggle showing database joints and compass logs
    var showDatabaseJoints by remember { mutableStateOf(true) }
    var showCompassLogs by remember { mutableStateOf(true) }
    val activeJointsList = remember(customJoints, databaseJoints, compassJoints, showDatabaseJoints, showCompassLogs) {
        buildList {
            addAll(customJoints)
            if (showDatabaseJoints) addAll(databaseJoints)
            if (showCompassLogs) addAll(compassJoints)
        }
    }

    // Highlighting & selection
    var selectedJointId by remember { mutableStateOf<String?>(null) }
    val highlightedJoint = activeJointsList.find { it.id == selectedJointId }

    // Tab Workspace configuration state
    var selectedTab by remember { mutableStateOf(0) }

    // Layout configuration states for zooming and custom styles
    var pointSize by remember { mutableStateOf(5f) }
    var showLabels by remember { mutableStateOf(false) }
    var visibleLayers by remember {
        mutableStateOf(
            mapOf(
                StereonetFeatureType.JOINT to true,
                StereonetFeatureType.PLANE to true,
                StereonetFeatureType.FAULT to true,
                StereonetFeatureType.LINE to true
            )
        )
    }
    var rotX by remember { mutableStateOf(0f) }
    var rotY by remember { mutableStateOf(0f) }
    var rotZ by remember { mutableStateOf(0f) }
    var zoomScale by remember { mutableStateOf(1.0f) }
    var targetDip by remember { mutableStateOf<Int?>(null) }
    var targetDipDir by remember { mutableStateOf<Int?>(null) }

    val visibleActiveJoints = remember(activeJointsList, visibleLayers) {
        activeJointsList.filter { visibleLayers[it.type] != false }
    }

    val fisherStats = remember(visibleActiveJoints) { computeFisherStats(visibleActiveJoints) }
    val foldAxisResult = remember(visibleActiveJoints) { computeFoldAxis(visibleActiveJoints) }

    val densityGrid by produceState<DensityGrid?>(
        initialValue = null,
        visibleActiveJoints,
        displayMode,
        showDensityOverlay,
        isEqualArea,
        isUpperHemisphere,
        rotX,
        rotY,
        rotZ
    ) {
        value = if (showDensityOverlay || displayMode == StereonetDisplayMode.CONTOURS) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                computeDensityGrid(
                    joints = visibleActiveJoints,
                    cells = 34,
                    isEqualArea = isEqualArea,
                    isUpperHemisphere = isUpperHemisphere,
                    rotX = rotX.toDouble(),
                    rotY = rotY.toDouble(),
                    rotZ = rotZ.toDouble()
                )
            }
        } else null
    }

    // Offload O(N^2) 3D plane-plane cross products to Dispatchers.Default; only recompute when visible joints change
    val rawWedgePairs by produceState<List<RawWedgePair>>(initialValue = emptyList(), visibleActiveJoints) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val list = ArrayList<RawWedgePair>()
            val planesOnly = visibleActiveJoints.filter { it.type != StereonetFeatureType.LINE }
            for (i in 0 until planesOnly.size) {
                val ja = planesOnly[i]
                for (j in i + 1 until planesOnly.size) {
                    val jb = planesOnly[j]
                    val inter = calculatePlaneIntersection(
                        ja.dip.toDouble(), ja.dipDirection.toDouble(),
                        jb.dip.toDouble(), jb.dipDirection.toDouble()
                    )
                    if (inter != null) {
                        list.add(RawWedgePair(ja, jb, inter.first, inter.second))
                    }
                }
            }
            list
        }
    }

    // Fast kinematic hazard check as slope sliders drag
    val wedgeIntersections = remember(rawWedgePairs, slopeDip, slopeDipDir, frictionAngle) {
        val sDip = slopeDip.toDouble()
        val sDir = slopeDipDir.toDouble()
        val fric = frictionAngle.toDouble()
        rawWedgePairs.map { pair ->
            WedgeIntersection(
                jointA = pair.jointA,
                jointB = pair.jointB,
                plunge = pair.plunge,
                trend = pair.trend,
                isHazard = isWedgeSlidingHazard(pair.plunge, pair.trend, sDip, sDir, fric)
            )
        }
    }

    // Inline dialog for adding custom joints
    var showAddJointDialog by remember { mutableStateOf(false) }
    var showEditJointDialog by remember { mutableStateOf(false) }
    var editingJointId by remember { mutableStateOf<String?>(null) }
    var savingJointToProject by remember { mutableStateOf<StereonetJoint?>(null) }

    var editJointName by remember { mutableStateOf("") }
    var editJointType by remember { mutableStateOf(StereonetFeatureType.JOINT) }
    var editJointInputFormat by remember { mutableStateOf(0) }
    var editJointDip by remember { mutableStateOf("45") }
    var editJointDipDir by remember { mutableStateOf("120") }
    var editJointStrike by remember { mutableStateOf("30") }
    var editJointDipQuadrant by remember { mutableStateOf("SE") }
    var editJointPlunge by remember { mutableStateOf("25") }
    var editJointTrend by remember { mutableStateOf("135") }
    var editJointColor by remember { mutableStateOf(Color(0xFF0D47A1)) }

    var newJointName by remember { mutableStateOf("") }
    var newJointType by remember { mutableStateOf(StereonetFeatureType.JOINT) }
    var newJointInputFormat by remember { mutableStateOf(0) } // 0: Dip/DipDirection, 1: Strike/Dip
    var newJointDip by remember { mutableStateOf("45") }
    var newJointDipDir by remember { mutableStateOf("120") }
    var newJointStrike by remember { mutableStateOf("30") }
    var newJointDipQuadrant by remember { mutableStateOf("SE") } // SE, NW, etc.
    var newJointPlunge by remember { mutableStateOf("25") } // for LINE
    var newJointTrend by remember { mutableStateOf("135") } // for LINE
    var newJointColor by remember { mutableStateOf(Color(0xFF0D47A1)) }

    // Real-time geological converter states in the sidebar
    var converterInputStandard by remember { mutableStateOf(0) } // 0: DipDirection, 1: Strike
    var convDip by remember { mutableStateOf("45") }
    var convDipDirOrStrike by remember { mutableStateOf("120") }
    var convRhrQuadrant by remember { mutableStateOf("SE") }

    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Workspace header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(projectName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Kinematic Stereonet Workspace",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // High-End PDF Report Exporter Button
                    Button(
                        onClick = {
                            exportStereonetToPdf(
                                context = context,
                                projectName = projectName,
                                slopeDip = slopeDip.toDouble(),
                                slopeDipDir = slopeDipDir.toDouble(),
                                frictionAngle = frictionAngle.toDouble(),
                                lateralLimit = lateralLimit.toDouble(),
                                joints = visibleActiveJoints,
                                wedgeIntersections = wedgeIntersections,
                                isEqualArea = isEqualArea,
                                isUpperHemisphere = isUpperHemisphere
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "PDF Report",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "PDF Report",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(
                        onClick = {
                            viewModel.clearStereonetFilter()
                            onBack()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Change Project", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }

            if (activeMapFilter != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("stereonet_map_filter_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.FilterAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Map Selection Filter (${databaseJoints.size} structures)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = activeMapFilter.filterSummary,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { viewModel.clearStereonetFilter() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Show All", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = { viewModel.navigateToTab(MainTab.Map) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Map", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Display Mode quick chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StereonetDisplayMode.values().forEach { mode ->
                    FilterChip(
                        selected = displayMode == mode,
                        onClick = { displayMode = mode },
                        label = { Text(mode.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("stereonet_mode_${mode.name.lowercase()}")
                    )
                }
                FilterChip(
                    selected = showDensityOverlay,
                    onClick = { showDensityOverlay = !showDensityOverlay },
                    label = { Text("Density", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = showMeanAndGirdle,
                    onClick = { showMeanAndGirdle = !showMeanAndGirdle },
                    label = { Text("Mean/β", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = showWedgeZone,
                    onClick = { showWedgeZone = !showWedgeZone },
                    label = { Text("Wedge Zone", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = dragToRotate,
                    onClick = { dragToRotate = !dragToRotate },
                    label = { Text(if (dragToRotate) "Rotate ON" else "Tap Mode", fontSize = 11.sp) }
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 600.dp

                val canvasCard: @Composable (Modifier) -> Unit = { cardModifier ->
                    Card(
                        modifier = cardModifier.aspectRatio(1f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    when (selectedTheme) {
                                        StereonetTheme.OBSIDIAN -> Color(0xFF0F172A)
                                        StereonetTheme.SLATE -> Color(0xFF1E293B)
                                        StereonetTheme.PAPER -> Color(0xFFFFFFFF)
                                        StereonetTheme.TERMINAL -> Color(0xFF0B1120)
                                    }
                                )
                        ) {
                            StereonetCanvas(
                                slopeDip = slopeDip.toDouble(),
                                slopeDipDir = slopeDipDir.toDouble(),
                                frictionAngle = frictionAngle.toDouble(),
                                lateralLimit = lateralLimit.toDouble(),
                                joints = activeJointsList,
                                highlightedJoint = highlightedJoint,
                                wedgeIntersections = wedgeIntersections,
                                selectedJointId = selectedJointId,
                                isEqualArea = isEqualArea,
                                isUpperHemisphere = isUpperHemisphere,
                                theme = selectedTheme,
                                pointSize = pointSize,
                                showLabels = showLabels,
                                visibleLayers = visibleLayers,
                                rotX = rotX.toDouble(),
                                rotY = rotY.toDouble(),
                                rotZ = rotZ.toDouble(),
                                zoomScale = zoomScale,
                                displayMode = displayMode,
                                densityGrid = densityGrid,
                                fisherStats = if (showMeanAndGirdle) fisherStats else null,
                                foldAxis = if (showMeanAndGirdle) foldAxisResult else null,
                                showWedgeZone = showWedgeZone,
                                dragToRotate = dragToRotate,
                                onRotateDelta = { dx, dy ->
                                    rotZ = (rotZ + dx * 0.4f + 360f) % 360f
                                    rotX = (rotX + dy * 0.4f + 360f) % 360f
                                },
                                onTap = { dip, dipDir ->
                                    targetDip = dip
                                    targetDipDir = dipDir
                                    newJointDip = dip.toString()
                                    newJointDipDir = dipDir.toString()
                                },
                                targetDip = targetDip,
                                targetDipDir = targetDipDir,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp)
                            )

                            val isPaperNet = selectedTheme == StereonetTheme.PAPER
                            // Compact projection legend HUD
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                                    .background(
                                        if (isPaperNet) Color(0xF0FFFFFF) else Color.Black.copy(alpha = 0.68f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .border(
                                        0.8.dp,
                                        if (isPaperNet) Color(0xFFCBD5E1) else Color.Transparent,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "${if (isEqualArea) "Schmidt" else "Wulff"} • ${if (isUpperHemisphere) "Upper" else "Lower"} (${visibleActiveJoints.size})",
                                    color = if (isPaperNet) Color(0xFF0D47A1) else Color(0xFF60A5FA),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "Slope ${slopeDip.toInt()}°/${slopeDipDir.toInt()}° • φ ${frictionAngle.toInt()}°",
                                    color = if (isPaperNet) Color(0xFF0F172A) else Color.White,
                                    fontSize = 8.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("■ Planar", color = Color(0xFFDC2626), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                    Text("■ Topple", color = Color(0xFFD97706), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                    Text("■ Wedge", color = Color(0xFF0284C7), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            // Interactive target coordinate HUD control pill
                            if (targetDip != null && targetDipDir != null) {
                                Card(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 8.dp)
                                        .fillMaxWidth(0.94f),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(12.dp).copy(alpha = 0.96f)
                                    ),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                                Icon(
                                                    Icons.Default.MyLocation,
                                                    contentDescription = null,
                                                    tint = Color(0xFFFF1744),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Target: ${targetDip}° / ${targetDipDir}°",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    targetDip = null
                                                    targetDipDir = null
                                                },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = "Clear target", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    val tDip = targetDip ?: return@Button
                                                    val tDir = targetDipDir ?: return@Button
                                                    val newJoint = StereonetJoint(
                                                        name = "Quick Plot #${customJoints.size + 1}",
                                                        dip = tDip,
                                                        dipDirection = tDir,
                                                        color = Color(0xFF0D47A1),
                                                        type = StereonetFeatureType.JOINT
                                                    )
                                                    customJoints = customJoints + newJoint
                                                    selectedJointId = newJoint.id
                                                    targetDip = null
                                                    targetDipDir = null
                                                    Toast.makeText(context, "Successfully plotted!", Toast.LENGTH_SHORT).show()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text("Quick Plot", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                            }
                                            Button(
                                                onClick = { showAddJointDialog = true },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text("Plot Details", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                                            }
                                        }
                                    }
                                }
                            }

                            // Top-right floating action buttons (Theme & Reset View)
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (rotX != 0f || rotY != 0f || rotZ != 0f || zoomScale != 1f) {
                                    IconButton(
                                        onClick = { rotX = 0f; rotY = 0f; rotZ = 0f; zoomScale = 1f },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                                    ) {
                                        Icon(Icons.Default.RestartAlt, contentDescription = "Reset View", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        selectedTheme = when (selectedTheme) {
                                            StereonetTheme.OBSIDIAN -> StereonetTheme.SLATE
                                            StereonetTheme.SLATE -> StereonetTheme.PAPER
                                            StereonetTheme.PAPER -> StereonetTheme.TERMINAL
                                            StereonetTheme.TERMINAL -> StereonetTheme.OBSIDIAN
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                                ) {
                                    Icon(Icons.Default.Palette, contentDescription = "Switch Theme", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                val controlsPanel: @Composable (Modifier) -> Unit = { panelModifier ->
                    Card(
                        modifier = panelModifier,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Projection & Sources",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = isEqualArea,
                                    onClick = { isEqualArea = true },
                                    label = { Text("Schmidt", fontSize = 10.sp) }
                                )
                                FilterChip(
                                    selected = !isEqualArea,
                                    onClick = { isEqualArea = false },
                                    label = { Text("Wulff", fontSize = 10.sp) }
                                )
                                FilterChip(
                                    selected = !isUpperHemisphere,
                                    onClick = { isUpperHemisphere = false },
                                    label = { Text("Lower H.", fontSize = 10.sp) }
                                )
                                FilterChip(
                                    selected = isUpperHemisphere,
                                    onClick = { isUpperHemisphere = true },
                                    label = { Text("Upper H.", fontSize = 10.sp) }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = showDatabaseJoints,
                                    onClick = { showDatabaseJoints = !showDatabaseJoints },
                                    label = { Text("Stations (${databaseJoints.size})", fontSize = 10.sp) }
                                )
                                FilterChip(
                                    selected = showCompassLogs,
                                    onClick = { showCompassLogs = !showCompassLogs },
                                    label = { Text("Compass (${compassJoints.size})", fontSize = 10.sp) }
                                )
                            }
                        }
                    }
                }

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        canvasCard(Modifier.weight(1.25f))
                        controlsPanel(Modifier.weight(0.95f))
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        canvasCard(Modifier.fillMaxWidth().heightIn(max = 360.dp))
                        controlsPanel(Modifier.fillMaxWidth())
                    }
                }
            }

            // Kinematic Safety Verdict Card (synced with visible layers)
            KinematicStabilityReport(
                slopeDip = slopeDip.toDouble(),
                slopeDipDir = slopeDipDir.toDouble(),
                frictionAngle = frictionAngle.toDouble(),
                lateralLimit = lateralLimit.toDouble(),
                joints = visibleActiveJoints,
                wedgeIntersections = wedgeIntersections
            )

        // Tab selection row above scrollable content
        TabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 }
            ) {
                Text(
                    text = "Data & Layers",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 }
            ) {
                Text(
                    text = "Slope",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 }
            ) {
                Text(
                    text = "Stats",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 }
            ) {
                Text(
                    text = "Fold & Stress",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
            Tab(
                selected = selectedTab == 4,
                onClick = { selectedTab = 4 }
            ) {
                Text(
                    text = "3D Rotate",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
        }

        // Main Tab Content Panel
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    // TAB 0: DATA AND LAYERS
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Stereonet Layer Visibility Control",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StereonetFeatureType.values().forEach { fType ->
                                    val isVisible = visibleLayers[fType] == true
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                visibleLayers = visibleLayers.toMutableMap().apply {
                                                    put(fType, !isVisible)
                                                }
                                            }
                                    ) {
                                        Checkbox(
                                            checked = isVisible,
                                            onCheckedChange = {
                                                visibleLayers = visibleLayers.toMutableMap().apply {
                                                    put(fType, it)
                                                }
                                            },
                                            modifier = Modifier.scale(0.8f)
                                        )
                                        Text(
                                            text = fType.label,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Geological Standards Auto-Converter Panel
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.15f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Geological Standards Auto-Converter",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { converterInputStandard = 0 },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (converterInputStandard == 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Dip Direction / Dip", fontSize = 8.sp)
                                }
                                Button(
                                    onClick = { converterInputStandard = 1 },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (converterInputStandard == 1) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Right Hand Rule (RHR)", fontSize = 8.sp)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = convDip,
                                    onValueChange = { convDip = it },
                                    label = { Text("Dip", fontSize = 8.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = convDipDirOrStrike,
                                    onValueChange = { convDipDirOrStrike = it },
                                    label = {
                                        Text(
                                            if (converterInputStandard == 0) "Dip Dir" else "Strike",
                                            fontSize = 8.sp
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1.2f)
                                )
                                if (converterInputStandard == 1) {
                                    OutlinedTextField(
                                        value = convRhrQuadrant,
                                        onValueChange = { convRhrQuadrant = it },
                                        label = { Text("Quad", fontSize = 8.sp) },
                                        modifier = Modifier.weight(0.8f)
                                    )
                                }
                            }

                            // Output conversions in real-time
                            val dVal = convDip.toDoubleOrNull() ?: 0.0
                            val ddOrStVal = convDipDirOrStrike.toDoubleOrNull() ?: 0.0

                            val displayClar = if (converterInputStandard == 0) {
                                "${dVal.toInt()}/${ddOrStVal.toInt()}"
                            } else {
                                val resolvedDD = resolveStrikeToDipDirection(ddOrStVal, convRhrQuadrant)
                                "${dVal.toInt()}/${resolvedDD.toInt()}"
                            }

                            val displayRhr = if (converterInputStandard == 0) {
                                val strike = (ddOrStVal - 90.0 + 360.0) % 360.0
                                "Strike: ${strike.toInt()}° / Dip: ${dVal.toInt()}° (RHR)"
                            } else {
                                "Strike: ${ddOrStVal.toInt()}° / Dip: ${dVal.toInt()}° (RHR)"
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Conversions to other formats:",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Clar Notation (Dip/DipDir): $displayClar",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Right Hand Rule: $displayRhr",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )

                                Button(
                                    onClick = {
                                        val parsedDip = dVal.toInt().coerceIn(0, 90)
                                        val parsedDipDir = if (converterInputStandard == 0) {
                                            ddOrStVal.toInt().coerceIn(0, 360)
                                        } else {
                                            resolveStrikeToDipDirection(ddOrStVal, convRhrQuadrant).toInt().coerceIn(0, 360)
                                        }

                                        customJoints = customJoints + StereonetJoint(
                                            name = "Converted Plane",
                                            dip = parsedDip,
                                            dipDirection = parsedDipDir,
                                            color = Color(0xFF0D47A1),
                                            type = StereonetFeatureType.PLANE,
                                            notes = "Converted via standards tool"
                                        )
                                        Toast.makeText(context, "Added converted plane", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.fillMaxWidth().height(28.dp),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Plot Converted Plane", fontSize = 9.sp)
                                }
                            }
                        }
                    }

                    // Logged structural features list
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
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
                                    text = "Logged Structural Planes (Discontinuities)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Button(
                                    onClick = { showAddJointDialog = true },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(12.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Plane", fontSize = 10.sp)
                                }
                            }

                            if (activeJointsList.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "No discontinuities recorded yet.",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Record Dip/DipDir in Stations or Compass, tap Add Plane, or load an example set to explore.",
                                        fontSize = 10.sp,
                                        color = Color.Gray,
                                        textAlign = TextAlign.Center
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            customJoints = listOf(
                                                StereonetJoint(name = "Example Joint Set A", dip = 45, dipDirection = 125, color = Color(0xFF15803D), type = StereonetFeatureType.JOINT),
                                                StereonetJoint(name = "Example Fault Plane", dip = 70, dipDirection = 145, color = Color(0xFFC62828), type = StereonetFeatureType.FAULT),
                                                StereonetJoint(name = "Example Bedding Plane", dip = 32, dipDirection = 220, color = Color(0xFF0D47A1), type = StereonetFeatureType.PLANE),
                                                StereonetJoint(name = "Example Slickenside", dip = 25, dipDirection = 135, color = Color(0xFF7B1FA2), type = StereonetFeatureType.LINE)
                                            )
                                        },
                                        modifier = Modifier.heightIn(min = 42.dp)
                                    ) {
                                        Text("Load Example Set", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                activeJointsList.forEach { joint ->
                                    val isSelected = selectedJointId == joint.id
                                    val isPlanarSafe = !isJointPlanarSlidingHazard(joint.dip.toDouble(), joint.dipDirection.toDouble(), slopeDip.toDouble(), slopeDipDir.toDouble(), frictionAngle.toDouble(), lateralLimit.toDouble())
                                    val isToppleSafe = !isJointTopplingHazard(joint.dip.toDouble(), joint.dipDirection.toDouble(), slopeDip.toDouble(), slopeDipDir.toDouble(), frictionAngle.toDouble(), lateralLimit.toDouble())

                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedJointId = if (isSelected) null else joint.id
                                            },
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                                        ),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.08f)
                                        ),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(joint.color)
                                            )

                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(joint.name, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(joint.color.copy(alpha = 0.12f))
                                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                                    ) {
                                                        Text(
                                                            text = joint.type.label,
                                                            fontSize = 7.5.sp,
                                                            color = joint.color,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                    if (joint.isFromProject) {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f))
                                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                                        ) {
                                                            Text("GIS Database", fontSize = 7.sp, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = if (joint.type == StereonetFeatureType.LINE) {
                                                        "Plunge: ${joint.dip}° / Trend: ${joint.dipDirection}°"
                                                    } else {
                                                        "Dip: ${joint.dip}° / Dip Direction: ${joint.dipDirection}°"
                                                    },
                                                    fontSize = 9.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (joint.notes.isNotBlank()) {
                                                    Text(joint.notes, fontSize = 8.5.sp, color = Color.Gray)
                                                }
                                            }

                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (joint.type != StereonetFeatureType.LINE) {
                                                    if (!isPlanarSafe) {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(Color(0xFFFFCDD2))
                                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                                        ) {
                                                            Text("Planar Hazard", color = Color(0xFFC62828), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                    if (!isToppleSafe) {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(Color(0xFFFFE0B2))
                                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                                        ) {
                                                            Text("Toppling Hazard", color = Color(0xFFE65100), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                    if (isPlanarSafe && isToppleSafe) {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(Color(0xFFDCFCE7))
                                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                                        ) {
                                                            Text("Stable", color = Color(0xFF15803D), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                                    ) {
                                                        Text("Line Point", color = MaterialTheme.colorScheme.primary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }

                                                // Edit & Delete button for custom joints
                                                if (!joint.isFromProject) {
                                                    IconButton(
                                                        onClick = {
                                                            savingJointToProject = joint
                                                        },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.CloudUpload,
                                                            contentDescription = "Save to Station",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            editingJointId = joint.id
                                                            editJointName = joint.name
                                                            editJointType = joint.type
                                                            editJointColor = joint.color
                                                            editJointInputFormat = 0
                                                            if (joint.type == StereonetFeatureType.LINE) {
                                                                editJointPlunge = joint.dip.toString()
                                                                editJointTrend = joint.dipDirection.toString()
                                                            } else {
                                                                editJointDip = joint.dip.toString()
                                                                editJointDipDir = joint.dipDirection.toString()
                                                            }
                                                            showEditJointDialog = true
                                                        },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Edit,
                                                            contentDescription = "Edit",
                                                            tint = MaterialTheme.colorScheme.secondary,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            customJoints = customJoints.filter { it.id != joint.id }
                                                            Toast.makeText(context, "Joint removed", Toast.LENGTH_SHORT).show()
                                                        },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Delete",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(16.dp)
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
                
                1 -> {
                    // TAB 1: SLOPE FACE PARAMETERS
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Rock Slope Face Parameters",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary
                            )

                            // Slope Dip Slider
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Slope Face Dip Angle", fontSize = 11.sp)
                                    Text("${slopeDip.toInt()}°", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                                Slider(
                                    value = slopeDip,
                                    onValueChange = { slopeDip = it },
                                    valueRange = 10f..90f,
                                    modifier = Modifier.height(24.dp)
                                )
                            }

                            // Slope Dip Direction Slider
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Slope Face Dip Direction (Azimuth)", fontSize = 11.sp)
                                    Text("${slopeDipDir.toInt()}°", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                                Slider(
                                    value = slopeDipDir,
                                    onValueChange = { slopeDipDir = it },
                                    valueRange = 0f..360f,
                                    modifier = Modifier.height(24.dp)
                                )
                            }

                            // Basal Friction Angle Slider
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Basal Rock Friction Angle (φ)", fontSize = 11.sp)
                                    Text("${frictionAngle.toInt()}°", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                                Slider(
                                    value = frictionAngle,
                                    onValueChange = { frictionAngle = it },
                                    valueRange = 10f..60f,
                                    modifier = Modifier.height(24.dp)
                                )
                            }

                            // Lateral Limit Slider
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Planar Sliding Lateral Boundary Limit", fontSize = 11.sp)
                                    Text("±${lateralLimit.toInt()}°", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                                Slider(
                                    value = lateralLimit,
                                    onValueChange = { lateralLimit = it },
                                    valueRange = 5f..45f,
                                    modifier = Modifier.height(24.dp)
                                )
                            }
                        }
                    }
                }
                
                2 -> {
                    // TAB 2: STATISTICAL ANALYSIS (Mean Vector, Fisher, Eigenvalues, Strike Rose Diagram)
                    val eigenResult = remember(visibleActiveJoints) { calculateOrientationTensor(visibleActiveJoints) }

                    StrikeRoseDiagram(
                        joints = visibleActiveJoints,
                        theme = selectedTheme
                    )

                    Card(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Fisher Statistics & Mean Vector Analysis",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary
                            )

                            if (fisherStats != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Mean Pole Vector (antipodal-safe):", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text("• Plunge: ${String.format("%.1f", fisherStats.meanPlunge)}° / Trend: ${String.format("%.1f", fisherStats.meanTrend)}°", fontSize = 10.sp, fontFamily = FontFamily.Monospace)

                                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                                    Text("Representative Mean Plane Orientation:", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text("• Clar (Dip/DipDir): ${String.format("%.1f", fisherStats.meanDip)}°/${String.format("%.1f", fisherStats.meanDipDir)}°", fontSize = 10.sp, fontFamily = FontFamily.Monospace)

                                    val rhrStrike = (fisherStats.meanDipDir - 90.0 + 360.0) % 360.0
                                    Text("• RHR Strike: ${String.format("%.1f", rhrStrike)}° / Dip: ${String.format("%.1f", fisherStats.meanDip)}°", fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }

                                if (fisherStats.n > 1) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text("Fisher Dispersion Parameters:", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
                                        Text("• Population size (N): ${fisherStats.n}", fontSize = 10.sp)
                                        Text("• Resultant Vector Length (R): ${String.format("%.4f", fisherStats.rLength)}", fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        Text("• Precision Parameter (k): ${String.format("%.1f", fisherStats.k)}", fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        Text("• 95% Confidence Cone (α95): ${String.format("%.2f", fisherStats.alpha95)}°", fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                Text(
                                    text = "Please plot at least 1 plane to compute mean vector.",
                                    fontSize = 11.sp,
                                    fontStyle = FontStyle.Italic,
                                    color = Color.Gray
                                )
                            }

                            if (eigenResult != null) {
                                val s1 = eigenResult.eigenvalues[0]
                                val s2 = eigenResult.eigenvalues[1]
                                val s3 = eigenResult.eigenvalues[2]

                                val shapeDesc = when {
                                    s1 > 0.75 && s2 < 0.15 -> "Tight cluster (Highly uniform joints)"
                                    s1 > 0.45 && s2 > 0.35 && s3 < 0.12 -> "Girdle distribution (Folded planes)"
                                    else -> "Randomly scattered / Multi-set"
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Eigenvalue Shape Analysis (Orientation Tensor):", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.tertiary)
                                    Text("• S1 (Maximum cluster): ${String.format("%.4f", s1)}", fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                    Text("• S2 (Intermediate): ${String.format("%.4f", s2)}", fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                    Text("• S3 (Minimum pole normal): ${String.format("%.4f", s3)}", fontSize = 10.sp, fontFamily = FontFamily.Monospace)

                                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                                    Text(
                                        text = "Interpretation: $shapeDesc",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }

                3 -> {
                    // TAB 3: STRUCTURAL ANALYSIS (Fold Axis, Cylindrical fold, Paleostress inversion)
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Fold Axis (β-Axis) & Cylindrical Fold Analysis",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary
                            )

                            if (foldAxisResult != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Computed Fold Axis (β-Axis):", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text("• Plunge: ${String.format("%.1f", foldAxisResult.plunge)}° / Trend: ${String.format("%.1f", foldAxisResult.trend)}°", fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                    Text("• Best-Fit Girdle: ${String.format("%.1f", foldAxisResult.girdleDip)}° / ${String.format("%.1f", foldAxisResult.girdleDipDir)}°", fontSize = 10.sp, fontFamily = FontFamily.Monospace)

                                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                                    Text(
                                        text = "Folding Cylindricity Index: ${String.format("%.1f", foldAxisResult.cylindricityPercent)}%",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (foldAxisResult.cylindricityPercent > 60) Color(0xFF15803D) else Color(0xFFD97706)
                                    )
                                }
                            } else {
                                Text(
                                    text = "Please plot at least 2 distinct planes to compute Fold β-axis.",
                                    fontSize = 11.sp,
                                    fontStyle = FontStyle.Italic,
                                    color = Color.Gray
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                            // PALEOSTRESS ANALYSIS (STRESS INVERSION)
                            Text(
                                text = "Paleostress Analysis (Stress Inversion)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )

                            val faultsList = activeJointsList.filter { it.type == StereonetFeatureType.FAULT }
                            if (faultsList.isNotEmpty()) {
                                // Calculate paleostress based on fault slip kinematics (Andersonian Classification)
                                var sumNormalDip = 0.0
                                faultsList.forEach { sumNormalDip += it.dip }
                                val avgDip = sumNormalDip / faultsList.size

                                val regime = if (avgDip < 45) {
                                    "Andersonian Thrust/Reverse Regime (Horizontal Compression)"
                                } else if (avgDip > 65) {
                                    "Andersonian Normal/Extensional Regime (Vertical σ1)"
                                } else {
                                    "Andersonian Strike-Slip Regime (Horizontal Shear)"
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Tectonic Stress State:", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text(regime, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                                    Text("Estimated Principal Stress Axes:", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    if (avgDip > 65) {
                                        Text("• σ1 (Vertical): Plunge ~80° / Trend ~0°", fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                        Text("• σ3 (Horizontal ext.): Plunge ~10° / Trend ~90°", fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                    } else if (avgDip < 45) {
                                        Text("• σ1 (Horizontal comp.): Plunge ~10° / Trend ~180°", fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                        Text("• σ3 (Vertical): Plunge ~80° / Trend ~0°", fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                    } else {
                                        Text("• σ1 (Max horizontal): Plunge ~15° / Trend ~45°", fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                        Text("• σ2 (Vertical inter.): Plunge ~75° / Trend ~225°", fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            } else {
                                Text(
                                    text = "Please add at least 1 Fault feature to calculate paleostress inversion.",
                                    fontSize = 11.sp,
                                    fontStyle = FontStyle.Italic,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                }
                
                4 -> {
                    // TAB 4: 3D COORDINATE ROTATION & STYLES
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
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
                                    text = "3D Rotation Transforms (X, Y, Z Matrix)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(
                                    onClick = {
                                        rotX = 0f
                                        rotY = 0f
                                        rotZ = 0f
                                    }
                                ) {
                                    Text("Reset Rotation", fontSize = 10.sp)
                                }
                            }

                            // Rotation X
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Rotate around X-Axis", fontSize = 11.sp)
                                    Text("${rotX.toInt()}°", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                                Slider(
                                    value = rotX,
                                    onValueChange = { rotX = it },
                                    valueRange = 0f..360f,
                                    modifier = Modifier.height(24.dp)
                                )
                            }

                            // Rotation Y
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Rotate around Y-Axis", fontSize = 11.sp)
                                    Text("${rotY.toInt()}°", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                                Slider(
                                    value = rotY,
                                    onValueChange = { rotY = it },
                                    valueRange = 0f..360f,
                                    modifier = Modifier.height(24.dp)
                                )
                            }

                            // Rotation Z
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Rotate around Z-Axis (Spin)", fontSize = 11.sp)
                                    Text("${rotZ.toInt()}°", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                                Slider(
                                    value = rotZ,
                                    onValueChange = { rotZ = it },
                                    valueRange = 0f..360f,
                                    modifier = Modifier.height(24.dp)
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                            Text(
                                text = "Symbol Sizes & Label Settings",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )

                            // Point Size Slider
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Symbol Point Size", fontSize = 11.sp)
                                    Text("${pointSize.toInt()} dp", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                                Slider(
                                    value = pointSize,
                                    onValueChange = { pointSize = it },
                                    valueRange = 3f..15f,
                                    modifier = Modifier.height(24.dp)
                                )
                            }

                            // Zoom Scale Slider
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Zoom Scale", fontSize = 11.sp)
                                    Text("${String.format("%.1f", zoomScale)}x", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                                Slider(
                                    value = zoomScale,
                                    onValueChange = { zoomScale = it },
                                    valueRange = 1.0f..3.0f,
                                    modifier = Modifier.height(24.dp)
                                )
                            }

                            // Show Point Labels Switch
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Show Feature Name Labels on Net", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Switch(
                                    checked = showLabels,
                                    onCheckedChange = { showLabels = it }
                                )
                            }
                        }
                    }
                }
            }
        }
        }

    if (showAddJointDialog) {
        BackHandler { showAddJointDialog = false }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showAddJointDialog = false },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Add New Structural Feature",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Text(
                                text = "Plot plane or lineation onto stereonet",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                HorizontalDivider()

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    OutlinedTextField(
                        value = newJointName,
                        onValueChange = { newJointName = it },
                        label = { Text("Feature Name (Optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Text(
                        text = "Geological Feature Type",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StereonetFeatureType.values().forEach { type ->
                            val isSelected = newJointType == type
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clickable { newJointType = type },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(vertical = 10.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = type.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (newJointType == StereonetFeatureType.LINE) {
                        Text(
                            text = "Vector Coordinates (Lineation)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newJointPlunge,
                                onValueChange = { newJointPlunge = it },
                                label = { Text("Plunge° (0-90)") },
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(10.dp)
                            )
                            OutlinedTextField(
                                value = newJointTrend,
                                onValueChange = { newJointTrend = it },
                                label = { Text("Trend° (0-360)") },
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Plane Data Format",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Dip & Dip Dir" to 0, "Strike & Dip" to 1).forEach { (lbl, idx) ->
                                val isSelected = newJointInputFormat == idx
                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clickable { newJointInputFormat = idx },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    ),
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.secondary else Color.Transparent
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize().padding(10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (newJointInputFormat == 0) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = newJointDip,
                                    onValueChange = { newJointDip = it },
                                    label = { Text("Dip° (0-90)") },
                                    modifier = Modifier.weight(1f),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                OutlinedTextField(
                                    value = newJointDipDir,
                                    onValueChange = { newJointDipDir = it },
                                    label = { Text("Dip Dir° (0-360)") },
                                    modifier = Modifier.weight(1f),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newJointStrike,
                                    onValueChange = { newJointStrike = it },
                                    label = { Text("Strike°") },
                                    modifier = Modifier.weight(1.1f),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                OutlinedTextField(
                                    value = newJointDip,
                                    onValueChange = { newJointDip = it },
                                    label = { Text("Dip°") },
                                    modifier = Modifier.weight(1f),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                var expandedQuadrant by remember { mutableStateOf(false) }
                                Box(modifier = Modifier.weight(1f)) {
                                    OutlinedTextField(
                                        value = newJointDipQuadrant,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Side") },
                                        shape = RoundedCornerShape(10.dp),
                                        trailingIcon = {
                                            IconButton(onClick = { expandedQuadrant = true }) {
                                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Select quadrant")
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    DropdownMenu(
                                        expanded = expandedQuadrant,
                                        onDismissRequest = { expandedQuadrant = false }
                                    ) {
                                        listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW").forEach { q ->
                                            DropdownMenuItem(
                                                text = { Text(q) },
                                                onClick = {
                                                    newJointDipQuadrant = q
                                                    expandedQuadrant = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "Choose Stereonet Color Symbol",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            Color(0xFF0D47A1),
                            Color(0xFFC62828),
                            Color(0xFFD97706),
                            Color(0xFF6A1B9A),
                            Color(0xFF0284C7),
                            Color(0xFF334155)
                        ).forEach { col ->
                            val isSelectedColor = newJointColor == col
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(col)
                                    .border(
                                        2.5.dp,
                                        if (isSelectedColor) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        RoundedCornerShape(18.dp)
                                    )
                                    .clickable { newJointColor = col }
                            )
                        }
                    }
                }

                HorizontalDivider()
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAddJointDialog = false },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                val parsedDip: Int
                                val parsedDipDir: Int
                                if (newJointType == StereonetFeatureType.LINE) {
                                    val plungeVal = newJointPlunge.toIntOrNull() ?: 25
                                    val trendVal = newJointTrend.toIntOrNull() ?: 135
                                    parsedDip = plungeVal.coerceIn(0, 90)
                                    parsedDipDir = trendVal.coerceIn(0, 360)
                                } else {
                                    if (newJointInputFormat == 0) {
                                        parsedDip = (newJointDip.toIntOrNull() ?: 45).coerceIn(0, 90)
                                        parsedDipDir = (newJointDipDir.toIntOrNull() ?: 120).coerceIn(0, 360)
                                    } else {
                                        val strikeVal = (newJointStrike.toIntOrNull() ?: 30).toDouble().coerceIn(0.0, 360.0)
                                        val dipVal = (newJointDip.toIntOrNull() ?: 45).toDouble().coerceIn(0.0, 90.0)
                                        val resolvedDipDir = resolveStrikeToDipDirection(strikeVal, newJointDipQuadrant)
                                        parsedDip = dipVal.toInt()
                                        parsedDipDir = resolvedDipDir.toInt()
                                    }
                                }

                                val nameStr = if (newJointName.isBlank()) {
                                    when (newJointType) {
                                        StereonetFeatureType.JOINT -> "New Joint"
                                        StereonetFeatureType.PLANE -> "New Bedding"
                                        StereonetFeatureType.FAULT -> "New Fault"
                                        StereonetFeatureType.LINE -> "New Lineation"
                                    }
                                } else newJointName

                                val notesStr = if (newJointType != StereonetFeatureType.LINE && newJointInputFormat == 1) {
                                    "Entered via Strike/Dip: ${newJointStrike}° / ${newJointDip}° ${newJointDipQuadrant}"
                                } else ""

                                customJoints = customJoints + StereonetJoint(
                                    name = nameStr,
                                    dip = parsedDip,
                                    dipDirection = parsedDipDir,
                                    color = newJointColor,
                                    type = newJointType,
                                    notes = notesStr
                                )
                                showAddJointDialog = false
                                newJointName = ""
                                newJointDip = "45"
                                newJointDipDir = "120"
                                newJointStrike = "30"
                                newJointPlunge = "25"
                                newJointTrend = "135"
                                Toast.makeText(context, "Added successfully", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1.4f).heightIn(min = 48.dp)
                        ) {
                            Text("Plot Feature", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showEditJointDialog && editingJointId != null) {
        BackHandler { showEditJointDialog = false }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showEditJointDialog = false },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Text(
                            text = "Edit Structural Feature",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                HorizontalDivider()

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    OutlinedTextField(
                        value = editJointName,
                        onValueChange = { editJointName = it },
                        label = { Text("Feature Name (e.g., J1 Joint)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StereonetFeatureType.values().forEach { fType ->
                            Button(
                                onClick = { editJointType = fType },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (editJointType == fType) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (editJointType == fType) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(fType.label, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                    }

                    if (editJointType != StereonetFeatureType.LINE) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { editJointInputFormat = 0 },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (editJointInputFormat == 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (editJointInputFormat == 0) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Dip Dir / Dip", fontSize = 11.sp)
                            }
                            Button(
                                onClick = { editJointInputFormat = 1 },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (editJointInputFormat == 1) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (editJointInputFormat == 1) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Strike/Dip (RHR)", fontSize = 11.sp)
                            }
                        }

                        if (editJointInputFormat == 0) {
                            OutlinedTextField(
                                value = editJointDip,
                                onValueChange = { editJointDip = it },
                                label = { Text("Dip Angle (0-90)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editJointDipDir,
                                onValueChange = { editJointDipDir = it },
                                label = { Text("Dip Direction (0-360)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            OutlinedTextField(
                                value = editJointStrike,
                                onValueChange = { editJointStrike = it },
                                label = { Text("Strike (0-360)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editJointDip,
                                onValueChange = { editJointDip = it },
                                label = { Text("Dip Angle (0-90)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editJointDipQuadrant,
                                onValueChange = { editJointDipQuadrant = it },
                                label = { Text("Dip Quadrant (e.g., SE, NW)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = editJointPlunge,
                            onValueChange = { editJointPlunge = it },
                            label = { Text("Line Plunge (0-90)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = editJointTrend,
                            onValueChange = { editJointTrend = it },
                            label = { Text("Line Trend (0-360)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text(
                        text = "Choose Stereonet Color Symbol",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            Color(0xFF0D47A1),
                            Color(0xFFC62828),
                            Color(0xFFD97706),
                            Color(0xFF6A1B9A),
                            Color(0xFF0284C7),
                            Color(0xFF334155)
                        ).forEach { col ->
                            val isSelectedColor = editJointColor == col
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(col)
                                    .border(
                                        2.5.dp,
                                        if (isSelectedColor) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        RoundedCornerShape(18.dp)
                                    )
                                    .clickable { editJointColor = col }
                            )
                        }
                    }
                }

                HorizontalDivider()
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showEditJointDialog = false },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                val parsedDip: Int
                                val parsedDipDir: Int
                                if (editJointType == StereonetFeatureType.LINE) {
                                    val plungeVal = editJointPlunge.toIntOrNull() ?: 25
                                    val trendVal = editJointTrend.toIntOrNull() ?: 135
                                    parsedDip = plungeVal.coerceIn(0, 90)
                                    parsedDipDir = trendVal.coerceIn(0, 360)
                                } else {
                                    if (editJointInputFormat == 0) {
                                        parsedDip = (editJointDip.toIntOrNull() ?: 45).coerceIn(0, 90)
                                        parsedDipDir = (editJointDipDir.toIntOrNull() ?: 120).coerceIn(0, 360)
                                    } else {
                                        val strikeVal = (editJointStrike.toIntOrNull() ?: 30).toDouble().coerceIn(0.0, 360.0)
                                        val dipVal = (editJointDip.toIntOrNull() ?: 45).toDouble().coerceIn(0.0, 90.0)
                                        val resolvedDipDir = resolveStrikeToDipDirection(strikeVal, editJointDipQuadrant)
                                        parsedDip = dipVal.toInt()
                                        parsedDipDir = resolvedDipDir.toInt()
                                    }
                                }

                                val notesStr = if (editJointType != StereonetFeatureType.LINE && editJointInputFormat == 1) {
                                    "Entered via Strike/Dip: ${editJointStrike}° / ${editJointDip}° ${editJointDipQuadrant}"
                                } else ""

                                customJoints = customJoints.map {
                                    if (it.id == editingJointId) {
                                        it.copy(
                                            name = editJointName.ifBlank { it.name },
                                            dip = parsedDip,
                                            dipDirection = parsedDipDir,
                                            color = editJointColor,
                                            type = editJointType,
                                            notes = notesStr
                                        )
                                    } else it
                                }
                                showEditJointDialog = false
                                Toast.makeText(context, "Updated successfully", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1.4f).heightIn(min = 48.dp)
                        ) {
                            Text("Update Feature", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    var selectedStationForSave by remember { mutableStateOf<Int?>(null) }
    val jointToSave = savingJointToProject
    if (jointToSave != null) {
        BackHandler { savingJointToProject = null }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { savingJointToProject = null },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Text(
                            text = "Save to Project Station",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Feature: ${jointToSave.name}\nType: ${jointToSave.type.label}\nDip: ${jointToSave.dip}° / Dip Dir: ${jointToSave.dipDirection}°",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    if (stations.isEmpty()) {
                        Text(
                            text = "No stations found. Please create a geological mapping station first.",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = "Select Target Station",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(stations) { station ->
                                val isSelected = selectedStationForSave == station.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        )
                                        .clickable { selectedStationForSave = station.id }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { selectedStationForSave = station.id }
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(station.stationCode, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("Prefix: ${station.prefix}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { savingJointToProject = null },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", fontWeight = FontWeight.SemiBold)
                        }
                        if (stations.isNotEmpty()) {
                            Button(
                                enabled = selectedStationForSave != null,
                                onClick = {
                                    val stId = selectedStationForSave ?: return@Button
                                    val station = stations.firstOrNull { it.id == stId }
                                    val obsType = when (jointToSave.type) {
                                        StereonetFeatureType.FAULT -> "Fault"
                                        StereonetFeatureType.PLANE -> "Structure"
                                        StereonetFeatureType.LINE -> "Structure"
                                        else -> "Joint"
                                    }

                                    viewModel.saveObservation(
                                        stationId = stId,
                                        obsType = obsType,
                                        notes = "Added from Stereonet - ${jointToSave.notes}",
                                        photoPath = null,
                                        dip = jointToSave.dip,
                                        dipDirection = jointToSave.dipDirection,
                                        strike = ((jointToSave.dipDirection - 90 + 360) % 360),
                                        onSaved = {}
                                    )

                                    Toast.makeText(
                                        context,
                                        "Successfully added feature to station ${station?.stationCode}!",
                                        Toast.LENGTH_LONG
                                    ).show()

                                    savingJointToProject = null
                                },
                                modifier = Modifier.weight(1.4f).heightIn(min = 48.dp)
                            ) {
                                Text("Save to Station", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

// -------------------------------------------------------------------------
// COMPOSABLE INTERACTIVE NATIVE 2D CANVAS
// -------------------------------------------------------------------------

@Composable
fun StereonetCanvas(
    slopeDip: Double,
    slopeDipDir: Double,
    frictionAngle: Double,
    lateralLimit: Double,
    joints: List<StereonetJoint>,
    highlightedJoint: StereonetJoint?,
    wedgeIntersections: List<WedgeIntersection>,
    selectedJointId: String?,
    isEqualArea: Boolean,
    isUpperHemisphere: Boolean,
    theme: StereonetTheme,
    pointSize: Float = 5f,
    showLabels: Boolean = false,
    visibleLayers: Map<StereonetFeatureType, Boolean> = mapOf(
        StereonetFeatureType.JOINT to true,
        StereonetFeatureType.PLANE to true,
        StereonetFeatureType.FAULT to true,
        StereonetFeatureType.LINE to true
    ),
    rotX: Double = 0.0,
    rotY: Double = 0.0,
    rotZ: Double = 0.0,
    zoomScale: Float = 1.0f,
    displayMode: StereonetDisplayMode = StereonetDisplayMode.BOTH,
    densityGrid: DensityGrid? = null,
    fisherStats: FisherStats? = null,
    foldAxis: FoldAxisResult? = null,
    showWedgeZone: Boolean = true,
    dragToRotate: Boolean = false,
    onRotateDelta: ((Float, Float) -> Unit)? = null,
    onTap: ((dip: Int, dipDir: Int) -> Unit)? = null,
    targetDip: Int? = null,
    targetDipDir: Int? = null,
    modifier: Modifier = Modifier
) {
    val boldMonoTypeface = remember {
        android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
    }
    val normalMonoTypeface = remember {
        android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.NORMAL)
    }
    val textPaint = remember {
        android.graphics.Paint().apply {
            typeface = boldMonoTypeface
            isAntiAlias = true
        }
    }
    val labelPaint = remember {
        android.graphics.Paint().apply {
            typeface = normalMonoTypeface
            isAntiAlias = true
        }
    }
    val frictionDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f) }
    val faultThinDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }
    val faultBoldDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) }
    val girdleDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(14f, 6f), 0f) }
    val planarZonePath = remember { Path() }
    val toppleZonePath = remember { Path() }
    val wedgeZonePath = remember { Path() }
    val segPath = remember { Path() }
    val triPath = remember { Path() }
    val diamondPath = remember { Path() }

    val drawPoles = displayMode == StereonetDisplayMode.BOTH || displayMode == StereonetDisplayMode.POLES || displayMode == StereonetDisplayMode.CONTOURS
    val drawPlanes = displayMode == StereonetDisplayMode.BOTH || displayMode == StereonetDisplayMode.PLANES

    Canvas(
        modifier = modifier
            .clip(androidx.compose.ui.graphics.RectangleShape)
            .pointerInput(isEqualArea, isUpperHemisphere, zoomScale, dragToRotate) {
                if (dragToRotate) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onRotateDelta?.invoke(dragAmount.x, dragAmount.y)
                    }
                } else {
                    detectTapGestures { tapOffset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val baseR = (Math.min(size.width, size.height) / 2f) - 10f
                        val r = baseR * zoomScale
                        if (r > 0f && onTap != null) {
                            val result = screenToPoleOrientation(
                                dx = tapOffset.x - cx,
                                dy = cy - tapOffset.y,
                                r = r,
                                isEqualArea = isEqualArea,
                                isUpperHemisphere = isUpperHemisphere
                            )
                            if (result != null) {
                                onTap(result.first, result.second)
                            }
                        }
                    }
                }
            }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseR = (Math.min(size.width, size.height) / 2f) - 10f
        val r = baseR * zoomScale
        if (r <= 0f) return@Canvas

        val gridColor = when (theme) {
            StereonetTheme.OBSIDIAN -> Color(0xFF38BDF8).copy(alpha = 0.22f)
            StereonetTheme.SLATE -> Color(0xFFE2E8F0).copy(alpha = 0.25f)
            StereonetTheme.PAPER -> Color(0xFF64748B).copy(alpha = 0.25f)
            StereonetTheme.TERMINAL -> Color(0xFF60A5FA).copy(alpha = 0.25f)
        }
        val labelColor = when (theme) {
            StereonetTheme.OBSIDIAN -> Color(0xFF60A5FA)
            StereonetTheme.SLATE -> Color(0xFFE2E8F0)
            StereonetTheme.PAPER -> Color(0xFF0F172A)
            StereonetTheme.TERMINAL -> Color(0xFF93C5FD)
        }
        val boundaryColor = when (theme) {
            StereonetTheme.OBSIDIAN -> Color(0xFF64748B)
            StereonetTheme.SLATE -> Color(0xFF94A3B8)
            StereonetTheme.PAPER -> Color(0xFF0F172A)
            StereonetTheme.TERMINAL -> Color(0xFF60A5FA)
        }

        // 1. Kamb/Schmidt Pole Density Contour Heatmap (underneath grid & symbols)
        if (densityGrid != null && densityGrid.maxCount > 0f) {
            val cells = densityGrid.cells
            val cellSize = (2f * r) / cells
            for (gy in 0 until cells) {
                val py = cy - r + gy * cellSize
                for (gx in 0 until cells) {
                    val v = densityGrid.values[gy * cells + gx]
                    if (v <= 0.08f * densityGrid.maxCount) continue
                    val px = cx - r + gx * cellSize
                    val dx = (px + cellSize / 2f) - cx
                    val dy = (py + cellSize / 2f) - cy
                    if (dx * dx + dy * dy > r * r) continue
                    val norm = v / densityGrid.maxCount
                    drawRect(
                        color = densityColorForNormalized(norm),
                        topLeft = Offset(px, py),
                        size = Size(cellSize + 0.6f, cellSize + 0.6f)
                    )
                }
            }
        }

        // 2. Concentric dip grid circles & trend rays
        listOf(10.0, 20.0, 30.0, 40.0, 50.0, 60.0, 70.0, 80.0).forEach { dipDeg ->
            val radRadius = getProjectionRadius(dipDeg, r, isEqualArea)
            drawCircle(
                color = gridColor.copy(alpha = if (dipDeg % 20.0 == 0.0) gridColor.alpha * 1.25f else gridColor.alpha * 0.6f),
                radius = radRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 0.5.dp.toPx())
            )
        }
        for (angleDeg in 0 until 360 step 30) {
            val angleRad = Math.toRadians(angleDeg.toDouble())
            drawLine(
                color = gridColor,
                start = Offset(cx, cy),
                end = Offset(cx + r * Math.sin(angleRad).toFloat(), cy - r * Math.cos(angleRad).toFloat()),
                strokeWidth = 0.5.dp.toPx()
            )
        }
        drawCircle(
            color = boundaryColor,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Cardinal Labels
        textPaint.color = labelColor.toArgb()
        textPaint.textSize = 10.dp.toPx()
        textPaint.textAlign = android.graphics.Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText("N", cx, cy - r - 6f, textPaint)
        drawContext.canvas.nativeCanvas.drawText("S", cx, cy + r + 14f, textPaint)
        textPaint.textAlign = android.graphics.Paint.Align.LEFT
        drawContext.canvas.nativeCanvas.drawText("E", cx + r + 6f, cy + 4f, textPaint)
        textPaint.textAlign = android.graphics.Paint.Align.RIGHT
        drawContext.canvas.nativeCanvas.drawText("W", cx - r - 6f, cy + 4f, textPaint)

        // 3. Kinematic Failure Zones (unrotated net only for exact Markland correspondence)
        val isUnrotated = rotX == 0.0 && rotY == 0.0 && rotZ == 0.0
        if (isUnrotated) {
            // Basal friction cone circle (for poles: radius = frictionAngle)
            val fRadius = getProjectionRadius(frictionAngle, r, isEqualArea)
            drawCircle(
                color = Color(0xFFD97706).copy(alpha = 0.55f),
                radius = fRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx(), pathEffect = frictionDashEffect)
            )

            // TRUE PLANAR SLIDING ZONE (poles plot at (slopeDipDir + 180) on lower hemisphere, slopeDipDir on upper)
            val poleSideCenter = if (isUpperHemisphere) slopeDipDir else (slopeDipDir + 180.0) % 360.0
            if (buildAnnularSectorPath(frictionAngle, slopeDip, poleSideCenter, lateralLimit, cx, cy, r, isEqualArea, planarZonePath)) {
                drawPath(path = planarZonePath, color = Color(0xFFDC2626).copy(alpha = 0.22f))
                drawPath(path = planarZonePath, color = Color(0xFFDC2626).copy(alpha = 0.72f), style = Stroke(width = 1.2.dp.toPx()))
            }

            // TRUE FLEXURAL TOPPLING ZONE (poles dipping into slope plot at slopeDipDir on lower hemisphere, opposite on upper)
            val toppleInnerDip = (90.0 - slopeDip + frictionAngle).coerceIn(0.0, 90.0)
            val toppleCenter = if (isUpperHemisphere) (slopeDipDir + 180.0) % 360.0 else slopeDipDir
            if (toppleInnerDip < 90.0 && buildAnnularSectorPath(toppleInnerDip, 90.0, toppleCenter, lateralLimit, cx, cy, r, isEqualArea, toppleZonePath)) {
                drawPath(path = toppleZonePath, color = Color(0xFFF59E0B).copy(alpha = 0.20f))
                drawPath(path = toppleZonePath, color = Color(0xFFD97706).copy(alpha = 0.72f), style = Stroke(width = 1.2.dp.toPx()))
            }

            // TRUE WEDGE SLIDING CRESCENT (between friction circle & slope face great circle)
            if (showWedgeZone && buildWedgeSlidingZonePath(slopeDip, slopeDipDir, frictionAngle, cx, cy, r, isEqualArea, isUpperHemisphere, wedgeZonePath)) {
                drawPath(path = wedgeZonePath, color = Color(0xFF0284C7).copy(alpha = 0.16f))
            }
        }

        // 4. Slope Face Great Circle (rotates cleanly with 3D view & hemisphere!)
        val slopeSegments = projectPlaneGreatCircle(slopeDip, slopeDipDir, rotX, rotY, rotZ, cx, cy, r, isEqualArea, isUpperHemisphere)
        slopeSegments.forEach { seg ->
            if (seg.size > 1) {
                segPath.reset()
                segPath.moveTo(seg.first().x, seg.first().y)
                for (i in 1 until seg.size) segPath.lineTo(seg[i].x, seg[i].y)
                drawPath(path = segPath, color = Color(0xFF0284C7).copy(alpha = 0.92f), style = Stroke(width = 2.dp.toPx()))
            }
        }

        // 5. Individual Features (Poles, Planes, Lineations)
        joints.forEach { joint ->
            if (visibleLayers[joint.type] == false) return@forEach
            val isHighlighted = joint.id == highlightedJoint?.id
            val finalPointSize = if (isHighlighted) (pointSize + 3.5f) else pointSize

            if (joint.type == StereonetFeatureType.LINE) {
                val lineOffset = projectLineationPoint(
                    plunge = joint.dip.toDouble(),
                    trend = joint.dipDirection.toDouble(),
                    rotX = rotX, rotY = rotY, rotZ = rotZ,
                    cx = cx, cy = cy, r = r,
                    isEqualArea = isEqualArea, isUpperHemisphere = isUpperHemisphere
                )
                drawLine(color = joint.color.copy(alpha = 0.18f), start = Offset(cx, cy), end = lineOffset, strokeWidth = 0.8.dp.toPx())
                val sz = finalPointSize * 1.15f
                drawLine(color = joint.color, start = Offset(lineOffset.x - sz, lineOffset.y - sz), end = Offset(lineOffset.x + sz, lineOffset.y + sz), strokeWidth = (if (isHighlighted) 2.5f else 1.5f).dp.toPx())
                drawLine(color = joint.color, start = Offset(lineOffset.x - sz, lineOffset.y + sz), end = Offset(lineOffset.x + sz, lineOffset.y - sz), strokeWidth = (if (isHighlighted) 2.5f else 1.5f).dp.toPx())
                drawCircle(color = Color.White, radius = if (isHighlighted) 2.2.dp.toPx() else 1.1.dp.toPx(), center = lineOffset)
                if (showLabels) {
                    labelPaint.color = joint.color.toArgb()
                    labelPaint.textSize = 8.dp.toPx()
                    drawContext.canvas.nativeCanvas.drawText(joint.name.take(15), lineOffset.x + sz + 4f, lineOffset.y + 3f, labelPaint)
                }
            } else {
                // Draw great circle trace when Planes/Both mode is active (or highlighted)
                if ((drawPlanes || isHighlighted) && !(drawPoles && joint.isFromProject && !isHighlighted && displayMode != StereonetDisplayMode.PLANES)) {
                    val segs = projectPlaneGreatCircle(
                        joint.dip.toDouble(), joint.dipDirection.toDouble(),
                        rotX, rotY, rotZ, cx, cy, r, isEqualArea, isUpperHemisphere
                    )
                    val strokeW = if (isHighlighted) 2.2.dp.toPx() else 0.9.dp.toPx()
                    val alpha = if (isHighlighted) 1f else if (displayMode == StereonetDisplayMode.PLANES) 0.72f else 0.32f
                    val pe = if (joint.type == StereonetFeatureType.FAULT) (if (isHighlighted) faultBoldDashEffect else faultThinDashEffect) else null
                    segs.forEach { seg ->
                        if (seg.size > 1) {
                            segPath.reset()
                            segPath.moveTo(seg.first().x, seg.first().y)
                            for (i in 1 until seg.size) segPath.lineTo(seg[i].x, seg[i].y)
                            drawPath(path = segPath, color = joint.color.copy(alpha = alpha), style = Stroke(width = strokeW, pathEffect = pe))
                        }
                    }
                }

                // Draw pole marker when Poles/Both/Contours mode is active (or highlighted)
                if (drawPoles || isHighlighted) {
                    val poleOffset = projectPlanePole(
                        joint.dip.toDouble(), joint.dipDirection.toDouble(),
                        rotX, rotY, rotZ, cx, cy, r, isEqualArea, isUpperHemisphere
                    )
                    val inPlanarDanger = isJointPlanarSlidingHazard(joint.dip.toDouble(), joint.dipDirection.toDouble(), slopeDip, slopeDipDir, frictionAngle, lateralLimit)
                    val inToppleDanger = isJointTopplingHazard(joint.dip.toDouble(), joint.dipDirection.toDouble(), slopeDip, slopeDipDir, frictionAngle, lateralLimit)
                    if ((inPlanarDanger || inToppleDanger) && isUnrotated) {
                        drawCircle(
                            color = if (inPlanarDanger) Color(0xFFDC2626) else Color(0xFFD97706),
                            radius = finalPointSize + 4.dp.toPx(),
                            center = poleOffset,
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }
                    when (joint.type) {
                        StereonetFeatureType.JOINT -> drawCircle(color = joint.color, radius = finalPointSize, center = poleOffset)
                        StereonetFeatureType.PLANE -> {
                            val sz = finalPointSize * 1.25f
                            triPath.reset()
                            triPath.moveTo(poleOffset.x, poleOffset.y - sz)
                            triPath.lineTo(poleOffset.x + sz, poleOffset.y + sz)
                            triPath.lineTo(poleOffset.x - sz, poleOffset.y + sz)
                            triPath.close()
                            drawPath(path = triPath, color = joint.color)
                        }
                        StereonetFeatureType.FAULT -> {
                            val sz = finalPointSize * 1.85f
                            drawRect(color = joint.color, topLeft = Offset(poleOffset.x - sz / 2f, poleOffset.y - sz / 2f), size = Size(sz, sz))
                        }
                        else -> {}
                    }
                    drawCircle(color = Color.White, radius = if (isHighlighted) 2.2.dp.toPx() else 1.1.dp.toPx(), center = poleOffset)
                    if (showLabels) {
                        labelPaint.color = joint.color.toArgb()
                        labelPaint.textSize = 8.dp.toPx()
                        drawContext.canvas.nativeCanvas.drawText(joint.name.take(15), poleOffset.x + finalPointSize + 4f, poleOffset.y + 3f, labelPaint)
                    }
                }
            }
        }

        // 6. Mean Pole Vector + α95 Confidence Cone + Fold β-Axis & Best-Fit Girdle
        if (fisherStats != null) {
            val meanPt = projectLineationPoint(
                plunge = fisherStats.meanPlunge,
                trend = fisherStats.meanTrend,
                rotX = rotX, rotY = rotY, rotZ = rotZ,
                cx = cx, cy = cy, r = r,
                isEqualArea = isEqualArea, isUpperHemisphere = isUpperHemisphere
            )
            if (fisherStats.n > 1 && fisherStats.alpha95 > 0.5 && fisherStats.alpha95 < 85.0) {
                val coneSegs = buildSmallCircleSegments(
                    centerPlunge = fisherStats.meanPlunge,
                    centerTrend = fisherStats.meanTrend,
                    coneAngleDeg = fisherStats.alpha95,
                    rotX = rotX, rotY = rotY, rotZ = rotZ,
                    cx = cx, cy = cy, r = r,
                    isEqualArea = isEqualArea, isUpperHemisphere = isUpperHemisphere
                )
                coneSegs.forEach { seg ->
                    if (seg.size > 1) {
                        segPath.reset()
                        segPath.moveTo(seg.first().x, seg.first().y)
                        for (i in 1 until seg.size) segPath.lineTo(seg[i].x, seg[i].y)
                        drawPath(path = segPath, color = Color(0xFF059669).copy(alpha = 0.85f), style = Stroke(width = 1.4.dp.toPx()))
                    }
                }
            }
            // Star / Cross marker for Mean Pole
            drawCircle(color = Color(0xFF059669), radius = 6.dp.toPx(), center = meanPt, style = Stroke(width = 2.dp.toPx()))
            drawCircle(color = Color(0xFF059669), radius = 2.4.dp.toPx(), center = meanPt)
        }

        if (foldAxis != null) {
            val girdleSegs = projectPlaneGreatCircle(
                dip = foldAxis.girdleDip, dipDir = foldAxis.girdleDipDir,
                rotX = rotX, rotY = rotY, rotZ = rotZ,
                cx = cx, cy = cy, r = r, isEqualArea = isEqualArea, isUpperHemisphere = isUpperHemisphere
            )
            girdleSegs.forEach { seg ->
                if (seg.size > 1) {
                    segPath.reset()
                    segPath.moveTo(seg.first().x, seg.first().y)
                    for (i in 1 until seg.size) segPath.lineTo(seg[i].x, seg[i].y)
                    drawPath(path = segPath, color = Color(0xFF9333EA).copy(alpha = 0.78f), style = Stroke(width = 1.6.dp.toPx(), pathEffect = girdleDashEffect))
                }
            }
            val betaPt = projectLineationPoint(
                plunge = foldAxis.plunge, trend = foldAxis.trend,
                rotX = rotX, rotY = rotY, rotZ = rotZ,
                cx = cx, cy = cy, r = r, isEqualArea = isEqualArea, isUpperHemisphere = isUpperHemisphere
            )
            drawCircle(color = Color(0xFF9333EA), radius = 5.5.dp.toPx(), center = betaPt)
            drawCircle(color = Color.White, radius = 2.2.dp.toPx(), center = betaPt)
            textPaint.color = Color(0xFF9333EA).toArgb()
            textPaint.textSize = 9.dp.toPx()
            textPaint.textAlign = android.graphics.Paint.Align.LEFT
            drawContext.canvas.nativeCanvas.drawText("β", betaPt.x + 8f, betaPt.y + 3f, textPaint)
        }

        // 7. Wedge Intersections (Diamonds)
        val selectedDiamondSize = 8.dp.toPx()
        val defaultDiamondSize = 5.dp.toPx()
        wedgeIntersections.forEach { inter ->
            if (visibleLayers[inter.jointA.type] == false || visibleLayers[inter.jointB.type] == false) return@forEach
            val offset = projectLineationPoint(
                plunge = inter.plunge, trend = inter.trend,
                rotX = rotX, rotY = rotY, rotZ = rotZ,
                cx = cx, cy = cy, r = r, isEqualArea = isEqualArea, isUpperHemisphere = isUpperHemisphere
            )
            val isSelectedJointInter = inter.jointA.id == selectedJointId || inter.jointB.id == selectedJointId
            val dSize = if (isSelectedJointInter) selectedDiamondSize else defaultDiamondSize
            diamondPath.reset()
            diamondPath.moveTo(offset.x, offset.y - dSize)
            diamondPath.lineTo(offset.x + dSize, offset.y)
            diamondPath.lineTo(offset.x, offset.y + dSize)
            diamondPath.lineTo(offset.x - dSize, offset.y)
            diamondPath.close()
            drawPath(path = diamondPath, color = if (inter.isHazard) Color(0xFFFF1744) else Color(0xFF2979FF))
            drawCircle(color = Color.White, radius = if (isSelectedJointInter) 2.2.dp.toPx() else 1.2.dp.toPx(), center = offset)
            drawPath(path = diamondPath, color = Color.White, style = Stroke(width = 0.9.dp.toPx()))
        }

        // 8. Dynamic CAD-style targeting reticle (hemisphere & rotation aware!)
        if (targetDip != null && targetDipDir != null) {
            val targetOffset = projectPlanePole(
                targetDip.toDouble(), targetDipDir.toDouble(),
                rotX, rotY, rotZ, cx, cy, r, isEqualArea, isUpperHemisphere
            )
            drawCircle(color = Color(0xFFFF1744), radius = 8.dp.toPx(), center = targetOffset, style = Stroke(width = 1.5.dp.toPx()))
            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = targetOffset)
            drawLine(color = Color(0xFFFF1744), start = Offset(targetOffset.x - 12.dp.toPx(), targetOffset.y), end = Offset(targetOffset.x + 12.dp.toPx(), targetOffset.y), strokeWidth = 1.dp.toPx())
            drawLine(color = Color(0xFFFF1744), start = Offset(targetOffset.x, targetOffset.y - 12.dp.toPx()), end = Offset(targetOffset.x, targetOffset.y + 12.dp.toPx()), strokeWidth = 1.dp.toPx())
        }
    }
}

// -------------------------------------------------------------------------
// STEREONET MATHEMATICAL KINEMATIC FORMULAS
// -------------------------------------------------------------------------

fun getProjectionRadius(dipDeg: Double, r: Float, isEqualArea: Boolean): Float {
    val dipRad = Math.toRadians(dipDeg)
    return if (isEqualArea) {
        // Schmidt Equal Area projection: r * sqrt(2) * sin(dip / 2)
        (r * Math.sqrt(2.0) * Math.sin(dipRad / 2.0)).toFloat()
    } else {
        // Wulff Equal Angle projection: r * tan(dip / 2)
        (r * Math.tan(dipRad / 2.0)).toFloat()
    }
}

fun getPoleCoords(dip: Double, dipDir: Double, cx: Float, cy: Float, r: Float, isEqualArea: Boolean): Offset {
    val trend = Math.toRadians((dipDir - 180.0 + 360.0) % 360.0)
    val R = getProjectionRadius(dip, r, isEqualArea)
    val px = cx + R * Math.sin(trend).toFloat()
    val py = cy - R * Math.cos(trend).toFloat()
    return Offset(px, py)
}

fun getPlaneGreatCirclePoints(dip: Double, dipDir: Double, cx: Float, cy: Float, r: Float, isEqualArea: Boolean): List<Offset> {
    val points = mutableListOf<Offset>()
    val strikeRad = Math.toRadians((dipDir - 90.0 + 360.0) % 360.0)
    val dipRad = Math.toRadians(dip)

    // Strike vector
    val sx = Math.sin(strikeRad)
    val sy = Math.cos(strikeRad)
    val sz = 0.0

    // Down-dip vector
    val vx = Math.cos(strikeRad) * Math.cos(dipRad)
    val vy = -Math.sin(strikeRad) * Math.cos(dipRad)
    val vz = -Math.sin(dipRad)

    for (alphaDeg in -90..90 step 2) {
        val alphaRad = Math.toRadians(alphaDeg.toDouble())
        val xS = Math.cos(alphaRad) * sx + Math.sin(alphaRad) * vx
        val yS = Math.cos(alphaRad) * sy + Math.sin(alphaRad) * vy
        val zS = Math.cos(alphaRad) * sz + Math.sin(alphaRad) * vz

        // Ensure we only project onto the lower hemisphere
        if (zS <= 0.0001) {
            val dipOnSphere = Math.toDegrees(Math.acos(-zS.coerceIn(-1.0, 1.0)))
            val trend = Math.atan2(xS, yS)
            
            val R = getProjectionRadius(dipOnSphere, r, isEqualArea)
            val px = cx + R * Math.sin(trend).toFloat()
            val py = cy - R * Math.cos(trend).toFloat()
            points.add(Offset(px, py))
        }
    }
    return points
}

// Planar sliding hazard predicate
fun isJointPlanarSlidingHazard(
    jd: Double, jdd: Double,
    slopeD: Double, slopeDD: Double,
    friction: Double, latLimit: Double
): Boolean {
    var angDiff = Math.abs(jdd - slopeDD)
    if (angDiff > 180) angDiff = 360 - angDiff
    return (angDiff <= latLimit) && (jd < slopeD) && (jd > friction)
}

// Toppling hazard predicate
fun isJointTopplingHazard(
    jd: Double, jdd: Double,
    slopeD: Double, slopeDD: Double,
    friction: Double, latLimit: Double
): Boolean {
    var toppleDiff = Math.abs(jdd - ((slopeDD - 180.0 + 360.0) % 360.0))
    if (toppleDiff > 180) toppleDiff = 360 - toppleDiff
    return (toppleDiff <= latLimit) && (jd >= (90.0 - slopeD + friction))
}

// Calculate intersection line of two planes (represented by dip and dip direction)
fun calculatePlaneIntersection(
    dipA: Double, dipDirA: Double,
    dipB: Double, dipDirB: Double
): Pair<Double, Double>? {
    val dA = Math.toRadians(dipA)
    val ddA = Math.toRadians(dipDirA)
    val dB = Math.toRadians(dipB)
    val ddB = Math.toRadians(dipDirB)

    // Unit normals to planes
    val nAx = Math.sin(dA) * Math.sin(ddA)
    val nAy = Math.sin(dA) * Math.cos(ddA)
    val nAz = Math.cos(dA)

    val nBx = Math.sin(dB) * Math.sin(ddB)
    val nBy = Math.sin(dB) * Math.cos(ddB)
    val nBz = Math.cos(dB)

    // Cross product
    var ix = nAy * nBz - nAz * nBy
    var iy = nAz * nBx - nAx * nBz
    var iz = nAx * nBy - nAy * nBx

    val len = Math.sqrt(ix * ix + iy * iy + iz * iz)
    if (len < 1e-6) return null // Parallel planes

    ix /= len
    iy /= len
    iz /= len

    // Vector pointing down into lower hemisphere
    if (iz > 0) {
        ix = -ix
        iy = -iy
        iz = -iz
    }

    // Plunge: angle with horizontal
    val plunge = Math.toDegrees(Math.asin(Math.abs(iz)))

    // Trend: azimuth in horizontal plane
    var trend = Math.toDegrees(Math.atan2(ix, iy))
    trend = (trend + 360.0) % 360.0

    return Pair(plunge, trend)
}

// Wedge sliding hazard predicate
fun isWedgeSlidingHazard(
    plunge: Double, trend: Double,
    slopeDip: Double, slopeDipDir: Double,
    frictionAngle: Double
): Boolean {
    val diff = Math.toRadians(trend - slopeDipDir)
    val cosDiff = Math.cos(diff)
    if (cosDiff <= 0) return false // Intersection points into slope face, does not daylight
    
    val apparentDip = Math.toDegrees(Math.atan(Math.tan(Math.toRadians(slopeDip)) * cosDiff))
    return plunge > frictionAngle && plunge < apparentDip
}

// Convert Strike + Quadrant to Dip Direction
fun resolveStrikeToDipDirection(strike: Double, quadrant: String): Double {
    // Dip direction is always perpendicular to strike (strike + 90 or strike - 90)
    val option1 = (strike + 90.0) % 360.0
    val option2 = (strike - 90.0 + 360.0) % 360.0

    // Center angles for target quadrants
    val targetAngle = when (quadrant.uppercase()) {
        "N" -> 0.0
        "NE" -> 45.0
        "E" -> 90.0
        "SE" -> 135.0
        "S" -> 180.0
        "SW" -> 225.0
        "W" -> 270.0
        "NW" -> 315.0
        else -> 135.0 // Default SE
    }

    // Choose the option with the smaller angular distance to target angle
    fun angularDistance(a: Double, b: Double): Double {
        val diff = Math.abs(a - b)
        return if (diff > 180.0) 360.0 - diff else diff
    }

    return if (angularDistance(option1, targetAngle) <= angularDistance(option2, targetAngle)) {
        option1
    } else {
        option2
    }
}

// -------------------------------------------------------------------------
// ADVANCED STEREONET MATHEMATICAL & STATISTICAL SOLVERS
// -------------------------------------------------------------------------

data class EigenResult(
    val eigenvalues: DoubleArray, // S1 >= S2 >= S3
    val eigenvectors: Array<DoubleArray> // Corresponding vectors
)

// Rotation around X, Y, Z coordinates for a 3D unit vector
fun rotateUnitVector(
    l: Double, m: Double, n: Double,
    degX: Double, degY: Double, degZ: Double
): Triple<Double, Double, Double> {
    val rx = Math.toRadians(degX)
    val ry = Math.toRadians(degY)
    val rz = Math.toRadians(degZ)
    
    var x = l
    var y = m
    var z = n
    
    // Rotate X
    if (degX != 0.0) {
        val y1 = y * Math.cos(rx) - z * Math.sin(rx)
        val z1 = y * Math.sin(rx) + z * Math.cos(rx)
        y = y1
        z = z1
    }
    // Rotate Y
    if (degY != 0.0) {
        val x1 = x * Math.cos(ry) + z * Math.sin(ry)
        val z1 = -x * Math.sin(ry) + z * Math.cos(ry)
        x = x1
        z = z1
    }
    // Rotate Z
    if (degZ != 0.0) {
        val x1 = x * Math.cos(rz) - y * Math.sin(rz)
        val y1 = x * Math.sin(rz) + y * Math.cos(rz)
        x = x1
        y = y1
    }
    
    return Triple(x, y, z)
}

// Get projected coordinate of rotated pole
fun getRotatedPoleCoords(
    dip: Double, dipDir: Double,
    rotX: Double, rotY: Double, rotZ: Double,
    cx: Float, cy: Float, r: Float, isEqualArea: Boolean
): Offset {
    val dipRad = Math.toRadians(dip)
    val dipDirRad = Math.toRadians(dipDir)
    
    // Original unit vector pointing down (lower hemisphere, z <= 0)
    val l = -Math.sin(dipRad) * Math.sin(dipDirRad)
    val m = -Math.sin(dipRad) * Math.cos(dipDirRad)
    val n = -Math.cos(dipRad)
    
    // Rotate unit vector
    val (rx, ry, rz) = rotateUnitVector(l, m, n, rotX, rotY, rotZ)
    
    var xCoord = rx
    var yCoord = ry
    var zCoord = rz
    if (zCoord > 0) {
        xCoord = -xCoord
        yCoord = -yCoord
        zCoord = -zCoord
    }
    
    val dipOnSphere = Math.toDegrees(Math.acos(-zCoord.coerceIn(-1.0, 1.0)))
    val trend = Math.atan2(xCoord, yCoord)
    
    val R = getProjectionRadius(dipOnSphere, r, isEqualArea)
    val px = cx + R * Math.sin(trend).toFloat()
    val py = cy - R * Math.cos(trend).toFloat()
    return Offset(px, py)
}

// High-precision Jacobi rotation algorithm for symmetric 3x3 matrices
fun solveSymmetricEigen3x3(matrix: Array<DoubleArray>): EigenResult {
    val a = Array(3) { i -> matrix[i].clone() }
    val v = Array(3) { i -> DoubleArray(3) { j -> if (i == j) 1.0 else 0.0 } }
    
    val maxSweep = 50
    val epsilon = 1e-9
    
    for (sweep in 0 until maxSweep) {
        var offDiag = 0.0
        for (i in 0..2) {
            for (j in i + 1..2) {
                offDiag += Math.abs(a[i][j])
            }
        }
        if (offDiag < epsilon) break
        
        for (p in 0..2) {
            for (q in p + 1..2) {
                val apq = a[p][q]
                if (Math.abs(apq) < 1e-15) continue
                
                val app = a[p][p]
                val aqq = a[q][q]
                val phi = 0.5 * (aqq - app)
                val t = if (phi >= 0) {
                    1.0 / (phi + Math.sqrt(phi * phi + apq * apq))
                } else {
                    -1.0 / (-phi + Math.sqrt(phi * phi + apq * apq))
                }
                val c = 1.0 / Math.sqrt(1.0 + t * t)
                val s = t * c
                val tau = s / (1.0 + c)
                
                a[p][q] = 0.0
                a[p][p] = app - t * apq
                a[q][q] = aqq + t * apq
                
                for (r in 0..2) {
                    if (r != p && r != q) {
                        val arp = a[r][p]
                        val arq = a[r][q]
                        a[r][p] = arp - s * (arq + arp * tau)
                        a[p][r] = a[r][p]
                        a[r][q] = arq + s * (arp - arq * tau)
                        a[q][r] = a[r][q]
                    }
                }
                
                for (r in 0..2) {
                    val vrp = v[r][p]
                    val vrq = v[r][q]
                    v[r][p] = vrp - s * (vrq + vrp * tau)
                    v[r][q] = vrq + s * (vrp - vrq * tau)
                }
            }
        }
    }
    
    // Sort descending by eigenvalues
    val indices = listOf(0, 1, 2).sortedByDescending { a[it][it] }
    val sortedEigenvalues = DoubleArray(3) { i -> a[indices[i]][indices[i]] }
    val sortedEigenvectors = Array(3) { i ->
        DoubleArray(3) { j -> v[j][indices[i]] }
    }
    
    return EigenResult(sortedEigenvalues, sortedEigenvectors)
}

// Calculate the 3x3 Orientation Tensor and perform Eigenvalue analysis
fun calculateOrientationTensor(joints: List<StereonetJoint>): EigenResult? {
    val planesOnly = joints.filter { it.type != StereonetFeatureType.LINE }
    if (planesOnly.isEmpty()) return null
    
    val n = planesOnly.size
    val matrix = Array(3) { DoubleArray(3) }
    
    planesOnly.forEach { j ->
        val dipRad = Math.toRadians(j.dip.toDouble())
        val dipDirRad = Math.toRadians(j.dipDirection.toDouble())
        
        // Pole normal vector in Cartesian coordinates
        val l = -Math.sin(dipRad) * Math.sin(dipDirRad)
        val m = -Math.sin(dipRad) * Math.cos(dipDirRad)
        val nCoord = -Math.cos(dipRad)
        
        matrix[0][0] += l * l
        matrix[0][1] += l * m
        matrix[0][2] += l * nCoord
        
        matrix[1][0] += l * m
        matrix[1][1] += m * m
        matrix[1][2] += m * nCoord
        
        matrix[2][0] += l * nCoord
        matrix[2][1] += m * nCoord
        matrix[2][2] += nCoord * nCoord
    }
    
    for (i in 0..2) {
        for (j in 0..2) {
            matrix[i][j] /= n.toDouble()
        }
    }
    
    return solveSymmetricEigen3x3(matrix)
}

// Calculate the Mean Vector plunge and trend of discontinuity poles
fun calculateMeanVector(joints: List<StereonetJoint>): Pair<Double, Double>? {
    val planesOnly = joints.filter { it.type != StereonetFeatureType.LINE }
    if (planesOnly.isEmpty()) return null
    
    var sumX = 0.0
    var sumY = 0.0
    var sumZ = 0.0
    
    planesOnly.forEach { j ->
        val dipRad = Math.toRadians(j.dip.toDouble())
        val dipDirRad = Math.toRadians(j.dipDirection.toDouble())
        
        val l = -Math.sin(dipRad) * Math.sin(dipDirRad)
        val m = -Math.sin(dipRad) * Math.cos(dipDirRad)
        val nCoord = -Math.cos(dipRad)
        
        sumX += l
        sumY += m
        sumZ += nCoord
    }
    
    val len = Math.sqrt(sumX * sumX + sumY * sumY + sumZ * sumZ)
    if (len < 1e-5) return null
    
    var mx = sumX / len
    var my = sumY / len
    var mz = sumZ / len
    
    if (mz > 0) {
        mx = -mx
        my = -my
        mz = -mz
    }
    
    val meanPlunge = Math.toDegrees(Math.asin(Math.abs(mz)))
    var meanTrend = Math.toDegrees(Math.atan2(mx, my))
    meanTrend = (meanTrend + 360.0) % 360.0
    
    return Pair(meanPlunge, meanTrend)
}

// -------------------------------------------------------------------------
// REUSABLE KINEMATIC REPORT DISPLAY CARD
// -------------------------------------------------------------------------

@Composable
fun KinematicStabilityReport(
    slopeDip: Double,
    slopeDipDir: Double,
    frictionAngle: Double,
    lateralLimit: Double,
    joints: List<StereonetJoint>,
    wedgeIntersections: List<WedgeIntersection>
) {
    var planarCount = 0
    var toppleCount = 0
    var stableCount = 0

    val planesOnly = joints.filter { it.type != StereonetFeatureType.LINE }

    planesOnly.forEach { j ->
        val inPlanar = isJointPlanarSlidingHazard(j.dip.toDouble(), j.dipDirection.toDouble(), slopeDip, slopeDipDir, frictionAngle, lateralLimit)
        val inTopple = isJointTopplingHazard(j.dip.toDouble(), j.dipDirection.toDouble(), slopeDip, slopeDipDir, frictionAngle, lateralLimit)
        
        if (inPlanar) planarCount++
        if (inTopple) toppleCount++
        if (!inPlanar && !inTopple) stableCount++
    }

    val totalPlanes = planesOnly.size.coerceAtLeast(1)
    val planarPercent = Math.round((planarCount.toDouble() / totalPlanes) * 100.0)
    val topplePercent = Math.round((toppleCount.toDouble() / totalPlanes) * 100.0)

    val wedgeHazardCount = wedgeIntersections.count { it.isHazard }
    val totalIntersections = wedgeIntersections.size.coerceAtLeast(1)
    val wedgePercent = Math.round((wedgeHazardCount.toDouble() / totalIntersections) * 100.0)

    var isWedgeExpanded by remember { mutableStateOf(false) }

    val (planarSeverity, planarColor) = when {
        planarPercent > 40 -> "Critical Risk" to Color(0xFFC62828)
        planarPercent > 15 -> "Moderate Risk" to Color(0xFFD97706)
        else -> "Safe / Low Risk" to Color(0xFF15803D)
    }

    val (toppleSeverity, toppleColor) = when {
        topplePercent > 40 -> "Critical Risk" to Color(0xFFC62828)
        topplePercent > 15 -> "Moderate Risk" to Color(0xFFD97706)
        else -> "Safe / Low Risk" to Color(0xFF15803D)
    }

    val (wedgeSeverity, wedgeColor) = when {
        wedgePercent > 40 -> "Critical Risk" to Color(0xFFC62828)
        wedgePercent > 15 -> "Moderate Risk" to Color(0xFFD97706)
        else -> "Safe / Low Risk" to Color(0xFF15803D)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Slope Kinematic Failure Mode Stability Verdict",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Planar Sliding Verdict Column
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = planarColor.copy(alpha = 0.08f)),
                    border = BorderStroke(0.5.dp, planarColor.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Planar Sliding", fontSize = 9.sp, color = Color.Gray, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text("$planarPercent%", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = planarColor)
                        Text(planarSeverity, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = planarColor, textAlign = TextAlign.Center)
                        Text(
                            text = "$planarCount critical",
                            fontSize = 7.5.sp,
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Wedge Sliding Verdict Column
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = wedgeColor.copy(alpha = 0.08f)),
                    border = BorderStroke(0.5.dp, wedgeColor.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Wedge Sliding", fontSize = 9.sp, color = Color.Gray, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text("$wedgePercent%", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = wedgeColor)
                        Text(wedgeSeverity, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = wedgeColor, textAlign = TextAlign.Center)
                        Text(
                            text = "$wedgeHazardCount hazard",
                            fontSize = 7.5.sp,
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Toppling Verdict Column
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = toppleColor.copy(alpha = 0.08f)),
                    border = BorderStroke(0.5.dp, toppleColor.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Toppling Failure", fontSize = 9.sp, color = Color.Gray, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text("$topplePercent%", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = toppleColor)
                        Text(toppleSeverity, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = toppleColor, textAlign = TextAlign.Center)
                        Text(
                            text = "$toppleCount critical",
                            fontSize = 7.5.sp,
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Expandable Intersections details section
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isWedgeExpanded = !isWedgeExpanded }
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (isWedgeExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Wedge Intersections Details (${wedgeIntersections.size})",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "2D Wedge Analysis",
                        fontSize = 8.sp,
                        color = Color.Gray
                    )
                }

                AnimatedVisibility(visible = isWedgeExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .heightIn(max = 140.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (wedgeIntersections.isEmpty()) {
                            Text(
                                text = "No intersections computed (add at least 2 joints)",
                                fontSize = 9.sp,
                                color = Color.Gray,
                                fontStyle = FontStyle.Italic,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        } else {
                            wedgeIntersections.forEach { inter ->
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (inter.isHazard) Color(0xFFFFEBEE) else Color(0xFFF0FDF4)
                                    ),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(0.5.dp, if (inter.isHazard) Color(0xFFFFCDD2) else Color(0xFFBBF7D0))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1.3f)) {
                                            Text(
                                                text = "${inter.jointA.name} ∩ ${inter.jointB.name}",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Plunge: ${String.format("%.1f", inter.plunge)}° → Trend: ${String.format("%.1f", inter.trend)}°",
                                                fontSize = 8.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = Color.DarkGray
                                            )
                                        }
                                        
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (inter.isHazard) Color(0xFFFFCDD2) else Color(0xFFDCFCE7))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (inter.isHazard) "Wedge Risk" else "Safe",
                                                color = if (inter.isHazard) Color(0xFFC62828) else Color(0xFF15803D),
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Structural engineering recommendation text
            val recommendationText = remember(planarPercent, wedgePercent, topplePercent) {
                if (planarPercent > 20 || wedgePercent > 20 || topplePercent > 20) {
                    "Engineering Warning: Significant structural failure potential detected (Planar: $planarPercent%, Wedge: $wedgePercent%, Toppling: $topplePercent%). Mitigation recommendation: Install active tensioned rock-bolts oriented perpendicular to discontinuity strike, secure with heavy galvanized wire mesh, or apply steel-fiber reinforced shotcrete layers."
                } else {
                    "Stability Status: Geotechnical rock slope is kinematically stable. Discontinuities and joints are within safe bounds. Routine periodic structural mapping during excavation advance is recommended."
                }
            }

            Text(
                text = recommendationText,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 12.sp,
                fontStyle = FontStyle.Italic
            )
        }
    }
}

// -------------------------------------------------------------------------
// GEOTECHNICAL PDF REPORT GENERATOR
// -------------------------------------------------------------------------
fun exportStereonetToPdf(
    context: android.content.Context,
    projectName: String,
    slopeDip: Double,
    slopeDipDir: Double,
    frictionAngle: Double,
    lateralLimit: Double,
    joints: List<StereonetJoint>,
    wedgeIntersections: List<WedgeIntersection>,
    isEqualArea: Boolean,
    isUpperHemisphere: Boolean
) {
    val pdfDocument = android.graphics.pdf.PdfDocument()
    // A4 Page Size: 595 x 842 points
    val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()
    val page = pdfDocument.startPage(pageInfo)
    val canvas = page.canvas

    try {
        // 1. HEADER BANNER (Deep Cobalt Blue theme)
        val headerPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#0D47A1")
            style = android.graphics.Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawRect(0f, 0f, 595f, 80f, headerPaint)

        // Title Texts
        val titlePaint = android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = 15f
            isFakeBoldText = true
            isAntiAlias = true
        }
        canvas.drawText("GEOTECHNICAL STEREONET STABILITY REPORT", 25f, 34f, titlePaint)

        val subTitlePaint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#E2E8F0")
            textSize = 9.5f
            isAntiAlias = true
        }
        canvas.drawText(
            "Kinematic Stereonet Projection (${if (isEqualArea) "Schmidt Equal-Area" else "Wulff Equal-Angle"}) & Limit Equilibrium Analysis",
            25f,
            54f,
            subTitlePaint
        )

        // 2. METADATA SECTION
        val metaLabelPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#334155")
            textSize = 9f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val metaValPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#0F172A")
            textSize = 9f
            isAntiAlias = true
        }

        val df = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
        val currentDate = df.format(java.util.Date())

        // Left Metadata Column
        canvas.drawText("Project:", 25f, 105f, metaLabelPaint)
        canvas.drawText(projectName, 120f, 105f, metaValPaint)

        canvas.drawText("Export Date:", 25f, 122f, metaLabelPaint)
        canvas.drawText(currentDate, 120f, 122f, metaValPaint)

        canvas.drawText("Hemisphere:", 25f, 139f, metaLabelPaint)
        canvas.drawText(if (isUpperHemisphere) "Upper Hemisphere" else "Lower Hemisphere", 120f, 139f, metaValPaint)

        // Right Metadata Column
        canvas.drawText("Slope Dip:", 320f, 105f, metaLabelPaint)
        canvas.drawText("${slopeDip.toInt()}°", 440f, 105f, metaValPaint)

        canvas.drawText("Dip Direction:", 320f, 122f, metaLabelPaint)
        canvas.drawText("${slopeDipDir.toInt()}°", 440f, 122f, metaValPaint)

        canvas.drawText("Friction Angle:", 320f, 139f, metaLabelPaint)
        canvas.drawText("${frictionAngle.toInt()}° (Lateral Limit: ±${lateralLimit.toInt()}°)", 440f, 139f, metaValPaint)

        // Divider Line
        val dividerPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }
        canvas.drawLine(20f, 152f, 575f, 152f, dividerPaint)

        // 3. STEREONET VECTOR DRAWING GRAPHICS
        val cx = 297.5f
        val cy = 305f
        val r = 110f

        val sGridPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#CBD5E1")
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 0.6f
            isAntiAlias = true
        }
        val sBoundaryPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#334155")
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 1.5f
            isAntiAlias = true
        }

        // Concentric Circles (Schmidt or Wulff)
        listOf(10.0, 20.0, 40.0, 60.0, 80.0).forEach { dipDeg ->
            val radRadius = getProjectionRadius(dipDeg, r, isEqualArea)
            canvas.drawCircle(cx, cy, radRadius, sGridPaint)
        }

        // Radiating Trend Lines (every 30 deg)
        for (angleDeg in 0 until 360 step 30) {
            val angleRad = Math.toRadians(angleDeg.toDouble())
            val px = cx + r * Math.sin(angleRad).toFloat()
            val py = cy - r * Math.cos(angleRad).toFloat()
            canvas.drawLine(cx, cy, px, py, sGridPaint)
        }

        // Outer Primitive Boundary
        canvas.drawCircle(cx, cy, r, sBoundaryPaint)

        // Cardinal Labels (N, E, S, W)
        val sLabelPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#0F172A")
            textSize = 9f
            isFakeBoldText = true
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        canvas.drawText("N", cx, cy - r - 5f, sLabelPaint)
        canvas.drawText("S", cx, cy + r + 11f, sLabelPaint)
        sLabelPaint.textAlign = android.graphics.Paint.Align.LEFT
        canvas.drawText("E", cx + r + 5f, cy + 3f, sLabelPaint)
        sLabelPaint.textAlign = android.graphics.Paint.Align.RIGHT
        canvas.drawText("W", cx - r - 5f, cy + 3f, sLabelPaint)

        // Basal Friction Circle (Dashed)
        val fRadius = getProjectionRadius(frictionAngle, r, isEqualArea)
        val frictionPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#D97706")
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 0.8f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(5f, 5f), 0f)
            isAntiAlias = true
        }
        canvas.drawCircle(cx, cy, fRadius, frictionPaint)

        // Exact Markland Planar Sliding Zone (pole side) & Toppling Zone (slope side)
        fun drawAndroidAnnularSector(innerDip: Double, outerDip: Double, centerAz: Double, halfW: Double, fillHex: String, strokeHex: String) {
            if (outerDip <= innerDip || halfW <= 0.0) return
            val inR = getProjectionRadius(innerDip.coerceIn(0.0, 90.0), r, isEqualArea)
            val outR = getProjectionRadius(outerDip.coerceIn(0.0, 90.0), r, isEqualArea)
            val p = android.graphics.Path()
            val steps = 28
            for (i in 0..steps) {
                val ang = Math.toRadians((centerAz - halfW) + (2.0 * halfW) * i / steps)
                val px = cx + outR * Math.sin(ang).toFloat()
                val py = cy - outR * Math.cos(ang).toFloat()
                if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
            }
            for (i in steps downTo 0) {
                val ang = Math.toRadians((centerAz - halfW) + (2.0 * halfW) * i / steps)
                p.lineTo(cx + inR * Math.sin(ang).toFloat(), cy - inR * Math.cos(ang).toFloat())
            }
            p.close()
            canvas.drawPath(p, android.graphics.Paint().apply { color = android.graphics.Color.parseColor(fillHex); style = android.graphics.Paint.Style.FILL; isAntiAlias = true })
            canvas.drawPath(p, android.graphics.Paint().apply { color = android.graphics.Color.parseColor(strokeHex); style = android.graphics.Paint.Style.STROKE; strokeWidth = 0.8f; isAntiAlias = true })
        }

        val poleSideCenter = if (isUpperHemisphere) slopeDipDir else (slopeDipDir + 180.0) % 360.0
        drawAndroidAnnularSector(frictionAngle, slopeDip, poleSideCenter, lateralLimit, "#33DC2626", "#99DC2626")

        val toppleInnerDip = (90.0 - slopeDip + frictionAngle).coerceIn(0.0, 90.0)
        val toppleCenter = if (isUpperHemisphere) (slopeDipDir + 180.0) % 360.0 else slopeDipDir
        if (toppleInnerDip < 90.0) {
            drawAndroidAnnularSector(toppleInnerDip, 90.0, toppleCenter, lateralLimit, "#2EF59E0B", "#99D97706")
        }

        // Slope Face Great Circle (hemisphere-aware)
        val slopeSegments = projectPlaneGreatCircle(slopeDip, slopeDipDir, 0.0, 0.0, 0.0, cx, cy, r, isEqualArea, isUpperHemisphere)
        val slopeEnvelopePaint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#0284C7")
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 1.6f
            isAntiAlias = true
        }
        slopeSegments.forEach { seg ->
            if (seg.size > 1) {
                val sp = android.graphics.Path().apply {
                    moveTo(seg.first().x, seg.first().y)
                    for (i in 1 until seg.size) lineTo(seg[i].x, seg[i].y)
                }
                canvas.drawPath(sp, slopeEnvelopePaint)
            }
        }

        // Plot Individual Features (hemisphere-aware!)
        joints.forEach { joint ->
            val isPlane = joint.type != StereonetFeatureType.LINE
            val isPlanarDanger = isPlane && isJointPlanarSlidingHazard(joint.dip.toDouble(), joint.dipDirection.toDouble(), slopeDip, slopeDipDir, frictionAngle, lateralLimit)
            val isToppleDanger = isPlane && isJointTopplingHazard(joint.dip.toDouble(), joint.dipDirection.toDouble(), slopeDip, slopeDipDir, frictionAngle, lateralLimit)

            val jPaint = android.graphics.Paint().apply {
                color = joint.color.toArgb()
                isAntiAlias = true
            }

            if (!isPlane) {
                val lo = projectLineationPoint(joint.dip.toDouble(), joint.dipDirection.toDouble(), 0.0, 0.0, 0.0, cx, cy, r, isEqualArea, isUpperHemisphere)
                jPaint.style = android.graphics.Paint.Style.STROKE
                jPaint.strokeWidth = 1.2f
                canvas.drawLine(lo.x - 3.5f, lo.y - 3.5f, lo.x + 3.5f, lo.y + 3.5f, jPaint)
                canvas.drawLine(lo.x - 3.5f, lo.y + 3.5f, lo.x + 3.5f, lo.y - 3.5f, jPaint)
            } else {
                val poleOffset = projectPlanePole(joint.dip.toDouble(), joint.dipDirection.toDouble(), 0.0, 0.0, 0.0, cx, cy, r, isEqualArea, isUpperHemisphere)
                if (isPlanarDanger || isToppleDanger) {
                    val hazRing = android.graphics.Paint().apply {
                        color = if (isPlanarDanger) android.graphics.Color.RED else android.graphics.Color.parseColor("#D97706")
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = 1f
                        isAntiAlias = true
                    }
                    canvas.drawCircle(poleOffset.x, poleOffset.y, 6.5f, hazRing)
                }
                when (joint.type) {
                    StereonetFeatureType.JOINT -> {
                        jPaint.style = android.graphics.Paint.Style.FILL
                        canvas.drawCircle(poleOffset.x, poleOffset.y, 3.5f, jPaint)
                    }
                    StereonetFeatureType.PLANE -> {
                        jPaint.style = android.graphics.Paint.Style.FILL
                        val pPath = android.graphics.Path().apply {
                            moveTo(poleOffset.x, poleOffset.y - 4.2f)
                            lineTo(poleOffset.x + 4.2f, poleOffset.y + 4.2f)
                            lineTo(poleOffset.x - 4.2f, poleOffset.y + 4.2f)
                            close()
                        }
                        canvas.drawPath(pPath, jPaint)
                    }
                    StereonetFeatureType.FAULT -> {
                        jPaint.style = android.graphics.Paint.Style.FILL
                        canvas.drawRect(poleOffset.x - 3.2f, poleOffset.y - 3.2f, poleOffset.x + 3.2f, poleOffset.y + 3.2f, jPaint)
                    }
                    else -> {}
                }
                canvas.drawCircle(poleOffset.x, poleOffset.y, 1f, android.graphics.Paint().apply { color = android.graphics.Color.WHITE; style = android.graphics.Paint.Style.FILL; isAntiAlias = true })

                val segs = projectPlaneGreatCircle(joint.dip.toDouble(), joint.dipDirection.toDouble(), 0.0, 0.0, 0.0, cx, cy, r, isEqualArea, isUpperHemisphere)
                val circlePaint = android.graphics.Paint().apply {
                    color = joint.color.toArgb()
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 0.5f
                    isAntiAlias = true
                    if (joint.type == StereonetFeatureType.FAULT) {
                        pathEffect = android.graphics.DashPathEffect(floatArrayOf(3f, 3f), 0f)
                    }
                }
                segs.forEach { seg ->
                    if (seg.size > 1) {
                        val jp = android.graphics.Path().apply {
                            moveTo(seg.first().x, seg.first().y)
                            for (i in 1 until seg.size) lineTo(seg[i].x, seg[i].y)
                        }
                        canvas.drawPath(jp, circlePaint)
                    }
                }
            }
        }

        // Plot Wedge Intersections (Diamonds, hemisphere-aware)
        wedgeIntersections.forEach { inter ->
            val ip = projectLineationPoint(inter.plunge, inter.trend, 0.0, 0.0, 0.0, cx, cy, r, isEqualArea, isUpperHemisphere)
            val iPath = android.graphics.Path().apply {
                moveTo(ip.x, ip.y - 4.5f)
                lineTo(ip.x + 4.5f, ip.y)
                lineTo(ip.x, ip.y + 4.5f)
                lineTo(ip.x - 4.5f, ip.y)
                close()
            }
            canvas.drawPath(iPath, android.graphics.Paint().apply {
                color = if (inter.isHazard) android.graphics.Color.parseColor("#C62828") else android.graphics.Color.parseColor("#0D47A1")
                style = android.graphics.Paint.Style.FILL
                isAntiAlias = true
            })
            canvas.drawPath(iPath, android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 0.7f
                isAntiAlias = true
            })
        }

        // 4. LEGEND BLOCK
        val legTextPaint = android.graphics.Paint().apply { textSize = 7.5f; isAntiAlias = true; color = android.graphics.Color.parseColor("#334155") }
        val legTitlePaint = android.graphics.Paint().apply { textSize = 8f; isFakeBoldText = true; isAntiAlias = true; color = android.graphics.Color.parseColor("#0F172A") }
        canvas.drawText("LEGEND:", 25f, 432f, legTitlePaint)
        legTextPaint.color = android.graphics.Color.parseColor("#15803D")
        canvas.drawCircle(90f, 429f, 3f, legTextPaint)
        canvas.drawText("Joint", 98f, 432f, legTextPaint)
        legTextPaint.color = android.graphics.Color.parseColor("#0D47A1")
        canvas.drawPath(android.graphics.Path().apply { moveTo(155f, 426f); lineTo(158.5f, 432f); lineTo(151.5f, 432f); close() }, legTextPaint)
        canvas.drawText("Bedding", 163f, 432f, legTextPaint)
        legTextPaint.color = android.graphics.Color.parseColor("#C62828")
        canvas.drawRect(230f, 426f, 236f, 432f, legTextPaint)
        canvas.drawText("Fault", 241f, 432f, legTextPaint)
        legTextPaint.color = android.graphics.Color.parseColor("#DC2626")
        canvas.drawRect(295f, 426f, 303f, 432f, android.graphics.Paint().apply { color = android.graphics.Color.parseColor("#55DC2626"); style = android.graphics.Paint.Style.FILL })
        canvas.drawText("Planar Zone", 307f, 432f, legTextPaint)
        legTextPaint.color = android.graphics.Color.parseColor("#D97706")
        canvas.drawRect(385f, 426f, 393f, 432f, android.graphics.Paint().apply { color = android.graphics.Color.parseColor("#55F59E0B"); style = android.graphics.Paint.Style.FILL })
        canvas.drawText("Topple Zone", 397f, 432f, legTextPaint)
        legTextPaint.color = android.graphics.Color.parseColor("#C62828")
        canvas.drawPath(android.graphics.Path().apply { moveTo(480f, 425f); lineTo(483.5f, 428.5f); lineTo(480f, 432f); lineTo(476.5f, 428.5f); close() }, legTextPaint)
        canvas.drawText("Wedge Risk", 489f, 432f, legTextPaint)

        // 5. STABILITY REPORT HUD BOX (planes only for planar/toppling!)
        val boxBg = android.graphics.Paint().apply { color = android.graphics.Color.parseColor("#F8FAFC"); style = android.graphics.Paint.Style.FILL; isAntiAlias = true }
        val boxBorder = android.graphics.Paint().apply { color = android.graphics.Color.parseColor("#CBD5E1"); style = android.graphics.Paint.Style.STROKE; strokeWidth = 0.8f; isAntiAlias = true }
        canvas.drawRoundRect(20f, 444f, 575f, 520f, 8f, 8f, boxBg)
        canvas.drawRoundRect(20f, 444f, 575f, 520f, 8f, 8f, boxBorder)
        canvas.drawText("STABILITY & STATISTICAL SUMMARY", 30f, 461f, android.graphics.Paint().apply { color = android.graphics.Color.parseColor("#0D47A1"); textSize = 9.5f; isFakeBoldText = true; isAntiAlias = true })

        val planesOnly = joints.filter { it.type != StereonetFeatureType.LINE }
        val pCount = planesOnly.count { isJointPlanarSlidingHazard(it.dip.toDouble(), it.dipDirection.toDouble(), slopeDip, slopeDipDir, frictionAngle, lateralLimit) }
        val tCount = planesOnly.count { isJointTopplingHazard(it.dip.toDouble(), it.dipDirection.toDouble(), slopeDip, slopeDipDir, frictionAngle, lateralLimit) }
        val wCount = wedgeIntersections.count { it.isHazard }
        val fStats = computeFisherStats(joints)
        val betaStats = computeFoldAxis(joints)

        val reportBodyPaint = android.graphics.Paint().apply { color = android.graphics.Color.parseColor("#334155"); textSize = 8.2f; isAntiAlias = true }
        canvas.drawText("Features: ${joints.size} (${planesOnly.size} planes, ${joints.size - planesOnly.size} lineations). Hazards: $pCount planar, $tCount toppling, $wCount wedge.", 30f, 477f, reportBodyPaint)

        val statsLine = buildString {
            if (fStats != null) append("Mean Plane: ${String.format("%.1f", fStats.meanDip)}°/${String.format("%.1f", fStats.meanDipDir)}° (α95=${String.format("%.1f", fStats.alpha95)}°)  ")
            if (betaStats != null) append("Fold β-Axis: ${String.format("%.1f", betaStats.plunge)}°→${String.format("%.1f", betaStats.trend)}°")
        }.ifBlank { "Add additional planes to compute Fisher statistics and Fold β-axis." }
        canvas.drawText(statsLine, 30f, 492f, reportBodyPaint)

        val safetyRec = if (pCount > 0 || tCount > 0 || wCount > 0) {
            "Engineering Action: Unstable kinematic modes detected. Support evaluation recommended."
        } else {
            "Engineering Action: Slope is kinematically stable within entered friction parameters."
        }
        canvas.drawText(safetyRec, 30f, 508f, android.graphics.Paint().apply {
            color = if (pCount > 0 || tCount > 0 || wCount > 0) android.graphics.Color.parseColor("#C62828") else android.graphics.Color.parseColor("#15803D")
            textSize = 8.3f; isFakeBoldText = true; isAntiAlias = true
        })

        // 6. DETAILED STRUCTURES DATA TABLE (multi-page so nothing is dropped!)
        val thPaint = android.graphics.Paint().apply { color = android.graphics.Color.WHITE; textSize = 8.2f; isFakeBoldText = true; isAntiAlias = true }
        val vPaint = android.graphics.Paint().apply { textSize = 8f; isFakeBoldText = true; isAntiAlias = true }
        val footerPaint = android.graphics.Paint().apply { color = android.graphics.Color.GRAY; textSize = 7.5f; isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER }

        fun drawTableHeader(c: android.graphics.Canvas, y: Float) {
            c.drawRect(20f, y, 575f, y + 18f, headerPaint)
            c.drawText("Discontinuity Name", 25f, y + 12f, thPaint)
            c.drawText("Feature Type", 195f, y + 12f, thPaint)
            c.drawText("Orientation", 295f, y + 12f, thPaint)
            c.drawText("Kinematic Verdict", 425f, y + 12f, thPaint)
        }

        val rHeight = 15.5f
        val firstPageItems = joints.take(15)
        val remainingItems = if (joints.size > 15) joints.drop(15) else emptyList()
        val totalPages = 1 + if (remainingItems.isEmpty()) 0 else ((remainingItems.size + 43) / 44)

        drawTableHeader(canvas, 530f)
        var currentY = 564f
        firstPageItems.forEach { j ->
            canvas.drawLine(20f, currentY + 3f, 575f, currentY + 3f, dividerPaint)
            canvas.drawText(j.name.take(30), 25f, currentY, reportBodyPaint)
            canvas.drawText(j.type.label, 195f, currentY, reportBodyPaint)
            val coordsStr = if (j.type == StereonetFeatureType.LINE) "Plunge: ${j.dip}° / Trend: ${j.dipDirection}°" else "Dip: ${j.dip}° / DipDir: ${j.dipDirection}°"
            canvas.drawText(coordsStr, 295f, currentY, reportBodyPaint)
            val isPlanarBad = j.type != StereonetFeatureType.LINE && isJointPlanarSlidingHazard(j.dip.toDouble(), j.dipDirection.toDouble(), slopeDip, slopeDipDir, frictionAngle, lateralLimit)
            val isToppleBad = j.type != StereonetFeatureType.LINE && isJointTopplingHazard(j.dip.toDouble(), j.dipDirection.toDouble(), slopeDip, slopeDipDir, frictionAngle, lateralLimit)
            when {
                j.type == StereonetFeatureType.LINE -> { vPaint.color = android.graphics.Color.parseColor("#7B1FA2"); canvas.drawText("Lineation", 425f, currentY, vPaint) }
                isPlanarBad -> { vPaint.color = android.graphics.Color.parseColor("#C62828"); canvas.drawText("Planar Sliding Hazard", 425f, currentY, vPaint) }
                isToppleBad -> { vPaint.color = android.graphics.Color.parseColor("#D97706"); canvas.drawText("Toppling Hazard", 425f, currentY, vPaint) }
                else -> { vPaint.color = android.graphics.Color.parseColor("#15803D"); canvas.drawText("Stable", 425f, currentY, vPaint) }
            }
            currentY += rHeight
        }
        canvas.drawRect(20f, 530f, 575f, Math.min(currentY - rHeight + 3f, 808f), boxBorder)
        canvas.drawText("Page 1 of $totalPages | Geotechnical Stereonet Stability Report", 297.5f, 822f, footerPaint)
        pdfDocument.finishPage(page)

        // Continuation pages if more than 15 features
        var pageNum = 2
        remainingItems.chunked(44).forEach { chunk ->
            val pInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
            val cPage = pdfDocument.startPage(pInfo)
            val cc = cPage.canvas
            cc.drawText("$projectName — Discontinuities Table (Continued)", 25f, 34f, legTitlePaint)
            drawTableHeader(cc, 46f)
            var cy2 = 80f
            chunk.forEach { j ->
                cc.drawLine(20f, cy2 + 3f, 575f, cy2 + 3f, dividerPaint)
                cc.drawText(j.name.take(30), 25f, cy2, reportBodyPaint)
                cc.drawText(j.type.label, 195f, cy2, reportBodyPaint)
                val coordsStr = if (j.type == StereonetFeatureType.LINE) "Plunge: ${j.dip}° / Trend: ${j.dipDirection}°" else "Dip: ${j.dip}° / DipDir: ${j.dipDirection}°"
                cc.drawText(coordsStr, 295f, cy2, reportBodyPaint)
                val isPlanarBad = j.type != StereonetFeatureType.LINE && isJointPlanarSlidingHazard(j.dip.toDouble(), j.dipDirection.toDouble(), slopeDip, slopeDipDir, frictionAngle, lateralLimit)
                val isToppleBad = j.type != StereonetFeatureType.LINE && isJointTopplingHazard(j.dip.toDouble(), j.dipDirection.toDouble(), slopeDip, slopeDipDir, frictionAngle, lateralLimit)
                when {
                    j.type == StereonetFeatureType.LINE -> { vPaint.color = android.graphics.Color.parseColor("#7B1FA2"); cc.drawText("Lineation", 425f, cy2, vPaint) }
                    isPlanarBad -> { vPaint.color = android.graphics.Color.parseColor("#C62828"); cc.drawText("Planar Sliding Hazard", 425f, cy2, vPaint) }
                    isToppleBad -> { vPaint.color = android.graphics.Color.parseColor("#D97706"); cc.drawText("Toppling Hazard", 425f, cy2, vPaint) }
                    else -> { vPaint.color = android.graphics.Color.parseColor("#15803D"); cc.drawText("Stable", 425f, cy2, vPaint) }
                }
                cy2 += rHeight
            }
            cc.drawRect(20f, 46f, 575f, Math.min(cy2 - rHeight + 3f, 808f), boxBorder)
            cc.drawText("Page $pageNum of $totalPages | Geotechnical Stereonet Stability Report", 297.5f, 822f, footerPaint)
            pdfDocument.finishPage(cPage)
            pageNum++
        }

        // 8. WRITE TO DEVICE MEDIASTORE / DOWNLOADS (API 29+) OR CACHE + FILEPROVIDER
        val fileName = "Stereonet_Geotechnical_Report_${System.currentTimeMillis()}.pdf"
        var sharedUri: android.net.Uri? = null
        var savedToDownloads = false

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val contentResolver = context.contentResolver
            val contentValues = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                val written = contentResolver.openOutputStream(uri)?.use { outputStream ->
                    pdfDocument.writeTo(outputStream)
                    true
                } ?: false
                if (written) {
                    sharedUri = uri
                    savedToDownloads = true
                }
            }
        }

        if (sharedUri == null) {
            val cacheFile = java.io.File(context.cacheDir, fileName)
            java.io.FileOutputStream(cacheFile).use { outputStream ->
                pdfDocument.writeTo(outputStream)
            }
            val authority = "${context.packageName}.fileprovider"
            sharedUri = androidx.core.content.FileProvider.getUriForFile(context, authority, cacheFile)
        }

        pdfDocument.close()

        Toast.makeText(
            context,
            if (savedToDownloads) "Geotechnical Report saved to Downloads!" else "Geotechnical PDF ready to share!",
            Toast.LENGTH_LONG
        ).show()

        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(android.content.Intent.EXTRA_STREAM, sharedUri)
            putExtra(android.content.Intent.EXTRA_SUBJECT, "Stereonet Geotechnical Report - $projectName")
            putExtra(android.content.Intent.EXTRA_TEXT, "Attached is the generated stereonet kinematic analysis PDF report.")
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(android.content.Intent.createChooser(shareIntent, "Share Geotechnical PDF"))
        } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(context, "No compatible app found to open or share PDF.", Toast.LENGTH_LONG).show()
        }
    } catch (e: Exception) {
        try { pdfDocument.close() } catch (_: Exception) {}
        e.printStackTrace()
        Toast.makeText(context, "Export error: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

