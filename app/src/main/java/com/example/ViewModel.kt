package com.example

import android.app.Application
import android.content.Context
import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

// --- SCREEN ROTATION / CONFIGURATION ROUTING FLOWS ---
sealed class Screen {
    object ProjectList : Screen()
    object CreateProject : Screen()
    data class ProjectDashboard(val projectId: Int) : Screen()
    data class CreateStation(val projectId: Int) : Screen()
    data class StationDetail(val stationId: Int) : Screen()
    data class AddObservation(val stationId: Int) : Screen()
    data class ProjectPicklists(val projectId: Int) : Screen()
    data class ExportProject(val projectId: Int) : Screen()
}

// --- GPS CAPTURE STATE ---
data class GpsState(
    val isCaptured: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val elevation: Double = 0.0,
    val accuracy: Double = 0.0,
    val elevationAccuracy: Double = 0.0,
    val utmZone: String = "",
    val utmEasting: Double = 0.0,
    val utmNorthing: Double = 0.0,
    val isLocating: Boolean = false,
    val source: String = "None"
)

data class MapCoordinate(
    val lat: Double,
    val lon: Double
)

// --- APP-WIDE TAB & MAP COORDINATION ---
enum class MainTab {
    Home, GeologicalMapping, BoreholeLogging, RockMechanics, Stereonet, Map, Tools, SampleTour, Settings
}

data class MapPanCommand(
    val seq: Long,
    val centerLat: Double = 0.0,
    val centerLon: Double = 0.0,
    val zoom: Int? = null,
    val south: Double? = null,
    val west: Double? = null,
    val north: Double? = null,
    val east: Double? = null,
    val targetStation: Station? = null
)

data class GeologicalContact(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val type: String, // "FORMATION_CONTACT", "FAULT_CONTACT", "GRADATIONAL_CONTACT"
    val points: List<Station>,
    val colorHex: String
)

data class StereonetFilterRequest(
    val projectId: Int,
    val stationIds: Set<Int>,
    val filterSummary: String
)

data class CrossSectionFormationSeed(
    val name: String,
    val lithologyName: String,
    val trueDip: Double,
    val trueDipDir: Double,
    val thicknessMeters: Double = 120.0
)

data class CrossSectionLaunchRequest(
    val seq: Long = System.nanoTime(),
    val azimuthDeg: Int,
    val lengthMeters: Double,
    val startLat: Double,
    val startLon: Double,
    val endLat: Double,
    val endLon: Double,
    val baseElevationM: Double,
    val reliefM: Double,
    val seedFormations: List<CrossSectionFormationSeed>,
    val hasFault: Boolean = false,
    val faultPositionRatio: Float = 0.5f,
    val faultDip: Double = 65.0,
    val summary: String = ""
)

// --- SPATIAL DATA OVERLAY MODELS ---
data class Coord(val lat: Double, val lon: Double)

data class ImportedFeature(
    val id: String,
    val name: String,
    val description: String,
    val type: String, // e.g. "LineString", "Polygon"
    val coordinates: List<Coord>,
    val colorHex: String
)

