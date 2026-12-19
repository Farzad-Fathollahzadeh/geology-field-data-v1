package com.example

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Commodity Exploration Modes inspired by systematic mineral exploration workflows.
 * Shapes pathfinder matching, alteration targeting, and target prioritization weights.
 */
enum class CommodityMode(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val accentColorHex: String,
    val depositSummary: String,
    val pathfinders: List<String>,
    val targetAlterations: List<String>,
    val hostKeywords: List<String>
) {
    GENERAL(
        id = "GENERAL",
        displayName = "General Field Mapping",
        shortLabel = "General",
        accentColorHex = "#0D47A1",
        depositSummary = "Balanced multi-purpose structural, lithological, and mineralization weighting.",
        pathfinders = listOf("Pyrite", "Quartz", "Chalcopyrite", "Magnetite", "Hematite"),
        targetAlterations = listOf("Silicification", "Argillic", "Phyllic", "Potassic", "Skarn"),
        hostKeywords = listOf("Porphyry", "Granodiorite", "Andesite", "Limestone", "Schist")
    ),
    GOLD_EPITHERMAL(
        id = "GOLD_EPITHERMAL",
        displayName = "Gold (Epithermal / Orogenic)",
        shortLabel = "Au Gold",
        accentColorHex = "#D97706",
        depositSummary = "Prioritizes quartz-sulfide veining, arsenopyrite/stibnite pathfinders, shear faults & silicification.",
        pathfinders = listOf("Gold", "Arsenopyrite", "Stibnite", "Pyrite", "Quartz", "Barite", "Cinnabar", "Realgar"),
        targetAlterations = listOf("Silicification", "Argillic", "Phyllic", "Sericitization", "Carbonatization"),
        hostKeywords = listOf("Vein", "Breccia", "Andesite", "Rhyolite", "Schist", "Shear")
    ),
    PORPHYRY_COPPER(
        id = "PORPHYRY_COPPER",
        displayName = "Copper Porphyry (Cu-Au-Mo)",
        shortLabel = "Cu Porphyry",
        accentColorHex = "#0284C7",
        depositSummary = "Prioritizes potassic/phyllic zonation, stockwork B-veins, chalcopyrite/bornite/molybdenite & oxide caps.",
        pathfinders = listOf("Chalcopyrite", "Bornite", "Molybdenite", "Malachite", "Azurite", "Chalcocite", "Pyrite"),
        targetAlterations = listOf("Potassic", "Phyllic", "QSP", "Propylitic", "Argillic"),
        hostKeywords = listOf("Porphyry", "Monzonite", "Granodiorite", "Stockwork", "Dacite")
    ),
    IRON_SKARN(
        id = "IRON_SKARN",
        displayName = "Iron Skarn & IOCG",
        shortLabel = "Fe Skarn",
        accentColorHex = "#DC2626",
        depositSummary = "Prioritizes carbonate-intrusion contacts, magnetite/hematite/specularite & calc-silicate skarn halos.",
        pathfinders = listOf("Magnetite", "Hematite", "Specularite", "Garnet", "Epidote", "Chalcopyrite", "Pyrite"),
        targetAlterations = listOf("Skarn", "Calc-Silicate", "Potassic", "Propylitic"),
        hostKeywords = listOf("Limestone", "Skarn", "Dolomite", "Marble", "Diorite", "Gabbro")
    ),
    LITHIUM_PEGMATITE(
        id = "LITHIUM_PEGMATITE",
        displayName = "Lithium & Rare-Metal Pegmatite",
        shortLabel = "Li Pegmatite",
        accentColorHex = "#7C3AED",
        depositSummary = "Prioritizes LCT pegmatite dykes, spodumene/tourmaline/cassiterite & coarse feldspar-muscovite zones.",
        pathfinders = listOf("Spodumene", "Lepidolite", "Tourmaline", "Cassiterite", "Wolframite", "Muscovite", "Orthoclase"),
        targetAlterations = listOf("Greisen", "Albitic", "Tourmalinization", "Silicification"),
        hostKeywords = listOf("Pegmatite", "Granite", "Aplite", "Leucogranite", "Schist")
    ),
    BASE_METALS_VMS(
        id = "BASE_METALS_VMS",
        displayName = "Base Metals (Pb-Zn VMS / MVT)",
        shortLabel = "Pb-Zn VMS",
        accentColorHex = "#0F766E",
        depositSummary = "Prioritizes massive sulfide lenses, galena/sphalerite/barite gossans & seafloor volcanogenic strata.",
        pathfinders = listOf("Galena", "Sphalerite", "Chalcopyrite", "Barite", "Pyrite", "Limonite", "Siderite"),
        targetAlterations = listOf("Chloritic", "Sericitic", "Silicification", "Argillic"),
        hostKeywords = listOf("Rhyolite", "Basalt", "Tuff", "Limestone", "Dolomite", "Shale")
    );

    companion object {
        fun fromId(id: String?): CommodityMode =
            entries.firstOrNull { it.id == id } ?: GENERAL
    }
}

