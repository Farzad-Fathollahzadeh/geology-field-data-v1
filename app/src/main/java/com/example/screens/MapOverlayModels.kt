package com.example

import kotlin.math.*

data class MapBoreholeOverlay(
    val id: Int,
    val code: String,
    val lat: Double,
    val lon: Double,
    val elevation: Double,
    val azimuth: Double,
    val dip: Double,
    val plannedDepth: Double,
    val loggedMeters: Double,
    val avgRecovery: Double?,
    val avgRqd: Double?,
    val primaryLithology: String,
    val mineralization: String
)

data class MapSampleOverlay(
    val id: Int,
    val code: String,
    val lat: Double,
    val lon: Double,
    val sampleType: String,
    val assayStatus: String,
    val weightKg: Double?,
    val storageLocation: String,
    val stationCode: String,
    val fromStationFallback: Boolean
)

data class MapCompassOverlay(
    val id: Int,
    val stationId: Int?,
    val stationCode: String,
    val lat: Double,
    val lon: Double,
    val strike: Float,
    val dip: Float,
    val dipDir: Float,
    val structureType: String,
    val formation: String,
    val notes: String
)

data class MapRockMechOverlay(
    val id: Int,
    val locationName: String,
    val lat: Double,
    val lon: Double,
    val evaluationType: String,
    val rmrScore: Double,
    val rmrClass: String,
    val gsi: Double,
    val mrmrScore: Double,
    val rmiValue: Double
)

fun MapBoreholeOverlay.traceEndLatLon(): Pair<Double, Double> {
    val horizMeters = (plannedDepth.coerceAtLeast(10.0)) * cos(Math.toRadians(abs(dip).coerceIn(0.0, 90.0)))
    val azRad = Math.toRadians(azimuth)
    val dNorth = horizMeters * cos(azRad)
    val dEast = horizMeters * sin(azRad)
    val endLat = lat + dNorth / 111320.0
    val cosLat = cos(Math.toRadians(lat)).coerceAtLeast(0.05)
    val endLon = lon + dEast / (111320.0 * cosLat)
    return endLat to endLon
}

fun buildMapBoreholeOverlays(
    boreholes: List<Borehole>,
    coreRuns: List<BoreholeCoreRun>
): List<MapBoreholeOverlay> {
    val runsByBh = coreRuns.groupBy { it.boreholeId }
    return boreholes.filter { it.latitude.isFinite() && it.longitude.isFinite() && (it.latitude != 0.0 || it.longitude != 0.0) }
        .map { bh ->
            val runs = runsByBh[bh.id].orEmpty()
            val logged = runs.maxOfOrNull { it.depthTo } ?: 0.0
            val avgRec = runs.map { it.recoveryPercent }.takeIf { it.isNotEmpty() }?.average()
            val avgRqd = runs.map { it.rqdPercent }.takeIf { it.isNotEmpty() }?.average()
            val domLith = runs.map { it.lithology.trim() }.filter { it.isNotEmpty() }
                .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: ""
            val domMin = runs.map { it.mineralization.trim() }.filter { it.isNotEmpty() && !it.equals("None", true) }
                .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: ""
            MapBoreholeOverlay(
                id = bh.id,
                code = bh.boreholeCode,
                lat = bh.latitude,
                lon = bh.longitude,
                elevation = bh.elevation,
                azimuth = bh.azimuth,
                dip = bh.dip,
                plannedDepth = bh.plannedDepth,
                loggedMeters = logged,
                avgRecovery = avgRec,
                avgRqd = avgRqd,
                primaryLithology = domLith,
                mineralization = domMin
            )
        }
}