// --- CORRESPONDING GEOLOGY VIEWMODEL ---
class GeologyViewModel(
    val application: Application,
    val dao: GeologyDao,
    val repository: GeologyRepository = (application as GeologyApplication).repository
) : ViewModel() {

    private val prefs = application.getSharedPreferences("geofieldpro_prefs", Context.MODE_PRIVATE)

    // Basic flows backed by Room Repository & StateFlow
    val currentScreen = MutableStateFlow<Screen>(Screen.ProjectList)
    val projects: StateFlow<List<Project>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allStations: StateFlow<List<Station>> = repository.allStations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allObservations: StateFlow<List<Observation>> = repository.allObservations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tracks: StateFlow<List<Track>> = repository.tracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allSamples: StateFlow<List<Sample>> = repository.allSamples
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val compassLogs: StateFlow<List<CompassLogEntity>> = repository.compassLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active Selection State Flows
    private val _activeProject = MutableStateFlow<Project?>(null)
    val activeProject: StateFlow<Project?> = _activeProject

    private val _activeProjectStations = MutableStateFlow<List<Station>>(emptyList())
    val activeProjectStations: StateFlow<List<Station>> = _activeProjectStations

    private val _activeStation = MutableStateFlow<Station?>(null)
    val activeStation: StateFlow<Station?> = _activeStation

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeStationObservations: StateFlow<List<Observation>> = _activeStation
        .flatMapLatest { station ->
            if (station != null) {
                dao.getObservationsForStation(station.id)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Persistent Geological Contacts / Boundaries synced with active project
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeProjectContacts: StateFlow<List<GeologicalContact>> = combine(
        _activeProject,
        allStations,
        repository.allContacts
    ) { proj, stationsList, entities ->
        val stationById = stationsList.associateBy { it.id }
        val relevant = if (proj != null) {
            entities.filter { it.projectId == proj.id }
        } else {
            entities
        }
        relevant.map { entity ->
            GeologicalContact(
                id = entity.id,
                name = entity.name,
                type = entity.type,
                points = deserializeContactPoints(entity.pointsJson, entity.projectId, stationById),
                colorHex = entity.colorHex
            )
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Controlled Picklists synced with active project
    val activeProjectPicklists: StateFlow<List<ProjectPicklistEntity>> = combine(
        _activeProject,
        repository.allPicklists
    ) { proj, items ->
        if (proj != null) items.filter { it.projectId == proj.id } else items
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Systematic Soil Sampling Grid Samples (synced with active project)
    val allSoilGridSamples: StateFlow<List<SoilGridSampleEntity>> = repository.allSoilGridSamples
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProjectSoilGridSamples: StateFlow<List<SoilGridSampleEntity>> = combine(
        _activeProject,
        allSoilGridSamples
    ) { proj, items ->
        if (proj != null) items.filter { it.projectId == proj.id } else items
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeProjectBoreholes: StateFlow<List<Borehole>> = _activeProject
        .flatMapLatest { proj ->
            if (proj != null) repository.getBoreholesForProject(proj.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeProjectCoreRuns = MutableStateFlow<List<BoreholeCoreRun>>(emptyList())
    val activeProjectCoreRuns: StateFlow<List<BoreholeCoreRun>> = _activeProjectCoreRuns

    // Commodity Exploration Mode & Intelligence States
    val commodityMode: StateFlow<CommodityMode> = MutableStateFlow(
        CommodityMode.fromId(prefs.getString("commodity_mode", CommodityMode.GENERAL.id))
    )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeProjectRockMechanics: StateFlow<List<RockMechanicsEvaluation>> = _activeProject
        .flatMapLatest { proj ->
            if (proj != null) repository.getRockMechanicsEvaluationsForProject(proj.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val showSoilGridOnMap = MutableStateFlow(prefs.getBoolean("show_soil_grid_on_map", true))
    val showTargetPriorityRingsOnMap = MutableStateFlow(prefs.getBoolean("show_target_rings_on_map", true))
    val showBoreholesOnMap = MutableStateFlow(prefs.getBoolean("show_boreholes_on_map", true))
    val showSamplesOnMap = MutableStateFlow(prefs.getBoolean("show_samples_on_map", true))
    val showCompassLogsOnMap = MutableStateFlow(prefs.getBoolean("show_compass_logs_on_map", true))
    val showRockMechOnMap = MutableStateFlow(prefs.getBoolean("show_rock_mech_on_map", true))

    private val _pendingElevationProfile = MutableStateFlow<ElevationProfileReport?>(null)
    val pendingElevationProfile: StateFlow<ElevationProfileReport?> = _pendingElevationProfile

    private val _pendingSoilNavTarget = MutableStateFlow<SoilGridSampleEntity?>(null)
    val pendingSoilNavTarget: StateFlow<SoilGridSampleEntity?> = _pendingSoilNavTarget

    val activeTargetRanking: StateFlow<List<StationTargetRank>> = combine(
        _activeProjectStations,
        allObservations,
        allSamples,
        activeProjectContacts,
        activeProjectSoilGridSamples,
        commodityMode
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val stList = args[0] as List<Station>
        @Suppress("UNCHECKED_CAST")
        val obsList = args[1] as List<Observation>
        @Suppress("UNCHECKED_CAST")
        val smpList = args[2] as List<Sample>
        @Suppress("UNCHECKED_CAST")
        val cntList = args[3] as List<GeologicalContact>
        @Suppress("UNCHECKED_CAST")
        val soilList = args[4] as List<SoilGridSampleEntity>
        val mode = args[5] as CommodityMode
        ExplorationIntelligence.computeStationTargetRanking(stList, obsList, smpList, cntList, soilList, mode)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeLithologyAnalytics: StateFlow<LithologyAnalyticsReport> = combine(
        _activeProjectStations,
        allObservations,
        allSamples,
        activeProjectBoreholes,
        _activeProjectCoreRuns,
        activeProjectSoilGridSamples
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val stList = args[0] as List<Station>
        @Suppress("UNCHECKED_CAST")
        val obsList = args[1] as List<Observation>
        @Suppress("UNCHECKED_CAST")
        val smpList = args[2] as List<Sample>
        @Suppress("UNCHECKED_CAST")
        val bhList = args[3] as List<Borehole>
        @Suppress("UNCHECKED_CAST")
        val runList = args[4] as List<BoreholeCoreRun>
        @Suppress("UNCHECKED_CAST")
        val soilList = args[5] as List<SoilGridSampleEntity>
        ExplorationIntelligence.computeLithologyAnalytics(stList, obsList, smpList, bhList, runList, soilList)
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            LithologyAnalyticsReport(0, 0, 0, 0, 0, 0, null, null, 0, 0, 0, 0, null, emptyList(), emptyList())
        )

    // Cross-App Navigation Requests (Map <-> Station / Project / Stereonet / CrossSection)
    private val _requestedTab = MutableStateFlow<MainTab?>(null)
    val requestedTab: StateFlow<MainTab?> = _requestedTab

    private val _requestedToolTab = MutableStateFlow<Int?>(null)
    val requestedToolTab: StateFlow<Int?> = _requestedToolTab

    private val _pendingMapFocus = MutableStateFlow<MapPanCommand?>(null)
    val pendingMapFocus: StateFlow<MapPanCommand?> = _pendingMapFocus

    private val _pendingStereonetFilter = MutableStateFlow<StereonetFilterRequest?>(null)
    val pendingStereonetFilter: StateFlow<StereonetFilterRequest?> = _pendingStereonetFilter

    private val _pendingCrossSection = MutableStateFlow<CrossSectionLaunchRequest?>(null)
    val pendingCrossSection: StateFlow<CrossSectionLaunchRequest?> = _pendingCrossSection

    fun navigateToTab(tab: MainTab) {
        _requestedTab.value = tab
    }

    fun consumeTabNavigationRequest() {
        _requestedTab.value = null
    }

    fun consumeMapFocusRequest() {
        _pendingMapFocus.value = null
    }

    fun openMapSelectionInStereonet(projectId: Int, stationIds: Set<Int>, summary: String) {
        if (projectId > 0) loadProject(projectId)
        _pendingStereonetFilter.value = StereonetFilterRequest(
            projectId = projectId,
            stationIds = stationIds,
            filterSummary = summary
        )
        _requestedTab.value = MainTab.Stereonet
    }

    fun clearStereonetFilter() {
        _pendingStereonetFilter.value = null
    }

    fun openCrossSectionFromMap(request: CrossSectionLaunchRequest) {
        _pendingCrossSection.value = request
        _requestedToolTab.value = 3 // Cross-Section tab in ToolsModule
        _requestedTab.value = MainTab.Tools
    }

    fun consumePendingCrossSection() {
        _pendingCrossSection.value = null
    }

    fun consumeRequestedToolTab() {
        _requestedToolTab.value = null
    }

    fun openToolTab(tabIndex: Int) {
        _requestedToolTab.value = tabIndex
        _requestedTab.value = MainTab.Tools
    }

    fun setCommodityMode(mode: CommodityMode) {
        (commodityMode as MutableStateFlow<CommodityMode>).value = mode
        prefs.edit().putString("commodity_mode", mode.id).apply()
    }

    fun setShowSoilGridOnMap(show: Boolean) {
        showSoilGridOnMap.value = show
        prefs.edit().putBoolean("show_soil_grid_on_map", show).apply()
    }

    fun setShowTargetPriorityRingsOnMap(show: Boolean) {
        showTargetPriorityRingsOnMap.value = show
        prefs.edit().putBoolean("show_target_rings_on_map", show).apply()
    }

    fun setShowBoreholesOnMap(show: Boolean) {
        showBoreholesOnMap.value = show
        prefs.edit().putBoolean("show_boreholes_on_map", show).apply()
    }

    fun setShowSamplesOnMap(show: Boolean) {
        showSamplesOnMap.value = show
        prefs.edit().putBoolean("show_samples_on_map", show).apply()
    }

    fun setShowCompassLogsOnMap(show: Boolean) {
        showCompassLogsOnMap.value = show
        prefs.edit().putBoolean("show_compass_logs_on_map", show).apply()
    }

    fun setShowRockMechOnMap(show: Boolean) {
        showRockMechOnMap.value = show
        prefs.edit().putBoolean("show_rock_mech_on_map", show).apply()
    }

    fun openCorridorElevationProfile(
        title: String,
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double
    ) {
        val stList = _activeProjectStations.value
        val obsList = allObservations.value
        _pendingElevationProfile.value = ExplorationIntelligence.buildCorridorElevationProfile(
            title = title,
            startLat = startLat,
            startLon = startLon,
            endLat = endLat,
            endLon = endLon,
            stations = stList,
            observations = obsList
        )
        _requestedToolTab.value = 13 // Exploration Intelligence Hub (Terrain Profile)
        _requestedTab.value = MainTab.Tools
    }

    fun openTrackElevationProfile(track: Track) {
        val pts = parsePointsJson(track.pointsJson)
        val stList = _activeProjectStations.value
        val obsList = allObservations.value
        _pendingElevationProfile.value = ExplorationIntelligence.buildTrackElevationProfile(
            trackName = track.name,
            trackPoints = pts,
            stations = stList,
            observations = obsList
        )
        _requestedToolTab.value = 13 // Exploration Intelligence Hub (Terrain Profile)
        _requestedTab.value = MainTab.Tools
    }

    fun consumePendingElevationProfile() {
        _pendingElevationProfile.value = null
    }

    fun openSoilPointOnMap(sample: SoilGridSampleEntity, navigate: Boolean = false) {
        loadProject(sample.projectId)
        _pendingMapFocus.value = MapPanCommand(
            seq = System.nanoTime(),
            centerLat = sample.latitude,
            centerLon = sample.longitude,
            zoom = 17
        )
        if (navigate) {
            _pendingSoilNavTarget.value = sample
        }
        _requestedTab.value = MainTab.Map
    }

    fun consumePendingSoilNavTarget() {
        _pendingSoilNavTarget.value = null
    }

    fun generateAndSaveSoilGrid(
        projectId: Int,
        gridName: String,
        samplePrefix: String,
        centerLat: Double,
        centerLon: Double,
        rows: Int,
        cols: Int,
        spacingMeters: Double,
        azimuthDeg: Double,
        defaultHorizon: String,
        onDone: (Int) -> Unit = {}
    ) {
        if (projectId <= 0) {
            onDone(0)
            return
        }
        viewModelScope.launch {
            val generated = withContext(Dispatchers.Default) {
                ExplorationIntelligence.generateSoilSamplingGrid(
                    projectId = projectId,
                    gridName = gridName,
                    samplePrefix = samplePrefix,
                    centerLat = centerLat,
                    centerLon = centerLon,
                    rows = rows,
                    cols = cols,
                    spacingMeters = spacingMeters,
                    azimuthDeg = azimuthDeg,
                    defaultHorizon = defaultHorizon
                )
            }
            repository.insertSoilGridSamples(generated)
            onDone(generated.size)
        }
    }

    fun updateSoilGridSample(sample: SoilGridSampleEntity) {
        viewModelScope.launch {
            repository.insertSoilGridSample(sample)
        }
    }

    fun deleteSoilGridSample(id: Int) {
        viewModelScope.launch {
            repository.deleteSoilGridSampleById(id)
        }
    }

    fun deleteSoilGridCampaign(projectId: Int, gridName: String) {
        viewModelScope.launch {
            repository.deleteSoilGridByName(projectId, gridName)
        }
    }

    fun exportSoilGridCsv(context: Context, projectId: Int, gridNameFilter: String? = null) {
        viewModelScope.launch {
            val allSoil = repository.getSoilGridSamplesForProjectSync(projectId)
            val filtered = if (gridNameFilter.isNullOrBlank()) allSoil else allSoil.filter { it.gridName == gridNameFilter }
            if (filtered.isEmpty()) {
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "No soil grid samples to export.", android.widget.Toast.LENGTH_SHORT).show()
                }
                return@launch
            }
            val sb = StringBuilder("GRID_NAME,SAMPLE_CODE,ROW,COL,STATUS,HORIZON,LATITUDE,LONGITUDE,ELEVATION_M,UTM_ZONE,UTM_EASTING,UTM_NORTHING,SOIL_COLOR,MOISTURE,WEIGHT_KG,AU_PPM,CU_PPM,NOTES\n")
            filtered.forEach { s ->
                sb.append(
                    "${csvEscape(s.gridName)},${csvEscape(s.sampleCode)},${csvEscape(s.rowLabel)},${s.colIndex}," +
                        "${csvEscape(s.status)},${csvEscape(s.horizon)},${s.latitude},${s.longitude},${s.elevation}," +
                        "${csvEscape(s.utmZone)},${s.utmEasting},${s.utmNorthing},${csvEscape(s.soilColor)}," +
                        "${csvEscape(s.moisture)},${s.weightKg},${s.assayAuPpm ?: ""},${s.assayCuPpm ?: ""},${csvEscape(s.notes)}\n"
                )
            }
            val safeFile = (gridNameFilter ?: "project_$projectId").replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            shareTextFile(context, "soil_grid_${safeFile}.csv", sb.toString())
        }
    }

    fun exportTargetRankingCsv(context: Context) {
        val proj = _activeProject.value
        val ranked = activeTargetRanking.value
        val mode = commodityMode.value
        if (ranked.isEmpty()) {
            android.widget.Toast.makeText(
                context,
                "No ranked targets available to export.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            return
        }
        viewModelScope.launch {
            val sb = StringBuilder("RANK,STATION_CODE,SCORE,TIER,COMMODITY_MODEL,LITHOLOGY,ALTERATION,MIN_PTS,ALT_PTS,STRUCT_PTS,GEOCHEM_PTS,NEAREST_FAULT_M,OBSERVATIONS,SAMPLES,MATCHED_PATHFINDERS,LATITUDE,LONGITUDE,ELEVATION_M,SUMMARY\n")
            ranked.forEachIndexed { idx, r ->
                sb.append(
                    "${idx + 1},${csvEscape(r.station.stationCode)},${r.score},${csvEscape(r.tier.label)}," +
                        "${csvEscape(mode.displayName)},${csvEscape(r.primaryLithology)},${csvEscape(r.primaryAlteration)}," +
                        "${r.breakdown.mineralizationPts},${r.breakdown.alterationPts},${r.breakdown.structureFaultPts},${r.breakdown.sampleGeochemPts}," +
                        "${r.nearestFaultDistanceM?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: ""}," +
                        "${r.observationCount},${r.sampleCount},${csvEscape(r.commodityMatches.joinToString("; "))}," +
                        "${r.station.latitude},${r.station.longitude},${r.station.elevation},${csvEscape(r.reasonSummary)}\n"
                )
            }
            val safeProj = (proj?.name ?: "project_${proj?.id ?: 0}").replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            shareTextFile(context, "target_ranking_${safeProj}.csv", sb.toString())
        }
    }

    fun addProjectPicklistItem(
        projectId: Int,
        category: String,
        label: String,
        code: String = "",
        colorHex: String = "#0D47A1"
    ) {
        if (projectId <= 0 || label.isBlank()) return
        viewModelScope.launch {
            repository.insertPicklistItem(
                ProjectPicklistEntity(
                    projectId = projectId,
                    category = category,
                    label = label.trim(),
                    code = code.trim(),
                    colorHex = colorHex
                )
            )
        }
    }

    fun deleteProjectPicklistItem(id: Int) {
        viewModelScope.launch {
            repository.deletePicklistItemById(id)
        }
    }

    fun seedStandardProjectPicklists(projectId: Int) {
        if (projectId <= 0) return
        viewModelScope.launch {
            val existing = repository.getPicklistsForProjectSync(projectId)
            val existingKeys = existing.map { "${it.category}:${it.label.lowercase()}" }.toSet()
            val defaults = listOf(
                ProjectPicklistEntity(projectId = projectId, category = "LITHOLOGY", label = "Limestone", code = "Ls", colorHex = "#64B5F6"),
                ProjectPicklistEntity(projectId = projectId, category = "LITHOLOGY", label = "Sandstone", code = "Ss", colorHex = "#FFD54F"),
                ProjectPicklistEntity(projectId = projectId, category = "LITHOLOGY", label = "Shale / Marl", code = "Sh", colorHex = "#A1887F"),
                ProjectPicklistEntity(projectId = projectId, category = "LITHOLOGY", label = "Andesite", code = "An", colorHex = "#8D6E63"),
                ProjectPicklistEntity(projectId = projectId, category = "LITHOLOGY", label = "Granodiorite", code = "Gd", colorHex = "#F06292"),
                ProjectPicklistEntity(projectId = projectId, category = "LITHOLOGY", label = "Basalt", code = "Bs", colorHex = "#607D8B"),
                ProjectPicklistEntity(projectId = projectId, category = "ALTERATION", label = "Potassic", code = "Pot", colorHex = "#FF7043"),
                ProjectPicklistEntity(projectId = projectId, category = "ALTERATION", label = "Phyllic (QSP)", code = "Phy", colorHex = "#FFEE58"),
                ProjectPicklistEntity(projectId = projectId, category = "ALTERATION", label = "Argillic", code = "Arg", colorHex = "#BCAAA4"),
                ProjectPicklistEntity(projectId = projectId, category = "ALTERATION", label = "Propylitic", code = "Pro", colorHex = "#66BB6A"),
                ProjectPicklistEntity(projectId = projectId, category = "MINERALIZATION", label = "Porphyry Cu-Au", code = "CuAu", colorHex = "#26C6DA"),
                ProjectPicklistEntity(projectId = projectId, category = "MINERALIZATION", label = "Epithermal Quartz Vein", code = "EpV", colorHex = "#AB47BC")
            )
            val missing = defaults.filter { item ->
                "${item.category}:${item.label.lowercase()}" !in existingKeys
            }
            if (missing.isNotEmpty()) {
                repository.insertPicklistItems(missing)
            }
        }
    }

    fun updateObservationPhotoPath(obsId: Int, photoPath: String?, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            repository.updateObservationPhotoPath(obsId, photoPath)
            _activeStation.value?.id?.let { loadStation(it) }
            onDone?.invoke()
        }
    }

    fun openStationOnMap(station: Station) {
        loadProject(station.projectId)
        _activeStation.value = station
        _pendingMapFocus.value = MapPanCommand(
            seq = System.nanoTime(),
            centerLat = station.latitude,
            centerLon = station.longitude,
            zoom = 17,
            targetStation = station
        )
        _requestedTab.value = MainTab.Map
    }

    fun openProjectOnMap(projectId: Int, stationsList: List<Station>) {
        loadProject(projectId)
        if (stationsList.isNotEmpty()) {
            val minLat = stationsList.minOf { it.latitude }
            val maxLat = stationsList.maxOf { it.latitude }
            val minLon = stationsList.minOf { it.longitude }
            val maxLon = stationsList.maxOf { it.longitude }
            val midLat = (minLat + maxLat) / 2.0
            val midLon = (minLon + maxLon) / 2.0
            val isSinglePoint = stationsList.size == 1 || (Math.abs(maxLat - minLat) < 1e-5 && Math.abs(maxLon - minLon) < 1e-5)
            _pendingMapFocus.value = if (isSinglePoint) {
                MapPanCommand(
                    seq = System.nanoTime(),
                    centerLat = midLat,
                    centerLon = midLon,
                    zoom = 16,
                    targetStation = stationsList.firstOrNull()
                )
            } else {
                val padLat = ((maxLat - minLat) * 0.15).coerceAtLeast(0.002)
                val padLon = ((maxLon - minLon) * 0.15).coerceAtLeast(0.002)
                MapPanCommand(
                    seq = System.nanoTime(),
                    centerLat = midLat,
                    centerLon = midLon,
                    south = minLat - padLat,
                    west = minLon - padLon,
                    north = maxLat + padLat,
                    east = maxLon + padLon
                )
            }
        }
        _requestedTab.value = MainTab.Map
    }

    fun openStationDetailFromMap(stationId: Int) {
        if (stationId <= 0) return
        setActiveStation(stationId)
        navigateTo(Screen.StationDetail(stationId))
        _requestedTab.value = MainTab.GeologicalMapping
    }

    fun saveGeologicalContact(
        name: String,
        type: String,
        stations: List<Station>,
        colorHex: String,
        onSaved: ((Boolean) -> Unit)? = null
    ) {
        if (stations.size < 2) {
            onSaved?.invoke(false)
            return
        }
        val targetProjectId = _activeProject.value?.id ?: stations.firstOrNull()?.projectId
        if (targetProjectId == null || targetProjectId <= 0) {
            onSaved?.invoke(false)
            return
        }
        viewModelScope.launch {
            val entity = GeologicalContactEntity(
                projectId = targetProjectId,
                name = name.ifBlank { "Contact" },
                type = type,
                colorHex = colorHex,
                pointsJson = serializeContactPoints(stations)
            )
            repository.insertContact(entity)
            onSaved?.invoke(true)
        }
    }

    fun deleteGeologicalContact(contactId: String) {
        viewModelScope.launch {
            repository.deleteContactById(contactId)
        }
    }

    private fun serializeContactPoints(points: List<Station>): String {
        val arr = org.json.JSONArray()
        points.forEach { st ->
            arr.put(
                org.json.JSONObject().apply {
                    put("id", st.id)
                    put("code", st.stationCode)
                    put("lat", st.latitude)
                    put("lon", st.longitude)
                }
            )
        }
        return arr.toString()
    }

    private fun deserializeContactPoints(
        json: String,
        projectId: Int,
        stationById: Map<Int, Station>
    ): List<Station> {
        val result = mutableListOf<Station>()
        try {
            val arr = org.json.JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optInt("id", -1)
                val resolved = stationById[id]
                if (resolved != null) {
                    result.add(resolved)
                } else {
                    result.add(
                        Station(
                            id = id,
                            projectId = projectId,
                            stationCode = obj.optString("code", "PT-${i + 1}"),
                            prefix = "",
                            latitude = obj.optDouble("lat", 0.0),
                            longitude = obj.optDouble("lon", 0.0),
                            elevation = 0.0,
                            accuracy = 0.0,
                            utmEasting = 0.0,
                            utmNorthing = 0.0,
                            utmZone = ""
                        )
                    )
                }
            }
        } catch (_: Exception) {}
        return result
    }

    // Preference State Flows
    val themeSetting = MutableStateFlow(prefs.getString("theme", "Light") ?: "Light")
    val fontSizeSetting = MutableStateFlow(prefs.getString("font_size", "Standard") ?: "Standard")
    val coordSystemSetting = MutableStateFlow(prefs.getString("coord_system", "UTM") ?: "UTM")
    val customEpsgCode = MutableStateFlow(prefs.getString("custom_epsg_code", "32639") ?: "32639")
    val isGloveFieldModeSetting = MutableStateFlow(prefs.getBoolean("is_glove_field_mode", false))
    val isControlledPicklistEnforced = MutableStateFlow(prefs.getBoolean("controlled_picklist_enforced", false))
    val isKalmanSmoothingEnabled = MutableStateFlow(prefs.getBoolean("kalman_smoothing", true))
    val gpsAccuracyLimit = MutableStateFlow(prefs.getFloat("gps_accuracy_limit", 20.0f))
    val gpsMinDisplacement = MutableStateFlow(prefs.getFloat("gps_min_displacement", 2.0f))
    val gpsIntervalSetting = MutableStateFlow(prefs.getString("gps_interval", "Balanced") ?: "Balanced")

    fun setGloveFieldModeSetting(enabled: Boolean) {
        isGloveFieldModeSetting.value = enabled
        prefs.edit().putBoolean("is_glove_field_mode", enabled).apply()
    }

    fun setControlledPicklistEnforced(enabled: Boolean) {
        isControlledPicklistEnforced.value = enabled
        prefs.edit().putBoolean("controlled_picklist_enforced", enabled).apply()
    }

    // GPS drift and noise filtering preferences
    val isMovingAverageEnabled = MutableStateFlow(prefs.getBoolean("moving_average_enabled", true))
    val movingAverageWindowSize = MutableStateFlow(prefs.getInt("moving_average_window", 5))
    val geoidHeightCorrectionOffset = MutableStateFlow(prefs.getFloat("geoid_height_correction", -25.0f))
    val trackSpeedFilterEnabled = MutableStateFlow(prefs.getBoolean("track_speed_filter", true))
    val trackMinTimeBetweenPoints = MutableStateFlow(prefs.getInt("track_min_time", 3))

    // Custom Map Tile Layers
    val customTileUrl = MutableStateFlow(prefs.getString("custom_tile_url", "") ?: "")
    val customTileLabel = MutableStateFlow(prefs.getString("custom_tile_label", "") ?: "")
    val useCustomTile = MutableStateFlow(prefs.getBoolean("use_custom_tile", false))

    // Dynamic Spatial Data Overlays
    val importedFeatures = MutableStateFlow<List<ImportedFeature>>(emptyList())

    // User-Imported Maps State Flows (MBTiles & Calibrated Geological Overlays)
    val calibratedMaps = MutableStateFlow<List<CalibratedMap>>(emptyList())
    val activeMbtilesMap = MutableStateFlow<Map<String, Float>>(emptyMap())
    val importedMbtilesFiles = MutableStateFlow<List<java.io.File>>(emptyList())
    val requestOpenUserMapImport = MutableStateFlow(false)

    // SAS.Planet (sasgis/sas.planet.src) Map Providers, Overlays & ZMP Sources
    val sasCustomSources = MutableStateFlow<List<SasMapSource>>(emptyList())
    val activeSasSourceId = MutableStateFlow(prefs.getString("active_sas_source_id", "sas_google_sat") ?: "sas_google_sat")
    val activeSasOverlayIds = MutableStateFlow<Set<String>>(prefs.getStringSet("active_sas_overlay_ids", emptySet())?.toSet() ?: emptySet())
    val sasOverlayOpacity = MutableStateFlow(prefs.getFloat("sas_overlay_opacity", 0.72f))
    val sasDownloadProgress = MutableStateFlow<SasDownloadProgress?>(null)
    val sasCacheStats = MutableStateFlow(Pair(0, 0L))
    private var sasDownloadJob: Job? = null

    // Location Tracking Flows
    val liveLocation = MutableStateFlow<Location?>(null)
    val gpsState = MutableStateFlow(GpsState())
    val liveSatelliteCount = MutableStateFlow(10) // Mock base satellite count

    // Track Recording Flow States
    val isTrackRecordingActive = MutableStateFlow(false)
    val isTrackRecordingPaused = MutableStateFlow(false)
    val activePoints = MutableStateFlow<List<TrackPoint>>(emptyList())
    val recordingDurationSec = MutableStateFlow(0L)

    private var fusedLocationClient: FusedLocationProviderClient? = null
    private var locationCallback: LocationCallback? = null
    private var isCallbackRegistered = false
    private val gpsKalmanFilter = GpsKalmanFilter()
    private var recordingJob: Job? = null
    private var startRecordingTimeMs = 0L

    private var projectCollectJob: Job? = null
    private var stationsCollectJob: Job? = null
    private var loadStationJob: Job? = null
    private var activeBoreholeJob: Job? = null

    // Initialize state asynchronously to keep cold start fast
    init {
        if (prefs.getBoolean("is_farsi_mode", false)) {
            prefs.edit().putBoolean("is_farsi_mode", false).apply()
        }
        refreshUserMaps()
        viewModelScope.launch(Dispatchers.IO) {
            if (customTileUrl.value.isNotBlank() && SasZmpStorage.findSourceById(application, "custom_xyz_server") == null) {
                syncCustomTileSasSource(customTileLabel.value, customTileUrl.value)
            }
            val alreadyAutoSeeded = prefs.getBoolean("sample_project_auto_seeded_v1", false)
            val enSampleMigrated = prefs.getBoolean("sample_project_en_migrated_v1", false)
            val existingProjects = dao.getAllProjects().firstOrNull() ?: emptyList()
            val legacySample = existingProjects.firstOrNull { it.name.contains("\u067E\u0631\u0648\u0698\u0647 \u0646\u0645\u0648\u0646\u0647") }
            if (!enSampleMigrated && legacySample != null) {
                dao.deleteProjectById(legacySample.id)
                val res = SampleProjectSeeder.seedCompleteSampleProject(application, dao, repository)
                prefs.edit()
                    .putBoolean("sample_project_auto_seeded_v1", true)
                    .putBoolean("sample_project_en_migrated_v1", true)
                    .apply()
                withContext(Dispatchers.Main) { loadProject(res.projectId) }
            } else if (!alreadyAutoSeeded && existingProjects.isEmpty()) {
                val res = SampleProjectSeeder.seedCompleteSampleProject(application, dao, repository)
                prefs.edit()
                    .putBoolean("sample_project_auto_seeded_v1", true)
                    .putBoolean("sample_project_en_migrated_v1", true)
                    .apply()
                withContext(Dispatchers.Main) { loadProject(res.projectId) }
            } else {
                if (!alreadyAutoSeeded || !enSampleMigrated) {
                    prefs.edit()
                        .putBoolean("sample_project_auto_seeded_v1", true)
                        .putBoolean("sample_project_en_migrated_v1", true)
                        .apply()
                }
                if (_activeProject.value == null && existingProjects.isNotEmpty()) {
                    val preferred = SampleProjectSeeder.findExistingSampleProject(existingProjects) ?: existingProjects.first()
                    withContext(Dispatchers.Main) { loadProject(preferred.id) }
                }
            }
        }
    }

    fun refreshUserMaps() {
        viewModelScope.launch(Dispatchers.IO) {
            val calMaps = UserMapManager.getCalibratedMaps(application)
            val actMbtiles = UserMapManager.getActiveMbtiles(application)
            val mbtilesFiles = UserMapManager.getImportedMbtilesFiles(application)
            val customSas = SasZmpStorage.getCustomSources(application)
            calibratedMaps.value = calMaps
            activeMbtilesMap.value = actMbtiles
            importedMbtilesFiles.value = mbtilesFiles
            sasCustomSources.value = customSas
            sasCacheStats.value = TileCacheDatabaseHelper.getInstance(application).getCacheStats()
        }
    }

    fun refreshSasCacheStats() {
        viewModelScope.launch(Dispatchers.IO) {
            sasCacheStats.value = TileCacheDatabaseHelper.getInstance(application).getCacheStats()
        }
    }

    fun clearSasTileCache() {
        viewModelScope.launch(Dispatchers.IO) {
            TileCacheDatabaseHelper.getInstance(application).clearCache()
            sasCacheStats.value = Pair(0, 0L)
            if (sasDownloadProgress.value?.isRunning != true) {
                sasDownloadProgress.value = null
            }
        }
    }

    fun startSasAreaDownload(
        centerLat: Double,
        centerLon: Double,
        radiusKm: Double,
        minZoom: Int,
        maxZoom: Int
    ) {
        sasDownloadJob?.cancel()
        sasDownloadJob = viewModelScope.launch(Dispatchers.IO) {
            val effectiveSourceId = if (useCustomTile.value && customTileUrl.value.isNotBlank()) {
                "custom_xyz_server"
            } else {
                activeSasSourceId.value
            }
            val baseSource = SasZmpStorage.findSourceById(application, effectiveSourceId)
                ?: SasZmpStorage.findSourceById(application, activeSasSourceId.value)
                ?: SasPlanetCatalog.builtInBaseMaps.first()
            val effectiveMaxZoom = maxZoom.coerceAtMost(baseSource.maxZoom).coerceAtLeast(minZoom)
            val tiles = SasAreaDownloader.computeTileList(centerLat, centerLon, radiusKm, minZoom, effectiveMaxZoom)
            val completed = java.util.concurrent.atomic.AtomicInteger(0)
            val skipped = java.util.concurrent.atomic.AtomicInteger(0)
            val failed = java.util.concurrent.atomic.AtomicInteger(0)
            sasDownloadProgress.value = SasDownloadProgress(
                sourceId = baseSource.id,
                sourceName = baseSource.name,
                centerLat = centerLat,
                centerLon = centerLon,
                radiusKm = radiusKm,
                minZoom = minZoom,
                maxZoom = effectiveMaxZoom,
                totalTiles = tiles.size,
                completedTiles = 0,
                skippedCached = 0,
                failedTiles = 0,
                isRunning = true
            )
            val semaphore = kotlinx.coroutines.sync.Semaphore(10)
            kotlinx.coroutines.coroutineScope {
                tiles.map { (z, x, y) ->
                    async(Dispatchers.IO) {
                        if (!isActive) return@async
                        semaphore.acquire()
                        try {
                            if (!isActive) return@async
                            val res = SasAreaDownloader.downloadSingleTile(application, baseSource, z, x, y)
                            when (res) {
                                0 -> skipped.incrementAndGet()
                                1 -> completed.incrementAndGet()
                                else -> failed.incrementAndGet()
                            }
                            val c = completed.get()
                            val s = skipped.get()
                            val f = failed.get()
                            val totalDone = c + s + f
                            if (totalDone % 10 == 0 || totalDone == tiles.size) {
                                sasDownloadProgress.value = SasDownloadProgress(
                                    sourceId = baseSource.id,
                                    sourceName = baseSource.name,
                                    centerLat = centerLat,
                                    centerLon = centerLon,
                                    radiusKm = radiusKm,
                                    minZoom = minZoom,
                                    maxZoom = effectiveMaxZoom,
                                    totalTiles = tiles.size,
                                    completedTiles = c,
                                    skippedCached = s,
                                    failedTiles = f,
                                    isRunning = true
                                )
                            }
                        } finally {
                            semaphore.release()
                        }
                    }
                }.awaitAll()
            }
            sasDownloadProgress.value = SasDownloadProgress(
                sourceId = baseSource.id,
                sourceName = baseSource.name,
                centerLat = centerLat,
                centerLon = centerLon,
                radiusKm = radiusKm,
                minZoom = minZoom,
                maxZoom = effectiveMaxZoom,
                totalTiles = tiles.size,
                completedTiles = completed.get(),
                skippedCached = skipped.get(),
                failedTiles = failed.get(),
                isRunning = false
            )
            refreshSasCacheStats()
        }
    }

    fun dismissSasDownloadProgress() {
        if (sasDownloadProgress.value?.isRunning != true) {
            sasDownloadProgress.value = null
        }
    }

    fun saveDownloadedAreaToMbtiles(
        customName: String? = null,
        onResult: (Result<Pair<java.io.File, Int>>) -> Unit = {}
    ) {
        val prog = sasDownloadProgress.value ?: run {
            onResult(Result.failure(Exception("Download an area first.")))
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val source = SasZmpStorage.findSourceById(application, prog.sourceId)
                    ?: SasPlanetCatalog.builtInBaseMaps.first()
                val rawBase = (customName?.takeIf { it.isNotBlank() }
                    ?: "SAS_${source.id}_Z${prog.minZoom}-${prog.maxZoom}_${System.currentTimeMillis() / 1000}")
                val safeBase = rawBase.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF_\\-]"), "_").trim('_')
                    .ifBlank { "SAS_${source.id}_Z${prog.minZoom}-${prog.maxZoom}_${System.currentTimeMillis() / 1000}" }
                val fileName = if (safeBase.endsWith(".mbtiles", true)) safeBase else "$safeBase.mbtiles"
                val destFile = java.io.File(UserMapManager.getMbtilesDir(application), fileName)

                val exportRes = SasAreaDownloader.exportAreaToMbtiles(
                    context = application,
                    source = source,
                    mapTitle = customName?.takeIf { it.isNotBlank() } ?: "${source.name} (${prog.radiusKm.toInt()}km)",
                    centerLat = prog.centerLat,
                    centerLon = prog.centerLon,
                    radiusKm = prog.radiusKm,
                    minZoom = prog.minZoom,
                    maxZoom = prog.maxZoom,
                    outputFile = destFile
                )
                exportRes.map { count ->
                    UserMapManager.toggleMbtilesActive(application, fileName, true)
                    Pair(destFile, count)
                }
            }
            result.onSuccess { refreshUserMaps() }
            onResult(result)
        }
    }

    fun exportDownloadedAreaToUri(
        context: Context,
        uri: android.net.Uri,
        onResult: (Result<Int>) -> Unit = {}
    ) {
        val prog = sasDownloadProgress.value ?: run {
            onResult(Result.failure(Exception("Download an area first.")))
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val source = SasZmpStorage.findSourceById(application, prog.sourceId)
                    ?: SasPlanetCatalog.builtInBaseMaps.first()
                val tempFile = java.io.File(context.cacheDir, "export_${System.currentTimeMillis()}.mbtiles")
                val exportRes = SasAreaDownloader.exportAreaToMbtiles(
                    context = application,
                    source = source,
                    mapTitle = "${source.name} (${prog.radiusKm.toInt()}km)",
                    centerLat = prog.centerLat,
                    centerLon = prog.centerLon,
                    radiusKm = prog.radiusKm,
                    minZoom = prog.minZoom,
                    maxZoom = prog.maxZoom,
                    outputFile = tempFile
                )
                exportRes.mapCatching { count ->
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        tempFile.inputStream().use { inp -> inp.copyTo(out) }
                    } ?: throw Exception("Cannot write to selected file")
                    tempFile.delete()
                    count
                }
            }
            onResult(result)
        }
    }

    fun cancelSasAreaDownload() {
        sasDownloadJob?.cancel()
        sasDownloadProgress.value = sasDownloadProgress.value?.copy(isRunning = false)
        refreshSasCacheStats()
    }

    fun setActiveSasSourceId(sourceId: String) {
        activeSasSourceId.value = sourceId
        prefs.edit().putString("active_sas_source_id", sourceId).apply()
    }

    fun toggleSasOverlay(overlayId: String) {
        val current = activeSasOverlayIds.value.toMutableSet()
        if (current.contains(overlayId)) current.remove(overlayId) else current.add(overlayId)
        activeSasOverlayIds.value = current
        prefs.edit().putStringSet("active_sas_overlay_ids", current).apply()
    }

    fun setSasOverlayOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0.1f, 1.0f)
        sasOverlayOpacity.value = clamped
        prefs.edit().putFloat("sas_overlay_opacity", clamped).apply()
    }

    fun importSasZmp(context: Context, uri: android.net.Uri, onResult: (Result<SasMapSource>) -> Unit = {}) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                SasZmpParser.importFromUri(context, uri)
            }
            activateImportedSasSource(result, onResult)
        }
    }

    fun importSasZmpFromUrl(rawUrl: String, onResult: (Result<SasMapSource>) -> Unit = {}) {
        viewModelScope.launch {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) {
                onResult(Result.failure(Exception("Please enter a valid ZMP or params.txt URL.")))
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                SasZmpParser.importFromUrl(trimmed)
            }
            activateImportedSasSource(result, onResult)
        }
    }

    fun importSasZmpFromText(
        paramsText: String,
        scriptText: String? = null,
        fallbackName: String = "Manual ZMP",
        onResult: (Result<SasMapSource>) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (paramsText.isBlank()) {
                onResult(Result.failure(Exception("params.txt content cannot be empty.")))
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                try {
                    val parsed = SasZmpParser.parseParamsAndScript(paramsText, scriptText, fallbackName)
                    if (parsed.urlTemplate.isBlank()) {
                        Result.failure(Exception("DefURLBase key was not found in params.txt."))
                    } else {
                        Result.success(parsed)
                    }
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            activateImportedSasSource(result, onResult)
        }
    }

    private fun activateImportedSasSource(
        result: Result<SasMapSource>,
        onResult: (Result<SasMapSource>) -> Unit
    ) {
        result.onSuccess { source ->
            SasZmpStorage.addOrUpdateSource(application, source)
            sasCustomSources.value = SasZmpStorage.getCustomSources(application)
            if (source.isOverlay) {
                val current = activeSasOverlayIds.value.toMutableSet()
                current.add(source.id)
                activeSasOverlayIds.value = current
                prefs.edit().putStringSet("active_sas_overlay_ids", current).apply()
            } else {
                setUseCustomTile(false)
                setActiveSasSourceId(source.id)
            }
        }
        onResult(result)
    }

    fun exportMbtilesFileToUri(
        context: Context,
        file: java.io.File,
        destUri: android.net.Uri,
        onResult: (Result<Long>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                UserMapManager.exportMbtilesToUri(context, file, destUri)
            }
            onResult(result)
        }
    }

    fun deleteSasCustomSource(sourceId: String) {
        SasZmpStorage.deleteSource(application, sourceId)
        sasCustomSources.value = SasZmpStorage.getCustomSources(application)
        if (sourceId == "custom_xyz_server") {
            setUseCustomTile(false)
        }
        if (activeSasSourceId.value == sourceId) {
            setActiveSasSourceId("sas_google_sat")
        }
        if (activeSasOverlayIds.value.contains(sourceId)) {
            val current = activeSasOverlayIds.value.toMutableSet()
            current.remove(sourceId)
            activeSasOverlayIds.value = current
            prefs.edit().putStringSet("active_sas_overlay_ids", current).apply()
        }
    }

    fun toggleCalibratedMap(id: String, visible: Boolean) {
        UserMapManager.toggleCalibratedMapVisibility(application, id, visible)
        calibratedMaps.value = UserMapManager.getCalibratedMaps(application)
    }

    fun setCalibratedMapOpacity(id: String, opacity: Float) {
        UserMapManager.updateCalibratedMapOpacity(application, id, opacity)
        calibratedMaps.value = UserMapManager.getCalibratedMaps(application)
    }

    fun deleteCalibratedMap(id: String) {
        UserMapManager.deleteCalibratedMap(application, id)
        calibratedMaps.value = UserMapManager.getCalibratedMaps(application)
    }

    fun toggleMbtilesActive(fileName: String, active: Boolean) {
        UserMapManager.toggleMbtilesActive(application, fileName, active)
        activeMbtilesMap.value = UserMapManager.getActiveMbtiles(application)
    }

    fun setMbtilesOpacity(fileName: String, opacity: Float) {
        UserMapManager.setMbtilesOpacity(application, fileName, opacity)
        activeMbtilesMap.value = UserMapManager.getActiveMbtiles(application)
    }

    fun deleteMbtiles(fileName: String) {
        UserMapManager.deleteMbtilesFile(application, fileName)
        importedMbtilesFiles.value = UserMapManager.getImportedMbtilesFiles(application)
        activeMbtilesMap.value = UserMapManager.getActiveMbtiles(application)
    }

    fun requestOpenUserMapCenter() {
        requestOpenUserMapImport.value = true
    }

    fun clearOpenUserMapCenterRequest() {
        requestOpenUserMapImport.value = false
    }

    // Navigation & State loader
    fun navigateTo(screen: Screen) {
        currentScreen.value = screen
        viewModelScope.launch {
            when (screen) {
                is Screen.ProjectDashboard -> {
                    loadProject(screen.projectId)
                }
                is Screen.CreateStation -> {
                    loadProject(screen.projectId)
                }
                is Screen.StationDetail -> {
                    loadStation(screen.stationId)
                }
                is Screen.AddObservation -> {
                    loadStation(screen.stationId)
                }
                is Screen.ProjectPicklists -> {
                    loadProject(screen.projectId)
                }
                is Screen.ExportProject -> {
                    loadProject(screen.projectId)
                }
                else -> {}
            }
        }
    }

    fun loadProject(projectId: Int) {
        projectCollectJob?.cancel()
        stationsCollectJob?.cancel()
        
        projectCollectJob = viewModelScope.launch {
            dao.getProjectById(projectId).collect { proj ->
                _activeProject.value = proj
            }
        }
        stationsCollectJob = viewModelScope.launch {
            dao.getStationsForProject(projectId).collect { list ->
                _activeProjectStations.value = list
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val boreholes = dao.getBoreholesForProjectSync(projectId)
            val allRuns = boreholes.flatMap { dao.getCoreRunsForBoreholeSync(it.id) }
            _activeProjectCoreRuns.value = allRuns
        }
    }

    fun loadStation(stationId: Int) {
        loadStationJob?.cancel()
        loadStationJob = viewModelScope.launch {
            dao.getStationById(stationId).collect { station ->
                _activeStation.value = station
                station?.projectId?.let { loadProject(it) }
            }
        }
    }

    // Setters for SharedPreferences Settings
    fun setThemeSetting(theme: String) {
        themeSetting.value = theme
        prefs.edit().putString("theme", theme).apply()
    }

    fun setFontSizeSetting(size: String) {
        fontSizeSetting.value = size
        prefs.edit().putString("font_size", size).apply()
    }

    fun setCoordSystemSetting(coord: String) {
        coordSystemSetting.value = coord
        prefs.edit().putString("coord_system", coord).apply()
    }

    fun setCustomEpsgCode(code: String) {
        customEpsgCode.value = code
        prefs.edit().putString("custom_epsg_code", code).apply()
    }

    fun setKalmanSmoothingEnabled(enabled: Boolean) {
        isKalmanSmoothingEnabled.value = enabled
        prefs.edit().putBoolean("kalman_smoothing", enabled).apply()
    }

    fun setGpsAccuracyLimit(limit: Float) {
        gpsAccuracyLimit.value = limit
        prefs.edit().putFloat("gps_accuracy_limit", limit).apply()
    }

    fun setGpsMinDisplacement(disp: Float) {
        gpsMinDisplacement.value = disp
        prefs.edit().putFloat("gps_min_displacement", disp).apply()
    }

    fun setMovingAverageEnabled(enabled: Boolean) {
        isMovingAverageEnabled.value = enabled
        prefs.edit().putBoolean("moving_average_enabled", enabled).apply()
    }

    fun setMovingAverageWindowSize(size: Int) {
        movingAverageWindowSize.value = size
        prefs.edit().putInt("moving_average_window", size).apply()
    }

    fun setGeoidHeightCorrectionOffset(offset: Float) {
        geoidHeightCorrectionOffset.value = offset
        prefs.edit().putFloat("geoid_height_correction", offset).apply()
    }

    fun setTrackSpeedFilterEnabled(enabled: Boolean) {
        trackSpeedFilterEnabled.value = enabled
        prefs.edit().putBoolean("track_speed_filter", enabled).apply()
    }

    fun setTrackMinTimeBetweenPoints(seconds: Int) {
        trackMinTimeBetweenPoints.value = seconds
        prefs.edit().putInt("track_min_time", seconds).apply()
    }

    fun setCustomTileUrl(url: String) {
        customTileUrl.value = url
        prefs.edit().putString("custom_tile_url", url).apply()
        syncCustomTileSasSource(customTileLabel.value, url)
    }

    fun setCustomTileLabel(label: String) {
        customTileLabel.value = label
        prefs.edit().putString("custom_tile_label", label).apply()
        if (customTileUrl.value.isNotBlank()) {
            syncCustomTileSasSource(label, customTileUrl.value)
        }
    }

    fun setUseCustomTile(enabled: Boolean) {
        useCustomTile.value = enabled
        prefs.edit().putBoolean("use_custom_tile", enabled).apply()
        if (enabled && customTileUrl.value.isNotBlank()) {
            syncCustomTileSasSource(customTileLabel.value, customTileUrl.value)
        }
    }

    fun saveCustomTileServer(label: String, url: String, enable: Boolean) {
        val cleanUrl = url.trim()
        val cleanLabel = label.trim()
        customTileUrl.value = cleanUrl
        customTileLabel.value = cleanLabel
        useCustomTile.value = enable
        prefs.edit()
            .putString("custom_tile_url", cleanUrl)
            .putString("custom_tile_label", cleanLabel)
            .putBoolean("use_custom_tile", enable)
            .apply()
        syncCustomTileSasSource(cleanLabel, cleanUrl)
    }

    private fun syncCustomTileSasSource(label: String, rawUrl: String) {
        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isBlank()) return
        val addressing = when {
            cleanUrl.contains("{q}", ignoreCase = true) -> SasTileAddressing.QUADKEY
            cleanUrl.contains("{-y}", ignoreCase = true) -> SasTileAddressing.TMS
            cleanUrl.contains("{z+1}", ignoreCase = true) -> SasTileAddressing.Z_PLUS_1
            else -> SasTileAddressing.XYZ
        }
        val subdomains = when {
            cleanUrl.contains("mt{s}", ignoreCase = true) -> listOf("0", "1", "2", "3")
            cleanUrl.contains("{s}", ignoreCase = true) -> listOf("a", "b", "c")
            else -> emptyList()
        }
        val displayTitle = label.trim().ifEmpty { "Custom XYZ / WMS Server" }
        val customSrc = SasMapSource(
            id = "custom_xyz_server",
            name = displayTitle,
            category = "Custom Server",
            urlTemplate = cleanUrl,
            subdomains = subdomains,
            addressing = addressing,
            maxZoom = 20,
            isBuiltIn = false
        )
        SasZmpStorage.saveCustomXyzSource(application, customSrc)
    }

    fun setGpsIntervalSetting(interval: String, context: Context?) {
        gpsIntervalSetting.value = interval
        prefs.edit().putString("gps_interval", interval).apply()
        if (context != null && (locationCallback != null)) {
            startLocationTracking(context)
        }
    }

    fun clearImportedFeatures() {
        importedFeatures.value = emptyList()
    }

    // Projects CRUD
    fun createProject(name: String, description: String?, date: String, utmZoneMode: String, utmZoneManual: String) {
        viewModelScope.launch {
            val proj = Project(
                name = name,
                description = description,
                date = date,
                utmZoneMode = utmZoneMode,
                utmZoneManual = utmZoneManual
            )
            val newId = dao.insertProject(proj).toInt()
            loadProject(newId)
            navigateTo(Screen.ProjectDashboard(newId))
        }
    }

    fun updateProjectSettings(projectId: Int, zoneMode: String, manualZone: String) {
        viewModelScope.launch {
            val proj = dao.getProjectById(projectId).firstOrNull()
            if (proj != null) {
                dao.insertProject(proj.copy(utmZoneMode = zoneMode, utmZoneManual = manualZone))
                loadProject(projectId)
            }
        }
    }

    fun deleteProject(projectId: Int) {
        viewModelScope.launch {
            dao.deleteProjectById(projectId)
            if (_activeProject.value?.id == projectId) {
                _activeProject.value = null
                _activeProjectStations.value = emptyList()
            }
            if (_activeStation.value?.projectId == projectId) {
                _activeStation.value = null
            }
        }
    }

    // GPS & Fused Location Service management
    fun startLocationTracking(context: Context) {
        stopLocationTracking() // avoid leaks
        
        val hasFinePermission = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        val hasCoarsePermission = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (!hasFinePermission && !hasCoarsePermission) {
            // Safe guard against AppOps and permissions issues
            return
        }

        val client = try {
            LocationServices.getFusedLocationProviderClient(context)
        } catch (_: Throwable) {
            return
        }
        fusedLocationClient = client

        val intervalMs = when (gpsIntervalSetting.value) {
            "UltraPrecise" -> 1000L
            "BatterySaver" -> 10000L
            else -> 2500L
        }

        // Dynamically choose location request priority to prevent AppOps/permission mismatch errors
        val priority = if (hasFinePermission) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }

        val locationRequest = try {
            LocationRequest.Builder(priority, intervalMs)
                .apply {
                    setMinUpdateIntervalMillis(intervalMs / 2)
                }.build()
        } catch (_: Throwable) {
            fusedLocationClient = null
            return
        }

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                
                val correctedElevation = loc.altitude + geoidHeightCorrectionOffset.value.toDouble()
                
                // Live Location smoothing
                val (displayLat, displayLon) = if (isKalmanSmoothingEnabled.value) {
                    gpsKalmanFilter.process(loc.latitude, loc.longitude, loc.accuracy.toDouble(), System.currentTimeMillis())
                } else {
                    Pair(loc.latitude, loc.longitude)
                }
                
                val smoothedLoc = Location(loc).apply {
                    latitude = displayLat
                    longitude = displayLon
                    altitude = correctedElevation
                }
                liveLocation.value = smoothedLoc
                
                gpsState.value = GpsState(
                    isCaptured = true,
                    latitude = displayLat,
                    longitude = displayLon,
                    elevation = correctedElevation,
                    accuracy = loc.accuracy.toDouble()
                )
                
                // Append active tracking points for track registration
                if (isTrackRecordingActive.value && !isTrackRecordingPaused.value) {
                    val accLimit = gpsAccuracyLimit.value.toDouble()
                    if (loc.accuracy <= accLimit) {
                        val (finalLat, finalLon) = if (isKalmanSmoothingEnabled.value) {
                            gpsKalmanFilter.process(loc.latitude, loc.longitude, loc.accuracy.toDouble(), System.currentTimeMillis())
                        } else {
                            Pair(loc.latitude, loc.longitude)
                        }

                        // Apply moving average if enabled
                        var smoothedLat = finalLat
                        var smoothedLon = finalLon
                        if (isMovingAverageEnabled.value) {
                            val window = movingAverageWindowSize.value.coerceAtLeast(1)
                            val recentPoints = activePoints.value.takeLast(window - 1)
                            if (recentPoints.isNotEmpty()) {
                                val sumLat = recentPoints.sumOf { it.lat } + finalLat
                                val sumLon = recentPoints.sumOf { it.lon } + finalLon
                                smoothedLat = sumLat / (recentPoints.size + 1)
                                smoothedLon = sumLon / (recentPoints.size + 1)
                            }
                        }

                        val lastPoint = activePoints.value.lastOrNull()
                        var shouldAppend = true

                        // 1. Min Time Interval Check to filter out excessively frequent updates
                        if (lastPoint != null) {
                            val timeDiffSec = (System.currentTimeMillis() - lastPoint.time) / 1000.0
                            if (timeDiffSec < trackMinTimeBetweenPoints.value.toDouble()) {
                                shouldAppend = false
                            }
                        }

                        // 2. Speed Spike Check (if calculated speed > 15 m/s or 54 km/h, ignore as GPS noise)
                        if (shouldAppend && lastPoint != null && trackSpeedFilterEnabled.value) {
                            val results = FloatArray(1)
                            Location.distanceBetween(lastPoint.lat, lastPoint.lon, smoothedLat, smoothedLon, results)
                            val distance = results[0]
                            val timeDiffSec = (System.currentTimeMillis() - lastPoint.time) / 1000.0
                            if (timeDiffSec > 0.1) {
                                val calculatedSpeed = distance / timeDiffSec
                                if (calculatedSpeed > 15.0) { // Unrealistic hike speed, discard spike
                                    shouldAppend = false
                                }
                            }
                        }

                        // 3. Min Displacement Check
                        if (shouldAppend && lastPoint != null) {
                            val results = FloatArray(1)
                            Location.distanceBetween(lastPoint.lat, lastPoint.lon, smoothedLat, smoothedLon, results)
                            val distance = results[0]
                            if (distance < gpsMinDisplacement.value.toDouble()) {
                                shouldAppend = false
                            }
                        }

                        if (shouldAppend) {
                            val p = TrackPoint(
                                lat = smoothedLat,
                                lon = smoothedLon,
                                ele = correctedElevation,
                                time = System.currentTimeMillis(),
                                accuracy = loc.accuracy.toDouble(),
                                heading = loc.bearing.toDouble()
                            )
                            activePoints.value = activePoints.value + p
                        }
                    }
                }
            }
        }
        locationCallback = callback
        isCallbackRegistered = false

        try {
            client.requestLocationUpdates(locationRequest, callback, android.os.Looper.getMainLooper())
                .addOnSuccessListener {
                    isCallbackRegistered = true
                }
                .addOnFailureListener {
                    isCallbackRegistered = false
                    if (locationCallback == callback) {
                        locationCallback = null
                    }
                }
        } catch (e: java.lang.SecurityException) {
            // Clean up state if registration fails to avoid AppOps warnings on removal
            isCallbackRegistered = false
            locationCallback = null
            fusedLocationClient = null
        } catch (e: Exception) {
            // Clean up state if registration fails
            isCallbackRegistered = false
            locationCallback = null
            fusedLocationClient = null
        }
    }

    fun stopLocationTracking() {
        try {
            if (isCallbackRegistered) {
                locationCallback?.let {
                    fusedLocationClient?.removeLocationUpdates(it)
                }
            }
        } catch (e: Exception) {
            // Handled gracefully
        } finally {
            isCallbackRegistered = false
            locationCallback = null
            fusedLocationClient = null
        }
    }



    // Tracks Registration & Management
    fun startRecordingTrack() {
        gpsKalmanFilter.reset()
        isTrackRecordingActive.value = true
        isTrackRecordingPaused.value = false
        activePoints.value = emptyList()
        recordingDurationSec.value = 0L
        startRecordingTimeMs = System.currentTimeMillis()
        recordingJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                if (!isTrackRecordingPaused.value) {
                    recordingDurationSec.value += 1
                }
            }
        }
    }

    fun pauseRecordingTrack() {
        isTrackRecordingPaused.value = true
    }

    fun resumeRecordingTrack() {
        isTrackRecordingPaused.value = false
    }

    fun stopRecordingTrack(onDone: (String, Double, Long) -> Unit) {
        isTrackRecordingActive.value = false
        isTrackRecordingPaused.value = false
        recordingJob?.cancel()
        recordingJob = null
        
        val duration = recordingDurationSec.value
        val list = activePoints.value
        val pointsJson = serializeTrackPoints(list)
        val length = calculateTrackDistance(list)
        onDone(pointsJson, length, duration)
    }

    private fun calculateTrackDistance(points: List<TrackPoint>): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 0 until points.size - 1) {
            val res = FloatArray(1)
            Location.distanceBetween(
                points[i].lat, points[i].lon,
                points[i + 1].lat, points[i + 1].lon,
                res
            )
            total += res[0]
        }
        return total
    }

    fun saveTrack(
        name: String,
        pointsJson: String,
        lengthMeters: Double,
        durationSeconds: Long,
        colorHex: String = "#ff3d00",
        strokeWidth: Float = 4.5f
    ) {
        viewModelScope.launch {
            val projId = _activeProject.value?.id ?: 0
            dao.insertTrack(
                Track(
                    projectId = projId,
                    name = name,
                    pointsJson = pointsJson,
                    lengthMeters = lengthMeters,
                    durationSeconds = durationSeconds,
                    colorHex = colorHex,
                    strokeWidth = strokeWidth
                )
            )
        }
    }

    fun deleteTrack(trackId: Int) {
        viewModelScope.launch {
            dao.deleteTrackById(trackId)
        }
    }

    fun updateTrackName(trackId: Int, name: String) {
        viewModelScope.launch {
            dao.updateTrackName(trackId, name)
        }
    }

    fun updateTrackStyling(trackId: Int, name: String, colorHex: String, strokeWidth: Float) {
        viewModelScope.launch {
            dao.updateTrackStyling(trackId, name, colorHex, strokeWidth)
        }
    }

    fun updateTrackPoints(trackId: Int, pointsJson: String) {
        viewModelScope.launch {
            dao.updateTrackPoints(trackId, pointsJson)
        }
    }

    fun appendTrackPoint(p: TrackPoint) {
        if (isTrackRecordingActive.value) {
            activePoints.value = activePoints.value + p
        }
    }



    // Stations Saving and Insertion
    fun saveStation(
        projectId: Int,
        stationCode: String,
        prefix: String,
        onSaved: ((Int) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val gps = gpsState.value
            val utm = UtmConverter.convertLatLngToUtm(gps.latitude, gps.longitude, _activeProject.value?.utmZoneManual)
            val station = Station(
                projectId = projectId,
                stationCode = stationCode,
                prefix = prefix,
                latitude = gps.latitude,
                longitude = gps.longitude,
                elevation = gps.elevation,
                accuracy = gps.accuracy,
                utmEasting = utm.easting,
                utmNorthing = utm.northing,
                utmZone = utm.zoneString
            )
            val newId = dao.insertStation(station).toInt()
            loadProject(projectId)
            onSaved?.invoke(newId)
        }
    }

    fun saveStationWithObservation(
        projectId: Int,
        stationCode: String,
        prefix: String,
        obsType: String,
        notes: String?,
        photoPath: String?,
        
        lithType: String? = null,
        texture: String? = null,
        color: String? = null,
        grainSize: String? = null,
        lithAlteration: String? = null,
        lithMineralization: String? = null,
        
        altType: String? = null,
        altIntensity: String? = null,
        hostRock: String? = null,
        altAssociated: String? = null,
        
        faultType: String? = null,
        strike: Int? = null,
        dip: Int? = null,
        dipDirection: Int? = null,
        rake: Int? = null,
        rakeDirection: String? = null,
        movement: String? = null,
        width: Double? = null,
        
        jointType: String? = null,
        jointSpacing: Double? = null,
        
        veinType: String? = null,
        veinMineralogy: String? = null,
        
        structureType: String? = null,
        
        minStyle: String? = null,
        minAssociatedMinerals: String? = null,
        minGradeEstimate: String? = null,
        
        sampleTaken: Boolean = false,
        sampleIdCode: String? = null,
        sampleType: String? = null,
        sampleDesc: String? = null,
        
        onSaved: ((Int) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val gps = gpsState.value
            val utm = UtmConverter.convertLatLngToUtm(gps.latitude, gps.longitude, _activeProject.value?.utmZoneManual)
            
            val station = Station(
                projectId = projectId,
                stationCode = stationCode,
                prefix = prefix,
                latitude = gps.latitude,
                longitude = gps.longitude,
                elevation = gps.elevation,
                accuracy = gps.accuracy,
                utmEasting = utm.easting,
                utmNorthing = utm.northing,
                utmZone = utm.zoneString
            )
            val stId = dao.insertStation(station).toInt()
            
            val observation = Observation(
                stationId = stId,
                observationType = obsType,
                photoPath = photoPath,
                notes = notes,
                
                lithologyType = lithType,
                texture = texture,
                color = color,
                grainSize = grainSize,
                lithologyAlteration = lithAlteration,
                lithologyMineralization = lithMineralization,
                
                alterationType = altType,
                intensity = altIntensity,
                hostRock = hostRock,
                associatedMinerals = altAssociated,
                
                faultType = faultType,
                strike = strike,
                dip = dip,
                dipDirection = dipDirection,
                rake = rake,
                rakeDirection = rakeDirection,
                movement = movement,
                width = width,
                
                jointType = jointType,
                jointSpacing = jointSpacing,
                
                veinType = veinType,
                veinMineralogy = veinMineralogy,
                
                structureType = structureType,
                
                minStyle = minStyle,
                minAssociatedMinerals = minAssociatedMinerals,
                minGradeEstimate = minGradeEstimate
            )
            val obsId = dao.insertObservation(observation).toInt()
            
            if (sampleTaken && !sampleIdCode.isNullOrBlank()) {
                val sample = Sample(
                    observationId = obsId,
                    sampleCodeId = sampleIdCode,
                    sampleType = sampleType ?: "Hand specimen",
                    description = sampleDesc,
                    photoPath = null
                )
                dao.insertSample(sample)
            }
            
            loadProject(projectId)
            onSaved?.invoke(stId)
        }
    }

    fun deleteStation(stationId: Int, projectId: Int) {
        viewModelScope.launch {
            dao.deleteStationById(stationId)
            if (_activeStation.value?.id == stationId) {
                _activeStation.value = null
            }
            loadProject(projectId)
        }
    }

    private fun resolveUriDisplayName(context: Context, uri: android.net.Uri): String {
        try {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        } catch (_: Exception) {}
        return uri.lastPathSegment ?: uri.toString()
    }

    // Spatial and File GIS importers
    fun importMapFile(context: Context, uri: android.net.Uri) {
        viewModelScope.launch {
            try {
                val uriStr = uri.toString().lowercase()
                val displayName = resolveUriDisplayName(context, uri).lowercase()
                val mimeType = (context.contentResolver.getType(uri) ?: "").lowercase()
                val isGpx = displayName.endsWith(".gpx") || uriStr.endsWith(".gpx") || mimeType.contains("gpx")
                val isKmz = displayName.endsWith(".kmz") || uriStr.endsWith(".kmz") || mimeType.contains("kmz")
                val isGeoJson = displayName.endsWith(".geojson") || displayName.endsWith(".json") || uriStr.endsWith(".geojson") || uriStr.endsWith(".json") || mimeType.contains("json")
                val isZmp = displayName.endsWith(".zmp") || displayName == "params.txt" || uriStr.endsWith(".zmp") || uriStr.endsWith("params.txt")
                val isMbtiles = displayName.endsWith(".mbtiles") || displayName.endsWith(".sqlite") || displayName.endsWith(".sqlitedb") || uriStr.endsWith(".mbtiles") || uriStr.endsWith(".sqlite") || uriStr.endsWith(".sqlitedb") || mimeType.contains("sqlite") || mimeType.contains("mbtiles")

                if (isZmp) {
                    importSasZmp(context, uri) { res ->
                        res.onSuccess { src ->
                            android.widget.Toast.makeText(context, "SAS.Planet ZMP (${src.name}) imported!", android.widget.Toast.LENGTH_LONG).show()
                        }.onFailure { err ->
                            android.widget.Toast.makeText(context, "ZMP import error: ${err.message}", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                    return@launch
                }

                if (isMbtiles) {
                    val result = withContext(Dispatchers.IO) {
                        UserMapManager.importMbtilesFromUri(context, uri) { _, _ -> }
                    }
                    withContext(Dispatchers.Main) {
                        result.onSuccess {
                            refreshUserMaps()
                            android.widget.Toast.makeText(context, "MBTiles offline map successfully loaded!", android.widget.Toast.LENGTH_LONG).show()
                        }.onFailure { err ->
                            android.widget.Toast.makeText(context, "MBTiles import error: ${err.message}", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                    return@launch
                }

                val features = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        when {
                            isGeoJson -> GeoJsonParser.parse(inputStream)
                            isGpx -> GpxParser.parse(inputStream)
                            else -> KmlParser.parse(inputStream, isKmz)
                        }
                    } ?: emptyList()
                }

                if (features.isNotEmpty()) {
                    importedFeatures.value = features
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "Successfully imported ${features.size} map layers!", android.widget.Toast.LENGTH_LONG).show()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "No map layers found or invalid spatial format.", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Error: ${e.localizedMessage}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun importStationsFromFile(context: Context, uri: android.net.Uri, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            var count = 0
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val projId = _activeProject.value?.id ?: 0
                if (projId != 0) {
                    text.split("\n").forEach { line ->
                        val p = line.split(",")
                        if (p.size >= 5) {
                            val code = p[0].trim()
                            val prefix = p[1].trim()
                            val lat = p[2].toDoubleOrNull()
                            val lon = p[3].toDoubleOrNull()
                            val ele = p[4].toDoubleOrNull()
                            if (lat != null && lon != null) {
                                val utm = UtmConverter.convertLatLngToUtm(lat, lon, _activeProject.value?.utmZoneManual)
                                val st = Station(
                                    projectId = projId,
                                    stationCode = code,
                                    prefix = prefix,
                                    latitude = lat,
                                    longitude = lon,
                                    elevation = ele ?: 1320.0,
                                    accuracy = 3.0,
                                    utmEasting = utm.easting,
                                    utmNorthing = utm.northing,
                                    utmZone = utm.zoneString
                                )
                                dao.insertStation(st)
                                count++
                            }
                        }
                    }
                    loadProject(projId)
                }
            } catch (e: Exception) {
                // ignore
            }
            onDone(count)
        }
    }

    fun seedDemoDataset(context: Context) {
        loadOrCreateSampleProject(context, forceReload = false)
    }

    fun loadOrCreateSampleProject(
        context: Context,
        forceReload: Boolean = false,
        onComplete: ((SampleSeedResult?) -> Unit)? = null
    ) {
        viewModelScope.launch {
            try {
                val existingProjects = dao.getAllProjects().firstOrNull() ?: emptyList()
                val existingSample = SampleProjectSeeder.findExistingSampleProject(existingProjects)
                val result = if (existingSample != null && !forceReload) {
                    val stations = dao.getStationsForProjectSync(existingSample.id)
                    val firstStId = stations.firstOrNull { it.stationCode == "SG-01" }?.id ?: stations.firstOrNull()?.id ?: 0
                    val faultStId = stations.firstOrNull { it.stationCode == "SG-02" }?.id ?: firstStId
                    val bhId = dao.getBoreholesForProjectSync(existingSample.id).firstOrNull()?.id ?: 0
                    SampleSeedResult(existingSample.id, firstStId, faultStId, bhId)
                } else {
                    if (existingSample != null && forceReload) {
                        dao.deleteProjectById(existingSample.id)
                    }
                    withContext(Dispatchers.IO) {
                        SampleProjectSeeder.seedCompleteSampleProject(context, dao, repository)
                    }
                }
                prefs.edit().putBoolean("sample_project_auto_seeded_v1", true).apply()
                loadProject(result.projectId)
                onComplete?.invoke(result)
            } catch (_: Exception) {
                onComplete?.invoke(null)
            }
        }
    }

    fun openSampleProjectOnMap(projectId: Int) {
        viewModelScope.launch {
            val stations = dao.getStationsForProjectSync(projectId)
            openProjectOnMap(projectId, stations)
        }
    }

    fun openSampleCrossSection(projectId: Int) {
        viewModelScope.launch {
            val stations = dao.getStationsForProjectSync(projectId)
            val obs = dao.getObservationsForProjectSync(projectId)
            val seeds = obs.filter { it.dip != null && it.dipDirection != null }
                .take(4)
                .mapIndexed { idx, o ->
                    val stCode = stations.firstOrNull { it.id == o.stationId }?.stationCode ?: "Unit ${idx + 1}"
                    CrossSectionFormationSeed(
                        name = "$stCode (${o.structureType ?: o.observationType})",
                        lithologyName = o.lithologyType ?: o.alterationType ?: "Limestone",
                        trueDip = (o.dip ?: 35).toDouble(),
                        trueDipDir = (o.dipDirection ?: 90).toDouble(),
                        thicknessMeters = 110.0
                    )
                }
            val minLat = stations.minOfOrNull { it.latitude } ?: 38.7155
            val maxLat = stations.maxOfOrNull { it.latitude } ?: 38.7235
            val minLon = stations.minOfOrNull { it.longitude } ?: 46.7165
            val maxLon = stations.maxOfOrNull { it.longitude } ?: 46.7272
            openCrossSectionFromMap(
                CrossSectionLaunchRequest(
                    azimuthDeg = 60,
                    lengthMeters = 1400.0,
                    startLat = minLat,
                    startLon = minLon,
                    endLat = maxLat,
                    endLon = maxLon,
                    baseElevationM = 1660.0,
                    reliefM = 120.0,
                    seedFormations = seeds,
                    hasFault = true,
                    faultPositionRatio = 0.52f,
                    faultDip = 64.0,
                    summary = "Sungun Demo: SW -> NE Cross-Section across Anticline & Main Fault (6 Stations)"
                )
            )
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            val projs = dao.getAllProjects().firstOrNull() ?: emptyList()
            projs.forEach { dao.deleteProjectById(it.id) }
            val trs = dao.getAllTracks().firstOrNull() ?: emptyList()
            trs.forEach { dao.deleteTrackById(it.id) }
            
            _activeProject.value = null
            _activeProjectStations.value = emptyList()
            _activeStation.value = null
        }
    }

    // --- BOREHOLE LOGGING STATE FLOWS ---
    private val _activeBorehole = MutableStateFlow<Borehole?>(null)
    val activeBorehole: StateFlow<Borehole?> = _activeBorehole

    fun setActiveProject(projectId: Int) {
        loadProject(projectId)
    }

    fun setActiveStation(stationId: Int) {
        loadStation(stationId)
    }

    fun setActiveBorehole(id: Int?) {
        activeBoreholeJob?.cancel()
        if (id == null) {
            _activeBorehole.value = null
            return
        }
        activeBoreholeJob = viewModelScope.launch {
            dao.getBoreholeById(id).collect { borehole ->
                _activeBorehole.value = borehole
            }
        }
    }

    fun getBoreholesForProject(projectId: Int): Flow<List<Borehole>> {
        return dao.getBoreholesForProject(projectId)
    }

    fun getDailyReportsForBorehole(boreholeId: Int): Flow<List<BoreholeDailyReport>> {
        return dao.getDailyReportsForBorehole(boreholeId)
    }

    fun getCoreRunsForBorehole(boreholeId: Int): Flow<List<BoreholeCoreRun>> {
        return dao.getCoreRunsForBorehole(boreholeId)
    }

    fun saveBorehole(borehole: Borehole, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            dao.insertBorehole(borehole)
            onSaved?.invoke()
        }
    }

    fun deleteBorehole(id: Int) {
        viewModelScope.launch {
            dao.deleteBoreholeById(id)
            if (_activeBorehole.value?.id == id) {
                _activeBorehole.value = null
            }
        }
    }

    fun saveDailyReport(report: BoreholeDailyReport) {
        viewModelScope.launch {
            dao.insertDailyReport(report)
        }
    }

    fun deleteDailyReport(id: Int) {
        viewModelScope.launch {
            dao.deleteDailyReportById(id)
        }
    }

    fun saveCoreRun(coreRun: BoreholeCoreRun) {
        viewModelScope.launch {
            dao.insertCoreRun(coreRun)
        }
    }

    fun deleteCoreRun(id: Int) {
        viewModelScope.launch {
            dao.deleteCoreRunById(id)
        }
    }

    // --- ROCK MECHANICS STATE FLOWS ---
    fun getRockMechanicsEvaluationsForProject(projectId: Int): Flow<List<RockMechanicsEvaluation>> {
        return dao.getRockMechanicsEvaluationsForProject(projectId)
    }

    fun saveRockMechanicsEvaluation(evaluation: RockMechanicsEvaluation) {
        viewModelScope.launch {
            dao.insertRockMechanicsEvaluation(evaluation)
        }
    }

    fun deleteRockMechanicsEvaluation(id: Int) {
        viewModelScope.launch {
            dao.deleteRockMechanicsEvaluationById(id)
        }
    }

    // --- SPATIAL COORD CONVERTER ---
    fun getNextStationCodeForPrefix(projectId: Int, prefix: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val stations = dao.getStationsForProjectSync(projectId)
            val filtered = stations.filter { it.prefix == prefix }
            if (filtered.isEmpty()) {
                onResult("$prefix-001")
            } else {
                val maxNum = filtered.mapNotNull { s ->
                    val part = s.stationCode.substringAfter("-")
                    part.toIntOrNull()
                }.maxOrNull() ?: 0
                onResult(String.format(java.util.Locale.US, "%s-%03d", prefix, maxNum + 1))
            }
        }
    }

    // --- ACTIVE POSITION CAPTURING ---
    fun resetGpsState() {
        gpsState.value = GpsState()
    }

    fun captureLocation(context: Context, mode: String) {
        if (mode == "GPS") {
            startLocationTracking(context)
        } else {
            setManualCoordinates(35.6892, 51.3890, 1200.0, 5.0)
        }
    }

    fun setManualCoordinates(lat: Double, lon: Double, elevation: Double, accuracy: Double) {
        val utm = UtmConverter.convertLatLngToUtm(lat, lon, _activeProject.value?.utmZoneManual)
        gpsState.value = GpsState(
            isCaptured = true,
            latitude = lat,
            longitude = lon,
            elevation = elevation,
            accuracy = accuracy,
            elevationAccuracy = accuracy,
            utmZone = utm.zoneString,
            utmEasting = utm.easting,
            utmNorthing = utm.northing,
            isLocating = false,
            source = "MANUAL"
        )
    }

    fun createProjectSilently(name: String, description: String?, onCreated: (Int) -> Unit) {
        viewModelScope.launch {
            val formattedDate = try {
                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            } catch (_: Exception) {
                "2026-01-01"
            }
            val proj = Project(
                name = name,
                description = description,
                date = formattedDate
            )
            val newId = dao.insertProject(proj).toInt()
            loadProject(newId)
            onCreated(newId)
        }
    }

    // --- BASE DATA SAVERS AND UPDATERS ---
    fun updateProject(project: Project) {
        viewModelScope.launch {
            dao.insertProject(project)
            loadProject(project.id)
        }
    }

    fun updateStation(station: Station) {
        viewModelScope.launch {
            dao.insertStation(station)
            loadStation(station.id)
        }
    }

    fun updateObservation(observation: Observation) {
        viewModelScope.launch {
            dao.insertObservation(observation)
            loadStation(observation.stationId)
        }
    }

    fun deleteObservation(observation: Observation) {
        viewModelScope.launch {
            dao.deleteObservationById(observation.id)
            loadStation(observation.stationId)
        }
    }

    fun deleteObservation(id: Int) {
        viewModelScope.launch {
            dao.getObservationById(id)?.let { obs ->
                dao.deleteObservationById(id)
                loadStation(obs.stationId)
            }
        }
    }

    fun saveSample(sample: Sample, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            dao.insertSample(sample)
            onSaved?.invoke()
        }
    }

    fun saveObservation(
        stationId: Int,
        obsType: String,
        notes: String?,
        photoPath: String?,
        
        lithType: String? = null,
        texture: String? = null,
        color: String? = null,
        grainSize: String? = null,
        lithAlteration: String? = null,
        lithMineralization: String? = null,
        
        altType: String? = null,
        altIntensity: String? = null,
        hostRock: String? = null,
        altAssociated: String? = null,
        
        faultType: String? = null,
        strike: Int? = null,
        dip: Int? = null,
        dipDirection: Int? = null,
        rake: Int? = null,
        rakeDirection: String? = null,
        movement: String? = null,
        width: Double? = null,
        
        jointType: String? = null,
        jointSpacing: Double? = null,
        
        veinType: String? = null,
        veinMineralogy: String? = null,
        
        structureType: String? = null,
        
        minStyle: String? = null,
        minAssociatedMinerals: String? = null,
        minGradeEstimate: String? = null,
        
        sampleTaken: Boolean = false,
        sampleIdCode: String? = null,
        sampleType: String? = null,
        sampleDesc: String? = null,
        samplePhotoPath: String? = null,
        
        onSaved: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            val observation = Observation(
                stationId = stationId,
                observationType = obsType,
                photoPath = photoPath ?: "",
                notes = notes ?: "",
                
                lithologyType = lithType,
                texture = texture,
                color = color,
                grainSize = grainSize,
                lithologyAlteration = lithAlteration,
                lithologyMineralization = lithMineralization,
                
                alterationType = altType,
                intensity = altIntensity,
                hostRock = hostRock,
                associatedMinerals = altAssociated,
                
                faultType = faultType,
                strike = strike,
                dip = dip,
                dipDirection = dipDirection,
                rake = rake,
                rakeDirection = rakeDirection,
                movement = movement,
                width = width,
                
                jointType = jointType,
                jointSpacing = jointSpacing,
                
                veinType = veinType,
                veinMineralogy = veinMineralogy,
                
                structureType = structureType,
                
                minStyle = minStyle,
                minAssociatedMinerals = minAssociatedMinerals,
                minGradeEstimate = minGradeEstimate
            )
            val obsId = dao.insertObservation(observation).toInt()
            
            if (sampleTaken && !sampleIdCode.isNullOrBlank()) {
                val sample = Sample(
                    observationId = obsId,
                    sampleCodeId = sampleIdCode,
                    sampleType = sampleType ?: "Hand specimen",
                    description = sampleDesc,
                    photoPath = samplePhotoPath
                )
                dao.insertSample(sample)
            }
            
            loadStation(stationId)
            onSaved?.invoke()
        }
    }

    // --- REAL INTEGRATION EXPORTS (EXPOSING HIGHLY POLISHED DOCUMENT OUTPUTS) ---
    private fun shareTextFile(context: Context, fileName: String, content: String) {
        try {
            val file = java.io.File(context.cacheDir, fileName)
            file.writeText(content)
            val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(android.content.Intent.createChooser(intent, "Share $fileName"))
        } catch (e: Exception) {
            android.widget.Toast.makeText(context, "Export error: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun exportProjectData(context: Context, projectId: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val project = dao.getProjectById(projectId).firstOrNull()
                val stations = dao.getStationsForProjectSync(projectId)
                val observations = dao.getObservationsForProjectSync(projectId)
                val samples = dao.getSamplesForProjectSync(projectId)

                val stationMap = stations.associateBy { it.id }
                val obsMap = observations.associateBy { it.id }
                val sampleObsIds = samples.map { it.observationId }.toSet()
                val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)

                val stationRows = stations.map { s ->
                    XlsxWriter.StationSheetData(
                        stationCode = s.stationCode,
                        prefix = s.prefix,
                        latitude = s.latitude,
                        longitude = s.longitude,
                        elevation = s.elevation,
                        accuracy = s.accuracy,
                        utmEasting = s.utmEasting,
                        utmNorthing = s.utmNorthing,
                        utmZone = s.utmZone,
                        createdAt = dateFormat.format(java.util.Date(s.createdAt))
                    )
                }

                val lithologyRows = observations
                    .filter { it.observationType.equals("Lithology", ignoreCase = true) || !it.lithologyType.isNullOrBlank() }
                    .map { o ->
                        XlsxWriter.LithologySheetData(
                            stationCode = stationMap[o.stationId]?.stationCode ?: "ST-${o.stationId}",
                            timestamp = dateFormat.format(java.util.Date(o.timestamp)),
                            lithologyType = o.lithologyType ?: "",
                            texture = o.texture ?: "",
                            color = o.color ?: "",
                            grainSize = o.grainSize ?: "",
                            alteration = o.lithologyAlteration ?: o.alterationType ?: "",
                            mineralization = o.lithologyMineralization ?: "",
                            notes = o.notes ?: "",
                            hasSample = if (sampleObsIds.contains(o.id)) "Yes" else "No",
                            photos = o.photoPath?.split(",")?.count { it.isNotBlank() }?.toString() ?: "0"
                        )
                    }

                val alterationRows = observations
                    .filter { it.observationType.equals("Alteration", ignoreCase = true) || !it.alterationType.isNullOrBlank() }
                    .map { o ->
                        XlsxWriter.AlterationSheetData(
                            stationCode = stationMap[o.stationId]?.stationCode ?: "ST-${o.stationId}",
                            timestamp = dateFormat.format(java.util.Date(o.timestamp)),
                            alterationType = o.alterationType ?: "",
                            intensity = o.intensity ?: "",
                            hostRock = o.hostRock ?: "",
                            associatedMinerals = o.associatedMinerals ?: "",
                            notes = o.notes ?: "",
                            hasSample = if (sampleObsIds.contains(o.id)) "Yes" else "No",
                            photos = o.photoPath?.split(",")?.count { it.isNotBlank() }?.toString() ?: "0"
                        )
                    }

                val faultRows = observations
                    .filter {
                        oTypeMatchesStructural(it.observationType) ||
                            it.strike != null || it.dip != null || it.dipDirection != null
                    }
                    .map { o ->
                        XlsxWriter.FaultSheetData(
                            stationCode = stationMap[o.stationId]?.stationCode ?: "ST-${o.stationId}",
                            timestamp = dateFormat.format(java.util.Date(o.timestamp)),
                            structureType = o.structureType ?: o.faultType ?: o.jointType ?: o.veinType ?: o.observationType,
                            strike = o.strike,
                            dip = o.dip,
                            dipDirection = o.dipDirection,
                            rake = o.rake,
                            rakeDirection = o.rakeDirection,
                            movement = o.movement ?: "",
                            width = o.width,
                            notes = o.notes ?: "",
                            hasSample = if (sampleObsIds.contains(o.id)) "Yes" else "No",
                            photos = o.photoPath?.split(",")?.count { it.isNotBlank() }?.toString() ?: "0"
                        )
                    }

                val sampleRows = samples.map { smp ->
                    val obs = obsMap[smp.observationId]
                    val stCode = obs?.stationId?.let { stationMap[it]?.stationCode } ?: ""
                    XlsxWriter.SampleSheetData(
                        stationCode = stCode,
                        observationType = obs?.observationType ?: "",
                        sampleId = smp.sampleCodeId,
                        sampleType = smp.sampleType,
                        description = smp.description ?: ""
                    )
                }

                val safeName = (project?.name ?: "Project_$projectId")
                    .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                    .ifBlank { "Project_$projectId" }
                val xlsxFile = java.io.File(context.cacheDir, "GeoField_${safeName}_workbook.xlsx")
                XlsxWriter.generateXlsxFile(
                    file = xlsxFile,
                    stations = stationRows,
                    lithology = lithologyRows,
                    alteration = alterationRows,
                    faults = faultRows,
                    samples = sampleRows
                )

                withContext(Dispatchers.Main) {
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        xlsxFile
                    )
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    try {
                        context.startActivity(android.content.Intent.createChooser(intent, "Share ${xlsxFile.name}"))
                    } catch (_: android.content.ActivityNotFoundException) {
                        android.widget.Toast.makeText(context, "No app available to share ${xlsxFile.name}", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Excel export error: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun oTypeMatchesStructural(type: String): Boolean {
        return type.equals("Fault", ignoreCase = true) ||
            type.equals("Joint", ignoreCase = true) ||
            type.equals("Vein", ignoreCase = true) ||
            type.equals("Structure", ignoreCase = true)
    }

    fun exportPdfReport(context: Context, projectId: Int) {
        viewModelScope.launch {
            val project = dao.getProjectById(projectId).firstOrNull()
            val stations = dao.getStationsForProjectSync(projectId)
            val textReport = StringBuilder()
            textReport.append("=== GEOLOGICAL EXPLORATION FIELD REPORT ===\n")
            textReport.append("PROJECT: ${project?.name ?: "Unknown"}\n")
            textReport.append("DATE: ${project?.date ?: "Unknown"}\n")
            textReport.append("STATIONS CAPTURED: ${stations.size}\n\n")
            stations.forEach { s ->
                textReport.append("- Station: ${s.stationCode} (UTM Zone: ${s.utmZone}, Easting: ${s.utmEasting}, Northing: ${s.utmNorthing})\n")
                textReport.append("  Coordinates: Latitude ${s.latitude}, Longitude ${s.longitude}\n\n")
            }
            shareTextFile(context, "project_${projectId}_geology_pdf_report.txt", textReport.toString())
        }
    }

    fun exportCsv(context: Context, projectId: Int) {
        viewModelScope.launch {
            val stations = dao.getStationsForProjectSync(projectId)
            val csvBuilder = StringBuilder()
            csvBuilder.append("id,stationCode,prefix,latitude,longitude,elevation,accuracy,utmEasting,utmNorthing,utmZone\n")
            stations.forEach { s ->
                csvBuilder.append("${s.id},${s.stationCode},${s.prefix},${s.latitude},${s.longitude},${s.elevation},${s.accuracy},${s.utmEasting},${s.utmNorthing},${s.utmZone}\n")
            }
            shareTextFile(context, "project_${projectId}_stations.csv", csvBuilder.toString())
        }
    }

    fun exportProjectZip(context: Context, projectId: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val project = dao.getProjectById(projectId).firstOrNull()
                val stations = dao.getStationsForProjectSync(projectId)
                val observations = dao.getObservationsForProjectSync(projectId)
                val samples = dao.getSamplesForProjectSync(projectId)
                val boreholes = dao.getBoreholesForProjectSync(projectId)
                val tracks = dao.getTracksForProjectSync(projectId)
                val contactEntities = repository.getContactsForProjectSync(projectId)
                val picklists = repository.getPicklistsForProjectSync(projectId)
                val stationMap = stations.associateBy { it.id }

                val safeProjName = (project?.name ?: "Project_$projectId")
                    .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                    .ifBlank { "Project_$projectId" }
                val dateStamp = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US).format(java.util.Date())
                val zipFile = java.io.File(context.cacheDir, "GeoField_${safeProjName}_$dateStamp.zip")

                var photosBundledCount = 0
                val obsPhotoNameMap = mutableMapOf<Int, List<String>>()
                val samplePhotoNameMap = mutableMapOf<Int, String>()

                fun csvEscape(v: String?): String {
                    val raw = (v ?: "").replace("\n", " ").replace("\r", " ")
                    return "\"" + raw.replace("\"", "\"\"") + "\""
                }

                java.util.zip.ZipOutputStream(java.io.BufferedOutputStream(java.io.FileOutputStream(zipFile))).use { zos ->
                    // 1. Copy all real photos first and track their relative bundle filenames
                    val addedPaths = mutableSetOf<String>()
                    observations.forEach { obs ->
                        val stCode = stationMap[obs.stationId]?.stationCode ?: "ST${obs.stationId}"
                        val paths = obs.photoPath?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
                        val relNames = mutableListOf<String>()
                        paths.forEachIndexed { idx, path ->
                            val f = java.io.File(path)
                            if (f.exists() && f.isFile) {
                                val ext = f.extension.ifBlank { "jpg" }
                                val entryName = "photos/${stCode}_OBS${obs.id}_${idx + 1}.$ext"
                                relNames.add(entryName)
                                if (addedPaths.add(entryName)) {
                                    zos.putNextEntry(java.util.zip.ZipEntry(entryName))
                                    f.inputStream().use { it.copyTo(zos) }
                                    zos.closeEntry()
                                    photosBundledCount++
                                }
                            }
                        }
                        if (relNames.isNotEmpty()) obsPhotoNameMap[obs.id] = relNames
                    }
                    samples.forEach { smp ->
                        val path = smp.photoPath?.trim()
                        if (!path.isNullOrBlank()) {
                            val f = java.io.File(path)
                            if (f.exists() && f.isFile) {
                                val ext = f.extension.ifBlank { "jpg" }
                                val entryName = "photos/${smp.sampleCodeId}_SMP${smp.id}.$ext"
                                samplePhotoNameMap[smp.id] = entryName
                                if (addedPaths.add(entryName)) {
                                    zos.putNextEntry(java.util.zip.ZipEntry(entryName))
                                    f.inputStream().use { it.copyTo(zos) }
                                    zos.closeEntry()
                                    photosBundledCount++
                                }
                            }
                        }
                    }

                    // 2. GeoJSON (Stations + Contacts + Tracks with relative Photo Links)
                    val geoFeatures = mutableListOf<String>()
                    stations.forEach { s ->
                        val obsList = observations.filter { it.stationId == s.id }
                        val lithology = obsList.firstOrNull { !it.lithologyType.isNullOrEmpty() }?.lithologyType ?: "Unspecified"
                        val strike = obsList.firstOrNull { it.strike != null }?.strike
                        val dip = obsList.firstOrNull { it.dip != null }?.dip
                        val dipDir = obsList.firstOrNull { it.dipDirection != null }?.dipDirection
                        val photoListStr = obsList.flatMap { obsPhotoNameMap[it.id].orEmpty() }.joinToString(";")
                        geoFeatures.add(
                            """    {
      "type": "Feature",
      "geometry": { "type": "Point", "coordinates": [${s.longitude}, ${s.latitude}, ${s.elevation}] },
      "properties": {
        "FEATURE_TYPE": "STATION",
        "STATION_ID": ${s.id},
        "STATION_CODE": "${escapeJson(s.stationCode)}",
        "PREFIX": "${escapeJson(s.prefix)}",
        "ELEVATION_M": ${s.elevation},
        "UTM_EASTING": ${s.utmEasting},
        "UTM_NORTHING": ${s.utmNorthing},
        "UTM_ZONE": "${escapeJson(s.utmZone)}",
        "LITHOLOGY": "${escapeJson(lithology)}",
        "STRIKE": ${strike ?: "null"},
        "DIP": ${dip ?: "null"},
        "DIP_DIRECTION": ${dipDir ?: "null"},
        "PHOTO_FILES": "${escapeJson(photoListStr)}"
      }
    }"""
                        )
                    }
                    contactEntities.forEach { c ->
                        val pts = deserializeContactPoints(c.pointsJson, projectId, stationMap)
                        if (pts.size >= 2) {
                            val coords = pts.joinToString(", ") { "[${it.longitude}, ${it.latitude}]" }
                            geoFeatures.add(
                                """    {
      "type": "Feature",
      "geometry": { "type": "LineString", "coordinates": [$coords] },
      "properties": {
        "FEATURE_TYPE": "GEOLOGICAL_CONTACT",
        "NAME": "${escapeJson(c.name)}",
        "BOUNDARY_TYPE": "${escapeJson(c.type)}",
        "COLOR": "${escapeJson(c.colorHex)}"
      }
    }"""
                            )
                        }
                    }
                    tracks.forEach { t ->
                        val pts = parseTrackCoordsForExport(t.pointsJson)
                        if (pts.size >= 2) {
                            val coords = pts.joinToString(", ") { "[${it.second}, ${it.first}]" }
                            geoFeatures.add(
                                """    {
      "type": "Feature",
      "geometry": { "type": "LineString", "coordinates": [$coords] },
      "properties": {
        "FEATURE_TYPE": "GPS_TRACK",
        "NAME": "${escapeJson(t.name)}",
        "LENGTH_M": ${t.lengthMeters},
        "DURATION_S": ${t.durationSeconds},
        "COLOR": "${escapeJson(t.colorHex)}"
      }
    }"""
                            )
                        }
                    }
                    val geoJsonStr = "{\n  \"type\": \"FeatureCollection\",\n  \"name\": \"${escapeJson(project?.name ?: "GeoField")}\",\n  \"crs\": { \"type\": \"name\", \"properties\": { \"name\": \"urn:ogc:def:crs:OGC:1.3:CRS84\" } },\n  \"features\": [\n${geoFeatures.joinToString(",\n")}\n  ]\n}"
                    zos.putNextEntry(java.util.zip.ZipEntry("gis/project_features.geojson"))
                    zos.write(geoJsonStr.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    // 3. KML Map
                    val kml = StringBuilder()
                    kml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n<Document>\n")
                    stations.forEach { s ->
                        kml.append("<Placemark><name>${escapeXml(s.stationCode)}</name><description>${escapeXml("Elev: ${s.elevation}m | Zone: ${s.utmZone}")}</description><Point><coordinates>${s.longitude},${s.latitude},${s.elevation}</coordinates></Point></Placemark>\n")
                    }
                    contactEntities.forEach { c ->
                        val pts = deserializeContactPoints(c.pointsJson, projectId, stationMap)
                        if (pts.size >= 2) {
                            val coords = pts.joinToString(" ") { "${it.longitude},${it.latitude},0" }
                            kml.append("<Placemark><name>${escapeXml(c.name)}</name><description>${escapeXml(c.type)}</description><LineString><tessellate>1</tessellate><coordinates>$coords</coordinates></LineString></Placemark>\n")
                        }
                    }
                    kml.append("</Document>\n</kml>")
                    zos.putNextEntry(java.util.zip.ZipEntry("gis/project_map.kml"))
                    zos.write(kml.toString().toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    // 4. Linked Tabular CSVs (Stations, Observations, Samples, Boreholes, Picklists)
                    val stCsv = StringBuilder("STATION_ID,STATION_CODE,PREFIX,LATITUDE,LONGITUDE,ELEVATION_M,ACCURACY_M,UTM_EASTING,UTM_NORTHING,UTM_ZONE,PHOTO_FILES\n")
                    stations.forEach { s ->
                        val photos = observations.filter { it.stationId == s.id }.flatMap { obsPhotoNameMap[it.id].orEmpty() }.joinToString(";")
                        stCsv.append("${s.id},${csvEscape(s.stationCode)},${csvEscape(s.prefix)},${s.latitude},${s.longitude},${s.elevation},${s.accuracy},${s.utmEasting},${s.utmNorthing},${csvEscape(s.utmZone)},${csvEscape(photos)}\n")
                    }
                    zos.putNextEntry(java.util.zip.ZipEntry("tables/stations.csv"))
                    zos.write(stCsv.toString().toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    val obsCsv = StringBuilder("OBS_ID,STATION_ID,STATION_CODE,OBS_TYPE,LITHOLOGY,TEXTURE,COLOR,ALTERATION,INTENSITY,STRIKE,DIP,DIP_DIRECTION,STRUCTURE_TYPE,FAULT_TYPE,NOTES,PHOTO_FILES\n")
                    observations.forEach { o ->
                        val stCode = stationMap[o.stationId]?.stationCode ?: ""
                        val photos = obsPhotoNameMap[o.id].orEmpty().joinToString(";")
                        obsCsv.append("${o.id},${o.stationId},${csvEscape(stCode)},${csvEscape(o.observationType)},${csvEscape(o.lithologyType)},${csvEscape(o.texture)},${csvEscape(o.color)},${csvEscape(o.alterationType ?: o.lithologyAlteration)},${csvEscape(o.intensity)},${o.strike ?: ""},${o.dip ?: ""},${o.dipDirection ?: ""},${csvEscape(o.structureType)},${csvEscape(o.faultType)},${csvEscape(o.notes)},${csvEscape(photos)}\n")
                    }
                    zos.putNextEntry(java.util.zip.ZipEntry("tables/structural_observations.csv"))
                    zos.write(obsCsv.toString().toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    val smpCsv = StringBuilder("SAMPLE_ID,OBS_ID,STATION_CODE,SAMPLE_CODE,SAMPLE_TYPE,DESCRIPTION,PHOTO_FILE\n")
                    val obsMap = observations.associateBy { it.id }
                    samples.forEach { smp ->
                        val stId = obsMap[smp.observationId]?.stationId
                        val stCode = stId?.let { stationMap[it]?.stationCode } ?: ""
                        smpCsv.append("${smp.id},${smp.observationId},${csvEscape(stCode)},${csvEscape(smp.sampleCodeId)},${csvEscape(smp.sampleType)},${csvEscape(smp.description)},${csvEscape(samplePhotoNameMap[smp.id] ?: "")}\n")
                    }
                    zos.putNextEntry(java.util.zip.ZipEntry("tables/samples.csv"))
                    zos.write(smpCsv.toString().toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    val bhCsv = StringBuilder("BOREHOLE_ID,BOREHOLE_CODE,LATITUDE,LONGITUDE,ELEVATION_M,AZIMUTH,DIP,PLANNED_DEPTH_M\n")
                    boreholes.forEach { b ->
                        bhCsv.append("${b.id},${csvEscape(b.boreholeCode)},${b.latitude},${b.longitude},${b.elevation},${b.azimuth},${b.dip},${b.plannedDepth}\n")
                    }
                    zos.putNextEntry(java.util.zip.ZipEntry("tables/boreholes.csv"))
                    zos.write(bhCsv.toString().toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    val pickCsv = StringBuilder("ID,CATEGORY,LABEL,UNIT_CODE,COLOR_HEX\n")
                    picklists.forEach { p ->
                        pickCsv.append("${p.id},${csvEscape(p.category)},${csvEscape(p.label)},${csvEscape(p.code)},${csvEscape(p.colorHex)}\n")
                    }
                    zos.putNextEntry(java.util.zip.ZipEntry("tables/project_picklists.csv"))
                    zos.write(pickCsv.toString().toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    val soilSamples = repository.getSoilGridSamplesForProjectSync(projectId)
                    if (soilSamples.isNotEmpty()) {
                        val soilCsv = StringBuilder("GRID_NAME,SAMPLE_CODE,ROW,COL,STATUS,HORIZON,LATITUDE,LONGITUDE,ELEVATION_M,UTM_ZONE,UTM_EASTING,UTM_NORTHING,WEIGHT_KG,AU_PPM,CU_PPM,NOTES\n")
                        soilSamples.forEach { ss ->
                            soilCsv.append(
                                "${csvEscape(ss.gridName)},${csvEscape(ss.sampleCode)},${csvEscape(ss.rowLabel)},${ss.colIndex}," +
                                    "${csvEscape(ss.status)},${csvEscape(ss.horizon)},${ss.latitude},${ss.longitude},${ss.elevation}," +
                                    "${csvEscape(ss.utmZone)},${ss.utmEasting},${ss.utmNorthing},${ss.weightKg}," +
                                    "${ss.assayAuPpm ?: ""},${ss.assayCuPpm ?: ""},${csvEscape(ss.notes)}\n"
                            )
                        }
                        zos.putNextEntry(java.util.zip.ZipEntry("tables/soil_grid_samples.csv"))
                        zos.write(soilCsv.toString().toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }

                    // 5. README for QGIS / ArcGIS Office Import
                    val readme = """
                        GEOFIELD PRO - FIELD-TO-OFFICE GIS PACKAGE
                        Project: ${project?.name ?: "Project $projectId"}
                        Date: ${project?.date ?: ""}
                        Exported: $dateStamp

                        CONTENTS:
                        - gis/project_features.geojson : All Stations (Point), Geological Contacts (LineString), and Tracks (LineString). Open directly in QGIS / ArcGIS Pro.
                        - gis/project_map.kml          : Google Earth & GIS compatible KML layers.
                        - tables/stations.csv          : Relational station master table (join on STATION_ID / STATION_CODE).
                        - tables/structural_observations.csv : Linked structural dips, strikes, lithologies, alterations, and notes.
                        - tables/samples.csv           : Physical specimen log linked to OBS_ID and STATION_CODE.
                        - tables/boreholes.csv         : Drillhole collars.
                        - tables/project_picklists.csv : Controlled project vocabulary & unit color scheme.
                        - photos/                      : Geotagged & annotated outcrop/sample photos referenced via PHOTO_FILES column ($photosBundledCount files).

                        Summary: ${stations.size} stations, ${observations.size} observations, ${contactEntities.size} contacts, ${samples.size} samples, $photosBundledCount bundled photos.
                    """.trimIndent()
                    zos.putNextEntry(java.util.zip.ZipEntry("README_QGIS_IMPORT.txt"))
                    zos.write(readme.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }

                withContext(Dispatchers.Main) {
                    val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", zipFile)
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    android.widget.Toast.makeText(
                        context,
                        "ZIP Package ready: ${stations.size} stn, ${observations.size} obs, $photosBundledCount photos",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                    try {
                        context.startActivity(android.content.Intent.createChooser(intent, "Share Field-to-Office ZIP"))
                    } catch (_: android.content.ActivityNotFoundException) {
                        android.widget.Toast.makeText(context, "No app available to share ZIP package", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "ZIP Export error: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun parseTrackCoordsForExport(pointsJson: String): List<Pair<Double, Double>> {
        val parsed = parsePointsJson(pointsJson)
        if (parsed.isNotEmpty()) {
            return parsed.map { it.lat to it.lon }
        }
        val out = mutableListOf<Pair<Double, Double>>()
        try {
            val arr = org.json.JSONArray(pointsJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val lat = obj.optDouble("lat", Double.NaN)
                val lon = obj.optDouble("lon", Double.NaN)
                if (!lat.isNaN() && !lon.isNaN()) out.add(lat to lon)
            }
        } catch (_: Exception) {}
        return out
    }

    private fun csvEscape(value: String?): String {
        val raw = (value ?: "").replace("\"", "\"\"")
        return "\"$raw\""
    }

    private fun escapeJson(value: String?): String {
        return (value ?: "")
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
    }

    private fun escapeXml(value: String?): String {
        return (value ?: "")
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    fun exportGeoJson(context: Context, projectId: Int) {
        viewModelScope.launch {
            val project = dao.getProjectById(projectId).firstOrNull()
            val stations = dao.getStationsForProjectSync(projectId)
            val observations = dao.getObservationsForProjectSync(projectId)
            val contactEntities = repository.getContactsForProjectSync(projectId)
            val stationMap = stations.associateBy { it.id }
            
            val geoJson = StringBuilder()
            geoJson.append("{\n")
            geoJson.append("  \"type\": \"FeatureCollection\",\n")
            geoJson.append("  \"name\": \"${escapeJson(project?.name ?: "Geological_Project")}\",\n")
            geoJson.append("  \"crs\": { \"type\": \"name\", \"properties\": { \"name\": \"urn:ogc:def:crs:OGC:1.3:CRS84\" } },\n")
            geoJson.append("  \"features\": [\n")
            
            val features = mutableListOf<String>()
            stations.forEach { s ->
                val obs = observations.filter { it.stationId == s.id }
                val lithology = obs.firstOrNull { !it.lithologyType.isNullOrEmpty() }?.lithologyType ?: "Unspecified"
                val strike = obs.firstOrNull { it.strike != null }?.strike
                val dip = obs.firstOrNull { it.dip != null }?.dip
                val dipDir = obs.firstOrNull { it.dipDirection != null }?.dipDirection
                
                val props = StringBuilder()
                props.append("      \"properties\": {\n")
                props.append("        \"FEATURE_TYPE\": \"STATION\",\n")
                props.append("        \"STATION_CODE\": \"${escapeJson(s.stationCode)}\",\n")
                props.append("        \"PREFIX\": \"${escapeJson(s.prefix)}\",\n")
                props.append("        \"ELEVATION\": ${s.elevation},\n")
                props.append("        \"UTM_EASTING\": ${s.utmEasting ?: 0.0},\n")
                props.append("        \"UTM_NORTHING\": ${s.utmNorthing ?: 0.0},\n")
                props.append("        \"UTM_ZONE\": \"${escapeJson(s.utmZone)}\",\n")
                props.append("        \"LITHOLOGY\": \"${escapeJson(lithology)}\",\n")
                props.append("        \"STRIKE\": ${strike ?: "null"},\n")
                props.append("        \"DIP\": ${dip ?: "null"},\n")
                props.append("        \"DIP_DIRECTION\": ${dipDir ?: "null"}\n")
                props.append("      }")
                
                val feat = "    {\n      \"type\": \"Feature\",\n      \"geometry\": {\n        \"type\": \"Point\",\n        \"coordinates\": [${s.longitude}, ${s.latitude}, ${s.elevation}]\n      },\n$props\n    }"
                features.add(feat)
            }
            contactEntities.forEach { contact ->
                val pts = deserializeContactPoints(contact.pointsJson, projectId, stationMap)
                if (pts.size >= 2) {
                    val coordsStr = pts.joinToString(", ") { "[${it.longitude}, ${it.latitude}]" }
                    val safeName = escapeJson(contact.name)
                    val feat = """    {
      "type": "Feature",
      "geometry": {
        "type": "LineString",
        "coordinates": [$coordsStr]
      },
      "properties": {
        "FEATURE_TYPE": "GEOLOGICAL_CONTACT",
        "NAME": "$safeName",
        "BOUNDARY_TYPE": "${escapeJson(contact.type)}",
        "COLOR": "${escapeJson(contact.colorHex)}"
      }
    }"""
                    features.add(feat)
                }
            }
            geoJson.append(features.joinToString(",\n"))
            geoJson.append("\n  ]\n}")
            
            shareTextFile(context, "project_${projectId}_gis.geojson", geoJson.toString())
        }
    }

    private suspend fun buildProjectKmlContent(projectId: Int): String {
        val stations = dao.getStationsForProjectSync(projectId)
        val contactEntities = repository.getContactsForProjectSync(projectId)
        val stationMap = stations.associateBy { it.id }
        val kml = StringBuilder()
        kml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        kml.append("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n<Document>\n")
        stations.forEach { s ->
            kml.append("<Placemark>\n<name>${escapeXml(s.stationCode)}</name>\n")
            kml.append("<description>Elevation: ${s.elevation}m</description>\n")
            kml.append("<Point>\n<coordinates>${s.longitude},${s.latitude},${s.elevation}</coordinates>\n</Point>\n</Placemark>\n")
        }
        contactEntities.forEach { contact ->
            val pts = deserializeContactPoints(contact.pointsJson, projectId, stationMap)
            if (pts.size >= 2) {
                val coordsStr = pts.joinToString(" ") { "${it.longitude},${it.latitude},0" }
                kml.append("<Placemark>\n<name>${escapeXml(contact.name)}</name>\n")
                kml.append("<description>Geological Boundary: ${escapeXml(contact.type)}</description>\n")
                kml.append("<LineString>\n<tessellate>1</tessellate>\n<coordinates>$coordsStr</coordinates>\n</LineString>\n</Placemark>\n")
            }
        }
        kml.append("</Document>\n</kml>")
        return kml.toString()
    }

    fun exportKml(context: Context, projectId: Int) {
        viewModelScope.launch {
            val kmlContent = buildProjectKmlContent(projectId)
            shareTextFile(context, "project_${projectId}_map_points.kml", kmlContent)
        }
    }

    fun exportKmz(context: Context, projectId: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val kmlContent = buildProjectKmlContent(projectId)
                val kmzFile = java.io.File(context.cacheDir, "project_${projectId}_map_points.kmz")
                java.util.zip.ZipOutputStream(java.io.BufferedOutputStream(java.io.FileOutputStream(kmzFile))).use { zos ->
                    zos.putNextEntry(java.util.zip.ZipEntry("doc.kml"))
                    zos.write(kmlContent.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
                withContext(Dispatchers.Main) {
                    val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", kmzFile)
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "application/vnd.google-earth.kmz"
                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    try {
                        context.startActivity(android.content.Intent.createChooser(intent, "Share ${kmzFile.name}"))
                    } catch (_: android.content.ActivityNotFoundException) {
                        android.widget.Toast.makeText(context, "No app available to share ${kmzFile.name}", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "KMZ export error: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun exportProjectAgs(context: Context, projectId: Int) {
        viewModelScope.launch {
            val project = dao.getProjectById(projectId).firstOrNull()
            val stations = dao.getStationsForProjectSync(projectId)
            val boreholes = dao.getBoreholesForProjectSync(projectId)
            
            val ags = StringBuilder()
            ags.append("\"GROUP\",\"PROJ\"\n")
            ags.append("\"HEADING\",\"PROJ_ID\",\"PROJ_NAME\",\"PROJ_LOC\",\"PROJ_CLNT\"\n")
            ags.append("\"DATA\",\"P${projectId}\",\"${project?.name ?: "GeoField Project"}\",\"Field Location\",\"Geological Survey\"\n\n")
            
            ags.append("\"GROUP\",\"LOCA\"\n")
            ags.append("\"HEADING\",\"LOCA_ID\",\"LOCA_TYPE\",\"LOCA_NORT\",\"LOCA_EAST\",\"LOCA_GL\",\"LOCA_FDEP\"\n")
            stations.forEach { s ->
                ags.append("\"DATA\",\"${s.stationCode}\",\"EXPOSURE\",\"${s.utmNorthing ?: s.latitude}\",\"${s.utmEasting ?: s.longitude}\",\"${s.elevation}\",\"0.00\"\n")
            }
            boreholes.forEach { b ->
                ags.append("\"DATA\",\"${b.boreholeCode}\",\"BH\",\"${b.latitude}\",\"${b.longitude}\",\"${b.elevation}\",\"${b.plannedDepth}\"\n")
            }
            
            shareTextFile(context, "project_${projectId}_ags4.ags", ags.toString())
        }
    }

    fun exportProjectSurpacCsv(context: Context, projectId: Int) {
        viewModelScope.launch {
            val boreholes = dao.getBoreholesForProjectSync(projectId)
            val stations = dao.getStationsForProjectSync(projectId)
            val observations = dao.getObservationsForProjectSync(projectId)
            
            val csv = StringBuilder()
            csv.append("=== LEAPFROG / SURPAC / DATAMINE 3D MINING EXPORT ===\n\n")
            
            // COLLAR TABLE
            csv.append("--- COLLAR TABLE (collar.csv) ---\n")
            csv.append("HOLE_ID,X_UTM,Y_UTM,Z_ELEV,MAX_DEPTH,AZIMUTH,DIP\n")
            boreholes.forEach { b ->
                csv.append("${b.boreholeCode},${b.longitude},${b.latitude},${b.elevation},${b.plannedDepth},${b.azimuth},${b.dip}\n")
            }
            if (boreholes.isEmpty()) {
                stations.forEach { s ->
                    csv.append("${s.stationCode},${s.utmEasting ?: s.longitude},${s.utmNorthing ?: s.latitude},${s.elevation},0.0,0,90\n")
                }
            }
            
            // SURVEY TABLE
            csv.append("\n--- SURVEY TABLE (survey.csv) ---\n")
            csv.append("HOLE_ID,DEPTH,DIP,AZIMUTH\n")
            boreholes.forEach { b ->
                csv.append("${b.boreholeCode},0.0,${b.dip},${b.azimuth}\n")
                csv.append("${b.boreholeCode},${b.plannedDepth},${b.dip},${b.azimuth}\n")
            }
            
            // STRUCTURAL ORIENTATION TABLE
            csv.append("\n--- STRUCTURAL ORIENTATIONS (structural.csv) ---\n")
            csv.append("POINT_ID,X_EAST,Y_NORTH,Z_ELEV,STRIKE,DIP,DIP_DIRECTION,FEATURE_TYPE\n")
            stations.forEach { s ->
                val obsList = observations.filter { it.stationId == s.id }
                obsList.forEach { o ->
                    if (o.strike != null || o.dip != null) {
                        csv.append("${s.stationCode},${s.utmEasting ?: s.longitude},${s.utmNorthing ?: s.latitude},${s.elevation},${o.strike ?: 0},${o.dip ?: 0},${o.dipDirection ?: 0},${o.observationType}\n")
                    }
                }
            }
            
            shareTextFile(context, "project_${projectId}_leapfrog_surpac_3d.csv", csv.toString())
        }
    }

    fun exportBoreholesCsv(context: Context, projectId: Int) {
        viewModelScope.launch {
            val boreholes = dao.getBoreholesForProjectSync(projectId)
            val csvBuilder = StringBuilder()
            csvBuilder.append("ID,BoreholeCode,Latitude,Longitude,Elevation,Azimuth,Dip,PlannedDepth\n")
            boreholes.forEach { b ->
                csvBuilder.append("${b.id},${b.boreholeCode},${b.latitude},${b.longitude},${b.elevation},${b.azimuth},${b.dip},${b.plannedDepth}\n")
            }
            shareTextFile(context, "boreholes_project_${projectId}.csv", csvBuilder.toString())
        }
    }

    fun exportBoreholeDailyReportsCsv(context: Context, boreholeId: Int, boreholeCode: String) {
        viewModelScope.launch {
            val reports = dao.getDailyReportsForBoreholeSync(boreholeId)
            val csvBuilder = StringBuilder()
            csvBuilder.append("ID,ReportDate,Shift,ProgressMeters,StoppagesHours,Geologist,Problems\n")
            reports.forEach { r ->
                csvBuilder.append("${r.id},${r.reportDate},${r.shift},${r.progressMeters},${r.stoppagesHours},${r.shiftGeologist},${r.problemsRemarks}\n")
            }
            shareTextFile(context, "borehole_${boreholeCode}_daily_reports.csv", csvBuilder.toString())
        }
    }

    fun exportBoreholeLogsCsv(context: Context, boreholeId: Int, boreholeCode: String) {
        viewModelScope.launch {
            val runs = dao.getCoreRunsForBoreholeSync(boreholeId)
            val csvBuilder = StringBuilder()
            csvBuilder.append("ID,RunNumber,DepthFrom,DepthTo,RecoveryPercent,RqdPercent,Lithology,Mineralization,Alteration,Fractures,UCS_MPa\n")
            runs.forEach { c ->
                csvBuilder.append("${c.id},${c.runNumber},${c.depthFrom},${c.depthTo},${c.recoveryPercent},${c.rqdPercent},${c.lithology},${c.mineralization},${c.alteration},${c.fractureFrequency},${c.ucsMpa}\n")
            }
            shareTextFile(context, "borehole_${boreholeCode}_core_runs.csv", csvBuilder.toString())
        }
    }

    fun saveCompassLog(
        azimuth: Float,
        dipAngle: Float,
        dipDirection: Float,
        strikeRHR: Float,
        structureType: String,
        formation: String,
        declination: Float,
        notes: String = "",
        stationId: Int? = null,
        stationCode: String? = null,
        onSaved: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            repository.insertCompassLog(
                CompassLogEntity(
                    projectId = _activeProject.value?.id,
                    stationId = stationId,
                    stationCode = stationCode,
                    azimuth = azimuth,
                    dipAngle = dipAngle,
                    dipDirection = dipDirection,
                    strikeRHR = strikeRHR,
                    structureType = structureType,
                    formation = formation.ifBlank { "Unspecified" },
                    declination = declination,
                    notes = notes.trim()
                )
            )
            onSaved?.invoke()
        }
    }

    fun saveCompassReadingAsObservation(
        station: Station,
        azimuth: Float,
        dipAngle: Float,
        dipDirection: Float,
        strikeRHR: Float,
        structureType: String,
        formation: String,
        declination: Float,
        notes: String = "",
        onSaved: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            val obsType = when {
                structureType.contains("Fault", ignoreCase = true) -> "Fault"
                structureType.contains("Joint", ignoreCase = true) -> "Joint"
                structureType.contains("Vein", ignoreCase = true) -> "Vein"
                else -> "Structure"
            }
            val strikeInt = Math.round(strikeRHR).let { ((it % 360) + 360) % 360 }
            val dipInt = Math.round(dipAngle).coerceIn(0, 90)
            val dipDirInt = Math.round(dipDirection).let { ((it % 360) + 360) % 360 }
            val combinedNotes = buildString {
                if (formation.isNotBlank()) append("Unit: $formation")
                append(" | Logged via Field Compass (Decl: ${String.format(java.util.Locale.US, "%.1f", declination)}°)")
                if (notes.isNotBlank()) append(" | ${notes.trim()}")
            }
            val obs = Observation(
                stationId = station.id,
                observationType = obsType,
                notes = combinedNotes,
                latitude = station.latitude,
                longitude = station.longitude,
                elevation = station.elevation,
                accuracy = station.accuracy,
                strike = strikeInt,
                dip = dipInt,
                dipDirection = dipDirInt,
                faultType = if (obsType == "Fault") structureType else null,
                jointType = if (obsType == "Joint") structureType else null,
                veinType = if (obsType == "Vein") structureType else null,
                structureType = if (obsType == "Structure") structureType else null
            )
            repository.insertObservation(obs)
            repository.insertCompassLog(
                CompassLogEntity(
                    projectId = station.projectId,
                    stationId = station.id,
                    stationCode = station.stationCode,
                    azimuth = azimuth,
                    dipAngle = dipAngle,
                    dipDirection = dipDirection,
                    strikeRHR = strikeRHR,
                    structureType = structureType,
                    formation = formation.ifBlank { "Unspecified" },
                    declination = declination,
                    notes = notes.trim()
                )
            )
            if (_activeStation.value?.id == station.id) {
                loadStation(station.id)
            }
            onSaved?.invoke()
        }
    }

    fun deleteCompassLog(id: Int) {
        viewModelScope.launch {
            repository.deleteCompassLogById(id)
        }
    }

    fun clearCompassLogs() {
        viewModelScope.launch {
            repository.clearCompassLogs()
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeBoreholeJob?.cancel()
        stopLocationTracking()
    }
}

// --- VIEWMODEL FACTORY PROVIDER ---
class GeologyViewModelFactory(
    private val application: Application,
    private val dao: GeologyDao,
    private val repository: GeologyRepository = (application as GeologyApplication).repository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GeologyViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return GeologyViewModel(application, dao, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class Exception")
    }
}

class GpsKalmanFilter {
    private var lastTime: Long = 0L
    private var lat: Double = 0.0
    private var lon: Double = 0.0
    private var variance: Double = -1.0 // negative means uninitialized

    fun process(newLat: Double, newLon: Double, accuracy: Double, timeMs: Long): Pair<Double, Double> {
        if (variance < 0.0) {
            // Initialize
            lastTime = timeMs
            lat = newLat
            lon = newLon
            variance = accuracy * accuracy
            return Pair(lat, lon)
        }

        val duration = timeMs - lastTime
        if (duration > 0) {
            // Process noise variance growth: 3.0 m/s^2 walking variance growth rate
            variance += duration * 0.003 * 0.003
            lastTime = timeMs
        }

        // Kalman gain
        val k = variance / (variance + accuracy * accuracy)

        // Update state
        lat += k * (newLat - lat)
        lon += k * (newLon - lon)

        // Update variance
        variance = (1.0 - k) * variance

        return Pair(lat, lon)
    }

    fun reset() {
        variance = -1.0
    }
}
