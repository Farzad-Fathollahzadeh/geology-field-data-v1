package com.example

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun ToolboxTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    activeColor: androidx.compose.ui.graphics.Color,
    isOutdoor: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (isActive) activeColor.copy(alpha = 0.15f) else androidx.compose.ui.graphics.Color.Transparent
    val borderCol = if (isActive) activeColor else (if (isOutdoor) androidx.compose.ui.graphics.Color(0xFFCBD5E1) else androidx.compose.ui.graphics.Color(0xFF475569))
    val textCol = if (isActive) activeColor else (if (isOutdoor) androidx.compose.ui.graphics.Color(0xFF0F172A) else androidx.compose.ui.graphics.Color(0xFFF8FAFC))
    val iconCol = if (isActive) activeColor else (if (isOutdoor) androidx.compose.ui.graphics.Color(0xFF334155) else androidx.compose.ui.graphics.Color(0xFFCBD5E1))

    androidx.compose.material3.Card(
        onClick = onClick,
        modifier = androidx.compose.ui.Modifier
            .width(80.dp)
            .height(68.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = bgColor
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderCol),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = androidx.compose.ui.Modifier.fillMaxSize().padding(4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            androidx.compose.material3.Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconCol,
                modifier = androidx.compose.ui.Modifier.size(20.dp)
            )
            Spacer(modifier = androidx.compose.ui.Modifier.height(6.dp))
            androidx.compose.material3.Text(
                text = label,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = textCol,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                lineHeight = 10.sp
            )
        }
    }
}

enum class MapPanel {
    TOOLBOX,
    LAYERS,
    SURVEYOR,
    SETTINGS,
    JOURNAL,
    STRUCTURES,
    DRAW_CONTACT
}

@Composable
fun UnifiedMapPanel(
    panel: MapPanel,
    isOutdoorMode: Boolean,
    onBackToToolbox: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    val containerBg = if (isOutdoorMode) Color.White else Color(0xFA0F172A)
    val borderColor = if (isOutdoorMode) Color(0xFF0F172A).copy(0.2f) else Color(0xFF60A5FA).copy(0.45f)
    val contentColor = if (isOutdoorMode) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val accentColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        colors = CardDefaults.cardColors(containerColor = containerBg),
        border = BorderStroke(1.5.dp, borderColor),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Header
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
                    val headerIcon = when (panel) {
                        MapPanel.TOOLBOX -> Icons.Default.Apps
                        MapPanel.LAYERS -> Icons.Default.Layers
                        MapPanel.SURVEYOR -> Icons.Default.Explore
                        MapPanel.SETTINGS -> Icons.Default.Settings
                        MapPanel.JOURNAL -> Icons.AutoMirrored.Filled.List
                        MapPanel.STRUCTURES -> Icons.Default.FilterAlt
                        MapPanel.DRAW_CONTACT -> Icons.Default.Brush
                    }
                    val headerTitle = when (panel) {
                        MapPanel.TOOLBOX -> "FIELD INSTRUMENTS"
                        MapPanel.LAYERS -> "MAP LAYER PROVIDER"
                        MapPanel.SURVEYOR -> "BEARING & DISTANCE SURVEYOR"
                        MapPanel.SETTINGS -> "ADVANCED GNSS PARAMETERS"
                        MapPanel.JOURNAL -> "SAVED PATHS & STATIONS JOURNAL"
                        MapPanel.STRUCTURES -> "GEOLOGICAL STRUCTURES FILTER"
                        MapPanel.DRAW_CONTACT -> "DRAW GEOLOGICAL BOUNDARIES"
                    }
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = headerTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = contentColor,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (panel != MapPanel.TOOLBOX) {
                        IconButton(onClick = onBackToToolbox) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Toolbox",
                                tint = contentColor.copy(alpha = 0.72f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Panel",
                            tint = contentColor.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = contentColor.copy(alpha = 0.1f), thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                content()
            }
        }
    }
}

