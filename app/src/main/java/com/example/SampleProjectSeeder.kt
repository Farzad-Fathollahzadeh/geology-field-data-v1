package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import java.io.File
import java.io.FileOutputStream

data class SampleSeedResult(
    val projectId: Int,
    val primaryStationId: Int,
    val faultStationId: Int,
    val boreholeId: Int
)

object SampleProjectSeeder {

    const val SAMPLE_PROJECT_NAME = "Demo Project: Sungun Copper Porphyry"

    fun findExistingSampleProject(projects: List<Project>): Project? {
        return projects.firstOrNull {
            it.name == SAMPLE_PROJECT_NAME ||
                it.name.contains("\u067E\u0631\u0648\u0698\u0647 \u0646\u0645\u0648\u0646\u0647") ||
                it.name.contains("Sungun")
        }
    }

    suspend fun seedCompleteSampleProject(
        context: Context,
        dao: GeologyDao,
        repository: GeologyRepository
    ): SampleSeedResult {
        // Ensure synthetic annotated outcrop photos exist on disk
        val (outcropFaultPhotoPath, stockworkVeinPhotoPath) = ensureSampleOutcropPhotos(context)

        val projId = dao.insertProject(
            Project(
                name = SAMPLE_PROJECT_NAME,
                description = "Comprehensive interactive field geology demo showcasing core workflows:\n" +
                    "• 6 field stations with high-precision UTM coordinates (Zone 38N) across the Sungun corridor\n" +
                    "• Folded anticline limbs (west/east S0 bedding), reverse-dextral fault & 3 joint sets for Stereonet & Cross-Section\n" +
                    "• Potassic, phyllic, propylitic & skarn alteration zones + stockwork mineralization + 2 rock samples\n" +
                    "• 2 annotated outcrop photos ready for live finger sketching & ZIP export\n" +
                    "• 1 exploration borehole (BH-SG-01) with daily shift reports & 4 core RQD runs\n" +
                    "• 2 rock mechanics evaluations (RMR & Hoek-Brown) + 2 mapped contacts + GPS traverse track",
                date = "2026-06-04",
                utmZoneMode = "MANUAL",
                utmZoneManual = "38N"
            )
        ).toInt()

        // 1. Controlled Project Picklists (Lithology, Formation, Alteration, Mineralization)
        val picklists = listOf(
            ProjectPicklistEntity(projectId = projId, category = "LITHOLOGY", label = "Granodiorite Porphyry", code = "GdP", colorHex = "#F06292"),
            ProjectPicklistEntity(projectId = projId, category = "LITHOLOGY", label = "Monzonite Porphyry", code = "MzP", colorHex = "#E91E63"),
            ProjectPicklistEntity(projectId = projId, category = "LITHOLOGY", label = "Andesite Porphyry", code = "AnP", colorHex = "#8D6E63"),
            ProjectPicklistEntity(projectId = projId, category = "LITHOLOGY", label = "Crystalline Limestone", code = "Ls", colorHex = "#1E88E5"),
            ProjectPicklistEntity(projectId = projId, category = "LITHOLOGY", label = "Hornfels Skarn", code = "Sk", colorHex = "#B45309"),
            ProjectPicklistEntity(projectId = projId, category = "FORMATION", label = "Sungun Intrusion", code = "Si", colorHex = "#AD1457"),
            ProjectPicklistEntity(projectId = projId, category = "FORMATION", label = "Eocene Volcanics", code = "Ev", colorHex = "#5D4037"),
            ProjectPicklistEntity(projectId = projId, category = "FORMATION", label = "Cretaceous Limestone", code = "Kl", colorHex = "#1565C0"),
            ProjectPicklistEntity(projectId = projId, category = "ALTERATION", label = "Potassic", code = "Pot", colorHex = "#D84315"),
            ProjectPicklistEntity(projectId = projId, category = "ALTERATION", label = "Phyllic (QSP)", code = "Phy", colorHex = "#F9A825"),
            ProjectPicklistEntity(projectId = projId, category = "ALTERATION", label = "Skarn Calc-Silicate", code = "Sk", colorHex = "#6A1B9A"),
            ProjectPicklistEntity(projectId = projId, category = "ALTERATION", label = "Propylitic", code = "Pro", colorHex = "#0D47A1"),
            ProjectPicklistEntity(projectId = projId, category = "MINERALIZATION", label = "Porphyry Cu-Mo Stockwork", code = "CuMo", colorHex = "#0277BD"),
            ProjectPicklistEntity(projectId = projId, category = "MINERALIZATION", label = "Malachite-Chalcocite Oxide", code = "OxCu", colorHex = "#C62828")
        )
        repository.insertPicklistItems(picklists)

        // Helper for Station creation with real UTM coordinates
        suspend fun addStation(
            code: String,
            prefix: String,
            lat: Double,
            lon: Double,
            elev: Double,
            acc: Double
        ): Station {
            val utm = UtmConverter.convertLatLngToUtm(lat, lon, "38N")
            val id = dao.insertStation(
                Station(
                    projectId = projId,
                    stationCode = code,
                    prefix = prefix,
                    latitude = lat,
                    longitude = lon,
                    elevation = elev,
                    accuracy = acc,
                    elevationAccuracy = 1.4,
                    utmEasting = utm.easting,
                    utmNorthing = utm.northing,
                    utmZone = utm.zoneString
                )
            ).toInt()
            return Station(
                id = id,
                projectId = projId,
                stationCode = code,
                prefix = prefix,
                latitude = lat,
                longitude = lon,
                elevation = elev,
                accuracy = acc,
                elevationAccuracy = 1.4,
                utmEasting = utm.easting,
                utmNorthing = utm.northing,
                utmZone = utm.zoneString
            )
        }

        // 2. Six Realistic Field Stations across a ~1.4 km porphyry + fold corridor
        val st1 = addStation("SG-01", "SG", 38.7185, 46.7210, 1745.0, 2.4) // Potassic Core + Vein + Sample
        val st2 = addStation("SG-02", "SG", 38.7202, 46.7235, 1712.0, 2.8) // Main Shear Fault + Annotated Outcrop Photo
        val st3 = addStation("SG-03", "SG", 38.7172, 46.7165, 1685.0, 3.1) // West Fold Limb (Limestone S0)
        val st4 = addStation("SG-04", "SG", 38.7218, 46.7272, 1698.0, 2.9) // East Fold Limb + Skarn Contact
        val st5 = addStation("SG-05", "SG", 38.7235, 46.7250, 1778.0, 2.1) // Phyllic Oxide Cap + Channel Sample
        val st6 = addStation("SG-06", "SG", 38.7155, 46.7200, 1660.0, 3.5) // Propylitic Andesite + Joint Set J3

        // 3. Detailed Bilingual Observations across Stations
        // SG-01: Lithology + Potassic Alteration + Sample + Stockwork Vein (with outcrop photo)
        dao.insertObservation(
            Observation(
                stationId = st1.id,
                observationType = "Lithology",
                notes = "Reference porphyry intrusion core station: Granodiorite to Monzonite Porphyry with plagioclase and magmatic biotite phenocrysts. Demonstrates controlled project lithology picklists.",
                latitude = st1.latitude,
                longitude = st1.longitude,
                elevation = st1.elevation,
                accuracy = st1.accuracy,
                lithologyType = "Granodiorite Porphyry",
                texture = "Porphyritic",
                color = "Pinkish Grey",
                grainSize = "Medium to Coarse",
                lithologyAlteration = "Potassic",
                lithologyMineralization = "Chalcopyrite + Bornite"
            )
        )
        val obsAlt1Id = dao.insertObservation(
            Observation(
                stationId = st1.id,
                observationType = "Alteration",
                notes = "Strong potassic alteration with quartz-K-feldspar stockwork veinlets and disseminated chalcopyrite/molybdenite. Hand specimen SG-01-HS collected and tagged for assay.",
                latitude = st1.latitude,
                longitude = st1.longitude,
                elevation = st1.elevation,
                accuracy = st1.accuracy,
                alterationType = "Potassic",
                intensity = "Strong",
                hostRock = "Monzonite Porphyry",
                associatedMinerals = "K-Feldspar, Secondary Biotite, Chalcopyrite, Bornite"
            )
        ).toInt()
        dao.insertSample(
            Sample(
                observationId = obsAlt1Id,
                sampleCodeId = "SG-01-HS",
                sampleType = "Hand specimen",
                description = "Potassic core hand specimen with quartz-chalcopyrite veinlet (visible in Sample Registry and Excel/ZIP exports)",
                photoPath = stockworkVeinPhotoPath,
                latitude = st1.latitude,
                longitude = st1.longitude,
                elevation = st1.elevation,
                accuracy = st1.accuracy,
                weightKg = 1.45,
                storageLocation = "Core Box Tray A-01",
                assayStatus = "Lab Dispatched"
            )
        )
        dao.insertObservation(
            Observation(
                stationId = st1.id,
                observationType = "Vein",
                photoPath = stockworkVeinPhotoPath,
                notes = "6 cm wide quartz-chalcopyrite-pyrite B-vein (stockwork). Strike/dip (048/72) plots directly on the GIS map and Stereonet.",
                latitude = st1.latitude,
                longitude = st1.longitude,
                elevation = st1.elevation,
                accuracy = st1.accuracy,
                veinType = "Stockwork B-Vein",
                veinMineralogy = "Quartz, Chalcopyrite, Pyrite, Molybdenite",
                strike = 48,
                dip = 72,
                dipDirection = 138,
                width = 0.06
            )
        )

        // SG-02: Main Shear Fault (with annotated outcrop photo) + Conjugate Joint J1
        dao.insertObservation(
            Observation(
                stationId = st2.id,
                observationType = "Fault",
                photoPath = outcropFaultPhotoPath,
                notes = "Sungun reverse-dextral shear zone with fault gouge and brecciated calcite veins. Photo includes outcrop annotations (fault trace, bedding S0, scale bar) — tap photo to open the sketch editor!",
                latitude = st2.latitude,
                longitude = st2.longitude,
                elevation = st2.elevation,
                accuracy = st2.accuracy,
                faultType = "Reverse / Oblique",
                strike = 35,
                dip = 64,
                dipDirection = 125,
                rake = 58,
                rakeDirection = "NE",
                movement = "Reverse-Dextral",
                width = 1.8
            )
        )
        dao.insertObservation(
            Observation(
                stationId = st2.id,
                observationType = "Joint",
                notes = "Shear joint set J1 with planar surfaces and chlorite-hematite infill. Used in Stereonet wedge hazard analysis and RMR spacing input.",
                latitude = st2.latitude,
                longitude = st2.longitude,
                elevation = st2.elevation,
                accuracy = st2.accuracy,
                jointType = "Shear Joint (Set J1)",
                jointSpacing = 0.25,
                strike = 122,
                dip = 76,
                dipDirection = 212
            )
        )

        // SG-03: West Limb Folded Limestone Bedding + Joint Set J2
        dao.insertObservation(
            Observation(
                stationId = st3.id,
                observationType = "Structure",
                notes = "Bedding S0 on the western anticline limb (42° dip toward SW 245°). Combined with SG-04, defines the full fold geometry in Stereonet and Cross-Section.",
                latitude = st3.latitude,
                longitude = st3.longitude,
                elevation = st3.elevation,
                accuracy = st3.accuracy,
                structureType = "Bedding (S0)",
                strike = 155,
                dip = 42,
                dipDirection = 245
            )
        )
        dao.insertObservation(
            Observation(
                stationId = st3.id,
                observationType = "Joint",
                notes = "Cross joint set J2 in crystalline limestone; 0.40 m spacing with white calcite infill.",
                latitude = st3.latitude,
                longitude = st3.longitude,
                elevation = st3.elevation,
                accuracy = st3.accuracy,
                jointType = "Cross Joint (Set J2)",
                jointSpacing = 0.40,
                strike = 65,
                dip = 82,
                dipDirection = 155
            )
        )
        dao.insertObservation(
            Observation(
                stationId = st3.id,
                observationType = "Lithology",
                notes = "Cretaceous crystalline limestone along the western margin of the intrusion with distinct bedding and white calcite veinlets.",
                latitude = st3.latitude,
                longitude = st3.longitude,
                elevation = st3.elevation,
                accuracy = st3.accuracy,
                lithologyType = "Crystalline Limestone",
                texture = "Crystalline / Banded",
                color = "Medium Bluish Grey",
                grainSize = "Fine"
            )
        )

        // SG-04: East Limb Fold + Skarn Alteration
        dao.insertObservation(
            Observation(
                stationId = st4.id,
                observationType = "Structure",
                notes = "Bedding S0 on the eastern anticline limb (38° dip toward NE 060°). Opposing dip azimuth to SG-03 reveals the fold hinge axis on the Stereonet.",
                latitude = st4.latitude,
                longitude = st4.longitude,
                elevation = st4.elevation,
                accuracy = st4.accuracy,
                structureType = "Bedding (S0)",
                strike = 330,
                dip = 38,
                dipDirection = 60
            )
        )
        dao.insertObservation(
            Observation(
                stationId = st4.id,
                observationType = "Alteration",
                notes = "Garnet-epidote-magnetite calc-silicate skarn zone at the contact between granodiorite porphyry and Cretaceous limestone.",
                latitude = st4.latitude,
                longitude = st4.longitude,
                elevation = st4.elevation,
                accuracy = st4.accuracy,
                alterationType = "Skarn Calc-Silicate",
                intensity = "Moderate",
                hostRock = "Crystalline Limestone",
                associatedMinerals = "Garnet, Epidote, Magnetite, Pyrite"
            )
        )

        // SG-05: Phyllic Oxide Cap + Mineralization + Channel Sample
        val obsMin5Id = dao.insertObservation(
            Observation(
                stationId = st5.id,
                observationType = "Mineralization",
                notes = "Oxide leached cap and supergene enrichment zone with malachite, azurite, and chalcocite over phyllic (QSP) alteration. Field grade est. ~1.15% Cu.",
                latitude = st5.latitude,
                longitude = st5.longitude,
                elevation = st5.elevation,
                accuracy = st5.accuracy,
                minStyle = "Oxide Fracture Fillings & Disseminated",
                minAssociatedMinerals = "Malachite, Azurite, Chalcocite, Limonite",
                minGradeEstimate = "1.15% Cu",
                strike = 52,
                dip = 68,
                dipDirection = 142
            )
        ).toInt()
        dao.insertSample(
            Sample(
                observationId = obsMin5Id,
                sampleCodeId = "SG-05-CH",
                sampleType = "Channel",
                description = "2-meter channel sample across malachite-bearing oxide horizon in phyllic zone for ICP-OES assay",
                photoPath = null,
                latitude = st5.latitude,
                longitude = st5.longitude,
                elevation = st5.elevation,
                accuracy = st5.accuracy,
                weightKg = 2.20,
                storageLocation = "Sample Bag B-14",
                assayStatus = "Pending"
            )
        )

        // SG-06: Propylitic Andesite + Joint Set J3
        dao.insertObservation(
            Observation(
                stationId = st6.id,
                observationType = "Joint",
                notes = "Release joint set J3 in peripheral propylitic andesite (54° dip toward 330°).",
                latitude = st6.latitude,
                longitude = st6.longitude,
                elevation = st6.elevation,
                accuracy = st6.accuracy,
                jointType = "Release Joint (Set J3)",
                jointSpacing = 0.55,
                strike = 240,
                dip = 54,
                dipDirection = 330
            )
        )
        dao.insertObservation(
            Observation(
                stationId = st6.id,
                observationType = "Lithology",
                notes = "Andesite porphyry unit with weak propylitic (epidote-chlorite) alteration along the southern exploration perimeter.",
                latitude = st6.latitude,
                longitude = st6.longitude,
                elevation = st6.elevation,
                accuracy = st6.accuracy,
                lithologyType = "Andesite Porphyry",
                texture = "Porphyritic",
                color = "Dark Olive Grey",
                grainSize = "Fine to Medium",
                lithologyAlteration = "Propylitic"
            )
        )

        // 4. Geological Contacts (Fault & Formation Contact shown on Map & Cross-Section)
        fun serializeStations(list: List<Station>): String {
            val arr = org.json.JSONArray()
            list.forEach { st ->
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

        repository.insertContact(
            GeologicalContactEntity(
                projectId = projId,
                name = "Main Shear Fault",
                type = "FAULT_CONTACT",
                colorHex = "#FF3D00",
                pointsJson = serializeStations(listOf(st1, st2, st5))
            )
        )
        repository.insertContact(
            GeologicalContactEntity(
                projectId = projId,
                name = "Porphyry-Skarn Contact",
                type = "FORMATION_CONTACT",
                colorHex = "#0D47A1",
                pointsJson = serializeStations(listOf(st3, st4, st6))
            )
        )

        // 5. Realistic GPS Survey Traverse Track
        val nowMs = System.currentTimeMillis()
        val trackPts = listOf(
            TrackPoint(38.7155, 46.7200, 1660.0, nowMs - 2580_000L, 2.5, 340.0),
            TrackPoint(38.7164, 46.7182, 1672.0, nowMs - 2100_000L, 2.3, 325.0),
            TrackPoint(38.7172, 46.7165, 1685.0, nowMs - 1740_000L, 2.2, 65.0),
            TrackPoint(38.7185, 46.7210, 1745.0, nowMs - 1260_000L, 2.0, 50.0),
            TrackPoint(38.7202, 46.7235, 1712.0, nowMs - 840_000L, 2.1, 35.0),
            TrackPoint(38.7218, 46.7272, 1698.0, nowMs - 420_000L, 2.4, 320.0),
            TrackPoint(38.7235, 46.7250, 1778.0, nowMs, 2.0, 315.0)
        )
        dao.insertTrack(
            Track(
                projectId = projId,
                name = "Day 1 Traverse (Sungun Corridor)",
                pointsJson = serializeTrackPoints(trackPts),
                lengthMeters = 1680.0,
                durationSeconds = 2580L,
                colorHex = "#ff3d00",
                strokeWidth = 5.0f
            )
        )

        // 6. Exploratory Borehole + Daily Shift Reports + 4 Core Runs (RQD / Recovery)
        val bhId = dao.insertBorehole(
            Borehole(
                projectId = projId,
                boreholeCode = "BH-SG-01",
                latitude = 38.7190,
                longitude = 46.7218,
                elevation = 1742.0,
                azimuth = 135.0,
                dip = -65.0,
                plannedDepth = 120.0
            )
        ).toInt()

        dao.insertDailyReport(
            BoreholeDailyReport(
                boreholeId = bhId,
                reportDate = "2026-06-03",
                shift = "Day",
                progressMeters = 24.0,
                stoppagesHours = 1.0,
                problemsRemarks = "Smooth drilling through upper oxide and phyllic intervals using standard bentonite mud.",
                shiftGeologist = "R. Rezaei",
                drillRigId = "Longyear LF-90"
            )
        )
        dao.insertDailyReport(
            BoreholeDailyReport(
                boreholeId = bhId,
                reportDate = "2026-06-04",
                shift = "Night",
                progressMeters = 24.0,
                stoppagesHours = 2.5,
                problemsRemarks = "Intersected crushed fault gouge zone at 36–48 m depth; switched to HQ3 triple-tube barrel.",
                shiftGeologist = "S. Mohammadi",
                drillRigId = "Longyear LF-90"
            )
        )

        val coreRuns = listOf(
            BoreholeCoreRun(
                boreholeId = bhId,
                runNumber = 1,
                depthFrom = 0.0,
                depthTo = 12.0,
                recoveryPercent = 82.0,
                rqdPercent = 52.0,
                lithology = "Argillic Oxide Cap",
                mineralization = "Malachite + Limonite",
                alteration = "Argillic",
                fractureFrequency = 11,
                ucsMpa = 34.0
            ),
            BoreholeCoreRun(
                boreholeId = bhId,
                runNumber = 2,
                depthFrom = 12.0,
                depthTo = 24.0,
                recoveryPercent = 91.0,
                rqdPercent = 68.0,
                lithology = "Granodiorite Porphyry",
                mineralization = "Pyrite + Chalcocite",
                alteration = "Phyllic (QSP)",
                fractureFrequency = 8,
                ucsMpa = 62.0
            ),
            BoreholeCoreRun(
                boreholeId = bhId,
                runNumber = 3,
                depthFrom = 24.0,
                depthTo = 36.0,
                recoveryPercent = 98.0,
                rqdPercent = 86.0,
                lithology = "Monzonite Porphyry",
                mineralization = "Chalcopyrite + Bornite + Mo",
                alteration = "Potassic",
                fractureFrequency = 4,
                ucsMpa = 94.0
            ),
            BoreholeCoreRun(
                boreholeId = bhId,
                runNumber = 4,
                depthFrom = 36.0,
                depthTo = 48.0,
                recoveryPercent = 68.0,
                rqdPercent = 38.0,
                lithology = "Fault Breccia / Gouge",
                mineralization = "Pyrite + Specularite",
                alteration = "Phyllic + Chlorite",
                fractureFrequency = 18,
                ucsMpa = 22.0
            )
        )
        dao.insertCoreRuns(coreRuns)

        // 7. Rock Mechanics Engineering Evaluations (RMR + Hoek-Brown)
        dao.insertRockMechanicsEvaluation(
            RockMechanicsEvaluation(
                projectId = projId,
                locationName = "Adit Portal #1",
                evaluationType = "RMR",
                evaluationDate = "2026-06-04",
                rmrUcsVal = 7.0,
                rmrRqdVal = 17.0,
                rmrSpacingVal = 10.0,
                rmrConditionVal = 20.0,
                rmrWaterVal = 15.0,
                rmrAdjustmentVal = -5.0,
                rmrScore = 64.0,
                rmrClass = "Class II - Good Rock",
                notes = "Granodiorite porphyry rock mass with RQD=86% and rough joint surfaces; suitable for systematic rockbolt support."
            )
        )
        dao.insertRockMechanicsEvaluation(
            RockMechanicsEvaluation(
                projectId = projId,
                locationName = "East Pit Slope",
                evaluationType = "Hoek-Brown",
                evaluationDate = "2026-06-04",
                hbSigci = 85.0,
                hbGsi = 58.0,
                hbMi = 19.0,
                hbD = 0.7,
                hbMb = 2.68,
                hbS = 0.0052,
                hbA = 0.503,
                hbSigmaci = 6.12,
                notes = "Generalized Hoek-Brown rock mass strength parameters for open-pit bench slope stability."
            )
        )

        // 8. Systematic 4x4 Geochem Soil Sampling Grid (150m spacing, 25° azimuth along corridor)
        val demoSoilGrid = ExplorationIntelligence.generateSoilSamplingGrid(
            projectId = projId,
            gridName = "Sungun-Soil-150m",
            samplePrefix = "SGS",
            centerLat = 38.7192,
            centerLon = 46.7222,
            rows = 4,
            cols = 4,
            spacingMeters = 150.0,
            azimuthDeg = 25.0,
            defaultHorizon = "B-Horizon"
        ).mapIndexed { idx, s ->
            when {
                idx in listOf(5, 6, 9, 10) -> s.copy(
                    status = "ASSAYED",
                    soilColor = "Reddish-Brown Oxide",
                    moisture = "Dry",
                    weightKg = 0.85,
                    assayAuPpm = 0.18 + (idx % 3) * 0.14,
                    assayCuPpm = 520.0 + (idx % 4) * 190.0,
                    notes = "Malachite-stained sericitic regolith; Cu anomaly confirmed",
                    collectedAt = System.currentTimeMillis() - 86_400_000L
                )
                idx in listOf(0, 1, 2, 4, 8) -> s.copy(
                    status = "COLLECTED",
                    soilColor = "Ochre Loam",
                    moisture = "Slightly Damp",
                    weightKg = 0.75,
                    notes = "B-horizon colluvium, 35 cm auger depth",
                    collectedAt = System.currentTimeMillis() - 43_200_000L
                )
                idx in listOf(3, 7) -> s.copy(
                    status = "SENT_TO_LAB",
                    soilColor = "Greyish Porphyry Saprolite",
                    moisture = "Dry",
                    weightKg = 0.90,
                    notes = "Dispatched in Batch #SG-B02",
                    collectedAt = System.currentTimeMillis() - 64_800_000L
                )
                else -> s
            }
        }
        repository.insertSoilGridSamples(demoSoilGrid)

        return SampleSeedResult(
            projectId = projId,
            primaryStationId = st1.id,
            faultStationId = st2.id,
            boreholeId = bhId
        )
    }

    private fun ensureSampleOutcropPhotos(context: Context): Pair<String, String> {
        val dir = File(context.filesDir, "sample_photos")
        if (!dir.exists()) dir.mkdirs()
        val faultFile = File(dir, "sg_outcrop_annotated_01.jpg")
        val veinFile = File(dir, "sg_outcrop_vein_02.jpg")

        if (!faultFile.exists()) {
            val bmp = Bitmap.createBitmap(960, 640, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            // Sky & bright rocky outcrop background
            val skyPaint = Paint().apply { color = Color.rgb(218, 232, 245) }
            canvas.drawRect(0f, 0f, 960f, 150f, skyPaint)
            val rockPaint = Paint().apply { color = Color.rgb(186, 173, 152) }
            canvas.drawRect(0f, 150f, 960f, 640f, rockPaint)

            // Subtle rock strata shading
            val strataFill = Paint().apply { color = Color.rgb(166, 152, 132) }
            val poly = Path().apply {
                moveTo(0f, 260f)
                lineTo(440f, 360f)
                lineTo(460f, 520f)
                lineTo(0f, 440f)
                close()
            }
            canvas.drawPath(poly, strataFill)

            val polyRight = Path().apply {
                moveTo(490f, 210f)
                lineTo(960f, 160f)
                lineTo(960f, 340f)
                lineTo(470f, 390f)
                close()
            }
            canvas.drawPath(polyRight, strataFill)

            // Annotated Bedding S0 lines (Cobalt Blue dashed)
            val s0Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(13, 71, 161)
                strokeWidth = 6f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(22f, 12f), 0f)
            }
            canvas.drawLine(40f, 250f, 420f, 345f, s0Paint)
            canvas.drawLine(40f, 355f, 425f, 450f, s0Paint)
            canvas.drawLine(510f, 200f, 920f, 155f, s0Paint)
            canvas.drawLine(500f, 300f, 920f, 255f, s0Paint)

            // Annotated Fault trace (Crimson Red)
            val faultPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(198, 40, 40)
                strokeWidth = 9f
                style = Paint.Style.STROKE
            }
            canvas.drawLine(560f, 110f, 380f, 610f, faultPaint)

            // Fault displacement arrows
            val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(198, 40, 40)
                strokeWidth = 5f
                textSize = 26f
                isFakeBoldText = true
            }
            canvas.drawLine(420f, 310f, 450f, 225f, arrowPaint)
            canvas.drawLine(515f, 335f, 485f, 420f, arrowPaint)

            // Scale bar + Labels
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(225, 255, 255, 255) }
            canvas.drawRoundRect(24f, 24f, 520f, 108f, 14f, 14f, badgeBg)
            val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 24f
                isFakeBoldText = true
            }
            canvas.drawText("SG-02 | Fault Zone 035/64 SE | Cam Az: 125°", 40f, 62f, txtPaint)
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(13, 71, 161)
                textSize = 20f
                isFakeBoldText = true
            }
            canvas.drawText("Blue Dashed: Bedding (S0)   |   Red: Reverse Fault", 40f, 94f, subPaint)

            // 1.0 m scale bar at bottom right
            canvas.drawRoundRect(680f, 560f, 930f, 616f, 10f, 10f, badgeBg)
            val scaleLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                strokeWidth = 6f
            }
            canvas.drawLine(705f, 594f, 845f, 594f, scaleLine)
            canvas.drawLine(705f, 582f, 705f, 606f, scaleLine)
            canvas.drawLine(845f, 582f, 845f, 606f, scaleLine)
            canvas.drawText("1.0 m", 860f, 602f, txtPaint)

            FileOutputStream(faultFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            bmp.recycle()
        }

        if (!veinFile.exists()) {
            val bmp = Bitmap.createBitmap(960, 640, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val hostPaint = Paint().apply { color = Color.rgb(194, 178, 170) }
            canvas.drawRect(0f, 0f, 960f, 640f, hostPaint)

            // Quartz vein band
            val qtzPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 245, 248) }
            val veinPath = Path().apply {
                moveTo(120f, 640f)
                lineTo(240f, 640f)
                lineTo(820f, 0f)
                lineTo(700f, 0f)
                close()
            }
            canvas.drawPath(veinPath, qtzPaint)

            // Chalcopyrite / Pyrite mineralization flecks along vein
            val cpyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(212, 160, 23) }
            listOf(
                Pair(260f, 520f), Pair(350f, 430f), Pair(440f, 340f),
                Pair(520f, 250f), Pair(610f, 165f), Pair(690f, 90f)
            ).forEach { (cx, cy) ->
                canvas.drawCircle(cx, cy, 14f, cpyPaint)
            }

            // Annotation outline
            val annPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(180, 83, 9)
                strokeWidth = 6f
                style = Paint.Style.STROKE
            }
            canvas.drawLine(180f, 620f, 760f, 20f, annPaint)

            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255) }
            canvas.drawRoundRect(24f, 24f, 580f, 108f, 14f, 14f, badgeBg)
            val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 23f
                isFakeBoldText = true
            }
            canvas.drawText("SG-01 | Qtz-Cpy-Mo Stockwork Vein (048/72 SE)", 40f, 60f, txtPaint)
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(180, 83, 9)
                textSize = 19f
                isFakeBoldText = true
            }
            canvas.drawText("Potassic Halo | Sample SG-01-HS | Scale Coin: 25 mm", 40f, 92f, subPaint)

            // Scale coin
            val coinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(180, 180, 190) }
            canvas.drawCircle(840f, 520f, 42f, coinPaint)
            canvas.drawText("25mm", 808f, 528f, txtPaint)

            FileOutputStream(veinFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            bmp.recycle()
        }

        return faultFile.absolutePath to veinFile.absolutePath
    }
}