enum class TargetTier(
    val label: String,
    val shortBadge: String,
    val colorHex: String
) {
    TIER_1_DRILL("TIER 1 • DRILL READY", "T1 DRILL", "#DC2626"),
    TIER_2_TRENCH("TIER 2 • TRENCH / DETAIL", "T2 TRENCH", "#D97706"),
    TIER_3_RECON("TIER 3 • FOLLOW-UP RECON", "T3 RECON", "#0D47A1")
}

data class TargetFactorBreakdown(
    val mineralizationPts: Int, // 0..35
    val alterationPts: Int,     // 0..25
    val structureFaultPts: Int, // 0..20
    val sampleGeochemPts: Int   // 0..20
) {
    val total: Int get() = (mineralizationPts + alterationPts + structureFaultPts + sampleGeochemPts).coerceIn(0, 100)
}

data class StationTargetRank(
    val station: Station,
    val score: Int,
    val tier: TargetTier,
    val commodityMatches: List<String>,
    val breakdown: TargetFactorBreakdown,
    val nearestFaultDistanceM: Double?,
    val observationCount: Int,
    val sampleCount: Int,
    val primaryLithology: String,
    val primaryAlteration: String,
    val reasonSummary: String
)

data class LithologyUnitStat(
    val name: String,
    val observationCount: Int,
    val coreIntervalMeters: Double,
    val percentage: Float,
    val avgDip: Double?,
    val dominantStrikeDeg: Int?,
    val topAlteration: String?
)

data class AlterationStat(
    val name: String,
    val count: Int,
    val percentage: Float,
    val strongCount: Int
)

data class LithologyAnalyticsReport(
    val totalStations: Int,
    val totalObservations: Int,
    val structuralReadings: Int,
    val sampleCount: Int,
    val boreholeCount: Int,
    val coreRunsCount: Int,
    val avgRqdPercent: Double?,
    val avgRecoveryPercent: Double?,
    val soilPlanned: Int,
    val soilCollected: Int,
    val soilSentToLab: Int,
    val soilAssayed: Int,
    val dominantStructuralStrikeDeg: Int?,
    val lithologies: List<LithologyUnitStat>,
    val alterations: List<AlterationStat>
)

data class ElevationProfileNode(
    val distanceMeters: Double,
    val elevationMeters: Double,
    val latitude: Double,
    val longitude: Double,
    val label: String = "",
    val lithology: String = ""
)

data class ProjectedProfileStation(
    val station: Station,
    val distanceAlongM: Double,
    val offsetPerpM: Double,
    val elevationMeters: Double,
    val lithology: String,
    val strike: Int?,
    val dip: Int?
)

data class ElevationProfileReport(
    val title: String,
    val subtitle: String,
    val totalDistanceMeters: Double,
    val minElevationM: Double,
    val maxElevationM: Double,
    val elevationGainM: Double,
    val elevationLossM: Double,
    val maxSlopePercent: Double,
    val nodes: List<ElevationProfileNode>,
    val projectedStations: List<ProjectedProfileStation>
)

