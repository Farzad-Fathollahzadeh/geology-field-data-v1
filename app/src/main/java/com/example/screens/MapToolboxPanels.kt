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
    val borderCol = if (isActive) activeColor else (if (isOutdoor) androidx.compose.ui.graphics.Color.LightGray else androidx.compose.ui.graphics.Color.Gray.copy(alpha = 0.3f))
    val textCol = if (isActive) activeColor else (if (isOutdoor) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White)
    val iconCol = if (isActive) activeColor else (if (isOutdoor) androidx.compose.ui.graphics.Color.DarkGray else androidx.compose.ui.graphics.Color.LightGray)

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
    isFarsiMode: Boolean,
    onBackToToolbox: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    val containerBg = if (isOutdoorMode) Color.White else Color(0xFA111513)
    val borderColor = if (isOutdoorMode) Color.Black.copy(0.2f) else Color(0xFF00E5FF).copy(0.4f)
    val contentColor = if (isOutdoorMode) Color.Black else Color.White
    val accentColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)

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
                        MapPanel.JOURNAL -> Icons.Default.List
                        MapPanel.STRUCTURES -> Icons.Default.FilterAlt
                        MapPanel.DRAW_CONTACT -> Icons.Default.Brush
                    }
                    val headerTitle = when (panel) {
                        MapPanel.TOOLBOX -> if (isFarsiMode) "ابزارهای صحرایی زمین‌شناختی" else "FIELD INSTRUMENTS"
                        MapPanel.LAYERS -> if (isFarsiMode) "مدیریت لایه‌های نقشه" else "MAP LAYER PROVIDER"
                        MapPanel.SURVEYOR -> if (isFarsiMode) "نقشه‌بردار گرای گرادیان و فاصله" else "BEARING & DISTANCE SURVEYOR"
                        MapPanel.SETTINGS -> if (isFarsiMode) "تنظیمات پیشرفته حسگرها" else "ADVANCED GNSS PARAMETERS"
                        MapPanel.JOURNAL -> if (isFarsiMode) "دفترچه لاگ مسیرها و ایستگاه‌ها" else "SAVED PATHS & STATIONS JOURNAL"
                        MapPanel.STRUCTURES -> if (isFarsiMode) "فیلتر لایه‌ها و ساختارها" else "GEOLOGICAL STRUCTURES FILTER"
                        MapPanel.DRAW_CONTACT -> if (isFarsiMode) "ترسیم مرزها و گسل‌های ساختاری" else "DRAW GEOLOGICAL BOUNDARIES"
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (panel != MapPanel.TOOLBOX) {
                        IconButton(
                            onClick = onBackToToolbox,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back to Toolbox",
                                tint = contentColor.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = contentColor.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Divider(color = contentColor.copy(alpha = 0.1f), thickness = 1.dp)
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
    isFarsiMode: Boolean,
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
    onPlotInStereonet: () -> Unit = {},
    isCrossSectionMode: Boolean = false,
    onToggleCrossSectionMode: () -> Unit = {},
    isGloveFieldMode: Boolean = false,
    onToggleGloveFieldMode: () -> Unit = {}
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
                isFarsiMode = isFarsiMode,
                onBackToToolbox = { onActiveMapPanelChange(MapPanel.TOOLBOX) },
                onClose = { onActiveMapPanelChange(null) }
            ) {
                val contentColor = if (isOutdoorMode) Color.Black else Color.White
                when (panel) {
                    MapPanel.TOOLBOX -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.Layers, if (isFarsiMode) "لایه‌های نقشه" else "Map Layer", false, if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF), isOutdoorMode, { onActiveMapPanelChange(MapPanel.LAYERS) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(if (isTrackRecordingEnabled) Icons.Default.Stop else Icons.Default.RadioButtonChecked, if (isTrackRecordingEnabled) (if (isFarsiMode) "درحال ضبط..." else "Logging...") else (if (isFarsiMode) "ضبط مسیر" else "Rec Track"), isTrackRecordingEnabled, Color(0xFFFF3030), isOutdoorMode, { onTrackRecordingChange(!isTrackRecordingEnabled) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.DirectionsWalk, if (isFarsiMode) "شبیه‌ساز گام" else "Simulator", showSimulator, if (isOutdoorMode) Color(0xFF0288D1) else Color(0xFF00B0FF), isOutdoorMode, { onShowSimulatorChange(!showSimulator) })
                                    }
                                }
                                Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.Explore, if (isFarsiMode) "سنجش فاصله" else "Surveyor", false, if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF), isOutdoorMode, { onActiveMapPanelChange(MapPanel.SURVEYOR) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.List, if (isFarsiMode) "تاریخچه لاگ" else "Logs Traves", false, if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF), isOutdoorMode, { onActiveMapPanelChange(MapPanel.JOURNAL) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.Settings, if (isFarsiMode) "تنظیمات نقشه" else "Geodetic Set", false, if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF), isOutdoorMode, { onActiveMapPanelChange(MapPanel.SETTINGS) })
                                    }
                                }
                                Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.FilterAlt, if (isFarsiMode) "فیلتر لایه‌ها" else "Geology Filt", false, if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF), isOutdoorMode, { onActiveMapPanelChange(MapPanel.STRUCTURES) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.Brush, if (isFarsiMode) "ترسیم مرزها" else "Bound Pencil", false, Color(0xFFD50000), isOutdoorMode, { onActiveMapPanelChange(MapPanel.DRAW_CONTACT) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(if (isOutdoorMode) Icons.Default.WbSunny else Icons.Default.BrightnessMedium, if (isFarsiMode) "نور آفتاب" else "Sunsight", isOutdoorMode, Color(0xFFFFD54F), isOutdoorMode, { onOutdoorModeChange(!isOutdoorMode) })
                                    }
                                }
                                Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.Timeline, if (isFarsiMode) "خط نیمرخ A-A'" else "Section A–A'", isCrossSectionMode, Color(0xFFFF6D00), isOutdoorMode, { onToggleCrossSectionMode(); onActiveMapPanelChange(null) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.DonutLarge, if (isFarsiMode) "استریونت" else "Stereonet", false, if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF), isOutdoorMode, { onPlotInStereonet(); onActiveMapPanelChange(null) })
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        ToolboxTile(Icons.Default.TouchApp, if (isFarsiMode) "حالت دستکش" else "Glove Mode", isGloveFieldMode, if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF60A5FA), isOutdoorMode, { onToggleGloveFieldMode() })
                                    }
                                }
                            }
                            Divider(color = if (isOutdoorMode) Color.LightGray.copy(0.4f) else Color.DarkGray.copy(0.4f), thickness = 1.dp)
                            Text(if (isFarsiMode) "مرکز ورود نقشه‌های کاربر (MBTiles / کالیبراسیون)" else "USER MAPS & OVERLAYS", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = if (isOutdoorMode) Color.DarkGray else Color.LightGray, modifier = androidx.compose.ui.Modifier.padding(horizontal = 4.dp))
                            Button(
                                onClick = onOpenUserMapCenter,
                                modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(38.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF), contentColor = if (isOutdoorMode) Color.White else Color(0xFF0C100D)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Default.CloudUpload, null, modifier = androidx.compose.ui.Modifier.size(16.dp))
                                Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                Text(if (isFarsiMode) "ورود نقشه آفلاین یا تصویر کالیبره‌شده" else "Import User Map & Overlays", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                            if (importedFeaturesCount > 0) {
                                OutlinedButton(
                                    onClick = onClearKmlClick,
                                    modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(32.dp).testTag("clear_kml_button"),
                                    border = BorderStroke(1.dp, if (isOutdoorMode) Color(0xFFC62828) else Color(0xFFFF5252)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = if (isOutdoorMode) Color(0xFFC62828) else Color(0xFFFF5252)),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Default.Delete, null, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(4.dp))
                                    Text(if (isFarsiMode) "حذف لایه‌ها ($importedFeaturesCount)" else "Clear Overlay ($importedFeaturesCount)", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    MapPanel.LAYERS -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onOpenUserMapCenter,
                                modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(38.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF), contentColor = if (isOutdoorMode) Color.White else Color(0xFF0C100D)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, null, modifier = androidx.compose.ui.Modifier.size(15.dp))
                                Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                Text(if (isFarsiMode) "مرکز ورود نقشه‌های کاربر (MBTiles / تصویر)" else "User Map Import Center", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().background(if (isOutdoorMode) Color(0xFFF1F1F1) else Color.Black.copy(0.3f), RoundedCornerShape(6.dp)).padding(3.dp)) {
                                Button(onClick = { onMapModeChange(MapMode.ONLINE) }, modifier = androidx.compose.ui.Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (mapMode == MapMode.ONLINE) (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)) else Color.Transparent, contentColor = if (mapMode == MapMode.ONLINE) (if (isOutdoorMode) Color.White else Color.Black) else (if (isOutdoorMode) Color.Black else Color.White)), contentPadding = PaddingValues(0.dp), shape = RoundedCornerShape(4.dp)) {
                                    Text(if (isFarsiMode) "آنلاین وب" else "Online Webs", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(onClick = { onMapModeChange(MapMode.OFFLINE) }, modifier = androidx.compose.ui.Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (mapMode == MapMode.OFFLINE) (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)) else Color.Transparent, contentColor = if (mapMode == MapMode.OFFLINE) (if (isOutdoorMode) Color.White else Color.Black) else (if (isOutdoorMode) Color.Black else Color.White)), contentPadding = PaddingValues(0.dp), shape = RoundedCornerShape(4.dp)) {
                                    Text(if (isFarsiMode) "شبکه آفلاین" else "Offline Grid", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (mapMode == MapMode.ONLINE) {
                                var selectedCategory by remember { mutableStateOf("All") }
                                val categories = listOf(
                                    "All" to (if (isFarsiMode) "همه" else "All"),
                                    "Satellite" to (if (isFarsiMode) "ماهواره" else "Sat"),
                                    "Topo" to (if (isFarsiMode) "توپو" else "Topo"),
                                    "Geology" to (if (isFarsiMode) "زمین‌شناسی" else "Geo")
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
                                                .background(if (isCatSel) (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)) else Color.Gray.copy(alpha = 0.15f))
                                                .clickable { selectedCategory = catKey }
                                                .padding(vertical = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                catLabel,
                                                fontSize = 9.sp,
                                                fontWeight = if (isCatSel) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isCatSel) (if (isOutdoorMode) Color.White else Color.Black) else (if (isOutdoorMode) Color.Black else Color.White),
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
                                    Text(if (isFarsiMode) "منابع نقشه SAS.Planet:" else "SAS.Planet Base Maps:", fontSize = 9.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                    val allBaseSources = sasCustomSources.filter { !it.isOverlay } + SasPlanetCatalog.builtInBaseMaps
                                    val filteredBase = if (selectedCategory == "All") allBaseSources else allBaseSources.filter {
                                        it.category.contains(selectedCategory, ignoreCase = true) || (selectedCategory == "Satellite" && it.category.contains("Custom", ignoreCase = true))
                                    }
                                    filteredBase.forEach { src ->
                                        val selected = activeSasSourceId == src.id
                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onSasSourceChange(src.id); onActiveMapPanelChange(null) }.background(if (selected) (if (isOutdoorMode) Color(0xFF0D47A1).copy(0.12f) else Color(0xFF00E5FF).copy(0.12f)) else Color.Transparent, RoundedCornerShape(4.dp)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(if (selected) Icons.Default.CheckCircle else Icons.Default.Layers, null, tint = if (selected) (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)) else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                            Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                            Text(if (isFarsiMode) src.nameFa else src.name, fontSize = 10.5.sp, color = if (selected) (if (isOutdoorMode) Color(0xFF0A2E6E) else Color(0xFF00FFE0)) else (if (isOutdoorMode) Color.Black else Color.White), maxLines = 1)
                                        }
                                    }
                                    Divider(color = Color.Gray.copy(alpha = 0.2f), modifier = androidx.compose.ui.Modifier.padding(vertical = 2.dp))
                                    Text(if (isFarsiMode) "لایه‌های ترکیبی (Overlays):" else "SAS.Planet Overlays:", fontSize = 9.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                    val overlaySources = sasCustomSources.filter { it.isOverlay } + SasPlanetCatalog.builtInOverlays
                                    overlaySources.forEach { ov ->
                                        val checked = activeSasOverlayIds.contains(ov.id)
                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onToggleSasOverlay(ov.id) }.background(if (checked) (if (isOutdoorMode) Color(0xFF0D47A1).copy(0.10f) else Color(0xFF00E5FF).copy(0.10f)) else Color.Transparent, RoundedCornerShape(4.dp)).padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank, null, tint = if (checked) (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)) else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                            Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                            Text(if (isFarsiMode) ov.nameFa else ov.name, fontSize = 10.sp, color = if (isOutdoorMode) Color.Black else Color.White, maxLines = 1)
                                        }
                                    }
                                    if (activeSasOverlayIds.isNotEmpty()) {
                                        Row(
                                            modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(if (isFarsiMode) "شفافیت:" else "Opacity:", fontSize = 9.sp, color = Color.Gray)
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
                                    Text(if (isFarsiMode) "ذخیره آفلاین محدوده فعلی (3km)" else "Cache Current Area (3km)", fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Column(modifier = androidx.compose.ui.Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(if (isFarsiMode) "شبکه آفلاین بدون ماهواره فعال است" else "Offline Vector Grid Mode Active", fontSize = 10.sp, color = if (isOutdoorMode) Color.Black else Color.LightGray, fontWeight = FontWeight.Bold)
                                    Text(if (isFarsiMode) "امکان ثبت فواصل، برداشت‌های ساختاری و فیلترهای زمین‌شناختی بدون آتن‌دهی فراهم می‌باشد." else "Allows field recording of tracks and targets cleanly without high-resolution base layers if remote signal is offline.", fontSize = 9.sp, color = Color.Gray, lineHeight = 12.sp)
                                }
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { onShowUtmGridChange(!showUtmGrid) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.GridView, null, tint = if (showUtmGrid) (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)) else Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                    Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                    Text(if (isFarsiMode) "نمایش خطوط شبکه UTM" else "UTM Grid Overlay", fontSize = 11.sp, color = if (isOutdoorMode) Color.Black else Color.White)
                                }
                                Checkbox(checked = showUtmGrid, onCheckedChange = onShowUtmGridChange, colors = CheckboxDefaults.colors(checkedColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)))
                            }
                        }
                    }
                    MapPanel.SURVEYOR -> {
                        var targetLatStr by remember { mutableStateOf("35.7000") }
                        var targetLonStr by remember { mutableStateOf("51.4300") }
                        val targetLatVal = targetLatStr.toDoubleOrNull() ?: 35.7
                        val targetLonVal = targetLonStr.toDoubleOrNull() ?: 51.43
                        val lat1Rad = Math.toRadians(currentLat)
                        val lat2Rad = Math.toRadians(targetLatVal)
                        val deltaLatRad = Math.toRadians(targetLatVal - currentLat)
                        val deltaLonRad = Math.toRadians(targetLonVal - currentLon)
                        val a = Math.sin(deltaLatRad / 2.0) * Math.sin(deltaLatRad / 2.0) + Math.cos(lat1Rad) * Math.cos(lat2Rad) * Math.sin(deltaLonRad / 2.0) * Math.sin(deltaLonRad / 2.0)
                        val computedDistanceMeters = 6371000.0 * (2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a)))
                        val yAzimuth = Math.sin(deltaLonRad) * Math.cos(lat2Rad)
                        val xAzimuth = Math.cos(lat1Rad) * Math.sin(lat2Rad) - Math.sin(lat1Rad) * Math.cos(lat2Rad) * Math.cos(deltaLonRad)
                        val bearingDeg = (Math.toDegrees(Math.atan2(yAzimuth, xAzimuth)) + 360.0) % 360.0

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (isFarsiMode) "سنجش فاصله ژئودزیک با دقت بالا تا هدف معین" else "High-precision geodesic distance to borehole target", fontSize = 9.sp, color = if (isOutdoorMode) Color.DarkGray else Color.LightGray)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = androidx.compose.ui.Modifier.fillMaxWidth()) {
                                OutlinedTextField(value = targetLatStr, onValueChange = { targetLatStr = it }, label = { Text(if (isFarsiMode) "عرض هدف (°)" else "Target Lat (°)", fontSize = 8.sp, color = if (isOutdoorMode) Color.Black else Color.LightGray) }, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = if (isOutdoorMode) Color.Black else Color.White, fontFamily = FontFamily.Monospace), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = androidx.compose.ui.Modifier.weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = if (isOutdoorMode) Color.Black else Color(0xFF00E5FF), unfocusedBorderColor = Color.Gray.copy(0.4f)))
                                OutlinedTextField(value = targetLonStr, onValueChange = { targetLonStr = it }, label = { Text(if (isFarsiMode) "طول هدف (°)" else "Target Lng (°)", fontSize = 8.sp, color = if (isOutdoorMode) Color.Black else Color.LightGray) }, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = if (isOutdoorMode) Color.Black else Color.White, fontFamily = FontFamily.Monospace), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = androidx.compose.ui.Modifier.weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = if (isOutdoorMode) Color.Black else Color(0xFF00E5FF), unfocusedBorderColor = Color.Gray.copy(0.4f)))
                            }
                            if (stationsToShow.isNotEmpty()) {
                                var snapExpanded by remember { mutableStateOf(false) }
                                Box {
                                    OutlinedButton(onClick = { snapExpanded = !snapExpanded }, modifier = androidx.compose.ui.Modifier.fillMaxWidth(), shape = RoundedCornerShape(6.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = if (isOutdoorMode) Color.Black else Color(0xFF00E5FF)), border = BorderStroke(0.5.dp, if (isOutdoorMode) Color.Black else Color(0xFF00E5FF).copy(0.6f)), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                        Text(if (isFarsiMode) "نشاندن هدف روی ایستگاه‌های ثبت‌شده" else "Snap targeting to mapped station", fontSize = 10.sp)
                                        Spacer(androidx.compose.ui.Modifier.weight(1f))
                                        Icon(Icons.Default.ArrowDropDown, null, modifier = androidx.compose.ui.Modifier.size(16.dp))
                                    }
                                    DropdownMenu(expanded = snapExpanded, onDismissRequest = { snapExpanded = false }, modifier = androidx.compose.ui.Modifier.background(if (isOutdoorMode) Color.White else Color(0xFF161C19)).border(1.dp, if (isOutdoorMode) Color.Black else Color(0xFF00E5FF))) {
                                        stationsToShow.forEach { s ->
                                            DropdownMenuItem(text = { Text("${s.stationCode} (Lat: ${s.latitude})", fontSize = 11.sp, color = if (isOutdoorMode) Color.Black else Color.White) }, onClick = { targetLatStr = s.latitude.toString(); targetLonStr = s.longitude.toString(); snapExpanded = false })
                                        }
                                    }
                                }
                            }
                            Card(colors = CardDefaults.cardColors(containerColor = if (isOutdoorMode) Color(0xFFEEEEEE) else Color.Black.copy(0.4f)), border = BorderStroke(0.5.dp, if (isOutdoorMode) Color.Black else Color(0xFF00E5FF).copy(alpha = 0.2f))) {
                                Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(if (isFarsiMode) "فاصله ژئودزیک" else "Spheroidal Dist", fontSize = 8.5.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                        Text(if (computedDistanceMeters >= 1000.0) "${String.format(Locale.US, "%.3f", computedDistanceMeters / 1000.0)} km" else "${computedDistanceMeters.toInt()} m", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00FFE0))
                                    }
                                    Box(modifier = androidx.compose.ui.Modifier.width(1.dp).height(20.dp).background(Color.Gray.copy(0.5f)))
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(if (isFarsiMode) "گرای حقیقی" else "True Bearing", fontSize = 8.5.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                        Text("${String.format(Locale.US, "%.1f° N", bearingDeg)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00FFE0))
                                    }
                                }
                            }
                        }
                    }
                    MapPanel.SETTINGS -> {
                        Column(modifier = androidx.compose.ui.Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (isFarsiMode) "سامانه تقویت سخت‌افزاری RTK" else "RTK Hardware Phased Booster", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = contentColor)
                                Switch(checked = isRealPositionEnabled, onCheckedChange = onRealPositionChanged, colors = SwitchDefaults.colors(checkedThumbColor = if (isOutdoorMode) Color.White else Color.Black, checkedTrackColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)))
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (isFarsiMode) "فیلتر کالمن برای حذف نویز لوکیشن" else "Kalman Filter Location Smoothing", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = contentColor)
                                Switch(checked = showStationsOverlay, onCheckedChange = onShowStationsOverlayChange, colors = SwitchDefaults.colors(checkedThumbColor = if (isOutdoorMode) Color.White else Color.Black, checkedTrackColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)))
                            }
                            Divider(color = if (isOutdoorMode) Color.LightGray else Color.White.copy(0.1f))
                            Text(if (isFarsiMode) "توکن سفارشی مپ‌باکس:" else "Custom Mapbox SDK Token:", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            OutlinedTextField(value = mapboxTokenInput, onValueChange = onMapboxTokenInputChange, modifier = androidx.compose.ui.Modifier.fillMaxWidth(), textStyle = androidx.compose.ui.text.TextStyle(fontSize = 10.5.sp, color = contentColor, fontFamily = FontFamily.Monospace), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = if (isOutdoorMode) Color.Black else Color(0xFF00E5FF), unfocusedBorderColor = Color.Gray.copy(0.4f)))
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = androidx.compose.ui.Modifier.fillMaxWidth()) {
                                Text(if (isFarsiMode) "خطای فرضی جی‌پی‌اس: ±${if (gpsAccuracy < 1.0) String.format(Locale.US, "%.0f cm", gpsAccuracy * 100.0) else String.format(Locale.US, "%.1f m", gpsAccuracy)}" else "Sim GPS error: ±${if (gpsAccuracy < 1.0) String.format(Locale.US, "%.0f cm", gpsAccuracy * 100.0) else String.format(Locale.US, "%.1f m", gpsAccuracy)}", fontSize = 10.sp, color = contentColor, modifier = androidx.compose.ui.Modifier.weight(1f))
                                Slider(value = gpsAccuracy.toFloat(), onValueChange = { onGpsAccuracyChange(it.toDouble()) }, valueRange = 0.02f..12.0f, modifier = androidx.compose.ui.Modifier.width(120.dp), colors = SliderDefaults.colors(activeTrackColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF), thumbColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = androidx.compose.ui.Modifier.fillMaxWidth()) {
                                listOf(Triple("RTK FIXED", 0.02, 22), Triple("RTK FLOAT", 0.35, 18), Triple("3D DGPS", 1.8, 14), Triple("POOR GPS", 6.5, 6)).forEach { (name, acc, sats) ->
                                        val isSelected = Math.abs(gpsAccuracy - acc) < 0.1
                                        Box(modifier = androidx.compose.ui.Modifier.weight(1f).clip(RoundedCornerShape(4.dp)).background(if (isSelected) (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)) else (if (isOutdoorMode) Color(0xFFEEEEEE) else Color(0xFF222522))).clickable { onGpsAccuracyChange(acc); onSatelliteCountChange(sats) }.padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                                            Text(name, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, color = if (isSelected) (if (isOutdoorMode) Color.White else Color.Black) else (if (isOutdoorMode) Color.DarkGray else Color.LightGray))
                                        }
                                    }
                            }
                        }
                    }
                    MapPanel.JOURNAL -> {
                        var journalTabChoice by remember { mutableStateOf("Tracks") }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Tracks" to (if (isFarsiMode) "مسیرهای ضبط‌شده" else "Saved Tracks"), "Stations" to (if (isFarsiMode) "دفترچه ایستگاه‌ها" else "Saved Stations")).forEach { (tabKey, tabLabel) ->
                                        val active = journalTabChoice == tabKey
                                        Box(modifier = androidx.compose.ui.Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(if (active) (if (isOutdoorMode) Color.Black else Color(0x3300E5FF)) else (if (isOutdoorMode) Color(0xFFE0E0E0) else Color(0x11FFFFFF))).border(1.dp, if (active) (if (isOutdoorMode) Color.Black else Color(0xFF00E5FF)) else Color.Transparent, RoundedCornerShape(6.dp)).clickable { journalTabChoice = tabKey }.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                            Text(tabLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (active) (if (isOutdoorMode) Color.White else Color(0xFF00E5FF)) else (if (isOutdoorMode) Color.Black else Color.LightGray))
                                        }
                                    }
                            }
                            Box(modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(160.dp)) {
                                if (journalTabChoice == "Tracks") {
                                    if (savedTracks.isEmpty()) {
                                        Box(modifier = androidx.compose.ui.Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) { Text(if (isFarsiMode) "هیچ مسیر زمین‌شناسی ذخیره نشده است. دکمه رکورد مسیر را فشار دهید." else "No saved field GPS paths. Tap the red record indicator widget to log walks.", fontSize = 10.sp, color = if (isOutdoorMode) Color.DarkGray else Color.LightGray, textAlign = TextAlign.Center) }
                                    } else {
                                        LazyColumn(modifier = androidx.compose.ui.Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(savedTracks) { track ->
                                                Card(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (isOutdoorMode) Color(0xFFEEEEEE) else Color(0xFF1E2521)), border = BorderStroke(0.5.dp, if (isOutdoorMode) Color.Gray else Color(0xFF00E5FF).copy(alpha = 0.2f))) {
                                                    Column(modifier = androidx.compose.ui.Modifier.padding(6.dp)) {
                                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                            Text(track.name, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = if (isOutdoorMode) Color(0xFF0A2E6E) else Color(0xFF00E5FF))
                                                            Text(java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(track.createdAt)), fontSize = 8.sp, color = if (isOutdoorMode) Color.DarkGray else Color.Gray, fontFamily = FontFamily.Monospace)
                                                        }
                                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                            Text("Len: ${track.lengthMeters.toInt()}m | Dur: ${track.durationSeconds / 60}m", fontSize = 9.sp, color = if (isOutdoorMode) Color.Black else Color.LightGray)
                                                            IconButton(onClick = { onDeleteTrack(track) }, modifier = androidx.compose.ui.Modifier.size(20.dp)) { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF5252), modifier = androidx.compose.ui.Modifier.size(12.dp)) }
                                                        }
                                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                                            TextButton(onClick = { onEditTrack(track) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp), modifier = androidx.compose.ui.Modifier.height(26.dp).testTag("edit_track_btn_${track.id}")) { Icon(Icons.Default.Edit, null, modifier = androidx.compose.ui.Modifier.size(11.dp), tint = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00FFE0)); Spacer(androidx.compose.ui.Modifier.width(3.dp)); Text(if (isFarsiMode) "ویرایش / استایل" else "Edit / Style", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = if (isOutdoorMode) Color(0xFF0A2E6E) else Color(0xFF00FFE0)) }
                                                            Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                                            TextButton(onClick = { onShareTrack(track) }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp), modifier = androidx.compose.ui.Modifier.height(26.dp).testTag("share_track_btn_${track.id}")) { Icon(Icons.Default.Share, null, modifier = androidx.compose.ui.Modifier.size(11.dp), tint = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00FFE0)); Spacer(androidx.compose.ui.Modifier.width(3.dp)); Text(if (isFarsiMode) "اشتراک ($exportFormatChoice)" else "Share ($exportFormatChoice)", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = if (isOutdoorMode) Color(0xFF0A2E6E) else Color(0xFF00FFE0)) }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    if (filteredStations.isEmpty()) {
                                        Box(modifier = androidx.compose.ui.Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) { Text(if (isFarsiMode) "هیچ ایستگاهی در این محدوده ثبت نشده است." else "No saved stations in this area.", fontSize = 10.sp, color = if (isOutdoorMode) Color.DarkGray else Color.LightGray, textAlign = TextAlign.Center) }
                                    } else {
                                        LazyColumn(modifier = androidx.compose.ui.Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(filteredStations) { station ->
                                                val lat1RadVal = Math.toRadians(currentLat)
                                                val lat2RadVal = Math.toRadians(station.latitude)
                                                val deltaLatRadVal = Math.toRadians(station.latitude - currentLat)
                                                val deltaLonRadVal = Math.toRadians(station.longitude - currentLon)
                                                val aVal = Math.sin(deltaLatRadVal / 2.0) * Math.sin(deltaLatRadVal / 2.0) + Math.cos(lat1RadVal) * Math.cos(lat2RadVal) * Math.sin(deltaLonRadVal / 2.0) * Math.sin(deltaLonRadVal / 2.0)
                                                val distanceToMyPos = 6371000.0 * (2.0 * Math.atan2(Math.sqrt(aVal), Math.sqrt(1.0 - aVal)))

                                                Card(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (isOutdoorMode) Color(0xFFEEEEEE) else Color(0xFF1E2521)), border = BorderStroke(0.5.dp, if (isOutdoorMode) Color.Gray else Color(0xFF00E5FF).copy(alpha = 0.2f))) {
                                                    Column(modifier = androidx.compose.ui.Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                            Column(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                                                Text("STATION: ${station.stationCode}", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = if (isOutdoorMode) Color(0xFF0A2E6E) else Color(0xFF00E5FF))
                                                                Text("Dist: ${if (distanceToMyPos >= 1000.0) String.format(Locale.US, "%.2f km", distanceToMyPos / 1000.0) else String.format(Locale.US, "%.1f m", distanceToMyPos)}", fontSize = 9.sp, color = Color.Gray)
                                                            }
                                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                IconButton(onClick = { onOpenStationDetail(station); onActiveMapPanelChange(null) }, modifier = androidx.compose.ui.Modifier.size(24.dp)) { Icon(Icons.Default.OpenInNew, null, tint = if (isOutdoorMode) Color(0xFF1565C0) else Color(0xFF40C4FF), modifier = androidx.compose.ui.Modifier.size(12.dp)) }
                                                                IconButton(onClick = { onNavigationTargetStationChange(if (navigationTargetStation?.id == station.id) null else station); onActiveMapPanelChange(null) }, modifier = androidx.compose.ui.Modifier.size(24.dp).background(if (navigationTargetStation?.id == station.id) (if (isOutdoorMode) Color.Black else Color(0x3300E5FF)) else Color.Transparent, CircleShape)) { Icon(Icons.Default.Navigation, null, tint = if (navigationTargetStation?.id == station.id) (if (isOutdoorMode) Color.White else Color(0xFF00E5FF)) else Color.Gray, modifier = androidx.compose.ui.Modifier.size(12.dp)) }
                                                                IconButton(onClick = { onLocateStation(station); onActiveMapPanelChange(null) }, modifier = androidx.compose.ui.Modifier.size(24.dp)) { Icon(Icons.Default.MyLocation, null, tint = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00FFE0), modifier = androidx.compose.ui.Modifier.size(12.dp)) }
                                                                IconButton(onClick = { onDeleteStation(station) }, modifier = androidx.compose.ui.Modifier.size(24.dp)) { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF5252), modifier = androidx.compose.ui.Modifier.size(12.dp)) }
                                                            }
                                                        }
                                                        val obsList = allObservationsList.filter { it.stationId == station.id }
                                                        if (obsList.isNotEmpty()) {
                                                            Column(verticalArrangement = Arrangement.spacedBy(1.dp), modifier = androidx.compose.ui.Modifier.padding(start = 4.dp)) {
                                                                obsList.forEach { obs ->
                                                                    val dipText = if (obs.strike != null && obs.dip != null) "S: ${obs.strike}°/D: ${obs.dip}°" else ""
                                                                    Text("• ${obs.observationType}: $dipText ${obs.notes?.take(25) ?: ""}", fontSize = 8.5.sp, color = if (isOutdoorMode) Color.Black else Color.White.copy(0.7f))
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
                                Text(if (isFarsiMode) "قالب خروجی اشتراک‌گذاری:" else "Export Layout Format:", fontSize = 8.5.sp, color = Color.Gray)
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    listOf("GPX", "KML", "GeoJSON", "TXT").forEach { format ->
                                        FilterChip(selected = exportFormatChoice == format, onClick = { onExportFormatChoiceChange(format) }, label = { Text(format, fontSize = 8.sp, fontWeight = FontWeight.Bold) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = if (isOutdoorMode) Color(0xFF0A2E6E) else Color(0xFF00E5FF), selectedLabelColor = if (isOutdoorMode) Color.White else Color.Black, containerColor = if (isOutdoorMode) Color(0xFFE0E0E0) else Color.White.copy(0.1f), labelColor = if (isOutdoorMode) Color.Black else Color.White))
                                    }
                                }
                            }
                        }
                    }
                    MapPanel.STRUCTURES -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (isFarsiMode) "نوع ساختار زمین‌شناختی:" else "Structure Type:", fontSize = 11.sp, color = if (isOutdoorMode) Color.DarkGray else Color.Gray, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
                            val optList = listOf("ALL" to (if (isFarsiMode) "همه" else "All"), "Bedding" to (if (isFarsiMode) "لایه‌بندی" else "Bedding"), "Joint" to (if (isFarsiMode) "درزه" else "Joint"), "Fault" to (if (isFarsiMode) "گسل" else "Fault"), "Foliation" to (if (isFarsiMode) "چین‌خوردگی" else "Foliation"))
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                optList.take(3).forEach { (field, farsi) ->
                                        val active = structuralFilter == field
                                        Box(modifier = androidx.compose.ui.Modifier.weight(1f).clip(RoundedCornerShape(4.dp)).background(if (active) (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)) else (if (isOutdoorMode) Color(0xFFEEEEEE) else Color(0x1BFFFFFF))).clickable { onStructuralFilterChange(field) }.padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                                            Text(farsi, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (active) (if (isOutdoorMode) Color.White else Color.Black) else (if (isOutdoorMode) Color.Black else Color.White))
                                        }
                                    }
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                optList.drop(3).forEach { (field, farsi) ->
                                        val active = structuralFilter == field
                                        Box(modifier = androidx.compose.ui.Modifier.weight(1f).clip(RoundedCornerShape(4.dp)).background(if (active) (if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)) else (if (isOutdoorMode) Color(0xFFEEEEEE) else Color(0x1BFFFFFF))).clickable { onStructuralFilterChange(field) }.padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                                            Text(farsi, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (active) (if (isOutdoorMode) Color.White else Color.Black) else (if (isOutdoorMode) Color.Black else Color.White))
                                        }
                                    }
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = showNonStructural, onCheckedChange = onShowNonStructuralChange, colors = CheckboxDefaults.colors(checkedColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)))
                                Text(if (isFarsiMode) "نمایش ایستگاه‌های فاقد اطلاعات ساختاری" else "Show Non-Structural Stations", fontSize = 11.sp, color = contentColor)
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (isFarsiMode) "محدوده شیب مغناطیسی: ${dipMinFilter.toInt()}° تا ${dipMaxFilter.toInt()}°" else "Dip Range: ${dipMinFilter.toInt()}° to ${dipMaxFilter.toInt()}°", fontSize = 11.sp, color = if (isOutdoorMode) Color.Black else Color.LightGray)
                            }
                            RangeSlider(value = dipMinFilter..dipMaxFilter, onValueChange = { range -> onDipRangeChange(range) }, valueRange = 0f..90f, steps = 8, colors = SliderDefaults.colors(activeTrackColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF), thumbColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF)), modifier = androidx.compose.ui.Modifier.fillMaxWidth())
                            Text(if (isFarsiMode) "راهنمای لایه‌ها:" else "Legend:", fontSize = 10.sp, color = if (isOutdoorMode) Color.DarkGray else Color.Gray)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                listOf(Triple(if (isFarsiMode) "لایه‌بندی" else "Bedding", "#FFEB3B", allObservationsList.count { it.observationType.lowercase().contains("bedding") || it.structureType?.contains("bed", ignoreCase = true) == true }), Triple(if (isFarsiMode) "گسل" else "Fault", "#FF3D00", allObservationsList.count { it.observationType.lowercase().contains("fault") }), Triple(if (isFarsiMode) "درزه" else "Joint", "#6A1B9A", allObservationsList.count { it.observationType.lowercase().contains("joint") }), Triple(if (isFarsiMode) "تورُق" else "Foliation", "#E040FB", allObservationsList.count { it.observationType.lowercase().contains("structure") && (it.structureType?.contains("fol", ignoreCase = true) == true || it.structureType?.contains("schist", ignoreCase = true) == true) })).forEach { (title, hex, count) ->
                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(modifier = androidx.compose.ui.Modifier.size(14.dp, 3.dp).background(Color(android.graphics.Color.parseColor(hex))))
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
                                    containerColor = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF),
                                    contentColor = if (isOutdoorMode) Color.White else Color.Black
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.DonutLarge, contentDescription = null, modifier = androidx.compose.ui.Modifier.size(18.dp))
                                Spacer(androidx.compose.ui.Modifier.width(6.dp))
                                Text(
                                    text = if (isFarsiMode) "ارسال ${filteredStations.size} ایستگاه فیلترشده به استریونت" else "Plot Filtered Stations in Stereonet (${filteredStations.size})",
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
                            Text(if (isFarsiMode) "نام مرز یا خط گسل:" else "Boundary or Fault Name:", fontSize = 11.sp, color = if (isOutdoorMode) Color.DarkGray else Color.Gray)
                            OutlinedTextField(value = draftContactName, onValueChange = { draftContactName = it }, modifier = androidx.compose.ui.Modifier.fillMaxWidth(), textStyle = MaterialTheme.typography.bodyMedium.copy(color = contentColor), placeholder = { Text(if (isFarsiMode) "مثال: خط گسل غربی" else "e.g. North Fault Line", fontSize = 12.sp, color = Color.Gray) }, maxLines = 1, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = if (isOutdoorMode) Color.Black else Color(0xFFFF5252)))
                            Text(if (isFarsiMode) "نوع مرز ساختاری:" else "Boundary Line Type:", fontSize = 11.sp, color = if (isOutdoorMode) Color.DarkGray else Color.Gray)
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("FORMATION_CONTACT" to (if (isFarsiMode) "سازند" else "Formation"), "FAULT_CONTACT" to (if (isFarsiMode) "گسل" else "Fault"), "GRADATIONAL_CONTACT" to (if (isFarsiMode) "تدرجی" else "Gradational")).forEach { (typeKey, typeLabel) ->
                                        val selected = draftContactType == typeKey
                                        Box(modifier = androidx.compose.ui.Modifier.weight(1f).clip(RoundedCornerShape(4.dp)).background(if (selected) (if (isOutdoorMode) Color.Black else Color(0xFFFF5252)) else (if (isOutdoorMode) Color(0xFFEEEEEE) else Color(0x1BFFFFFF))).clickable { draftContactType = typeKey }.padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                                            Text(typeLabel, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else (if (isOutdoorMode) Color.Black else Color.White))
                                        }
                                    }
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(if (isFarsiMode) "${selectedStations.size} ایستگاه انتخاب شده" else "${selectedStations.size} stations selected", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = contentColor)
                                Icon(Icons.Default.Gesture, null, tint = if (isOutdoorMode) Color.Gray else Color.LightGray)
                            }
                            Text(if (isFarsiMode) "ایستگاه‌ها را انتخاب کنید:" else "Select stations to connect:", fontSize = 10.sp, color = if (isOutdoorMode) Color.DarkGray else Color.Gray)
                            Box(modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(90.dp).background(if (isOutdoorMode) Color(0xFFF9F9F9) else Color(0x1A000000), RoundedCornerShape(4.dp)).border(0.5.dp, Color.Gray.copy(0.3f), RoundedCornerShape(4.dp))) {
                                LazyColumn(modifier = androidx.compose.ui.Modifier.fillMaxSize(), contentPadding = PaddingValues(3.dp)) {
                                    items(stationsToShow) { station ->
                                        val indexInDraft = selectedStations.indexOfFirst { it.id == station.id }
                                        val isInDraft = indexInDraft >= 0
                                        Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth().clickable { selectedStations = if (isInDraft) selectedStations.filter { it.id != station.id } else selectedStations + station }.padding(vertical = 3.dp, horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            if (isInDraft) Box(modifier = androidx.compose.ui.Modifier.clip(CircleShape).background(if (isOutdoorMode) Color.Black else Color(0xFFFF5252)).size(16.dp), contentAlignment = Alignment.Center) { Text((indexInDraft + 1).toString(), fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold) }
                                            else Icon(Icons.Default.AddCircleOutline, null, tint = Color.Gray, modifier = androidx.compose.ui.Modifier.size(14.dp))
                                            Text("${station.stationCode} (Lat: ${String.format(Locale.US, "%.3f", station.latitude)})", fontSize = 11.sp, color = contentColor)
                                        }
                                    }
                                }
                            }
                            Row(modifier = androidx.compose.ui.Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(onClick = { selectedStations = emptyList() }, colors = ButtonDefaults.buttonColors(containerColor = if (isOutdoorMode) Color(0xFFE0E0E0) else Color(0x33FFFFFF), contentColor = if (isOutdoorMode) Color.Black else Color.White), modifier = androidx.compose.ui.Modifier.weight(1f), shape = RoundedCornerShape(6.dp)) { Text(if (isFarsiMode) "پاک کردن" else "Clear", fontSize = 11.sp) }
                                Button(onClick = { 
                                    if (selectedStations.size < 2) { 
                                        android.widget.Toast.makeText(context, if (isFarsiMode) "حداقل دو ایستگاه انتخاب کنید!" else "Select at least 2 stations!", android.widget.Toast.LENGTH_SHORT).show()
                                        return@Button 
                                    }
                                    val color = when (draftContactType) { 
                                        "FAULT_CONTACT" -> "#FF3D00" 
                                        "GRADATIONAL_CONTACT" -> "#6A1B9A" 
                                        else -> "#00E5FF" 
                                    }
                                    onSaveContact(draftContactName, draftContactType, selectedStations, color)
                                    selectedStations = emptyList()
                                    onActiveMapPanelChange(null)
                                    android.widget.Toast.makeText(context, if (isFarsiMode) "مرزبندی زمین‌شناسی در پایگاه‌داده ذخیره شد!" else "Geological boundary saved permanently!", android.widget.Toast.LENGTH_SHORT).show()
                                }, colors = ButtonDefaults.buttonColors(containerColor = if (isOutdoorMode) Color.Black else Color(0xFFFF5252), contentColor = Color.White), modifier = androidx.compose.ui.Modifier.weight(1.3f), shape = RoundedCornerShape(6.dp)) { 
                                    Text(if (isFarsiMode) "ذخیره مرز" else "Save Boundary", fontSize = 11.sp, fontWeight = FontWeight.Bold) 
                                }
                            }
                            if (contactsList.isNotEmpty()) {
                                Divider(color = Color.Gray.copy(alpha = 0.25f), modifier = androidx.compose.ui.Modifier.padding(vertical = 2.dp))
                                Text(if (isFarsiMode) "مرزهای ذخیره‌شده پروژه (${contactsList.size}):" else "Saved Project Boundaries (${contactsList.size}):", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = contentColor)
                                LazyColumn(modifier = androidx.compose.ui.Modifier.fillMaxWidth().heightIn(max = 90.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    items(contactsList, key = { it.id }) { contact ->
                                        val swatchColor = try { Color(android.graphics.Color.parseColor(contact.colorHex)) } catch (_: Exception) { Color.Cyan }
                                        Row(
                                            modifier = androidx.compose.ui.Modifier.fillMaxWidth().background(if (isOutdoorMode) Color(0xFFF3F3F3) else Color(0x18FFFFFF), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(modifier = androidx.compose.ui.Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Box(modifier = androidx.compose.ui.Modifier.size(10.dp).clip(CircleShape).background(swatchColor))
                                                Text("${contact.name} (${contact.points.size} pts)", fontSize = 10.sp, color = contentColor, maxLines = 1)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                IconButton(onClick = { onLocateContact(contact); onActiveMapPanelChange(null) }, modifier = androidx.compose.ui.Modifier.size(22.dp)) {
                                                    Icon(Icons.Default.MyLocation, null, tint = if (isOutdoorMode) Color(0xFF0D47A1) else Color(0xFF00E5FF), modifier = androidx.compose.ui.Modifier.size(13.dp))
                                                }
                                                IconButton(onClick = { onDeleteContact(contact) }, modifier = androidx.compose.ui.Modifier.size(22.dp)) {
                                                    Icon(Icons.Default.Delete, null, tint = Color(0xFFFF5252), modifier = androidx.compose.ui.Modifier.size(13.dp))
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
