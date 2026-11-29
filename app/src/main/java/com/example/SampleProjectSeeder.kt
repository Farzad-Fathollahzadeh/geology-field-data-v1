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

    const val SAMPLE_PROJECT_NAME = "پروژه نمونه: مس پورفیری سونگون (Demo)"

    fun findExistingSampleProject(projects: List<Project>): Project? {
        return projects.firstOrNull {
            it.name == SAMPLE_PROJECT_NAME ||
                it.name.contains("پروژه نمونه") ||
                it.name.contains("Sungun Copper-Gold Porphyry")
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
                description = "پروژه نمونه جامع برای آشنایی سریع با تمام امکانات برنامه:\n" +
                    "• ۶ ایستگاه صحرایی با مختصات دقیق UTM (زون 38N) در محدوده سونگون\n" +
                    "• ساختارهای چین‌خورده (یال غربی و شرقی تاقدیس)، گسل معکوس و ۳ دسته درزه برای تحلیل در استریونت و نیمرخ عرضی\n" +
                    "• دگرسانی‌های پتاسیک، فیلیک، پروپیلیتیک، اسکارن + رگه‌های کانی‌سازی + ۲ نمونه سنگی\n" +
                    "• ۲ تصویر رخنمون اسکچ‌شده قابل ویرایش و خروجی در بسته ZIP\n" +
                    "• ۱ گمانه اکتشافی (BH-SG-01) با گزارش شیفت روزانه و ۴ ران مغزه‌گیری RQD\n" +
                    "• ۲ ارزیابی مهندسی مکانیک سنگ (RMR و Hoek-Brown) + ۲ مرز زمین‌شناسی + مسیر پیمایش GPS",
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
        picklists.forEach { repository.insertPicklistItem(it) }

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
                notes = "ایستگاه مرجع هسته توده پورفیری: گرانودیوریت تا مونزونیت پورفیری با فنوکریست‌های پلاژیوکلاز و بیوتیت ماگمایی. این رکورد نمونه نحوه ثبت واحد سنگ‌شناسی از فرهنگ لغت کنترل‌شده پروژه را نمایش می‌دهد.",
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
                notes = "دگرسانی پتاسیک شدید همراه با رگچه‌های استوک‌ورک کوارتز-فلدسپار پتاسیک و کانی‌سازی پراکنده کالکوپیریت و مولیبدنیت. نمونه دستی SG-01-HS از این ایستگاه برداشت و به آزمایشگاه کدگذاری شد.",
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
                description = "نمونه دستی هسته پتاسیک با رگچه کوارتز-کالکوپیریت (قابل مشاهده در لیست نمونه‌ها و خروجی Excel/ZIP)",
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
                notes = "رگه کوارتز-کالکوپیریت-پیریت (Stockwork B-Vein) با ضخامت ۶ سانتی‌متر. جهت و شیب رگه (048/72) مستقیماً روی نقشه GIS و دیاگرام استریونت ترسیم می‌شود.",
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
                notes = "پهنه گسل معکوس-راست‌لغز سونگون با گوج گسلی و رگه‌های کلسیتی خردشده. روی عکس این رخنمون اسکچ خط گسل، لایه‌بندی و مقیاس انجام شده؛ با لمس عکس می‌توانید ویرایشگر اسکچ را آزمایش کنید!",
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
                notes = "دسته درزه برشی J1 با سطوح صاف و پرشدگی کلریت-هماتیت. در تحلیل گوه استریونت و محاسبه RMR استفاده می‌شود.",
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
                notes = "لایه‌بندی S0 در یال غربی تاقدیس آهکی (شیب ۴۲ درجه به سمت جنوب‌غرب ۲۴۵°). در کنار ایستگاه SG-04، هندسه کامل چین را در استریونت و نیمرخ عرضی ایجاد می‌کند.",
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
                notes = "دسته درزه متقاطع J2 در سنگ آهک بلورین؛ فاصله‌داری ۰.۴۰ متر با پرشدگی کلسیتی.",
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
                notes = "سنگ آهک بلورین کرتاسه در حاشیه غربی توده نفوذی با لایه‌بندی مشخص و رگچه‌های کلسیت سفید.",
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
                notes = "لایه‌بندی S0 در یال شرقی تاقدیس (شیب ۳۸ درجه به سمت شمال‌شرق ۰۶۰°). اختلاف جهت شیب با SG-03 محور چین را در استریونت آشکار می‌سازد.",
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
                notes = "زون اسکارن گارنت-اپیدوت-مگنتیت در مرز تماس توده گرانودیوریتی با آهک کرتاسه.",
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
                notes = "کلاهک اکسیدی و زون غنی‌شدگی سوپرژن با کانی‌های مالاکیت، آزوریت و کالکوسیت بر روی زون فیلیک (QSP). عیار برآوردی صحرایی ~۱.۱۵٪ مس.",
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
                description = "نمونه شیاری ۲ متری از افق اکسیدی مالاکیت‌دار زون فیلیک جهت آنالیز ICP-OES",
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
                notes = "دسته درزه J3 در آندزیت پروپیلیتیک حاشیه کانسار (شیب ۵۴ درجه به سمت ۳۳۰°).",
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
                notes = "واحد آندزیت پورفیری با دگرسانی ضعیف پروپیلیتیک (اپیدوت-کلریت) در حاشیه جنوبی محدوده اکتشافی.",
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
                name = "گسل اصلی سونگون / Main Shear Fault",
                type = "FAULT_CONTACT",
                colorHex = "#FF3D00",
                pointsJson = serializeStations(listOf(st1, st2, st5))
            )
        )
        repository.insertContact(
            GeologicalContactEntity(
                projectId = projId,
                name = "مرز توده پورفیری و اسکارن / Porphyry-Skarn Contact",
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
                name = "پیمایش صحرایی روز اول (Sungun Traverse)",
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
                problemsRemarks = "حفاری روان در زون اکسیدی و فیلیک بالایی با بنتونیت استاندارد",
                shiftGeologist = "مهندس رضایی / R. Rezaei",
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
                problemsRemarks = "برخورد به پهنه خردشده گسلی در عمق ۳۶ تا ۴۸ متر؛ استفاده از تیوب سه‌جداره HQ3",
                shiftGeologist = "مهندس محمدی / S. Mohammadi",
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
        coreRuns.forEach { dao.insertCoreRun(it) }

        // 7. Rock Mechanics Engineering Evaluations (RMR + Hoek-Brown)
        dao.insertRockMechanicsEvaluation(
            RockMechanicsEvaluation(
                projectId = projId,
                locationName = "پورتال تونل اکتشافی شماره ۱ / Adit Portal #1",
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
                notes = "توده سنگ گرانودیوریت پورفیری با RQD=86% و شرایط درزه زبر؛ مناسب برای نگهداری با راک‌بولت سیستماتیک"
            )
        )
        dao.insertRockMechanicsEvaluation(
            RockMechanicsEvaluation(
                projectId = projId,
                locationName = "دیواره شرقی پیت سونگون / East Pit Slope",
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
                notes = "برآورد پارامترهای مقاومتی معیار هوک-براون تعمیم‌یافته جهت پایداری شیب پیت روباز"
            )
        )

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