object ExplorationIntelligence {

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dPhi = Math.toRadians(lat2 - lat1)
        val dLambda = Math.toRadians(lon2 - lon1)
        val a = sin(dPhi / 2.0) * sin(dPhi / 2.0) +
            cos(phi1) * cos(phi2) * sin(dLambda / 2.0) * sin(dLambda / 2.0)
        return r * 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
    }

    /**
     * Generates a systematic geochemical soil sampling grid anchored cleanly around (centerLat, centerLon)
     * in real metric UTM space with optional azimuth rotation.
     */
    fun generateSoilSamplingGrid(
        projectId: Int,
        gridName: String,
        samplePrefix: String,
        centerLat: Double,
        centerLon: Double,
        rows: Int,
        cols: Int,
        spacingMeters: Double,
        azimuthDeg: Double,
        defaultHorizon: String = "B-Horizon"
    ): List<SoilGridSampleEntity> {
        val safeRows = rows.coerceIn(1, 20)
        val safeCols = cols.coerceIn(1, 20)
        val safeSpacing = spacingMeters.coerceIn(10.0, 2000.0)
        val cleanName = gridName.trim().ifBlank { "SoilGrid-${safeSpacing.toInt()}m" }
        val cleanPrefix = samplePrefix.trim().uppercase().ifBlank { "SL" }

        val centerUtm = UtmConverter.convertLatLngToUtm(centerLat, centerLon)
        val rotRad = Math.toRadians(azimuthDeg)
        val halfW = (safeCols - 1) / 2.0
        val halfH = (safeRows - 1) / 2.0

        val out = ArrayList<SoilGridSampleEntity>(safeRows * safeCols)
        for (r in 0 until safeRows) {
            val rowChar = ('A' + (r % 26)).toString() + if (r >= 26) (r / 26).toString() else ""
            val localN = (halfH - r) * safeSpacing
            for (c in 0 until safeCols) {
                val localE = (c - halfW) * safeSpacing
                // Rotate grid vector clockwise from North (azimuth convention)
                val rotE = localE * cos(rotRad) + localN * sin(rotRad)
                val rotN = -localE * sin(rotRad) + localN * cos(rotRad)
                val ptE = centerUtm.easting + rotE
                val ptN = centerUtm.northing + rotN
                val geo = UtmConverter.convertUtmToLatLng(
                    easting = ptE,
                    northing = ptN,
                    zoneNumber = centerUtm.zoneNumber,
                    zoneChar = centerUtm.zoneChar
                )
                val estElev = UtmConverter.estimateElevationFromUtm(geo.latitude, geo.longitude)
                val code = "$cleanPrefix-$rowChar${String.format(java.util.Locale.US, "%02d", c + 1)}"
                out.add(
                    SoilGridSampleEntity(
                        projectId = projectId,
                        gridName = cleanName,
                        sampleCode = code,
                        rowLabel = rowChar,
                        colIndex = c + 1,
                        latitude = geo.latitude,
                        longitude = geo.longitude,
                        elevation = estElev,
                        utmEasting = ptE,
                        utmNorthing = ptN,
                        utmZone = centerUtm.zoneString,
                        status = "PLANNED",
                        horizon = defaultHorizon
                    )
                )
            }
        }
        return out
    }

    /**
     * Ranks project stations using weighted multi-evidence geological scoring tailored to the active CommodityMode.
     */
    fun computeStationTargetRanking(
        stations: List<Station>,
        observations: List<Observation>,
        samples: List<Sample>,
        contacts: List<GeologicalContact>,
        soilSamples: List<SoilGridSampleEntity>,
        commodity: CommodityMode
    ): List<StationTargetRank> {
        if (stations.isEmpty()) return emptyList()

        val obsByStation = observations.groupBy { it.stationId }
        val obsIdsToSamples = samples.groupBy { it.observationId }
        val faultPoints = contacts
            .filter { it.type.contains("FAULT", ignoreCase = true) }
            .flatMap { it.points }

        return stations.map { st ->
            val stObs = obsByStation[st.id].orEmpty()
            val stSamples = stObs.flatMap { o -> obsIdsToSamples[o.id].orEmpty() }

            val combinedBlob = buildString {
                stObs.forEach { o ->
                    append(' ').append(o.observationType)
                    append(' ').append(o.lithologyType.orEmpty())
                    append(' ').append(o.lithologyAlteration.orEmpty())
                    append(' ').append(o.lithologyMineralization.orEmpty())
                    append(' ').append(o.alterationType.orEmpty())
                    append(' ').append(o.associatedMinerals.orEmpty())
                    append(' ').append(o.veinMineralogy.orEmpty())
                    append(' ').append(o.minAssociatedMinerals.orEmpty())
                    append(' ').append(o.minStyle.orEmpty())
                    append(' ').append(o.minGradeEstimate.orEmpty())
                    append(' ').append(o.notes.orEmpty())
                }
            }.lowercase(java.util.Locale.US)

            val matchedPathfinders = commodity.pathfinders.filter {
                combinedBlob.contains(it.lowercase(java.util.Locale.US))
            }
            val matchedAlterations = commodity.targetAlterations.filter {
                combinedBlob.contains(it.lowercase(java.util.Locale.US))
            }
            val matchedHosts = commodity.hostKeywords.filter {
                combinedBlob.contains(it.lowercase(java.util.Locale.US))
            }

            // 1. Mineralization & Commodity Pathfinders (max 35)
            val hasExplicitMinObs = stObs.any {
                it.observationType.equals("Mineralization", true) ||
                    it.observationType.equals("Vein", true) ||
                    !it.minGradeEstimate.isNullOrBlank() ||
                    !it.lithologyMineralization.isNullOrBlank()
            }
            var minPts = matchedPathfinders.size * 9
            if (hasExplicitMinObs) minPts += 8
            if (stObs.any { !it.minGradeEstimate.isNullOrBlank() }) minPts += 6
            minPts = minPts.coerceIn(0, 35)

            // 2. Hydrothermal Alteration & Intensity + Host Lithology Match (max 25)
            var altPts = matchedAlterations.size * 8 + matchedHosts.size * 3
            val strongIntensity = stObs.any { it.intensity?.equals("Strong", true) == true }
            val modIntensity = stObs.any { it.intensity?.equals("Moderate", true) == true }
            if (strongIntensity) altPts += 7 else if (modIntensity) altPts += 4
            if (stObs.any { it.observationType.equals("Alteration", true) }) altPts += 3
            altPts = altPts.coerceIn(0, 25)

            // 3. Structural Control & Fault Proximity (max 20)
            val hasFaultObs = stObs.any {
                it.observationType.equals("Fault", true) ||
                    it.structureType?.contains("fault", true) == true ||
                    it.structureType?.contains("shear", true) == true
            }
            val hasStructData = stObs.any { it.strike != null && it.dip != null }
            val minFaultDistM = if (faultPoints.isNotEmpty()) {
                faultPoints.minOf { fp -> haversineMeters(st.latitude, st.longitude, fp.latitude, fp.longitude) }
            } else null

            var structPts = 0
            if (hasFaultObs) structPts += 10
            if (hasStructData) structPts += 5
            if (minFaultDistM != null) {
                structPts += when {
                    minFaultDistM <= 120.0 -> 8
                    minFaultDistM <= 300.0 -> 5
                    minFaultDistM <= 600.0 -> 2
                    else -> 0
                }
            }
            structPts = structPts.coerceIn(0, 20)

            // 4. Physical Samples & Nearby Soil Geochemistry Coverage (max 20)
            val nearbyAssayedSoil = soilSamples.filter { ss ->
                haversineMeters(st.latitude, st.longitude, ss.latitude, ss.longitude) <= 350.0
            }
            val highAssayHit = nearbyAssayedSoil.any { ss ->
                (ss.assayAuPpm ?: 0.0) >= 0.3 || (ss.assayCuPpm ?: 0.0) >= 400.0
            }
            var samplePts = stSamples.size * 7
            if (stSamples.any { it.assayStatus?.contains("Assayed", true) == true || it.assayStatus?.contains("Lab", true) == true }) {
                samplePts += 4
            }
            if (nearbyAssayedSoil.any { it.status != "PLANNED" }) samplePts += 4
            if (highAssayHit) samplePts += 7
            samplePts = samplePts.coerceIn(0, 20)

            val breakdown = TargetFactorBreakdown(
                mineralizationPts = minPts,
                alterationPts = altPts,
                structureFaultPts = structPts,
                sampleGeochemPts = samplePts
            )
            val totalScore = breakdown.total
            val tier = when {
                totalScore >= 65 -> TargetTier.TIER_1_DRILL
                totalScore >= 38 -> TargetTier.TIER_2_TRENCH
                else -> TargetTier.TIER_3_RECON
            }

            val primLith = stObs.firstNotNullOfOrNull { it.lithologyType?.takeIf(String::isNotBlank) }
                ?: stObs.firstNotNullOfOrNull { it.hostRock?.takeIf(String::isNotBlank) }
                ?: "Unspecified"
            val primAlt = stObs.firstNotNullOfOrNull { it.alterationType?.takeIf(String::isNotBlank) }
                ?: stObs.firstNotNullOfOrNull { it.lithologyAlteration?.takeIf(String::isNotBlank) }
                ?: "Unaltered / Weak"

            val combinedMatches = (matchedPathfinders + matchedAlterations).distinct()
            val reasons = buildList {
                if (matchedPathfinders.isNotEmpty()) add("Pathfinders: ${matchedPathfinders.take(3).joinToString(", ")}")
                if (matchedAlterations.isNotEmpty()) add("Alt: ${matchedAlterations.take(2).joinToString(", ")}")
                if (minFaultDistM != null && minFaultDistM <= 300.0) add("${minFaultDistM.toInt()}m to fault")
                if (stSamples.isNotEmpty()) add("${stSamples.size} rock sample(s)")
            }

            StationTargetRank(
                station = st,
                score = totalScore,
                tier = tier,
                commodityMatches = combinedMatches,
                breakdown = breakdown,
                nearestFaultDistanceM = minFaultDistM,
                observationCount = stObs.size,
                sampleCount = stSamples.size,
                primaryLithology = primLith,
                primaryAlteration = primAlt,
                reasonSummary = reasons.ifEmpty { listOf("${stObs.size} field observations logged") }.joinToString(" • ")
            )
        }.sortedByDescending { it.score }
    }

    /**
     * Aggregates lithology percentages, hydrothermal alteration footprint, strike/dip statistics,
     * borehole RQD, and geochemical soil grid campaign completion for the active project.
     */
    fun computeLithologyAnalytics(
        stations: List<Station>,
        observations: List<Observation>,
        samples: List<Sample>,
        boreholes: List<Borehole>,
        coreRuns: List<BoreholeCoreRun>,
        soilSamples: List<SoilGridSampleEntity>
    ): LithologyAnalyticsReport {
        val stationIds = stations.map { it.id }.toSet()
        val projObs = if (stationIds.isNotEmpty()) {
            observations.filter { it.stationId in stationIds }
        } else emptyList()

        val obsIds = projObs.map { it.id }.toSet()
        val projSamples = samples.filter { it.observationId in obsIds }
        val projBoreholeIds = boreholes.map { it.id }.toSet()
        val projCoreRuns = coreRuns.filter { it.boreholeId in projBoreholeIds }

        // Group lithology observations + hostRock references
        val lithMap = linkedMapOf<String, MutableList<Observation>>()
        projObs.forEach { obs ->
            val rawLith = obs.lithologyType?.trim()?.takeIf { it.isNotEmpty() }
                ?: obs.hostRock?.trim()?.takeIf { it.isNotEmpty() }
            if (rawLith != null) {
                lithMap.getOrPut(rawLith) { mutableListOf() }.add(obs)
            }
        }
        val coreIntervalByLith = mutableMapOf<String, Double>()
        projCoreRuns.forEach { run ->
            val lith = run.lithology.trim()
            if (lith.isNotEmpty()) {
                val interval = (run.depthTo - run.depthFrom).coerceAtLeast(0.0)
                coreIntervalByLith[lith] = (coreIntervalByLith[lith] ?: 0.0) + interval
                lithMap.putIfAbsent(lith, mutableListOf())
            }
        }

        // Structural readings mapped to station's primary lithology where direct obs lacks lithology
        val stationPrimaryLith = mutableMapOf<Int, String>()
        projObs.forEach { o ->
            val l = o.lithologyType?.trim()?.takeIf { it.isNotEmpty() }
                ?: o.hostRock?.trim()?.takeIf { it.isNotEmpty() }
            if (l != null && o.stationId !in stationPrimaryLith) {
                stationPrimaryLith[o.stationId] = l
            }
        }

        val totalLithWeight = (projObs.count { !it.lithologyType.isNullOrBlank() || !it.hostRock.isNullOrBlank() } + projCoreRuns.size).coerceAtLeast(1)

        val lithStats = lithMap.entries.map { (name, list) ->
            val stIdsForUnit = list.map { it.stationId }.toSet()
            val structObs = projObs.filter { o ->
                (o.strike != null || o.dip != null) &&
                    (o.lithologyType.equals(name, true) || o.hostRock.equals(name, true) || o.stationId in stIdsForUnit || stationPrimaryLith[o.stationId].equals(name, true))
            }
            val dips = structObs.mapNotNull { it.dip?.toDouble() }
            val strikes = structObs.mapNotNull { it.strike }
            val domStrike = if (strikes.isNotEmpty()) circularMeanAngleDeg(strikes) else null
            val topAlt = list.mapNotNull {
                it.lithologyAlteration?.takeIf(String::isNotBlank) ?: it.alterationType?.takeIf(String::isNotBlank)
            }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
            val coreMeters = coreIntervalByLith[name] ?: 0.0
            val coreRunCountForLith = projCoreRuns.count { it.lithology.equals(name, true) }
            val share = ((list.size + coreRunCountForLith).toFloat() / totalLithWeight.toFloat()).coerceIn(0f, 1f)
            LithologyUnitStat(
                name = name,
                observationCount = list.size,
                coreIntervalMeters = coreMeters,
                percentage = share * 100f,
                avgDip = if (dips.isNotEmpty()) dips.average() else null,
                dominantStrikeDeg = domStrike,
                topAlteration = topAlt
            )
        }.sortedByDescending { it.observationCount + if (it.coreIntervalMeters > 0) 1 else 0 }

        // Alterations aggregation
        val altRecords = mutableListOf<Pair<String, Boolean>>()
        projObs.forEach { o ->
            val a = o.alterationType?.trim()?.takeIf { it.isNotEmpty() }
                ?: o.lithologyAlteration?.trim()?.takeIf { it.isNotEmpty() }
            if (a != null) {
                altRecords.add(a to (o.intensity?.equals("Strong", true) == true))
            }
        }
        projCoreRuns.forEach { r ->
            if (r.alteration.isNotBlank()) {
                altRecords.add(r.alteration.trim() to false)
            }
        }
        val totalAlts = altRecords.size.coerceAtLeast(1)
        val altStats = altRecords.groupBy { it.first }.entries.map { (name, items) ->
            AlterationStat(
                name = name,
                count = items.size,
                percentage = (items.size.toFloat() / totalAlts.toFloat()) * 100f,
                strongCount = items.count { it.second }
            )
        }.sortedByDescending { it.count }

        val allStrikes = projObs.mapNotNull { it.strike }
        val domStrike = if (allStrikes.isNotEmpty()) circularMeanAngleDeg(allStrikes) else null

        val avgRqd = if (projCoreRuns.isNotEmpty()) projCoreRuns.map { it.rqdPercent }.average() else null
        val avgRec = if (projCoreRuns.isNotEmpty()) projCoreRuns.map { it.recoveryPercent }.average() else null

        return LithologyAnalyticsReport(
            totalStations = stations.size,
            totalObservations = projObs.size,
            structuralReadings = projObs.count { it.strike != null && it.dip != null },
            sampleCount = projSamples.size,
            boreholeCount = boreholes.size,
            coreRunsCount = projCoreRuns.size,
            avgRqdPercent = avgRqd,
            avgRecoveryPercent = avgRec,
            soilPlanned = soilSamples.count { it.status == "PLANNED" },
            soilCollected = soilSamples.count { it.status == "COLLECTED" },
            soilSentToLab = soilSamples.count { it.status == "SENT_TO_LAB" },
            soilAssayed = soilSamples.count { it.status == "ASSAYED" },
            dominantStructuralStrikeDeg = domStrike,
            lithologies = lithStats,
            alterations = altStats
        )
    }

    private fun circularMeanAngleDeg(angles: List<Int>): Int {
        if (angles.isEmpty()) return 0
        // Double-angle vector mean for strike (axial 0..180 symmetry)
        var sumSin = 0.0
        var sumCos = 0.0
        angles.forEach { deg ->
            val rad2 = Math.toRadians((deg % 180) * 2.0)
            sumSin += sin(rad2)
            sumCos += cos(rad2)
        }
        val mean2 = Math.toDegrees(atan2(sumSin, sumCos))
        val axial = ((mean2 / 2.0) + 180.0) % 180.0
        return axial.toInt().coerceIn(0, 179)
    }

    /**
     * Builds a distance-vs-elevation topographic profile along a recorded GPS Track,
     * projecting nearby stations & their lithologies/attitudes onto the path.
     */
    fun buildTrackElevationProfile(
        trackName: String,
        trackPoints: List<TrackPoint>,
        stations: List<Station>,
        observations: List<Observation>
    ): ElevationProfileReport {
        if (trackPoints.size < 2) {
            return ElevationProfileReport(
                title = trackName,
                subtitle = "Insufficient points (< 2)",
                totalDistanceMeters = 0.0,
                minElevationM = 0.0,
                maxElevationM = 0.0,
                elevationGainM = 0.0,
                elevationLossM = 0.0,
                maxSlopePercent = 0.0,
                nodes = emptyList(),
                projectedStations = emptyList()
            )
        }

        val obsByStation = observations.groupBy { it.stationId }
        val nodes = mutableListOf<ElevationProfileNode>()
        var cumDist = 0.0
        var gain = 0.0
        var loss = 0.0
        var maxSlope = 0.0

        for (i in trackPoints.indices) {
            val pt = trackPoints[i]
            val elev = if (pt.ele > -400.0 && pt.ele != 0.0) pt.ele else UtmConverter.estimateElevationFromUtm(pt.lat, pt.lon)
            if (i > 0) {
                val prev = trackPoints[i - 1]
                val segDist = haversineMeters(prev.lat, prev.lon, pt.lat, pt.lon)
                cumDist += segDist
                val prevElev = nodes.last().elevationMeters
                val dElev = elev - prevElev
                if (dElev > 0) gain += dElev else loss += abs(dElev)
                if (segDist >= 3.0) {
                    val slopePct = (abs(dElev) / segDist) * 100.0
                    if (slopePct > maxSlope) maxSlope = slopePct
                }
            }
            val nearestStation = stations.minByOrNull { haversineMeters(pt.lat, pt.lon, it.latitude, it.longitude) }
            val nearDist = nearestStation?.let { haversineMeters(pt.lat, pt.lon, it.latitude, it.longitude) } ?: Double.MAX_VALUE
            val nearLith = if (nearestStation != null && nearDist <= 90.0) {
                obsByStation[nearestStation.id]?.firstNotNullOfOrNull { it.lithologyType?.takeIf(String::isNotBlank) } ?: ""
            } else ""

            nodes.add(
                ElevationProfileNode(
                    distanceMeters = cumDist,
                    elevationMeters = elev,
                    latitude = pt.lat,
                    longitude = pt.lon,
                    label = if (nearDist <= 90.0) nearestStation?.stationCode.orEmpty() else "",
                    lithology = nearLith
                )
            )
        }

        val projectedStations = mutableListOf<ProjectedProfileStation>()
        stations.forEach { st ->
            var bestIdx = 0
            var bestDist = Double.MAX_VALUE
            for (i in nodes.indices) {
                val d = haversineMeters(st.latitude, st.longitude, nodes[i].latitude, nodes[i].longitude)
                if (d < bestDist) {
                    bestDist = d
                    bestIdx = i
                }
            }
            if (bestDist <= max(220.0, cumDist * 0.25)) {
                val stObs = obsByStation[st.id].orEmpty()
                val lith = stObs.firstNotNullOfOrNull { it.lithologyType?.takeIf(String::isNotBlank) }
                    ?: stObs.firstNotNullOfOrNull { it.hostRock?.takeIf(String::isNotBlank) }
                    ?: "Station"
                val struct = stObs.firstOrNull { it.strike != null && it.dip != null }
                val elev = if (st.elevation > -400.0 && st.elevation != 0.0) st.elevation else nodes[bestIdx].elevationMeters
                projectedStations.add(
                    ProjectedProfileStation(
                        station = st,
                        distanceAlongM = nodes[bestIdx].distanceMeters,
                        offsetPerpM = bestDist,
                        elevationMeters = elev,
                        lithology = lith,
                        strike = struct?.strike,
                        dip = struct?.dip
                    )
                )
            }
        }

        val minE = nodes.minOf { it.elevationMeters }
        val maxE = nodes.maxOf { it.elevationMeters }
        return ElevationProfileReport(
            title = trackName,
            subtitle = "${nodes.size} GPS vertices • ${projectedStations.size} nearby stations",
            totalDistanceMeters = cumDist,
            minElevationM = minE,
            maxElevationM = maxE,
            elevationGainM = gain,
            elevationLossM = loss,
            maxSlopePercent = maxSlope,
            nodes = nodes,
            projectedStations = projectedStations.sortedBy { it.distanceAlongM }
        )
    }

    /**
     * Synthesizes a smooth terrain & station elevation transect between any two coordinates (or Stations A -> A').
     */
    fun buildCorridorElevationProfile(
        title: String,
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        stations: List<Station>,
        observations: List<Observation>
    ): ElevationProfileReport {
        val totalLen = haversineMeters(startLat, startLon, endLat, endLon).coerceAtLeast(50.0)
        val corridorHalfWidth = max(250.0, totalLen * 0.25)
        val dLatScale = 111320.0
        val midLatRad = Math.toRadians((startLat + endLat) / 2.0)
        val dLonScale = 111320.0 * cos(midLatRad).coerceAtLeast(0.1)
        val bx = (endLon - startLon) * dLonScale
        val by = (endLat - startLat) * dLatScale
        val abLenSq = (bx * bx + by * by).coerceAtLeast(1.0)
        val obsByStation = observations.groupBy { it.stationId }

        val projectedStations = stations.mapNotNull { st ->
            val sx = (st.longitude - startLon) * dLonScale
            val sy = (st.latitude - startLat) * dLatScale
            val t = (sx * bx + sy * by) / abLenSq
            if (t in -0.05..1.05) {
                val px = t * bx
                val py = t * by
                val perp = hypot(sx - px, sy - py)
                if (perp <= corridorHalfWidth) {
                    val stObs = obsByStation[st.id].orEmpty()
                    val lith = stObs.firstNotNullOfOrNull { it.lithologyType?.takeIf(String::isNotBlank) }
                        ?: stObs.firstNotNullOfOrNull { it.hostRock?.takeIf(String::isNotBlank) }
                        ?: "Station"
                    val struct = stObs.firstOrNull { it.strike != null && it.dip != null }
                    val stElev = if (st.elevation > -400.0 && st.elevation != 0.0) st.elevation else UtmConverter.estimateElevationFromUtm(st.latitude, st.longitude)
                    ProjectedProfileStation(
                        station = st,
                        distanceAlongM = (t.coerceIn(0.0, 1.0)) * totalLen,
                        offsetPerpM = perp,
                        elevationMeters = stElev,
                        lithology = lith,
                        strike = struct?.strike,
                        dip = struct?.dip
                    )
                } else null
            } else null
        }.sortedBy { it.distanceAlongM }

        val steps = 28
        val nodes = (0..steps).map { idx ->
            val t = idx.toDouble() / steps.toDouble()
            val lat = startLat + (endLat - startLat) * t
            val lon = startLon + (endLon - startLon) * t
            val distM = t * totalLen
            val demBase = UtmConverter.estimateElevationFromUtm(lat, lon)
            // Inverse-distance blend with real field station elevation along the corridor
            val blendedElev = if (projectedStations.isNotEmpty()) {
                var wSum = 0.0
                var valSum = 0.0
                projectedStations.forEach { ps ->
                    val d = abs(ps.distanceAlongM - distM) + 25.0
                    val w = 1.0 / (d * d)
                    wSum += w
                    valSum += w * ps.elevationMeters
                }
                val nearStDist = projectedStations.minOf { abs(it.distanceAlongM - distM) }
                val stWeight = (1.0 / (1.0 + nearStDist / 160.0)).coerceIn(0.15, 0.92)
                val stationInterp = valSum / wSum
                stationInterp * stWeight + demBase * (1.0 - stWeight)
            } else demBase

            val matchingStation = projectedStations.minByOrNull { abs(it.distanceAlongM - distM) }
            val nearEnough = matchingStation != null && abs(matchingStation.distanceAlongM - distM) <= (totalLen / steps)
            ElevationProfileNode(
                distanceMeters = distM,
                elevationMeters = blendedElev,
                latitude = lat,
                longitude = lon,
                label = if (nearEnough) matchingStation!!.station.stationCode else "",
                lithology = if (nearEnough) matchingStation!!.lithology else ""
            )
        }

        var gain = 0.0
        var loss = 0.0
        var maxSlope = 0.0
        for (i in 1 until nodes.size) {
            val dD = (nodes[i].distanceMeters - nodes[i - 1].distanceMeters).coerceAtLeast(1.0)
            val dE = nodes[i].elevationMeters - nodes[i - 1].elevationMeters
            if (dE > 0) gain += dE else loss += abs(dE)
            val slopePct = (abs(dE) / dD) * 100.0
            if (slopePct > maxSlope) maxSlope = slopePct
        }

        return ElevationProfileReport(
            title = title,
            subtitle = "${totalLen.toInt()} m corridor • ${projectedStations.size} mapped stations projected",
            totalDistanceMeters = totalLen,
            minElevationM = nodes.minOf { it.elevationMeters },
            maxElevationM = nodes.maxOf { it.elevationMeters },
            elevationGainM = gain,
            elevationLossM = loss,
            maxSlopePercent = maxSlope,
            nodes = nodes,
            projectedStations = projectedStations
        )
    }
}