fun buildMapSampleOverlays(
    samples: List<Sample>,
    observations: List<Observation>,
    stations: List<Station>
): List<MapSampleOverlay> {
    val obsMap = observations.associateBy { it.id }
    val stMap = stations.associateBy { it.id }
    val projectStationIds = stMap.keys
    return samples.mapNotNull { s ->
        val parentObs = obsMap[s.observationId]
        val parentStation = parentObs?.stationId?.let { stMap[it] }
        val hasOwnCoords = s.latitude.isFinite() && s.longitude.isFinite() &&
            (abs(s.latitude) > 0.0001 || abs(s.longitude) > 0.0001)
        val belongsToProject = parentStation != null || (s.observationId == 0 && hasOwnCoords) ||
            (parentObs != null && parentObs.stationId in projectStationIds)
        if (!belongsToProject && stations.isNotEmpty()) return@mapNotNull null

        val resolvedLat: Double
        val resolvedLon: Double
        val fallback: Boolean
        if (hasOwnCoords) {
            resolvedLat = s.latitude
            resolvedLon = s.longitude
            fallback = false
        } else if (parentStation != null && parentStation.latitude.isFinite() && parentStation.longitude.isFinite()) {
            resolvedLat = parentStation.latitude
            resolvedLon = parentStation.longitude
            fallback = true
        } else {
            return@mapNotNull null
        }

        MapSampleOverlay(
            id = s.id,
            code = s.sampleCodeId,
            lat = resolvedLat,
            lon = resolvedLon,
            sampleType = s.sampleType,
            assayStatus = s.assayStatus ?: "Pending",
            weightKg = s.weightKg,
            storageLocation = s.storageLocation ?: "",
            stationCode = parentStation?.stationCode ?: "",
            fromStationFallback = fallback
        )
    }
}

fun buildMapCompassOverlays(
    compassLogs: List<CompassLogEntity>,
    stations: List<Station>,
    projectId: Int?
): List<MapCompassOverlay> {
    val stById = stations.associateBy { it.id }
    val stByCode = stations.associateBy { it.stationCode.trim().lowercase() }
    return compassLogs.mapNotNull { log ->
        if (projectId != null && log.projectId != null && log.projectId != projectId) return@mapNotNull null
        val matched = log.stationId?.let { stById[it] }
            ?: log.stationCode?.trim()?.lowercase()?.let { stByCode[it] }
            ?: return@mapNotNull null
        if (!matched.latitude.isFinite() || !matched.longitude.isFinite()) return@mapNotNull null
        MapCompassOverlay(
            id = log.id,
            stationId = matched.id,
            stationCode = matched.stationCode,
            lat = matched.latitude,
            lon = matched.longitude,
            strike = log.strikeRHR,
            dip = log.dipAngle,
            dipDir = log.dipDirection,
            structureType = log.structureType,
            formation = log.formation,
            notes = log.notes
        )
    }
}

fun buildMapRockMechOverlays(
    evaluations: List<RockMechanicsEvaluation>,
    stations: List<Station>,
    boreholes: List<Borehole>
): List<MapRockMechOverlay> {
    val stByCode = stations.associateBy { it.stationCode.trim().lowercase() }
    val bhByCode = boreholes.associateBy { it.boreholeCode.trim().lowercase() }
    return evaluations.mapNotNull { ev ->
        val key = ev.locationName.trim().lowercase()
        if (key.isEmpty()) return@mapNotNull null
        val matchedLatLon: Pair<Double, Double> =
            stByCode[key]?.let { it.latitude to it.longitude }
                ?: bhByCode[key]?.let { it.latitude to it.longitude }
                ?: stations.firstOrNull { key.contains(it.stationCode.trim().lowercase()) && it.stationCode.length >= 2 }
                    ?.let { it.latitude to it.longitude }
                ?: boreholes.firstOrNull { key.contains(it.boreholeCode.trim().lowercase()) && it.boreholeCode.length >= 2 }
                    ?.let { it.latitude to it.longitude }
                ?: return@mapNotNull null
        if (!matchedLatLon.first.isFinite() || !matchedLatLon.second.isFinite()) return@mapNotNull null
        MapRockMechOverlay(
            id = ev.id,
            locationName = ev.locationName,
            lat = matchedLatLon.first,
            lon = matchedLatLon.second,
            evaluationType = ev.evaluationType,
            rmrScore = ev.rmrScore,
            rmrClass = ev.rmrClass,
            gsi = ev.hbGsi,
            mrmrScore = ev.mrmrScore,
            rmiValue = ev.rmiValue
        )
    }
}