@Composable
fun UnifiedMapPanelContainer(
    activeMapPanel: MapPanel?,
    onActiveMapPanelChange: (MapPanel?) -> Unit,
    isOutdoorMode: Boolean,
    onOutdoorModeChange: (Boolean) -> Unit,
    isTrackRecordingEnabled: Boolean,
    onTrackRecordingChange: (Boolean) -> Unit,
    showSimulator: Boolean,
    onShowSimulatorChange: (Boolean) -> Unit,
    importedFeaturesCount: Int,
    onImportKmlClick: () -> Unit,
    onClearKmlClick: () -> Unit,
    onOpenUserMapCenter: () -> Unit = {},
    mapMode: MapMode,
    onMapModeChange: (MapMode) -> Unit,
    mapLayer: MapLayerProvider,
    onMapLayerChange: (MapLayerProvider) -> Unit,
    activeSasSourceId: String = "sas_google_sat",
    onSasSourceChange: (String) -> Unit = {},
    sasCustomSources: List<SasMapSource> = emptyList(),
    activeSasOverlayIds: Set<String> = emptySet(),
    onToggleSasOverlay: (String) -> Unit = {},
    sasOverlayOpacity: Float = 0.72f,
    onSasOverlayOpacityChange: (Float) -> Unit = {},
    onQuickCacheArea: () -> Unit = {},
    showUtmGrid: Boolean,
    onShowUtmGridChange: (Boolean) -> Unit,
    currentLat: Double,
    currentLon: Double,
    stationsToShow: List<Station>,
    filteredStations: List<Station>,
    allObservationsList: List<Observation>,
    navigationTargetStation: Station?,
    onNavigationTargetStationChange: (Station?) -> Unit,
    onLocateStation: (Station) -> Unit,
    onDeleteStation: (Station) -> Unit,
    mapboxTokenInput: String,
    onMapboxTokenInputChange: (String) -> Unit,
    gpsAccuracy: Double,
    onGpsAccuracyChange: (Double) -> Unit,
    satelliteCount: Int,
    onSatelliteCountChange: (Int) -> Unit,
    savedTracks: List<Track>,
    onDeleteTrack: (Track) -> Unit,
    onEditTrack: (Track) -> Unit,
    onShareTrack: (Track) -> Unit,
    exportFormatChoice: String,
    onExportFormatChoiceChange: (String) -> Unit,
    structuralFilter: String,
    onStructuralFilterChange: (String) -> Unit,
    showNonStructural: Boolean,
    onShowNonStructuralChange: (Boolean) -> Unit,
    dipMinFilter: Float,
    dipMaxFilter: Float,
    onDipRangeChange: (ClosedFloatingPointRange<Float>) -> Unit,
    contactsList: List<GeologicalContact>,
    onContactsListChange: (List<GeologicalContact>) -> Unit,
    onSaveContact: (String, String, List<Station>, String) -> Unit = { _, _, _, _ -> },
    onDeleteContact: (GeologicalContact) -> Unit = {},
    onLocateContact: (GeologicalContact) -> Unit = {},
    onOpenStationDetail: (Station) -> Unit = {},
    isRealPositionEnabled: Boolean,
    onRealPositionChanged: (Boolean) -> Unit,
    showStationsOverlay: Boolean,
    onShowStationsOverlayChange: (Boolean) -> Unit,
    showSymbolsOverlay: Boolean = true,
    onShowSymbolsOverlayChange: (Boolean) -> Unit = {},
    showContactsOverlay: Boolean = true,
    onShowContactsOverlayChange: (Boolean) -> Unit = {},
    showTracksOverlay: Boolean = true,
    onShowTracksOverlayChange: (Boolean) -> Unit = {},
    isKalmanSmoothingEnabled: Boolean = true,
    onKalmanSmoothingChange: (Boolean) -> Unit = {},
    onNavigateToSurveyTarget: ((Double, Double) -> Unit)? = null,
    onPlotInStereonet: () -> Unit = {},
    isCrossSectionMode: Boolean = false,
    onToggleCrossSectionMode: () -> Unit = {},
    isGloveFieldMode: Boolean = false,
    onToggleGloveFieldMode: () -> Unit = {},
    showSoilGridOverlay: Boolean = true,
    onShowSoilGridOverlayChange: (Boolean) -> Unit = {},
    showTargetPriorityOverlay: Boolean = false,
    onShowTargetPriorityOverlayChange: (Boolean) -> Unit = {},
    onOpenSoilGrid: () -> Unit = {},
    onOpenExplorationHub: () -> Unit = {},
    onPlotTrackProfile: (Track) -> Unit = {},
    showBoreholesOverlay: Boolean = true,
    onShowBoreholesOverlayChange: (Boolean) -> Unit = {},
    boreholeCount: Int = 0,
    showSamplesOverlay: Boolean = true,
    onShowSamplesOverlayChange: (Boolean) -> Unit = {},
    sampleCount: Int = 0,
    showCompassLogsOverlay: Boolean = true,
    onShowCompassLogsOverlayChange: (Boolean) -> Unit = {},
    compassLogCount: Int = 0,
    showRockMechOverlay: Boolean = true,
    onShowRockMechOverlayChange: (Boolean) -> Unit = {},
    rockMechCount: Int = 0
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = activeMapPanel != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = androidx.compose.ui.Modifier
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .widthIn(max = 600.dp)
    ) {
        activeMapPanel?.let { panel ->
            UnifiedMapPanel(
                panel = panel,
                isOutdoorMode = isOutdoorMode,
                onBackToToolbox = { onActiveMapPanelChange(MapPanel.TOOLBOX) },
                onClose = { onActiveMapPanelChange(null) }
            ) {
                val contentColor = if (isOutdoorMode) Color(0xFF0F172A) else Color(0xFFF8FAFC)
                val accentColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA)
                val accentBtnText = if (isOutdoorMode) Color.White else Color(0xFF0F172A)
                when (panel) {
                    MapPanel.TOOLBOX -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.Layers, "Map Layer", false, accentColor, isOutdoorMode, { onActiveMapPanelChange(MapPanel.LAYERS) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(if (isTrackRecordingEnabled) Icons.Default.Stop else Icons.Default.RadioButtonChecked, if (isTrackRecordingEnabled) "Logging..." else "Rec Track", isTrackRecordingEnabled, Color(0xFFC62828), isOutdoorMode, { onTrackRecordingChange(!isTrackRecordingEnabled) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.AutoMirrored.Filled.DirectionsWalk, "Simulator", showSimulator, if (isOutdoorMode) Color(0xFF0284C7) else Color(0xFF38BDF8), isOutdoorMode, { onShowSimulatorChange(!showSimulator) })
                                    }
                                }
                                Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.Explore, "Surveyor", false, accentColor, isOutdoorMode, { onActiveMapPanelChange(MapPanel.SURVEYOR) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.AutoMirrored.Filled.List, "Logs & Paths", false, accentColor, isOutdoorMode, { onActiveMapPanelChange(MapPanel.JOURNAL) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.Settings, "Geodetic Set", false, accentColor, isOutdoorMode, { onActiveMapPanelChange(MapPanel.SETTINGS) })
                                    }
                                }
                                Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.FilterAlt, "Geology Filter", false, accentColor, isOutdoorMode, { onActiveMapPanelChange(MapPanel.STRUCTURES) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.Brush, "Boundaries", false, Color(0xFFC62828), isOutdoorMode, { onActiveMapPanelChange(MapPanel.DRAW_CONTACT) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(if (isOutdoorMode) Icons.Default.WbSunny else Icons.Default.BrightnessMedium, "Sunlight", isOutdoorMode, if (isOutdoorMode) Color(0xFFB45309) else Color(0xFFFBBF24), isOutdoorMode, { onOutdoorModeChange(!isOutdoorMode) })
                                    }
                                }
                                Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.Timeline, "Section A–A'", isCrossSectionMode, Color(0xFFD97706), isOutdoorMode, { onToggleCrossSectionMode(); onActiveMapPanelChange(null) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.DonutLarge, "Stereonet", false, accentColor, isOutdoorMode, { onPlotInStereonet(); onActiveMapPanelChange(null) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.TouchApp, "Glove Mode", isGloveFieldMode, accentColor, isOutdoorMode, { onToggleGloveFieldMode() })
                                    }
                                }
                                Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.GridOn, "Soil Grid", showSoilGridOverlay, Color(0xFF059669), isOutdoorMode, { onOpenSoilGrid(); onActiveMapPanelChange(null) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.TrackChanges, "Targets Rank", showTargetPriorityOverlay, Color(0xFFDC2626), isOutdoorMode, { onOpenExplorationHub(); onActiveMapPanelChange(null) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.Radar, "Target Rings", showTargetPriorityOverlay, Color(0xFFDC2626), isOutdoorMode, { onShowTargetPriorityOverlayChange(!showTargetPriorityOverlay) })
                                    }
                                }
                            }
                            HorizontalDivider(color = if (isOutdoorMode) Color(0xFFE2E8F0) else Color(0xFF334155), thickness = 1.dp)
                            Text("USER MAPS & OVERLAYS", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = if (isOutdoorMode) Color(0xFF475569) else Color(0xFF94A3B8), modifier = androidx.compose.ui.Modifier.padding(horizontal = 4.dp))
                            Button(
                                onClick = onOpenUserMapCenter,
                                modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(38.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = accentBtnText),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Default.CloudUpload, null, modifier = androidx.compose.ui.Modifier.size(16.dp))
                                Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                Text("Import User Map & Overlays", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                            if (importedFeaturesCount > 0) {
                                OutlinedButton(
                                    onClick = onClearKmlClick,
                                    modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(32.dp).testTag("clear_kml_button"),
                                    border = BorderStroke(1.dp, if (isOutdoorMode) Color(0xFFC62828) else Color(0xFFF87171)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = if (isOutdoorMode) Color(0xFFC62828) else Color(0xFFF87171)),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Default.Delete, null, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(4.dp))
                                    Text("Clear Overlay ($importedFeaturesCount)", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    MapPanel.LAYERS -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onOpenUserMapCenter,
                                modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(38.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = accentBtnText),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, null, modifier = androidx.compose.ui.Modifier.size(15.dp))
                                Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                Text("User Map Import Center", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().background(if (isOutdoorMode) Color(0xFFF1F5F9) else Color(0xFF1E293B), RoundedCornerShape(6.dp)).padding(3.dp)) {
                                Button(onClick = { onMapModeChange(MapMode.ONLINE) }, modifier = androidx.compose.ui.Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (mapMode == MapMode.ONLINE) accentColor else Color.Transparent, contentColor = if (mapMode == MapMode.ONLINE) accentBtnText else contentColor), contentPadding = PaddingValues(0.dp), shape = RoundedCornerShape(4.dp)) {
                                    Text("Online Web", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(onClick = { onMapModeChange(MapMode.OFFLINE) }, modifier = androidx.compose.ui.Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (mapMode == MapMode.OFFLINE) accentColor else Color.Transparent, contentColor = if (mapMode == MapMode.OFFLINE) accentBtnText else contentColor), contentPadding = PaddingValues(0.dp), shape = RoundedCornerShape(4.dp)) {
                                    Text("Offline Grid", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (mapMode == MapMode.ONLINE) {
                                var selectedCategory by remember { mutableStateOf("All") }
                                val categories = listOf(
                                    "All" to "All",
                                    "Satellite" to "Sat",
                                    "Topo" to "Topo",
                                    "Geology" to "Geo"
                                )
                                Row(
                                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    categories.forEach { (catKey, catLabel) ->
                                        val isCatSel = selectedCategory == catKey
                                        Box(
                                            modifier = androidx.compose.ui.Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (isCatSel) accentColor else Color.Gray.copy(alpha = 0.18f))
                                                .clickable { selectedCategory = catKey }
                                                .padding(vertical = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                catLabel,
                                                fontSize = 9.sp,
                                                fontWeight = if (isCatSel) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isCatSel) accentBtnText else contentColor,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = androidx.compose.ui.Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 260.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("SAS.Planet Base Maps:", fontSize = 9.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                    val allBaseSources = sasCustomSources.filter { !it.isOverlay } + SasPlanetCatalog.builtInBaseMaps
                                    val filteredBase = if (selectedCategory == "All") allBaseSources else allBaseSources.filter {
                                        it.category.contains(selectedCategory, ignoreCase = true) || (selectedCategory == "Satellite" && it.category.contains("Custom", ignoreCase = true))
                                    }
                                    filteredBase.forEach { src ->
                                        val selected = activeSasSourceId == src.id
                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onSasSourceChange(src.id); onActiveMapPanelChange(null) }.background(if (selected) accentColor.copy(0.14f) else Color.Transparent, RoundedCornerShape(4.dp)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(if (selected) Icons.Default.CheckCircle else Icons.Default.Layers, null, tint = if (selected) accentColor else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                            Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                            Text(src.name, fontSize = 10.5.sp, color = if (selected) accentColor else contentColor, maxLines = 1)
                                        }
                                    }
                                    HorizontalDivider(color = Color.Gray.copy(alpha = 0.2f), modifier = androidx.compose.ui.Modifier.padding(vertical = 2.dp))
                                    Text("SAS.Planet Overlays:", fontSize = 9.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                    val overlaySources = sasCustomSources.filter { it.isOverlay } + SasPlanetCatalog.builtInOverlays
                                    overlaySources.forEach { ov ->
                                        val checked = activeSasOverlayIds.contains(ov.id)
                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onToggleSasOverlay(ov.id) }.background(if (checked) accentColor.copy(0.12f) else Color.Transparent, RoundedCornerShape(4.dp)).padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank, null, tint = if (checked) accentColor else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                            Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                            Text(ov.name, fontSize = 10.sp, color = contentColor, maxLines = 1)
                                        }
                                    }
                                    if (activeSasOverlayIds.isNotEmpty()) {
                                        Row(
                                            modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text("Opacity:", fontSize = 9.sp, color = Color.Gray)
                                            Slider(
                                                value = sasOverlayOpacity,
                                                onValueChange = onSasOverlayOpacityChange,
                                                valueRange = 0.15f..1.0f,
                                                modifier = androidx.compose.ui.Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = onQuickCacheArea,
                                    modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(32.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Default.Download, null, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(4.dp))
                                    Text("Cache Current Area (3km)", fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Column(modifier = androidx.compose.ui.Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Offline Vector Grid Mode Active", fontSize = 10.sp, color = contentColor, fontWeight = FontWeight.Bold)
                                    Text("Allows field recording of tracks and targets cleanly without high-resolution base layers if remote signal is offline.", fontSize = 9.sp, color = Color.Gray, lineHeight = 12.sp)
                                }
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onShowUtmGridChange(!showUtmGrid) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.GridView, null, tint = if (showUtmGrid) accentColor else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text("UTM Grid Overlay", fontSize = 11.sp, color = contentColor)
                                }
                                Checkbox(checked = showUtmGrid, onCheckedChange = onShowUtmGridChange, colors = CheckboxDefaults.colors(checkedColor = accentColor))
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onShowStationsOverlayChange(!showStationsOverlay) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.LocationOn, null, tint = if (showStationsOverlay) accentColor else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text("Geological Stations", fontSize = 11.sp, color = contentColor)
                                }
                                Checkbox(checked = showStationsOverlay, onCheckedChange = onShowStationsOverlayChange, colors = CheckboxDefaults.colors(checkedColor = accentColor))
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onShowSymbolsOverlayChange(!showSymbolsOverlay) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Explore, null, tint = if (showSymbolsOverlay) accentColor else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text("Structural Dip Symbols", fontSize = 11.sp, color = contentColor)
                                }
                                Checkbox(checked = showSymbolsOverlay, onCheckedChange = onShowSymbolsOverlayChange, colors = CheckboxDefaults.colors(checkedColor = accentColor))
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onShowContactsOverlayChange(!showContactsOverlay) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Gesture, null, tint = if (showContactsOverlay) accentColor else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text("Contacts & Fault Lines", fontSize = 11.sp, color = contentColor)
                                }
                                Checkbox(checked = showContactsOverlay, onCheckedChange = onShowContactsOverlayChange, colors = CheckboxDefaults.colors(checkedColor = accentColor))
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onShowTracksOverlayChange(!showTracksOverlay) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Route, null, tint = if (showTracksOverlay) accentColor else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text("Survey Track Paths", fontSize = 11.sp, color = contentColor)
                                }
                                Checkbox(checked = showTracksOverlay, onCheckedChange = onShowTracksOverlayChange, colors = CheckboxDefaults.colors(checkedColor = accentColor))
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onShowSoilGridOverlayChange(!showSoilGridOverlay) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.GridOn, null, tint = if (showSoilGridOverlay) Color(0xFF059669) else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text("Soil Sampling Grid Overlay", fontSize = 11.sp, color = contentColor)
                                }
                                Checkbox(checked = showSoilGridOverlay, onCheckedChange = onShowSoilGridOverlayChange, colors = CheckboxDefaults.colors(checkedColor = Color(0xFF059669)))
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onShowTargetPriorityOverlayChange(!showTargetPriorityOverlay) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.TrackChanges, null, tint = if (showTargetPriorityOverlay) Color(0xFFDC2626) else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text("Exploration Target Halos", fontSize = 11.sp, color = contentColor)
                                }
                                Checkbox(checked = showTargetPriorityOverlay, onCheckedChange = onShowTargetPriorityOverlayChange, colors = CheckboxDefaults.colors(checkedColor = Color(0xFFDC2626)))
                            }
                            HorizontalDivider(color = Color.Gray.copy(alpha = 0.2f), modifier = androidx.compose.ui.Modifier.padding(vertical = 2.dp))
                            Text("Cross-Section Modules Data:", fontSize = 9.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onShowBoreholesOverlayChange(!showBoreholesOverlay) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Adjust, null, tint = if (showBoreholesOverlay) Color(0xFF7C3AED) else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text("Boreholes & Traces ($boreholeCount)", fontSize = 11.sp, color = contentColor)
                                }
                                Checkbox(checked = showBoreholesOverlay, onCheckedChange = onShowBoreholesOverlayChange, colors = CheckboxDefaults.colors(checkedColor = Color(0xFF7C3AED)))
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onShowSamplesOverlayChange(!showSamplesOverlay) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Diamond, null, tint = if (showSamplesOverlay) Color(0xFFF59E0B) else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text("Samples & Assays ($sampleCount)", fontSize = 11.sp, color = contentColor)
                                }
                                Checkbox(checked = showSamplesOverlay, onCheckedChange = onShowSamplesOverlayChange, colors = CheckboxDefaults.colors(checkedColor = Color(0xFFF59E0B)))
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onShowCompassLogsOverlayChange(!showCompassLogsOverlay) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Explore, null, tint = if (showCompassLogsOverlay) Color(0xFF0891B2) else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text("Compass Log Readings ($compassLogCount)", fontSize = 11.sp, color = contentColor)
                                }
                                Checkbox(checked = showCompassLogsOverlay, onCheckedChange = onShowCompassLogsOverlayChange, colors = CheckboxDefaults.colors(checkedColor = Color(0xFF0891B2)))
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onShowRockMechOverlayChange(!showRockMechOverlay) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Assessment, null, tint = if (showRockMechOverlay) Color(0xFF059669) else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text("Rock Mechanics RMR/GSI ($rockMechCount)", fontSize = 11.sp, color = contentColor)
                                }
                                Checkbox(checked = showRockMechOverlay, onCheckedChange = onShowRockMechOverlayChange, colors = CheckboxDefaults.colors(checkedColor = Color(0xFF059669)))
                            }
                        }
                    }
                    MapPanel.SURVEYOR -> {
                        val initialTarget = stationsToShow.firstOrNull()
                        var targetLatStr by remember(initialTarget?.id) {
                            mutableStateOf(
                                String.format(Locale.US, "%.6f", initialTarget?.latitude ?: (currentLat + 0.005))
                            )
                        }
                        var targetLonStr by remember(initialTarget?.id) {
                            mutableStateOf(
                                String.format(Locale.US, "%.6f", initialTarget?.longitude ?: (currentLon + 0.005))
                            )
                        }
                        val parsedTargetLat = targetLatStr.toDoubleOrNull()
                        val parsedTargetLon = targetLonStr.toDoubleOrNull()
                        val isTargetValid = parsedTargetLat != null && parsedTargetLon != null &&
                            parsedTargetLat.isFinite() && parsedTargetLon.isFinite() &&
                            parsedTargetLat in -90.0..90.0 && parsedTargetLon in -180.0..180.0
                        val targetLatVal = if (isTargetValid) parsedTargetLat!! else currentLat
                        val targetLonVal = if (isTargetValid) parsedTargetLon!! else currentLon
                        val lat1Rad = Math.toRadians(currentLat)
                        val lat2Rad = Math.toRadians(targetLatVal)
                        val deltaLatRad = Math.toRadians(targetLatVal - currentLat)
                        val deltaLonRad = Math.toRadians(targetLonVal - currentLon)
                        val a = Math.sin(deltaLatRad / 2.0) * Math.sin(deltaLatRad / 2.0) + Math.cos(lat1Rad) * Math.cos(lat2Rad) * Math.sin(deltaLonRad / 2.0) * Math.sin(deltaLonRad / 2.0)
                        val computedDistanceMeters = 6371000.0 * (2.0 * Math.atan2(Math.sqrt(a.coerceAtLeast(0.0)), Math.sqrt((1.0 - a).coerceAtLeast(0.0))))
                        val yAzimuth = Math.sin(deltaLonRad) * Math.cos(lat2Rad)
                        val xAzimuth = Math.cos(lat1Rad) * Math.sin(lat2Rad) - Math.sin(lat1Rad) * Math.cos(lat2Rad) * Math.cos(deltaLonRad)
                        val bearingDeg = (Math.toDegrees(Math.atan2(yAzimuth, xAzimuth)) + 360.0) % 360.0

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("High-precision geodesic distance to target coordinate", fontSize = 9.sp, color = if (isOutdoorMode) Color(0xFF475569) else Color(0xFFCBD5E1))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = androidx.compose.ui.Modifier.fillMaxWidth()) {
                                OutlinedTextField(value = targetLatStr, onValueChange = { targetLatStr = it }, label = { Text("Target Lat (°)", fontSize = 8.sp, color = contentColor) }, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = contentColor, fontFamily = FontFamily.Monospace), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = androidx.compose.ui.Modifier.weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor, unfocusedBorderColor = Color.Gray.copy(0.4f)))
                                OutlinedTextField(value = targetLonStr, onValueChange = { targetLonStr = it }, label = { Text("Target Lng (°)", fontSize = 8.sp, color = contentColor) }, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = contentColor, fontFamily = FontFamily.Monospace), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = androidx.compose.ui.Modifier.weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor, unfocusedBorderColor = Color.Gray.copy(0.4f)))
                            }
                            if (stationsToShow.isNotEmpty()) {
                                var snapExpanded by remember { mutableStateOf(false) }
                                Box {
                                    OutlinedButton(onClick = { snapExpanded = !snapExpanded }, modifier = androidx.compose.ui.Modifier.fillMaxWidth(), shape = RoundedCornerShape(6.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor), border = BorderStroke(0.5.dp, accentColor.copy(0.6f)), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                        Text("Snap targeting to mapped station", fontSize = 10.sp)
                                        Spacer(androidx.compose.ui.Modifier.weight(1f))
                                        Icon(Icons.Default.ArrowDropDown, null, modifier = androidx.compose.ui.Modifier.size(16.dp))
                                    }
                                    DropdownMenu(expanded = snapExpanded, onDismissRequest = { snapExpanded = false }, modifier = androidx.compose.ui.Modifier.background(if (isOutdoorMode) Color.White else Color(0xFF1E293B)).border(1.dp, accentColor)) {
                                        stationsToShow.forEach { s ->
                                            DropdownMenuItem(text = { Text("${s.stationCode} (Lat: ${String.format(Locale.US, "%.5f", s.latitude)})", fontSize = 11.sp, color = contentColor) }, onClick = { targetLatStr = String.format(Locale.US, "%.6f", s.latitude); targetLonStr = String.format(Locale.US, "%.6f", s.longitude); snapExpanded = false })
                                        }
                                    }
                                }
                            }
                            Card(colors = CardDefaults.cardColors(containerColor = if (isOutdoorMode) Color(0xFFF1F5F9) else Color(0xFF1E293B)), border = BorderStroke(0.5.dp, accentColor.copy(alpha = 0.25f))) {
                                Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Spheroidal Dist", fontSize = 8.5.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                        Text(if (!isTargetValid) "--" else if (computedDistanceMeters >= 1000.0) "${String.format(Locale.US, "%.3f", computedDistanceMeters / 1000.0)} km" else "${computedDistanceMeters.toInt()} m", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accentColor)
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.width(1.dp).height(20.dp).background(Color.Gray.copy(0.5f)))
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("True Bearing", fontSize = 8.5.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                        Text(if (!isTargetValid) "--" else "${String.format(Locale.US, "%.1f° N", bearingDeg)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accentColor)
                                    }
                                }
                            }
                            if (onNavigateToSurveyTarget != null) {
                                Button(
                                    onClick = {
                                        onNavigateToSurveyTarget(targetLatVal, targetLonVal)
                                        onActiveMapPanelChange(null)
                                    },
                                    enabled = isTargetValid,
                                    modifier = androidx.compose.ui.Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = accentBtnText),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = androidx.compose.ui.Modifier.size(16.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text("Pan Map to Target", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    MapPanel.SETTINGS -> {
                        Column(modifier = androidx.compose.ui.Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Live Device GPS Tracking", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = contentColor)
                                Switch(checked = isRealPositionEnabled, onCheckedChange = onRealPositionChanged, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor))
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Kalman Filter Location Smoothing", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = contentColor)
                                Switch(checked = isKalmanSmoothingEnabled, onCheckedChange = onKalmanSmoothingChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentColor))
                            }
                            HorizontalDivider(color = if (isOutdoorMode) Color(0xFFE2E8F0) else Color(0xFF334155))
                            Text("Custom Mapbox SDK Token:", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            OutlinedTextField(value = mapboxTokenInput, onValueChange = onMapboxTokenInputChange, placeholder = { Text("Optional Mapbox access token", fontSize = 10.sp, color = Color.Gray) }, modifier = androidx.compose.ui.Modifier.fillMaxWidth(), textStyle = androidx.compose.ui.text.TextStyle(fontSize = 10.5.sp, color = contentColor, fontFamily = FontFamily.Monospace), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor, unfocusedBorderColor = Color.Gray.copy(0.4f)))
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = androidx.compose.ui.Modifier.fillMaxWidth()) {
                                Text("Sim GPS error: ±${if (gpsAccuracy < 1.0) String.format(Locale.US, "%.0f cm", gpsAccuracy * 100.0) else String.format(Locale.US, "%.1f m", gpsAccuracy)}", fontSize = 10.sp, color = contentColor, modifier = androidx.compose.ui.Modifier.weight(1f))
                                Slider(value = gpsAccuracy.toFloat(), onValueChange = { onGpsAccuracyChange(it.toDouble()) }, valueRange = 0.02f..12.0f, modifier = androidx.compose.ui.Modifier.width(120.dp), colors = SliderDefaults.colors(activeTrackColor = accentColor, thumbColor = accentColor))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = androidx.compose.ui.Modifier.fillMaxWidth()) {
                                listOf(Triple("RTK FIXED", 0.02, 22), Triple("RTK FLOAT", 0.35, 18), Triple("3D DGPS", 1.8, 14), Triple("POOR GPS", 6.5, 6)).forEach { (name, acc, sats) ->
                                    val isSelected = Math.abs(gpsAccuracy - acc) < 0.1
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f).minimumInteractiveComponentSize().clip(RoundedCornerShape(4.dp)).background(if (isSelected) accentColor else (if (isOutdoorMode) Color(0xFFF1F5F9) else Color(0xFF1E293B))).clickable { onGpsAccuracyChange(acc); onSatelliteCountChange(sats) }.padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                                        Text(name, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, color = if (isSelected) accentBtnText else (if (isOutdoorMode) Color(0xFF334155) else Color(0xFFCBD5E1)))
                                    }
                                }
                            }
                        }
                    }
                    MapPanel.JOURNAL -> {
                        var journalTabChoice by remember { mutableStateOf("Tracks") }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Tracks" to "Saved Tracks", "Stations" to "Saved Stations").forEach { (tabKey, tabLabel) ->
                                    val active = journalTabChoice == tabKey
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f).minimumInteractiveComponentSize().clip(RoundedCornerShape(6.dp)).background(if (active) accentColor.copy(alpha = 0.16f) else (if (isOutdoorMode) Color(0xFFF1F5F9) else Color(0xFF1E293B))).border(1.dp, if (active) accentColor else Color.Transparent, RoundedCornerShape(6.dp)).clickable { journalTabChoice = tabKey }.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                        Text(tabLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (active) accentColor else contentColor)
                                    }
                                }
                            }
                            Box(modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(160.dp)) {
                                if (journalTabChoice == "Tracks") {
                                    if (savedTracks.isEmpty()) {
                                        Box(modifier = androidx.compose.ui.Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) { Text("No saved field GPS paths. Tap the record button to log walks.", fontSize = 10.sp, color = if (isOutdoorMode) Color(0xFF475569) else Color(0xFFCBD5E1), textAlign = TextAlign.Center) }
                                    } else {
                                        LazyColumn(modifier = androidx.compose.ui.Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(savedTracks) { track ->
                                                Card(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (isOutdoorMode) Color(0xFFF1F5F9) else Color(0xFF1E293B)), border = BorderStroke(0.5.dp, accentColor.copy(alpha = 0.25f))) {
                                                    Column(modifier = androidx.compose.ui.Modifier.padding(6.dp)) {
                                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                            Text(track.name, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = accentColor)
                                                            Text(java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(track.createdAt)), fontSize = 8.sp, color = Color.Gray, fontFamily = FontFamily.Monospace)
                                                        }
                                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                            Text("Len: ${track.lengthMeters.toInt()}m | Dur: ${track.durationSeconds / 60}m", fontSize = 9.sp, color = contentColor)
                                                            IconButton(onClick = { onDeleteTrack(track) }) { Icon(Icons.Default.Delete, "Delete track", tint = Color(0xFFC62828), modifier = androidx.compose.ui.Modifier.size(16.dp)) }
                                                        }
                                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                                            TextButton(onClick = { onPlotTrackProfile(track); onActiveMapPanelChange(null) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp), modifier = androidx.compose.ui.Modifier.minimumInteractiveComponentSize().testTag("track_elev_profile_btn_${track.id}")) { Icon(Icons.Default.Terrain, null, modifier = androidx.compose.ui.Modifier.size(12.dp), tint = Color(0xFF059669)); Spacer(androidx.compose.ui.Modifier.width(3.dp)); Text("Elev Profile", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF059669)) }
                                                            Spacer(androidx.compose.ui.Modifier.width(4.dp))
                                                            TextButton(onClick = { onEditTrack(track) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp), modifier = androidx.compose.ui.Modifier.minimumInteractiveComponentSize().testTag("edit_track_btn_${track.id}")) { Icon(Icons.Default.Edit, null, modifier = androidx.compose.ui.Modifier.size(12.dp), tint = accentColor); Spacer(androidx.compose.ui.Modifier.width(3.dp)); Text("Edit", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = accentColor) }
                                                            Spacer(androidx.compose.ui.Modifier.width(4.dp))
                                                            TextButton(onClick = { onShareTrack(track) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp), modifier = androidx.compose.ui.Modifier.minimumInteractiveComponentSize().testTag("share_track_btn_${track.id}")) { Icon(Icons.Default.Share, null, modifier = androidx.compose.ui.Modifier.size(12.dp), tint = accentColor); Spacer(androidx.compose.ui.Modifier.width(3.dp)); Text("Share ($exportFormatChoice)", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = accentColor) }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    if (filteredStations.isEmpty()) {
                                        Box(modifier = androidx.compose.ui.Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) { Text("No saved stations in this area.", fontSize = 10.sp, color = if (isOutdoorMode) Color(0xFF475569) else Color(0xFFCBD5E1), textAlign = TextAlign.Center) }
                                    } else {
                                        LazyColumn(modifier = androidx.compose.ui.Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(filteredStations) { station ->
                                                val lat1RadVal = Math.toRadians(currentLat)
                                                val lat2RadVal = Math.toRadians(station.latitude)
                                                val deltaLatRadVal = Math.toRadians(station.latitude - currentLat)
                                                val deltaLonRadVal = Math.toRadians(station.longitude - currentLon)
                                                val aVal = Math.sin(deltaLatRadVal / 2.0) * Math.sin(deltaLatRadVal / 2.0) + Math.cos(lat1RadVal) * Math.cos(lat2RadVal) * Math.sin(deltaLonRadVal / 2.0) * Math.sin(deltaLonRadVal / 2.0)
                                                val distanceToMyPos = 6371000.0 * (2.0 * Math.atan2(Math.sqrt(aVal.coerceAtLeast(0.0)), Math.sqrt((1.0 - aVal).coerceAtLeast(0.0))))

                                                Card(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (isOutdoorMode) Color(0xFFF1F5F9) else Color(0xFF1E293B)), border = BorderStroke(0.5.dp, accentColor.copy(alpha = 0.25f))) {
                                                    Column(modifier = androidx.compose.ui.Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                            Column(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                                                Text("STATION: ${station.stationCode}", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = accentColor)
                                                                Text("Dist: ${if (distanceToMyPos >= 1000.0) String.format(Locale.US, "%.2f km", distanceToMyPos / 1000.0) else String.format(Locale.US, "%.1f m", distanceToMyPos)}", fontSize = 9.sp, color = Color.Gray)
                                                            }
                                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                IconButton(onClick = { onOpenStationDetail(station); onActiveMapPanelChange(null) }) { Icon(Icons.AutoMirrored.Filled.OpenInNew, "Open station detail", tint = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF38BDF8), modifier = androidx.compose.ui.Modifier.size(16.dp)) }
                                                                IconButton(onClick = { onNavigationTargetStationChange(if (navigationTargetStation?.id == station.id) null else station); onActiveMapPanelChange(null) }, modifier = androidx.compose.ui.Modifier.background(if (navigationTargetStation?.id == station.id) accentColor.copy(0.2f) else Color.Transparent, CircleShape)) { Icon(Icons.Default.Navigation, "Navigate to station", tint = if (navigationTargetStation?.id == station.id) accentColor else Color.Gray, modifier = androidx.compose.ui.Modifier.size(16.dp)) }
                                                                IconButton(onClick = { onLocateStation(station); onActiveMapPanelChange(null) }) { Icon(Icons.Default.MyLocation, "Locate station on map", tint = accentColor, modifier = androidx.compose.ui.Modifier.size(16.dp)) }
                                                                IconButton(onClick = { onDeleteStation(station) }) { Icon(Icons.Default.Delete, "Delete station", tint = Color(0xFFC62828), modifier = androidx.compose.ui.Modifier.size(16.dp)) }
                                                            }
                                                        }
                                                        val obsList = allObservationsList.filter { it.stationId == station.id }
                                                        if (obsList.isNotEmpty()) {
                                                            Column(verticalArrangement = Arrangement.spacedBy(1.dp), modifier = androidx.compose.ui.Modifier.padding(start = 4.dp)) {
                                                                obsList.forEach { obs ->
                                                                    val dipText = if (obs.strike != null && obs.dip != null) "S: ${obs.strike}°/D: ${obs.dip}°" else ""
                                                                    Text("• ${obs.observationType}: $dipText ${obs.notes?.take(25) ?: ""}", fontSize = 8.5.sp, color = contentColor.copy(alpha = 0.78f))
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
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Export Layout Format:", fontSize = 8.5.sp, color = Color.Gray)
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    listOf("GPX", "KML", "GeoJSON", "TXT").forEach { format ->
                                        FilterChip(selected = exportFormatChoice == format, onClick = { onExportFormatChoiceChange(format) }, label = { Text(format, fontSize = 8.sp, fontWeight = FontWeight.Bold) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = accentColor, selectedLabelColor = accentBtnText, containerColor = if (isOutdoorMode) Color(0xFFF1F5F9) else Color(0xFF1E293B), labelColor = contentColor))
                                    }
                                }
                            }
                        }
                    }
                    MapPanel.STRUCTURES -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Structure Type:", fontSize = 11.sp, color = Color.Gray, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
                            val optList = listOf("ALL" to "All", "Bedding" to "Bedding", "Joint" to "Joint", "Fault" to "Fault", "Foliation" to "Foliation")
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                optList.take(3).forEach { (field, labelText) ->
                                    val active = structuralFilter == field
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f).minimumInteractiveComponentSize().clip(RoundedCornerShape(4.dp)).background(if (active) accentColor else (if (isOutdoorMode) Color(0xFFF1F5F9) else Color(0xFF1E293B))).clickable { onStructuralFilterChange(field) }.padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                                        Text(labelText, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (active) accentBtnText else contentColor)
                                    }
                                }
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                optList.drop(3).forEach { (field, labelText) ->
                                    val active = structuralFilter == field
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f).minimumInteractiveComponentSize().clip(RoundedCornerShape(4.dp)).background(if (active) accentColor else (if (isOutdoorMode) Color(0xFFF1F5F9) else Color(0xFF1E293B))).clickable { onStructuralFilterChange(field) }.padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                                        Text(labelText, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (active) accentBtnText else contentColor)
                                    }
                                }
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = showNonStructural, onCheckedChange = onShowNonStructuralChange, colors = CheckboxDefaults.colors(checkedColor = accentColor))
                                Text("Show Non-Structural Stations", fontSize = 11.sp, color = contentColor)
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Dip Range: ${dipMinFilter.toInt()}° to ${dipMaxFilter.toInt()}°", fontSize = 11.sp, color = contentColor)
                            }
                            RangeSlider(value = dipMinFilter..dipMaxFilter, onValueChange = { range -> onDipRangeChange(range) }, valueRange = 0f..90f, steps = 8, colors = SliderDefaults.colors(activeTrackColor = accentColor, thumbColor = accentColor), modifier = androidx.compose.ui.Modifier.fillMaxWidth())
                            Text("Legend:", fontSize = 10.sp, color = Color.Gray)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                listOf(
                                    Triple("Bedding", "#EAB308", allObservationsList.count { it.observationType.lowercase().contains("bedding") || it.structureType?.contains("bed", ignoreCase = true) == true }),
                                    Triple("Fault", "#FF3D00", allObservationsList.count { it.observationType.lowercase().contains("fault") }),
                                    Triple("Joint", "#6A1B9A", allObservationsList.count { it.observationType.lowercase().contains("joint") }),
                                    Triple("Foliation", "#E040FB", allObservationsList.count { it.observationType.lowercase().contains("structure") && (it.structureType?.contains("fol", ignoreCase = true) == true || it.structureType?.contains("schist", ignoreCase = true) == true) })
                                ).forEach { (title, hex, count) ->
                                    Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        val swatchColor = try { Color(android.graphics.Color.parseColor(hex)) } catch (_: Exception) { accentColor }
                                        Box(modifier = androidx.compose.ui.Modifier.size(14.dp, 3.dp).background(swatchColor))
                                        Text("$title ($count)", fontSize = 11.sp, color = contentColor)
                                    }
                                }
                            }
                            Spacer(modifier = androidx.compose.ui.Modifier.height(6.dp))
                            Button(
                                onClick = {
                                    onPlotInStereonet()
                                    onActiveMapPanelChange(null)
                                },
                                modifier = androidx.compose.ui.Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("map_to_stereonet_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accentColor,
                                    contentColor = accentBtnText
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.DonutLarge, contentDescription = null, modifier = androidx.compose.ui.Modifier.size(18.dp))
                                Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                Text(
                                    text = "Plot Filtered Stations in Stereonet (${filteredStations.size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    MapPanel.DRAW_CONTACT -> {
                        var draftContactName by remember { mutableStateOf("Contact 1") }
                        var draftContactType by remember { mutableStateOf("FORMATION_CONTACT") }
                        var selectedStations by remember { mutableStateOf(listOf<Station>()) }
                        val context = LocalContext.current

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Boundary or Fault Name:", fontSize = 11.sp, color = Color.Gray)
                            OutlinedTextField(value = draftContactName, onValueChange = { draftContactName = it }, modifier = androidx.compose.ui.Modifier.fillMaxWidth(), textStyle = MaterialTheme.typography.bodyMedium.copy(color = contentColor), placeholder = { Text("e.g. North Fault Line", fontSize = 12.sp, color = Color.Gray) }, maxLines = 1, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFFC62828)))
                            Text("Boundary Line Type:", fontSize = 11.sp, color = Color.Gray)
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("FORMATION_CONTACT" to "Formation", "FAULT_CONTACT" to "Fault", "GRADATIONAL_CONTACT" to "Gradational").forEach { (typeKey, typeLabel) ->
                                    val selected = draftContactType == typeKey
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f).minimumInteractiveComponentSize().clip(RoundedCornerShape(4.dp)).background(if (selected) Color(0xFFC62828) else (if (isOutdoorMode) Color(0xFFF1F5F9) else Color(0xFF1E293B))).clickable { draftContactType = typeKey }.padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                                        Text(typeLabel, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else contentColor)
                                    }
                                }
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${selectedStations.size} stations selected", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = contentColor)
                                Icon(Icons.Default.Gesture, null, tint = Color.Gray)
                            }
                            Text("Select stations to connect:", fontSize = 10.sp, color = Color.Gray)
                            Box(modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(90.dp).background(if (isOutdoorMode) Color(0xFFF8FAFC) else Color(0xFF0F172A), RoundedCornerShape(4.dp)).border(0.5.dp, Color.Gray.copy(0.3f), RoundedCornerShape(4.dp))) {
                                LazyColumn(modifier = androidx.compose.ui.Modifier.fillMaxSize(), contentPadding = PaddingValues(3.dp)) {
                                    items(stationsToShow) { station ->
                                        val indexInDraft = selectedStations.indexOfFirst { it.id == station.id }
                                        val isInDraft = indexInDraft >= 0
                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { selectedStations = if (isInDraft) selectedStations.filter { it.id != station.id } else selectedStations + station }.padding(vertical = 3.dp, horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            if (isInDraft) Box(modifier = androidx.compose.ui.Modifier.clip(CircleShape).background(Color(0xFFC62828)).size(16.dp), contentAlignment = Alignment.Center) { Text((indexInDraft + 1).toString(), fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold) }
                                            else Icon(Icons.Default.AddCircleOutline, null, tint = Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                            Text("${station.stationCode} (Lat: ${String.format(Locale.US, "%.3f", station.latitude)})", fontSize = 11.sp, color = contentColor)
                                        }
                                    }
                                }
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(onClick = { selectedStations = emptyList() }, colors = ButtonDefaults.buttonColors(containerColor = if (isOutdoorMode) Color(0xFFE2E8F0) else Color(0xFF334155), contentColor = contentColor), modifier = androidx.compose.ui.Modifier.weight(1f), shape = RoundedCornerShape(6.dp)) { Text("Clear", fontSize = 11.sp) }
                                Button(onClick = { 
                                    if (selectedStations.size < 2) { 
                                        android.widget.Toast.makeText(context, "Select at least 2 stations!", android.widget.Toast.LENGTH_SHORT).show()
                                        return@Button 
                                    }
                                    val color = when (draftContactType) { 
                                        "FAULT_CONTACT" -> "#FF3D00" 
                                        "GRADATIONAL_CONTACT" -> "#6A1B9A" 
                                        else -> "#0D47A1" 
                                    }
                                    val finalContactName = draftContactName.trim().ifBlank { "Contact ${contactsList.size + 1}" }
                                    onSaveContact(finalContactName, draftContactType, selectedStations, color)
                                    draftContactName = "Contact ${contactsList.size + 2}"
                                    selectedStations = emptyList()
                                    onActiveMapPanelChange(null)
                                    android.widget.Toast.makeText(context, "Geological boundary saved permanently!", android.widget.Toast.LENGTH_SHORT).show()
                                }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828), contentColor = Color.White), modifier = androidx.compose.ui.Modifier.weight(1.3f), shape = RoundedCornerShape(6.dp)) { 
                                    Text("Save Boundary", fontSize = 11.sp, fontWeight = FontWeight.Bold) 
                                }
                            }
                            if (contactsList.isNotEmpty()) {
                                HorizontalDivider(color = Color.Gray.copy(alpha = 0.25f), modifier = androidx.compose.ui.Modifier.padding(vertical = 2.dp))
                                Text("Saved Project Boundaries (${contactsList.size}):", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = contentColor)
                                LazyColumn(modifier = androidx.compose.ui.Modifier.fillMaxWidth().heightIn(max = 90.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    items(contactsList, key = { it.id }) { contact ->
                                        val swatchColor = try { Color(android.graphics.Color.parseColor(contact.colorHex)) } catch (_: Exception) { Color(0xFF0D47A1) }
                                        Row(
                                            modifier = androidx.compose.ui.Modifier.fillMaxWidth().background(if (isOutdoorMode) Color(0xFFF1F5F9) else Color(0xFF1E293B), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(modifier = androidx.compose.ui.Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Box(modifier = androidx.compose.ui.Modifier.size(10.dp).clip(CircleShape).background(swatchColor))
                                                Text("${contact.name} (${contact.points.size} pts)", fontSize = 10.sp, color = contentColor, maxLines = 1)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                IconButton(onClick = { onLocateContact(contact); onActiveMapPanelChange(null) }) {
                                                    Icon(Icons.Default.MyLocation, "Locate boundary on map", tint = accentColor, modifier = androidx.compose.ui.Modifier.size(16.dp))
                                                }
                                                IconButton(onClick = { onDeleteContact(contact) }) {
                                                    Icon(Icons.Default.Delete, "Delete boundary", tint = Color(0xFFC62828), modifier = androidx.compose.ui.Modifier.size(16.dp))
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
}
