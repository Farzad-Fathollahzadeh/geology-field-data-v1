package com.example

import android.net.ConnectivityManager
import android.net.NetworkCapabilities

// -------------------------------------------------------------------------
// 4. MAP TAB: CANVAS GIS PLOTTER & TRACK RECORDER
// -------------------------------------------------------------------------
enum class MapMode { ONLINE, OFFLINE }
enum class GisTab { MAP, LAYERS, DATA, POSITION, SETTINGS }

// GeologicalContact moved to ViewModel.kt (package com.example)

data class OfflineRegion(
    val id: String,
    val name: String,
    val minLat: Double,
    val minLon: Double,
    val maxLat: Double,
    val maxLon: Double,
    val sizeMb: Double,
    val zoomRange: String,
    val dateDownloaded: String
)

fun isInternetAvailable(context: android.content.Context): Boolean {
    return try {
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeCap = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        if (activeCap != null && activeCap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return true
        }
        @Suppress("DEPRECATION")
        cm.allNetworks.any { net ->
            val cap = cm.getNetworkCapabilities(net)
            cap != null && cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    } catch (e: Exception) {
        false
    }
}

fun openBrowserLink(context: android.content.Context, url: String) {
    try {
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
        context.startActivity(intent)
    } catch (_: Exception) {
        android.widget.Toast.makeText(context, "No browser app found to open this link.", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun escapeJsJson(raw: String): String {
    return buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\'' -> append("\\'")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '<' -> append("\\u003C")
                '>' -> append("\\u003E")
                else -> append(ch)
            }
        }
    }
}

fun generateLeafletHtml(
    stations: List<Station>,
    observations: List<Observation>,
    trackPoints: List<TrackPoint>,
    contactsList: List<GeologicalContact>,
    isRealPos: Boolean,
    currentLat: Double,
    currentLon: Double,
    zoom: Int,
    tileUrl: String,
    gpsAccuracy: Double,
    lockGpsCenter: Boolean,
    isOutdoorMode: Boolean,
    baseMapOpacity: Float = 0.95f,
    offlineModeForce: Boolean = false,
    showOfflineBoundaries: Boolean = true,
    downloadedRegions: List<OfflineRegion> = emptyList(),
    importedFeatures: List<ImportedFeature> = emptyList(),
    savedTracks: List<Track> = emptyList(),
    showTracksOverlay: Boolean = true,
    isSimpleMode: Boolean = false,
    gridSizeSetting: Int = 0,
    gridColorSetting: String = "",
    activeMbtilesList: List<Pair<String, Float>> = emptyList(),
    calibratedMapsList: List<CalibratedMap> = emptyList(),
    sasOverlayIds: Set<String> = emptySet(),
    sasOverlayOpacity: Float = 0.72f,
    baseMaxNativeZoom: Int = 19,
    sasOverlayMaxZooms: Map<String, Int> = emptyMap(),
    mbtilesMaxZooms: Map<String, Int> = emptyMap(),
    soilGridSamples: List<SoilGridSampleEntity> = emptyList(),
    showSoilGridOverlay: Boolean = true,
    targetRanks: List<StationTargetRank> = emptyList(),
    showTargetPriorityOverlay: Boolean = false,
    showStationsOverlay: Boolean = true,
    showSymbolsOverlay: Boolean = true,
    showContactsOverlay: Boolean = true,
    boreholeOverlays: List<MapBoreholeOverlay> = emptyList(),
    showBoreholesOverlay: Boolean = true,
    sampleOverlays: List<MapSampleOverlay> = emptyList(),
    showSamplesOverlay: Boolean = true,
    compassOverlays: List<MapCompassOverlay> = emptyList(),
    showCompassLogsOverlay: Boolean = true,
    rockMechOverlays: List<MapRockMechOverlay> = emptyList(),
    showRockMechOverlay: Boolean = true,
    inlinedLeafletCss: String = "",
    inlinedLeafletJs: String = ""
): String {
    val sasOverlaysJson = sasOverlayIds.joinToString(prefix = "[", postfix = "]") { id ->
        val maxZ = sasOverlayMaxZooms[id] ?: 19
        """{"id": "${escapeJsJson(id)}", "opacity": $sasOverlayOpacity, "maxNativeZoom": $maxZ}"""
    }

    val activeMbtilesJson = activeMbtilesList.joinToString(prefix = "[", postfix = "]") { (name, opacity) ->
        val maxZ = mbtilesMaxZooms[name] ?: 19
        """{"name": "${escapeJsJson(name)}", "opacity": $opacity, "maxNativeZoom": $maxZ}"""
    }

    val calibratedMapsJson = calibratedMapsList.filter { it.isVisible }.joinToString(prefix = "[", postfix = "]") { map ->
        """{"fileName": "${escapeJsJson(map.fileName)}", "name": "${escapeJsJson(map.name)}", "northLat": ${map.northLat}, "southLat": ${map.southLat}, "eastLon": ${map.eastLon}, "westLon": ${map.westLon}, "opacity": ${map.opacity}}"""
    }

    val savedTracksJson = if (showTracksOverlay) {
        savedTracks.joinToString(prefix = "[", postfix = "]") { track ->
            val safePoints = track.pointsJson.trim().let { if (it.startsWith("[") && it.endsWith("]")) it else "[]" }
            """{"id": ${track.id}, "name": "${escapeJsJson(track.name)}", "points": $safePoints, "color": "${escapeJsJson(track.colorHex)}", "weight": ${track.strokeWidth}, "lengthMeters": ${track.lengthMeters}}"""
        }
    } else {
        "[]"
    }

    val downloadedRegionsJson = downloadedRegions.joinToString(prefix = "[", postfix = "]") { reg ->
        """{"id": "${escapeJsJson(reg.id)}", "name": "${escapeJsJson(reg.name)}", "minLat": ${reg.minLat}, "minLon": ${reg.minLon}, "maxLat": ${reg.maxLat}, "maxLon": ${reg.maxLon}, "sizeMb": ${reg.sizeMb}}"""
    }

    val stationsJson = if (showStationsOverlay) {
        stations.joinToString(prefix = "[", postfix = "]") { st ->
            val obs = if (showSymbolsOverlay) {
                observations.firstOrNull { it.stationId == st.id && (it.strike != null || it.dip != null) }
            } else null
            val strikeVal = obs?.strike ?: -1
            val dipVal = obs?.dip ?: -1
            val dipDirVal = obs?.dipDirection ?: -1
            val typeStr = obs?.observationType ?: ""
            """{"id": ${st.id}, "lat": ${st.latitude}, "lon": ${st.longitude}, "code": "${escapeJsJson(st.stationCode)}", "strike": $strikeVal, "dip": $dipVal, "dipDir": $dipDirVal, "type": "${escapeJsJson(typeStr)}"}"""
        }
    } else {
        "[]"
    }
    
    val trackJson = trackPoints.joinToString(prefix = "[", postfix = "]") { pt ->
        """{"lat": ${pt.lat}, "lon": ${pt.lon}}"""
    }

    val contactsJson = if (showContactsOverlay) {
        contactsList.joinToString(prefix = "[", postfix = "]") { contact ->
            val pointsJsonStr = contact.points.joinToString(prefix = "[", postfix = "]") { st ->
                "[${st.latitude}, ${st.longitude}]"
            }
            """{"id": "${escapeJsJson(contact.id)}", "name": "${escapeJsJson(contact.name)}", "type": "${escapeJsJson(contact.type)}", "latlngs": $pointsJsonStr, "color": "${escapeJsJson(contact.colorHex)}"}"""
        }
    } else {
        "[]"
    }

    val importedJson = importedFeatures.joinToString(prefix = "[", postfix = "]") { feat ->
        val coordsStr = feat.coordinates.joinToString(prefix = "[", postfix = "]") { c ->
            "[${c.lat}, ${c.lon}]"
        }
        """{"id": "${escapeJsJson(feat.id)}", "name": "${escapeJsJson(feat.name)}", "desc": "${escapeJsJson(feat.description.replace("\n", " "))}", "type": "${escapeJsJson(feat.type)}", "coords": $coordsStr, "color": "${escapeJsJson(feat.colorHex)}"}"""
    }

    val soilGridJson = if (showSoilGridOverlay && soilGridSamples.isNotEmpty()) {
        soilGridSamples.joinToString(prefix = "[", postfix = "]") { s ->
            val col = when (s.status) {
                "ASSAYED" -> "#059669"
                "SENT_TO_LAB" -> "#7C3AED"
                "COLLECTED" -> "#D97706"
                else -> "#0284C7"
            }
            val assayInfo = buildString {
                if (s.assayAuPpm != null) append("Au ${s.assayAuPpm}ppm ")
                if (s.assayCuPpm != null) append("Cu ${s.assayCuPpm.toInt()}ppm")
            }.trim()
            """{"code": "${escapeJsJson(s.sampleCode)}", "grid": "${escapeJsJson(s.gridName)}", "lat": ${s.latitude}, "lon": ${s.longitude}, "status": "${escapeJsJson(s.status)}", "horizon": "${escapeJsJson(s.horizon)}", "color": "$col", "assay": "${escapeJsJson(assayInfo)}"}"""
        }
    } else {
        "[]"
    }

    val targetHalosJson = if (showTargetPriorityOverlay && targetRanks.isNotEmpty()) {
        targetRanks.filter { it.score >= 38 }.joinToString(prefix = "[", postfix = "]") { r ->
            """{"code": "${escapeJsJson(r.station.stationCode)}", "lat": ${r.station.latitude}, "lon": ${r.station.longitude}, "score": ${r.score}, "tier": "${escapeJsJson(r.tier.shortBadge)}", "color": "${escapeJsJson(r.tier.colorHex)}", "lith": "${escapeJsJson(r.primaryLithology)}"}"""
        }
    } else {
        "[]"
    }

    val boreholesJson = if (showBoreholesOverlay && boreholeOverlays.isNotEmpty()) {
        boreholeOverlays.joinToString(prefix = "[", postfix = "]") { bh ->
            val (endLat, endLon) = bh.traceEndLatLon()
            val recStr = bh.avgRecovery?.let { String.format(java.util.Locale.US, "%.1f%%", it) } ?: "N/A"
            val rqdStr = bh.avgRqd?.let { String.format(java.util.Locale.US, "%.1f%%", it) } ?: "N/A"
            """{"id": ${bh.id}, "code": "${escapeJsJson(bh.code)}", "lat": ${bh.lat}, "lon": ${bh.lon}, "endLat": $endLat, "endLon": $endLon, "elev": ${bh.elevation}, "az": ${bh.azimuth}, "dip": ${bh.dip}, "planned": ${bh.plannedDepth}, "logged": ${bh.loggedMeters}, "rec": "$recStr", "rqd": "$rqdStr", "lith": "${escapeJsJson(bh.primaryLithology)}", "min": "${escapeJsJson(bh.mineralization)}"}"""
        }
    } else {
        "[]"
    }

    val samplesJson = if (showSamplesOverlay && sampleOverlays.isNotEmpty()) {
        sampleOverlays.joinToString(prefix = "[", postfix = "]") { s ->
            val stLow = s.assayStatus.lowercase()
            val col = when {
                stLow.contains("assay") || stLow.contains("complete") || stLow.contains("done") -> "#059669"
                stLow.contains("sent") || stLow.contains("lab") -> "#7C3AED"
                else -> "#F59E0B"
            }
            val wtStr = s.weightKg?.let { String.format(java.util.Locale.US, "%.2f kg", it) } ?: ""
            """{"id": ${s.id}, "code": "${escapeJsJson(s.code)}", "lat": ${s.lat}, "lon": ${s.lon}, "type": "${escapeJsJson(s.sampleType)}", "status": "${escapeJsJson(s.assayStatus)}", "weight": "${escapeJsJson(wtStr)}", "storage": "${escapeJsJson(s.storageLocation)}", "station": "${escapeJsJson(s.stationCode)}", "fallback": ${s.fromStationFallback}, "color": "$col"}"""
        }
    } else {
        "[]"
    }

    val compassJson = if (showCompassLogsOverlay && compassOverlays.isNotEmpty()) {
        compassOverlays.joinToString(prefix = "[", postfix = "]") { c ->
            """{"id": ${c.id}, "stationId": ${c.stationId ?: -1}, "station": "${escapeJsJson(c.stationCode)}", "lat": ${c.lat}, "lon": ${c.lon}, "strike": ${c.strike}, "dip": ${c.dip}, "dipDir": ${c.dipDir}, "type": "${escapeJsJson(c.structureType)}", "form": "${escapeJsJson(c.formation)}", "notes": "${escapeJsJson(c.notes)}"}"""
        }
    } else {
        "[]"
    }

    val rockMechJson = if (showRockMechOverlay && rockMechOverlays.isNotEmpty()) {
        rockMechOverlays.joinToString(prefix = "[", postfix = "]") { rm ->
            val col = when {
                rm.rmrScore >= 81 -> "#059669"
                rm.rmrScore >= 61 -> "#16A34A"
                rm.rmrScore >= 41 -> "#D97706"
                rm.rmrScore >= 21 -> "#EA580C"
                rm.rmrScore > 0 -> "#DC2626"
                else -> "#6366F1"
            }
            val badge = when {
                rm.rmrScore > 0 -> "RMR ${rm.rmrScore.toInt()}"
                rm.gsi > 0 -> "GSI ${rm.gsi.toInt()}"
                rm.mrmrScore > 0 -> "MRMR ${rm.mrmrScore.toInt()}"
                else -> "RMi ${String.format(java.util.Locale.US, "%.1f", rm.rmiValue)}"
            }
            """{"id": ${rm.id}, "loc": "${escapeJsJson(rm.locationName)}", "lat": ${rm.lat}, "lon": ${rm.lon}, "type": "${escapeJsJson(rm.evaluationType)}", "rmr": ${rm.rmrScore}, "rmrClass": "${escapeJsJson(rm.rmrClass)}", "gsi": ${rm.gsi}, "mrmr": ${rm.mrmrScore}, "rmi": ${rm.rmiValue}, "badge": "${escapeJsJson(badge)}", "color": "$col"}"""
        }
    } else {
        "[]"
    }

    val safeCurrentLat = if (currentLat.isFinite() && currentLat in -90.0..90.0) currentLat else 35.69439
    val safeCurrentLon = if (currentLon.isFinite() && currentLon in -180.0..180.0) currentLon else 51.42151
    val safeGpsAccuracy = if (gpsAccuracy.isFinite() && gpsAccuracy >= 0.0) gpsAccuracy else 5.0

    val rawDefaultLat = if (lockGpsCenter) safeCurrentLat else (if (stations.isNotEmpty()) stations.map { it.latitude }.filter { it.isFinite() }.let { if (it.isNotEmpty()) it.average() else safeCurrentLat } else safeCurrentLat)
    val rawDefaultLon = if (lockGpsCenter) safeCurrentLon else (if (stations.isNotEmpty()) stations.map { it.longitude }.filter { it.isFinite() }.let { if (it.isNotEmpty()) it.average() else safeCurrentLon } else safeCurrentLon)
    val defaultLat = if (rawDefaultLat.isFinite()) rawDefaultLat else safeCurrentLat
    val defaultLon = if (rawDefaultLon.isFinite()) rawDefaultLon else safeCurrentLon

    val leafZoom = zoom.coerceIn(3, 21)

    val bgColor = "#FFFFFF"
    val gridColor = "rgba(0,121,107,0.12)"

    val isSatellite = tileUrl.contains("lyrs=s") || tileUrl.contains("lyrs=y") || tileUrl.contains("World_Imagery") || tileUrl.contains("satellite")

    val tileFilterStyle = if (isOutdoorMode) {
        """
        .leaflet-container { background-color: #E2E8F0 !important; }
        .leaflet-container img.leaflet-tile, .leaflet-tile { mix-blend-mode: normal !important; }
        .leaflet-bar { border: 1.5px solid rgba(13, 71, 161, 0.45) !important; background-color: #ffffff !important; }
        .leaflet-bar a { background-color: #ffffff !important; color: #0D47A1 !important; border-bottom: 1.5px solid rgba(13, 71, 161, 0.25) !important; }
        .leaflet-bar a:hover { background-color: #0D47A1 !important; color: #ffffff !important; }
        .leaflet-popup-content-wrapper, .leaflet-popup-tip { background-color: #ffffff !important; color: #0F172A !important; border: 1.5px solid #0D47A1 !important; box-shadow: 0 4px 12px rgba(0,0,0,0.15) !important; }
        .leaflet-popup-content { font-family: monospace !important; font-size: 11px !important; }
        .leaflet-control-attribution, .leaflet-control-scale { background: rgba(255, 255, 255, 0.88) !important; color: #0D47A1 !important; font-size: 9px !important; text-shadow: none !important; }
        .leaflet-control-zoom-in, .leaflet-control-zoom-out { font-weight: bold; }
        """.trimIndent()
    } else {
        val filterVal = if (isSatellite) {
            "brightness(85%) contrast(105%) saturate(110%)"
        } else {
            "none"
        }
        """
        .leaflet-container { background-color: #0F172A !important; }
        .leaflet-container img.leaflet-tile, .leaflet-tile {
            mix-blend-mode: normal !important;
            filter: $filterVal;
            -webkit-filter: $filterVal;
        }
        .leaflet-bar { border: 1.5px solid #38BDF8 !important; background-color: #ffffff !important; }
        .leaflet-bar a { background-color: #ffffff !important; color: #0D47A1 !important; border-bottom: 1.5px solid rgba(13, 71, 161, 0.25) !important; }
        .leaflet-bar a:hover { background-color: #0D47A1 !important; color: #ffffff !important; }
        .leaflet-popup-content-wrapper, .leaflet-popup-tip { background-color: #ffffff !important; color: #0F172A !important; border: 1.5px solid #0D47A1 !important; box-shadow: 0 4px 12px rgba(0,0,0,0.15) !important; }
        .leaflet-popup-content { font-family: monospace !important; font-size: 11px !important; }
        .leaflet-control-attribution, .leaflet-control-scale { background: rgba(255, 255, 255, 0.88) !important; color: #0D47A1 !important; font-size: 9px !important; text-shadow: none !important; }
        .leaflet-control-zoom-in, .leaflet-control-zoom-out { font-weight: bold; }
        """.trimIndent()
    }

    val scaleBg = if (isOutdoorMode) "rgba(255, 255, 255, 0.96)" else "rgba(15, 23, 42, 0.94)"
    val scaleBorderColor = if (isOutdoorMode) "#0D47A1" else "#38BDF8"
    val scaleTextColor = if (isOutdoorMode) "#0F172A" else "#F8FAFC"

    val coordinatesDisplay = if (isSimpleMode) "none" else "flex"
    val toolsDisplay = if (isSimpleMode) "none" else "flex"
    val scaleDisplay = if (isSimpleMode) "none" else "block"

    return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=5.0, user-scalable=yes" />
            ${if (inlinedLeafletCss.isNotBlank()) "<style>$inlinedLeafletCss</style>" else "<link rel=\"stylesheet\" href=\"https://assets.local/leaflet/leaflet.css\" />"}
            ${if (inlinedLeafletJs.isNotBlank()) "<script>$inlinedLeafletJs</script>" else "<script src=\"https://assets.local/leaflet/leaflet.js\"></script>"}
            <style>
                body { padding: 0; margin: 0; background-color: $bgColor; }
                html, body { height: 100%; width: 100%; overflow: hidden; }
                #map { 
                    height: 100%; 
                    width: 100%; 
                    overflow: hidden; 
                    background-color: ${if (isOutdoorMode) "#E2E8F0" else "#0F172A"} !important; 
                    background-image: 
                        linear-gradient(rgba(13,71,161,0.14) 1.5px, transparent 1.5px),
                        linear-gradient(90deg, rgba(13,71,161,0.14) 1.5px, transparent 1.5px),
                        linear-gradient(rgba(13,71,161,0.06) 1px, transparent 1px),
                        linear-gradient(90deg, rgba(13,71,161,0.06) 1px, transparent 1px) !important;
                    background-size: 100px 100px, 100px 100px, 20px 20px, 20px 20px !important;
                }
                .leaflet-container { 
                    background-color: ${if (isOutdoorMode) "#E2E8F0" else "#0F172A"} !important; 
                    background-image: 
                        linear-gradient(rgba(13,71,161,0.14) 1.5px, transparent 1.5px),
                        linear-gradient(90deg, rgba(13,71,161,0.14) 1.5px, transparent 1.5px),
                        linear-gradient(rgba(13,71,161,0.06) 1px, transparent 1px),
                        linear-gradient(90deg, rgba(13,71,161,0.06) 1px, transparent 1px) !important;
                    background-size: 100px 100px, 100px 100px, 20px 20px, 20px 20px !important;
                }
                .leaflet-container img.leaflet-tile, .leaflet-tile {
                    mix-blend-mode: normal !important;
                }
                .custom-div-icon {
                    background-color: #ffb300;
                    border: 2px solid #000;
                    border-radius: 50%;
                    width: 12px;
                    height: 12px;
                }
                /* Elegant center crosshair */
                #center-crosshair {
                    position: absolute;
                    top: 50%;
                    left: 50%;
                    width: 20px;
                    height: 20px;
                    margin-top: -10px;
                    margin-left: -10px;
                    z-index: 1001;
                    pointer-events: none;
                    display: flex;
                    align-items: center;
                    justify-content: center;
                }
                #center-crosshair::before, #center-crosshair::after {
                    content: '';
                    position: absolute;
                    background: $scaleBorderColor;
                    opacity: 0.8;
                }
                #center-crosshair::before {
                    width: 16px;
                    height: 1.5px;
                }
                #center-crosshair::after {
                    width: 1.5px;
                    height: 16px;
                }
                #center-crosshair-dot {
                    width: 4px;
                    height: 4px;
                    background: $scaleBorderColor;
                    border-radius: 50%;
                }
                $tileFilterStyle
            </style>
        </head>
        <body>
            <div id="map"></div>
            
            <!-- Precise Center Crosshair target -->
            <div id="center-crosshair">
                <div id="center-crosshair-dot"></div>
            </div>

            <!-- Dynamic coordinates overlay (WGS84 + UTM) -->
            <div id="center-coordinates" style="position: absolute; top: 12px; left: 50%; transform: translateX(-50%); z-index: 1000; background: $scaleBg; border: 1.5px solid $scaleBorderColor; padding: 6px 14px; border-radius: 20px; box-shadow: 0 3px 10px rgba(0,0,0,0.25); font-family: monospace; font-size: 10px; font-weight: bold; color: $scaleTextColor; white-space: nowrap; text-align: center; display: flex; flex-direction: column; align-items: center; gap: 2px; display: none !important;">
                <div id="latlon-label">Lat: 0.00000° | Lon: 0.00000°</div>
                <div id="utm-label" style="font-size: 8.5px; opacity: 0.85;">UTM: Zone -- • 0 E • 0 N</div>
            </div>

            <!-- Interactive Measurement tools -->
            <div id="map-tools" style="position: absolute; bottom: 95px; left: 12px; z-index: 1000; display: $toolsDisplay; flex-direction: column; gap: 8px;">
                <button id="ruler-btn" style="width: 32px; height: 32px; border-radius: 4px; border: 1.5px solid $scaleBorderColor; background: $scaleBg; color: $scaleTextColor; font-size: 15px; cursor: pointer; display: flex; align-items: center; justify-content: center; box-shadow: 0 2px 6px rgba(0,0,0,0.2); transition: all 0.2s;" title="Distance Ruler" onclick="toggleRulerMode()">📏</button>
                <button id="area-btn" style="width: 32px; height: 32px; border-radius: 4px; border: 1.5px solid $scaleBorderColor; background: $scaleBg; color: $scaleTextColor; font-size: 15px; cursor: pointer; display: flex; align-items: center; justify-content: center; box-shadow: 0 2px 6px rgba(0,0,0,0.2); transition: all 0.2s;" title="Area Measurement" onclick="toggleAreaMode()">📐</button>
                <button id="clear-ruler-btn" style="width: 32px; height: 32px; border-radius: 4px; border: 1.5px solid $scaleBorderColor; background: $scaleBg; color: $scaleTextColor; font-size: 14px; cursor: pointer; display: none; align-items: center; justify-content: center; box-shadow: 0 2px 6px rgba(0,0,0,0.2); transition: all 0.2s;" title="Clear Measurements" onclick="clearMeasurements()">🧹</button>
            </div>

            <!-- Distance and Area tracker result panel -->
            <div id="ruler-distance-display" style="position: absolute; bottom: 35px; right: 12px; z-index: 1000; background: $scaleBg; border: 1.5px solid $scaleBorderColor; padding: 6px 12px; border-radius: 4px; box-shadow: 0 2px 6px rgba(0,0,0,0.2); font-family: monospace; font-size: 10px; font-weight: bold; color: $scaleTextColor; pointer-events: none; display: none; text-align: left; direction: ltr; max-width: 250px;">
                <div id="ruler-distance-label">Total Distance: 0 m</div>
            </div>

            <!-- Custom Toast container -->
            <div id="map-toast" style="position: absolute; bottom: 85px; left: 50%; transform: translateX(-50%); z-index: 1002; background: rgba(0,0,0,0.85); color: #ffffff; padding: 6px 16px; border-radius: 20px; font-family: system-ui, -apple-system; font-size: 11px; font-weight: bold; pointer-events: none; opacity: 0; transition: opacity 0.3s; text-align: center; white-space: nowrap; direction: ltr; box-shadow: 0 2px 8px rgba(0,0,0,0.35);"></div>

            <div id="dual-scale-container" style="position: absolute; bottom: 35px; left: 12px; z-index: 1000; background: $scaleBg; border: 1.5px solid $scaleBorderColor; padding: 4px 10px; border-radius: 4px; box-shadow: 0 2px 6px rgba(0,0,0,0.15); font-family: monospace; font-size: 10px; font-weight: bold; color: $scaleTextColor; pointer-events: none; display: $scaleDisplay;">
                <div id="dual-scale-label" style="text-align: center; margin-bottom: 2px;">0 m ⇄ 0 km</div>
                <div style="height: 5px; border: 1.5px solid $scaleBorderColor; border-top: none; margin: 0 auto; width: 100px;" id="dual-scale-bar"></div>
            </div>
            <script>
                window.onerror = function(msg, src, line) {
                    try {
                        if (window.AndroidInterface && window.AndroidInterface.onMapError) {
                            window.AndroidInterface.onMapError("JS: " + String(msg || "error") + (line ? " (L" + line + ")" : ""));
                        }
                    } catch (_) {}
                    return false;
                };
                window.addEventListener('unhandledrejection', function(ev) {
                    try {
                        if (window.AndroidInterface && window.AndroidInterface.onMapError) {
                            var r = ev && ev.reason ? (ev.reason.message || ev.reason) : "Promise rejected";
                            window.AndroidInterface.onMapError("JS: " + String(r));
                        }
                    } catch (_) {}
                });
                // --- GLOBAL UTM PROJECTION UTILS ---
                window.utmGridEnabled = true;

                function escapeHtml(raw) {
                    return String(raw == null ? '' : raw)
                        .replace(/&/g, '&amp;')
                        .replace(/</g, '&lt;')
                        .replace(/>/g, '&gt;')
                        .replace(/"/g, '&quot;')
                        .replace(/'/g, '&#39;');
                }

                function latLngToUtm(lat, lon) {
                    var normLon = (((lon + 180) % 360) + 360) % 360 - 180;
                    var safeLat = Math.max(-80, Math.min(84, lat));
                    var latRad = safeLat * Math.PI / 180;
                    var lonRad = normLon * Math.PI / 180;
                    var zone = Math.floor((normLon + 180) / 6) + 1;
                    if (zone <= 0) zone = 1;
                    if (zone > 60) zone = 60;
                    var lonOrigin = (zone - 1) * 6 - 180 + 3;
                    var lonOriginRad = lonOrigin * Math.PI / 180;

                    var a = 6378137.0;
                    var eccSquared = 0.00669437999013;
                    var k0 = 0.9996;

                    var eccPrimeSquared = eccSquared / (1 - eccSquared);
                    var n = a / Math.sqrt(1 - eccSquared * Math.sin(latRad) * Math.sin(latRad));
                    var t = Math.tan(latRad) * Math.tan(latRad);
                    var c = eccPrimeSquared * Math.cos(latRad) * Math.cos(latRad);
                    var aCoeff = Math.cos(latRad) * (lonRad - lonOriginRad);

                    var m = a * ((1 - eccSquared / 4 - 3 * eccSquared * eccSquared / 64 - 5 * eccSquared * eccSquared * eccSquared / 256) * latRad
                            - (3 * eccSquared / 8 + 3 * eccSquared * eccSquared / 32 + 45 * eccSquared * eccSquared * eccSquared / 1024) * Math.sin(2 * latRad)
                            + (15 * eccSquared * eccSquared / 256 + 45 * eccSquared * eccSquared * eccSquared / 1024) * Math.sin(4 * latRad)
                            - (35 * eccSquared * eccSquared * eccSquared / 3072) * Math.sin(6 * latRad));

                    var easting = k0 * n * (aCoeff + (1 - t + c) * aCoeff * aCoeff * aCoeff / 6
                            + (5 - 18 * t + t * t + 72 * c - 58 * eccPrimeSquared) * aCoeff * aCoeff * aCoeff * aCoeff * aCoeff / 120) + 500000.0;

                    var northing = k0 * (m + n * Math.tan(latRad) * (aCoeff * aCoeff / 2 + (5 - t + 9 * c + 4 * c * c) * aCoeff * aCoeff * aCoeff * aCoeff / 24
                            + (61 - 58 * t + t * t + 600 * c - 330 * eccPrimeSquared) * aCoeff * aCoeff * aCoeff * aCoeff * aCoeff * aCoeff / 720));

                    if (lat < 0) {
                        northing += 10000000.0;
                    }
                    return { easting: easting, northing: northing, zone: zone };
                }

                function utmToLatLng(easting, northing, zone, isSouthern) {
                    var k0 = 0.9996;
                    var a = 6378137.0;
                    var eccSquared = 0.00669437999013;
                    var e1 = (1 - Math.sqrt(1 - eccSquared)) / (1 + Math.sqrt(1 - eccSquared));

                    var x = easting - 500000.0;
                    var y = northing;
                    if (isSouthern) {
                        y -= 10000000.0;
                    }

                    var lonOrigin = (zone - 1) * 6 - 180 + 3;
                    var eccPrimeSquared = eccSquared / (1 - eccSquared);

                    var m = y / k0;
                    var mu = m / (a * (1 - eccSquared / 4 - 3 * eccSquared * eccSquared / 64 - 5 * eccSquared * eccSquared * eccSquared / 256));

                    var phi1Rad = mu + (3 * e1 / 2 - 27 * e1 * e1 * e1 / 32) * Math.sin(2 * mu)
                            + (21 * e1 * e1 / 16 - 55 * e1 * e1 * e1 * e1 / 32) * Math.sin(4 * mu)
                            + (151 * e1 * e1 * e1 / 96) * Math.sin(6 * mu);

                    var lat1Rad = phi1Rad;
                    var n1 = a / Math.sqrt(1 - eccSquared * Math.sin(lat1Rad) * Math.sin(lat1Rad));
                    var t1 = Math.tan(lat1Rad) * Math.tan(lat1Rad);
                    var c1 = eccPrimeSquared * Math.cos(lat1Rad) * Math.cos(lat1Rad);
                    var r1 = a * (1 - eccSquared) / Math.pow(1 - eccSquared * Math.sin(lat1Rad) * Math.sin(lat1Rad), 1.5);
                    var d = x / (n1 * k0);

                    var lat = lat1Rad - (n1 * Math.tan(lat1Rad) / r1) * (d * d / 2 - (5 + 3 * t1 + 10 * c1 - 4 * c1 * c1 - 9 * eccPrimeSquared) * Math.pow(d, 4) / 24
                            + (61 + 90 * t1 + 298 * c1 + 45 * t1 * t1 - 252 * eccPrimeSquared - 3 * c1 * c1) * Math.pow(d, 6) / 720);
                    lat = lat * 180 / Math.PI;

                    var lon = (d - (1 + 2 * t1 + c1) * Math.pow(d, 3) / 6 + (5 - 2 * c1 + 28 * t1 - 3 * c1 * c1 + 8 * eccPrimeSquared + 24 * t1 * t1) * Math.pow(d, 5) / 120) / Math.cos(lat1Rad);
                    lon = lonOrigin + lon * 180 / Math.PI;

                    return { lat: lat, lon: lon };
                }

                // ---------------------------------------------------------------------
                // OFFLINE HEAL / FALLBACK: If Leaflet is missing, load raw Canvas map!
                // ---------------------------------------------------------------------
                if (typeof L === 'undefined') {
                    console.warn("Leaflet lib offline. Falling back to High-Survival UTM Grid Canvas.");
                    if (window.AndroidInterface && window.AndroidInterface.onMapError) {
                        window.AndroidInterface.onMapError("Leaflet library failed to load");
                    }
                    document.getElementById('map').innerHTML = `
                        <div id="canvas-host" style="position: relative; width: 100%; height: 100%; overflow: hidden;">
                            <canvas id="offlineCanvas" style="position: absolute; top:0; left:0; width:100%; height:100%; display:block;"></canvas>
                        </div>
                    `;
                    initOfflineCanvasMap();
                } else {
                    try {
                        initLeafletMap();
                    } catch (e) {
                        console.error("initLeafletMap error:", e);
                        if (window.AndroidInterface && window.AndroidInterface.onMapError) {
                            window.AndroidInterface.onMapError(String(e && e.message ? e.message : e));
                        }
                        document.getElementById('map').innerHTML = `
                            <div id="canvas-host" style="position: relative; width: 100%; height: 100%; overflow: hidden;">
                                <canvas id="offlineCanvas" style="position: absolute; top:0; left:0; width:100%; height:100%; display:block;"></canvas>
                            </div>
                        `;
                        initOfflineCanvasMap();
                    }
                }

                function initOfflineCanvasMap() {
                    var canvas = document.getElementById('offlineCanvas');
                    if (!canvas) return;
                    var ctx = canvas.getContext('2d');
                    
                    var centerX = $defaultLat;
                    var centerY = $defaultLon;
                    var zoomLevel = $leafZoom;
                    
                    function getScale() {
                        return Math.pow(2, zoomLevel) * 256 / 360;
                    }
                    
                    function toPixels(lat, lon) {
                        var scaleFactor = getScale();
                        var x = canvas.width / 2 + (lon - centerY) * scaleFactor * Math.cos(centerX * Math.PI / 180);
                        var y = canvas.height / 2 - (lat - centerX) * scaleFactor;
                        return { x: x, y: y };
                    }
                    
                    function toCoords(px, py) {
                        var scaleFactor = getScale();
                        var lon = centerY + (px - canvas.width / 2) / (scaleFactor * Math.cos(centerX * Math.PI / 180));
                        var lat = centerX - (py - canvas.height / 2) / scaleFactor;
                        return { lat: lat, lon: lon };
                    }
                    
                    function resizeCanvas() {
                        canvas.width = canvas.parentElement.clientWidth;
                        canvas.height = canvas.parentElement.clientHeight;
                        draw();
                    }
                    window.addEventListener('resize', resizeCanvas);
                    setTimeout(resizeCanvas, 200);
                    
                    var isDragging = false;
                    var startX, startY;
                    
                    canvas.addEventListener('mousedown', function(e) {
                        isDragging = true;
                        startX = e.clientX;
                        startY = e.clientY;
                    });
                    
                    canvas.addEventListener('mousemove', function(e) {
                        if (!isDragging) return;
                        var dx = e.clientX - startX;
                        var dy = e.clientY - startY;
                        startX = e.clientX;
                        startY = e.clientY;
                        
                        var dCoords = toCoords(canvas.width/2 - dx, canvas.height/2 - dy);
                        centerX = dCoords.lat;
                        centerY = dCoords.lon;
                        if (window.AndroidInterface && window.AndroidInterface.onCenterChanged) {
                            window.AndroidInterface.onCenterChanged(centerX, centerY);
                        }
                        draw();
                    });
                    
                    canvas.addEventListener('mouseup', function() { isDragging = false; });
                    canvas.addEventListener('mouseleave', function() { isDragging = false; });
                    
                    canvas.addEventListener('wheel', function(e) {
                        if (e.deltaY < 0) {
                            zoomLevel = Math.min(21, zoomLevel + 0.5);
                        } else {
                            zoomLevel = Math.max(2, zoomLevel - 0.5);
                        }
                        draw();
                        e.preventDefault();
                    });
                    
                    var isZooming = false;
                    var startDist = 0;
                    var startZoom = 0;

                    canvas.addEventListener('touchstart', function(e) {
                        if (e.touches.length === 1) {
                            isDragging = true;
                            isZooming = false;
                            startX = e.touches[0].clientX;
                            startY = e.touches[0].clientY;
                        } else if (e.touches.length === 2) {
                            isDragging = false;
                            isZooming = true;
                            var dx = e.touches[0].clientX - e.touches[1].clientX;
                            var dy = e.touches[0].clientY - e.touches[1].clientY;
                            startDist = Math.sqrt(dx * dx + dy * dy);
                            startZoom = zoomLevel;
                        }
                    });
                    canvas.addEventListener('touchmove', function(e) {
                        if (isDragging && e.touches.length === 1) {
                            var dx = e.touches[0].clientX - startX;
                            var dy = e.touches[0].clientY - startY;
                            startX = e.touches[0].clientX;
                            startY = e.touches[0].clientY;
                            var dCoords = toCoords(canvas.width/2 - dx, canvas.height/2 - dy);
                            centerX = dCoords.lat;
                            centerY = dCoords.lon;
                            if (window.AndroidInterface && window.AndroidInterface.onCenterChanged) {
                                window.AndroidInterface.onCenterChanged(centerX, centerY);
                            }
                            draw();
                        } else if (isZooming && e.touches.length === 2) {
                            var dx = e.touches[0].clientX - e.touches[1].clientX;
                            var dy = e.touches[0].clientY - e.touches[1].clientY;
                            var currentDist = Math.sqrt(dx * dx + dy * dy);
                            if (startDist > 0) {
                                var ratio = currentDist / startDist;
                                zoomLevel = startZoom + Math.log2(ratio);
                                zoomLevel = Math.max(3, Math.min(21, zoomLevel));
                                if (window.AndroidInterface && window.AndroidInterface.onZoomChanged) {
                                    window.AndroidInterface.onZoomChanged(Math.round(zoomLevel));
                                }
                                draw();
                            }
                        }
                    });
                    canvas.addEventListener('touchend', function() {
                        isDragging = false;
                        isZooming = false;
                    });
                    canvas.addEventListener('touchcancel', function() {
                        isDragging = false;
                        isZooming = false;
                    });
                    
                    function draw() {
                        ctx.clearRect(0, 0, canvas.width, canvas.height);
                        
                        var isOutdoor = $isOutdoorMode;
                        var gridColor = isOutdoor ? '#CBD5E1' : 'rgba(56, 189, 248, 0.16)';
                        var textColor = isOutdoor ? '#0F172A' : '#60A5FA';
                        
                        ctx.fillStyle = isOutdoor ? '#FFFFFF' : '#0F172A';
                        ctx.fillRect(0, 0, canvas.width, canvas.height);
                        
                        ctx.strokeStyle = gridColor;
                        ctx.lineWidth = 1;
                        ctx.font = '10px monospace';
                        
                        if (window.utmGridEnabled) {
                            var swCoord = toCoords(0, canvas.height);
                            var neCoord = toCoords(canvas.width, 0);
                            
                            var swUtm = latLngToUtm(swCoord.lat, swCoord.lon);
                            var neUtm = latLngToUtm(neCoord.lat, neCoord.lon);
                            
                            var utmZone = swUtm.zone;
                            var isSouthern = swCoord.lat < 0;
                            
                            var spacingUtm = 10000;
                            if (zoomLevel >= 18) spacingUtm = 100;
                            else if (zoomLevel >= 16) spacingUtm = 500;
                            else if (zoomLevel >= 14) spacingUtm = 1000;
                            else if (zoomLevel >= 11) spacingUtm = 5000;
                            else if (zoomLevel >= 9) spacingUtm = 10000;
                            else spacingUtm = 50000;
                            
                            var eStart = Math.floor(Math.min(swUtm.easting, neUtm.easting) / spacingUtm) * spacingUtm;
                            var eEnd = Math.ceil(Math.max(swUtm.easting, neUtm.easting) / spacingUtm) * spacingUtm;
                            var nStart = Math.floor(Math.min(swUtm.northing, neUtm.northing) / spacingUtm) * spacingUtm;
                            var nEnd = Math.ceil(Math.max(swUtm.northing, neUtm.northing) / spacingUtm) * spacingUtm;
                            
                            if (isNaN(eStart) || isNaN(eEnd) || isNaN(nStart) || isNaN(nEnd) || eEnd - eStart <= 0 || nEnd - nStart <= 0) return;
                            
                            ctx.strokeStyle = isOutdoor ? '#0D47A1' : '#38BDF8';
                            ctx.lineWidth = 0.7;
                            if (ctx.setLineDash) ctx.setLineDash([3, 4]);
                            ctx.fillStyle = isOutdoor ? '#0D47A1' : '#60A5FA';
                            ctx.font = '8px monospace';
                            
                            // Draw vertical lines (constant easting)
                            var stepN = (nEnd - nStart) / 4;
                            if (stepN > 0 && isFinite(stepN) && spacingUtm > 0) {
                                for (var e = eStart; e <= eEnd; e += spacingUtm) {
                                    ctx.beginPath();
                                    var first = true;
                                    for (var n = nStart; n <= nEnd; n += stepN) {
                                        var ptC = utmToLatLng(e, n, utmZone, isSouthern);
                                        var ptPx = toPixels(ptC.lat, ptC.lon);
                                        if (first) {
                                            ctx.moveTo(ptPx.x, ptPx.y);
                                            first = false;
                                        } else {
                                            ctx.lineTo(ptPx.x, ptPx.y);
                                        }
                                    }
                                    ctx.stroke();
                                    
                                    // Label
                                    var lblPtC = utmToLatLng(e, nStart + (nEnd - nStart) * 0.1, utmZone, isSouthern);
                                    var lblPtPx = toPixels(lblPtC.lat, lblPtC.lon);
                                    if (lblPtPx.x >= 0 && lblPtPx.x <= canvas.width && lblPtPx.y >= 0 && lblPtPx.y <= canvas.height) {
                                        ctx.fillText((e / 1000).toFixed(0) + 'k E', lblPtPx.x + 4, lblPtPx.y - 4);
                                    }
                                }
                            }
                            
                            // Draw horizontal lines (constant northing)
                            var stepE = (eEnd - eStart) / 4;
                            if (stepE > 0 && isFinite(stepE) && spacingUtm > 0) {
                                for (var n = nStart; n <= nEnd; n += spacingUtm) {
                                    ctx.beginPath();
                                    var first = true;
                                    for (var e = eStart; e <= eEnd; e += stepE) {
                                        var ptC = utmToLatLng(e, n, utmZone, isSouthern);
                                        var ptPx = toPixels(ptC.lat, ptC.lon);
                                        if (first) {
                                            ctx.moveTo(ptPx.x, ptPx.y);
                                            first = false;
                                        } else {
                                            ctx.lineTo(ptPx.x, ptPx.y);
                                        }
                                    }
                                    ctx.stroke();
                                
                                    // Label
                                    var lblPtC = utmToLatLng(eStart + (eEnd - eStart) * 0.1, n, utmZone, isSouthern);
                                    var lblPtPx = toPixels(lblPtC.lat, lblPtC.lon);
                                    if (lblPtPx.x >= 0 && lblPtPx.x <= canvas.width && lblPtPx.y >= 0 && lblPtPx.y <= canvas.height) {
                                        ctx.fillText((n / 1000).toFixed(0) + 'k N', lblPtPx.x + 4, lblPtPx.y - 4);
                                    }
                                }
                            }
                            if (ctx.setLineDash) ctx.setLineDash([]); // Reset
                        } else {
                            var spacing = 0.01;
                            if (zoomLevel > 19) spacing = 0.0001;
                            else if (zoomLevel > 17) spacing = 0.0005;
                            else if (zoomLevel > 15) spacing = 0.001;
                            else if (zoomLevel > 12) spacing = 0.005;
                            else if (zoomLevel > 9) spacing = 0.02;
                            else if (zoomLevel > 6) spacing = 0.1;
                            else spacing = 0.5;
                            
                            var latStart = Math.floor((centerX - 1) / spacing) * spacing;
                            var latEnd = Math.ceil((centerX + 1) / spacing) * spacing;
                            var lonStart = Math.floor((centerY - 1.5) / spacing) * spacing;
                            var lonEnd = Math.ceil((centerY + 1.5) / spacing) * spacing;
                            
                            for (var lat = latStart; lat < latEnd; lat += spacing) {
                                var pt = toPixels(lat, centerY);
                                if (pt.y >= 0 && pt.y <= canvas.height) {
                                    ctx.beginPath();
                                    ctx.moveTo(0, pt.y);
                                    ctx.lineTo(canvas.width, pt.y);
                                    ctx.stroke();
                                    ctx.fillStyle = textColor;
                                    ctx.fillText(lat.toFixed(7) + '°N', 8, pt.y - 4);
                                }
                            }
                            
                            for (var lon = lonStart; lon < lonEnd; lon += spacing) {
                                var pt = toPixels(centerX, lon);
                                if (pt.x >= 0 && pt.x <= canvas.width) {
                                    ctx.beginPath();
                                    ctx.moveTo(pt.x, 0);
                                    ctx.lineTo(pt.x, canvas.height);
                                    ctx.stroke();
                                    ctx.fillStyle = textColor;
                                    ctx.fillText(lon.toFixed(7) + '°E', pt.x + 4, canvas.height - 8);
                                }
                            }
                        }
                        
                        ctx.strokeStyle = isOutdoor ? '#0D47A1' : '#38BDF8';
                        ctx.lineWidth = 1.2;
                        ctx.beginPath();
                        ctx.arc(canvas.width/2, canvas.height/2, 12, 0, 2*Math.PI);
                        ctx.stroke();
                        ctx.beginPath();
                        ctx.moveTo(canvas.width/2 - 20, canvas.height/2);
                        ctx.lineTo(canvas.width/2 + 20, canvas.height/2);
                        ctx.moveTo(canvas.width/2, canvas.height/2 - 20);
                        ctx.lineTo(canvas.width/2, canvas.height/2 + 20);
                        ctx.stroke();

                        if ($showOfflineBoundaries) {
                            var regions = $downloadedRegionsJson;
                            regions.forEach(function(reg) {
                                var pMin = toPixels(reg.minLat, reg.minLon);
                                var pMax = toPixels(reg.maxLat, reg.maxLon);
                                
                                var x = Math.min(pMin.x, pMax.x);
                                var y = Math.min(pMin.y, pMax.y);
                                var w = Math.abs(pMin.x - pMax.x);
                                var h = Math.abs(pMin.y - pMax.y);
                                
                                ctx.save();
                                ctx.strokeStyle = '#15803D';
                                ctx.lineWidth = 1.8;
                                ctx.setLineDash([4, 4]);
                                ctx.strokeRect(x, y, w, h);
                                
                                ctx.fillStyle = 'rgba(21, 128, 61, 0.08)';
                                ctx.fillRect(x, y, w, h);
                                
                                ctx.fillStyle = '#15803D';
                                ctx.font = 'bold 8px monospace';
                                ctx.fillText(reg.name + ' [OFFLINE SECTOR]', x + 6, y + 12);
                                ctx.restore();
                            });
                        }

                        if ($offlineModeForce) {
                            ctx.fillStyle = 'rgba(255, 167, 38, 0.95)';
                            ctx.fillRect(canvas.width / 2 - 120, 10, 240, 20);
                            ctx.strokeStyle = '#FF9100';
                            ctx.lineWidth = 1;
                            ctx.strokeRect(canvas.width / 2 - 120, 10, 240, 20);
                            
                            ctx.fillStyle = '#000000';
                            ctx.font = 'bold 8px monospace';
                            ctx.textAlign = 'center';
                            ctx.fillText('⚠️ OFFLINE CONTINUITY WORKSPACE ENFORCED', canvas.width / 2, 22);
                            ctx.textAlign = 'start';
                        }
                        
                        var contacts = $contactsJson;
                        contacts.forEach(function(c) {
                            if (c.latlngs && c.latlngs.length > 1) {
                                ctx.beginPath();
                                ctx.strokeStyle = c.color;
                                ctx.lineWidth = c.type === 'FAULT_CONTACT' ? 3 : 2;
                                var first = toPixels(c.latlngs[0][0], c.latlngs[0][1]);
                                ctx.moveTo(first.x, first.y);
                                for (var i = 1; i < c.latlngs.length; i++) {
                                    var pt = toPixels(c.latlngs[i][0], c.latlngs[i][1]);
                                    ctx.lineTo(pt.x, pt.y);
                                }
                                ctx.stroke();
                            }
                        });

                        var imported = $importedJson;
                        imported.forEach(function(feat) {
                            if (feat.coords && feat.coords.length > 0) {
                                if (feat.type === 'Point') {
                                    var pt = toPixels(feat.coords[0][0], feat.coords[0][1]);
                                    ctx.beginPath();
                                    ctx.arc(pt.x, pt.y, 5, 0, 2 * Math.PI);
                                    ctx.fillStyle = feat.color;
                                    ctx.fill();
                                    ctx.strokeStyle = '#FFFFFF';
                                    ctx.lineWidth = 1;
                                    ctx.stroke();
                                    ctx.fillStyle = isOutdoor ? '#000000' : '#FFFFFF';
                                    ctx.font = '8px monospace';
                                    ctx.fillText('📌 ' + feat.name, pt.x + 8, pt.y + 3);
                                } else {
                                    ctx.beginPath();
                                    ctx.strokeStyle = feat.color;
                                    ctx.lineWidth = 2.5;
                                    var first = toPixels(feat.coords[0][0], feat.coords[0][1]);
                                    ctx.moveTo(first.x, first.y);
                                    for (var i = 1; i < feat.coords.length; i++) {
                                        var pt = toPixels(feat.coords[i][0], feat.coords[i][1]);
                                        ctx.lineTo(pt.x, pt.y);
                                    }
                                    if (feat.type === 'Polygon') {
                                        ctx.closePath();
                                        ctx.globalAlpha = 0.15;
                                        ctx.fillStyle = feat.color;
                                        ctx.fill();
                                        ctx.globalAlpha = 1.0;
                                    }
                                    ctx.stroke();
                                }
                            }
                        });
                        
                        var tracks = $trackJson;
                        if (tracks.length > 1) {
                            ctx.beginPath();
                            ctx.strokeStyle = '#FF3D00';
                            ctx.lineWidth = 3;
                            var startPt = toPixels(tracks[0].lat, tracks[0].lon);
                            ctx.moveTo(startPt.x, startPt.y);
                            for (var j = 1; j < tracks.length; j++) {
                                var pt = toPixels(tracks[j].lat, tracks[j].lon);
                                ctx.lineTo(pt.x, pt.y);
                            }
                            ctx.stroke();
                        }
                        
                        var targetHalos = $targetHalosJson;
                        targetHalos.forEach(function(th) {
                            var tpt = toPixels(th.lat, th.lon);
                            if (tpt.x < -30 || tpt.x > canvas.width + 30 || tpt.y < -30 || tpt.y > canvas.height + 30) return;
                            ctx.save();
                            ctx.beginPath();
                            ctx.arc(tpt.x, tpt.y, th.score >= 65 ? 20 : 14, 0, 2 * Math.PI);
                            ctx.strokeStyle = th.color;
                            ctx.lineWidth = 2.5;
                            ctx.stroke();
                            ctx.globalAlpha = 0.16;
                            ctx.fillStyle = th.color;
                            ctx.fill();
                            ctx.restore();
                        });

                        var soilPoints = $soilGridJson;
                        soilPoints.forEach(function(sp) {
                            var spt = toPixels(sp.lat, sp.lon);
                            if (spt.x < -20 || spt.x > canvas.width + 20 || spt.y < -20 || spt.y > canvas.height + 20) return;
                            ctx.fillStyle = sp.color;
                            ctx.fillRect(spt.x - 4, spt.y - 4, 8, 8);
                            ctx.strokeStyle = '#FFFFFF';
                            ctx.lineWidth = 1;
                            ctx.strokeRect(spt.x - 4, spt.y - 4, 8, 8);
                            ctx.fillStyle = isOutdoor ? '#0F172A' : '#E2E8F0';
                            ctx.font = '8px monospace';
                            ctx.fillText(sp.code, spt.x + 6, spt.y + 3);
                        });

                        // Offline Canvas: Boreholes & azimuth traces
                        var boreholePoints = $boreholesJson;
                        boreholePoints.forEach(function(bh) {
                            var bp = toPixels(bh.lat, bh.lon);
                            var ep = toPixels(bh.endLat, bh.endLon);
                            ctx.save();
                            ctx.strokeStyle = '#7C3AED';
                            ctx.lineWidth = 2;
                            ctx.setLineDash([5, 4]);
                            ctx.beginPath();
                            ctx.moveTo(bp.x, bp.y);
                            ctx.lineTo(ep.x, ep.y);
                            ctx.stroke();
                            ctx.setLineDash([]);
                            ctx.fillStyle = '#7C3AED';
                            ctx.beginPath();
                            ctx.arc(bp.x, bp.y, 6, 0, 2 * Math.PI);
                            ctx.fill();
                            ctx.strokeStyle = '#FFFFFF';
                            ctx.lineWidth = 1.5;
                            ctx.stroke();
                            ctx.fillStyle = isOutdoor ? '#4C1D95' : '#DDD6FE';
                            ctx.font = 'bold 9px monospace';
                            ctx.fillText('BH ' + bh.code, bp.x + 8, bp.y + 3);
                            ctx.restore();
                        });

                        // Offline Canvas: Lab/Hand Samples (diamonds)
                        var samplePoints = $samplesJson;
                        samplePoints.forEach(function(sm, idx) {
                            var sp2 = toPixels(sm.lat, sm.lon);
                            var ox = sm.fallback ? 10 : 0;
                            var oy = sm.fallback ? (-8 - (idx % 3) * 6) : 0;
                            var sx = sp2.x + ox, sy = sp2.y + oy;
                            if (sx < -20 || sx > canvas.width + 20 || sy < -20 || sy > canvas.height + 20) return;
                            ctx.save();
                            ctx.fillStyle = sm.color;
                            ctx.strokeStyle = '#FFFFFF';
                            ctx.lineWidth = 1;
                            ctx.beginPath();
                            ctx.moveTo(sx, sy - 5);
                            ctx.lineTo(sx + 5, sy);
                            ctx.lineTo(sx, sy + 5);
                            ctx.lineTo(sx - 5, sy);
                            ctx.closePath();
                            ctx.fill();
                            ctx.stroke();
                            ctx.restore();
                        });

                        // Offline Canvas: Compass Logs (cyan structural ticks)
                        var compassPts = $compassJson;
                        compassPts.forEach(function(cp) {
                            var ptc = toPixels(cp.lat, cp.lon);
                            ctx.save();
                            ctx.translate(ptc.x, ptc.y);
                            ctx.rotate((cp.strike - 90) * Math.PI / 180);
                            ctx.strokeStyle = '#0891B2';
                            ctx.lineWidth = 2;
                            ctx.beginPath();
                            ctx.moveTo(-10, 0);
                            ctx.lineTo(10, 0);
                            ctx.stroke();
                            ctx.restore();
                        });

                        // Offline Canvas: Rock Mechanics badges
                        var rmPts = $rockMechJson;
                        rmPts.forEach(function(rm) {
                            var rmp = toPixels(rm.lat, rm.lon);
                            ctx.save();
                            ctx.fillStyle = rm.color;
                            ctx.fillRect(rmp.x + 8, rmp.y - 20, 44, 12);
                            ctx.fillStyle = '#FFFFFF';
                            ctx.font = 'bold 8px monospace';
                            ctx.fillText(rm.badge, rmp.x + 11, rmp.y - 11);
                            ctx.restore();
                        });

                        var stations = $stationsJson;
                        stations.forEach(function(st) {
                            var pt = toPixels(st.lat, st.lon);
                            if (pt.x < -20 || pt.x > canvas.width + 20 || pt.y < -20 || pt.y > canvas.height + 20) return;
                            
                            ctx.save();
                            ctx.translate(pt.x, pt.y);
                            
                            if (st.strike >= 0 && st.dip >= 0) {
                                var rotRad = (st.strike - 90) * Math.PI / 180;
                                ctx.rotate(rotRad);
                                var symbolCol = '#FFB300';
                                var sLower = st.type.toLowerCase();
                                if (sLower.includes('fault')) symbolCol = '#FF3D00';
                                else if (sLower.includes('joint')) symbolCol = '#6A1B9A';
                                else if (sLower.includes('foli')) symbolCol = '#E040FB';
                                
                                ctx.strokeStyle = symbolCol;
                                ctx.lineWidth = 3;
                                ctx.beginPath();
                                ctx.moveTo(-15, 0);
                                ctx.lineTo(15, 0);
                                ctx.stroke();
                                ctx.beginPath();
                                ctx.moveTo(0, 0);
                                ctx.lineTo(0, 8);
                                ctx.stroke();
                                ctx.restore();
                                
                                ctx.fillStyle = symbolCol;
                                ctx.font = 'bold 9px monospace';
                                ctx.fillText(st.dip, pt.x + 8, pt.y + 12);
                                ctx.fillStyle = isOutdoor ? '#0D47A1' : '#60A5FA';
                                ctx.fillText(st.code, pt.x + 8, pt.y - 6);
                            } else {
                                ctx.restore();
                                ctx.fillStyle = '#FF9100';
                                ctx.beginPath();
                                ctx.arc(pt.x, pt.y, 4, 0, 2*Math.PI);
                                ctx.fill();
                                ctx.strokeStyle = '#FFFFFF';
                                ctx.lineWidth = 1;
                                ctx.stroke();
                                
                                ctx.fillStyle = isOutdoor ? '#0F172A' : '#FFFFFF';
                                ctx.font = '9px sans-serif';
                                ctx.fillText(st.code, pt.x + 6, pt.y - 2);
                            }
                        });
                        
                        var gpsPt = toPixels($safeCurrentLat, $safeCurrentLon);
                        if (gpsPt.x >= 0 && gpsPt.x <= canvas.width && gpsPt.y >= 0 && gpsPt.y <= canvas.height) {
                            ctx.beginPath();
                            ctx.arc(gpsPt.x, gpsPt.y, 16, 0, 2*Math.PI);
                            ctx.fillStyle = isOutdoor ? 'rgba(13,71,161,0.16)' : 'rgba(56,189,248,0.18)';
                            ctx.fill();
                            ctx.beginPath();
                            ctx.arc(gpsPt.x, gpsPt.y, 5, 0, 2*Math.PI);
                            ctx.fillStyle = isOutdoor ? '#0D47A1' : '#38BDF8';
                            ctx.fill();
                            ctx.strokeStyle = '#FFFFFF';
                            ctx.lineWidth = 1.5;
                            ctx.stroke();
                        }

                        // --- ACCURATE MILITARY DUAL SCALE BAR (METERS vs KILOMETERS) ---
                        ctx.save();
                        var scaleWidthDesired = 120; 
                        var latRad = centerX * Math.PI / 180;
                        var metersPerPx = (156543 * Math.cos(latRad)) / Math.pow(2, zoomLevel);
                        var rawMeters = scaleWidthDesired * metersPerPx;
                        
                        var niceMeters = 10;
                        var niceOptions = [1, 2, 5, 10, 20, 50, 100, 250, 500, 1000, 2000, 5000, 10000, 20000, 50000, 100000, 250000, 500000];
                        for (var i = 0; i < niceOptions.length; i++) {
                            niceMeters = niceOptions[i];
                            if (niceMeters >= rawMeters * 0.7) {
                                break;
                            }
                        }
                        
                        var pxWidth = niceMeters / metersPerPx;
                        var barX = 15;
                        var barY = canvas.height - 40;
                        
                        ctx.strokeStyle = '#0D47A1';
                        ctx.fillStyle = '#0A2E6E';
                        ctx.lineWidth = 2;
                        
                        ctx.beginPath();
                        ctx.moveTo(barX, barY - 5);
                        ctx.lineTo(barX, barY + 5);
                        ctx.moveTo(barX, barY);
                        ctx.lineTo(barX + pxWidth, barY);
                        ctx.moveTo(barX + pxWidth, barY - 5);
                        ctx.lineTo(barX + pxWidth, barY + 5);
                        
                        ctx.moveTo(barX + pxWidth / 2, barY);
                        ctx.lineTo(barX + pxWidth / 2, barY + 3);
                        ctx.stroke();
                        
                        ctx.font = 'bold 9px monospace';
                        var mLabel = niceMeters + " m";
                        var kmLabel = (niceMeters >= 1000) ? ((niceMeters / 1000) + " km") : "";
                        var comparisonText = kmLabel ? mLabel + " / " + kmLabel : mLabel;
                        ctx.fillText(comparisonText, barX, barY - 8);
                        ctx.restore();
                    }
                    
                    window.updateLiveLocation = function(lat, lon, accuracy, isRealPos, lockCenter, leafZoom) {
                        if (lockCenter) {
                            centerX = lat;
                            centerY = lon;
                        }
                        draw();
                    };
                    window.setUtmGridVisible = function(visible) {
                        window.utmGridEnabled = visible;
                        draw();
                    };
                    window.updateNavigationLine = function(sLat, sLon, dLat, dLon, show) {};
                    resizeCanvas();
                }

                var map = null;
                function initLeafletMap() {
                    map = L.map('map', {
                        zoomControl: false,
                        attributionControl: false,
                        touchZoom: true,
                        doubleClickZoom: true,
                        boxZoom: true
                    }).setView([$defaultLat, $defaultLon], $leafZoom);
                    setTimeout(function() { if (map) map.invalidateSize(true); }, 150);
                    setTimeout(function() { if (map) map.invalidateSize(true); }, 600);

                    L.control.scale({
                        position: 'bottomleft',
                        metric: true,
                        imperial: false
                    }).addTo(map);

                    // Custom Dual Scale Controller (Comparing Meters vs Kilometers for military precision)
                    function updateDualScale() {
                        var center = map.getCenter();
                        var lat = center.lat;
                        var zoom = map.getZoom();
                        var widthInPx = 100;
                        var metersPerPx = 156543.03392 * Math.cos(lat * Math.PI / 180) / Math.pow(2, zoom);
                        var rawMeters = widthInPx * metersPerPx;
                        
                        var niceMeters = 10;
                        var niceOptions = [1, 2, 5, 10, 20, 50, 100, 250, 500, 1000, 2000, 5000, 10000, 20000, 50000, 100000, 250000, 500000];
                        for (var i = 0; i < niceOptions.length; i++) {
                            niceMeters = niceOptions[i];
                            if (niceMeters >= rawMeters * 0.7) {
                                break;
                            }
                        }
                        var targetPxWidth = niceMeters / metersPerPx;
                        
                        // English Scale Labels
                        var mLabel = niceMeters + " m";
                        var kmLabel = (niceMeters >= 1000) ? ((niceMeters / 1000) + " km") : "";
                        var comparisonText = kmLabel ? mLabel + " ⇄ " + kmLabel : mLabel;
                        
                        var scaleBar = document.getElementById('dual-scale-bar');
                        var scaleLabel = document.getElementById('dual-scale-label');
                        if (scaleBar && scaleLabel) {
                            scaleBar.style.width = targetPxWidth + "px";
                            scaleLabel.innerText = comparisonText;
                        }
                    }
                    map.on('move', updateDualScale);
                    map.on('zoomend', updateDualScale);
                    setTimeout(updateDualScale, 200);

                    // --- LIVE CENTER COORDINATES UPDATE ---
                    function updateCenterCoordinates() {
                        var center = map.getCenter();
                        var lat = center.lat;
                        var lon = center.lng;
                        var utm = latLngToUtm(lat, lon);
                        var zoneChar = (lat >= 0) ? 'N' : 'S';
                        
                        var latLabel = document.getElementById('latlon-label');
                        var utmLabel = document.getElementById('utm-label');
                        if (latLabel) {
                            latLabel.innerText = "Lat: " + lat.toFixed(5) + "° | Lon: " + lon.toFixed(5) + "°";
                        }
                        if (utmLabel) {
                            utmLabel.innerText = "UTM: Zone " + utm.zone + zoneChar + " • " + Math.round(utm.easting).toLocaleString() + " E • " + Math.round(utm.northing).toLocaleString() + " N";
                        }
                    }
                    map.on('move', updateCenterCoordinates);
                    setTimeout(updateCenterCoordinates, 300);

                    // --- GEOLOGICAL LEGEND TOGGLE ---
                    window.legendCollapsed = false;
                    window.toggleLegend = function() {
                        window.legendCollapsed = !window.legendCollapsed;
                        var content = document.getElementById('legend-content');
                        var icon = document.getElementById('legend-toggle-icon');
                        if (content && icon) {
                            if (window.legendCollapsed) {
                                content.style.display = 'none';
                                icon.innerText = '▲';
                            } else {
                                content.style.display = 'flex';
                                icon.innerText = '▼';
                            }
                        }
                    };

                    // --- TOAST NOTIFICATIONS ---
                    window.toastTimeout = null;
                    window.showToast = function(text) {
                        var toast = document.getElementById('map-toast');
                        if (!toast) return;
                        toast.innerText = text;
                        toast.style.opacity = '1';
                        clearTimeout(window.toastTimeout);
                        window.toastTimeout = setTimeout(function() {
                            toast.style.opacity = '0';
                        }, 3500);
                    };

                    // --- DISTANCE MEASURING RULER TOOL ---
                    window.isRulerMode = false;
                    window.rulerPoints = [];
                    window.rulerMarkers = [];
                    window.rulerPolyline = null;
                    window.rulerTempLine = null;

                    window.toggleRulerMode = function() {
                        if (window.isAreaMode) {
                            window.toggleAreaMode();
                        }
                        window.isRulerMode = !window.isRulerMode;
                        var btn = document.getElementById('ruler-btn');
                        if (window.isRulerMode) {
                            if (btn) {
                                btn.style.background = '$scaleBorderColor';
                                btn.style.color = (typeof isOutdoorMode !== 'undefined' && isOutdoorMode) ? '#ffffff' : '#0F172A';
                            }
                            if (map && map.getContainer()) {
                                map.getContainer().style.cursor = 'crosshair';
                            }
                            var clearBtn = document.getElementById('clear-ruler-btn');
                            if (clearBtn) clearBtn.style.display = 'flex';
                            window.showToast("📏 Distance ruler active. Tap map points to measure.");
                        } else {
                            window.resetRulerModeUI();
                        }
                    };

                    window.resetRulerModeUI = function() {
                        window.isRulerMode = false;
                        var btn = document.getElementById('ruler-btn');
                        if (btn) {
                            btn.style.background = '$scaleBg';
                            btn.style.color = '$scaleTextColor';
                        }
                        if (map && map.getContainer()) {
                            map.getContainer().style.cursor = '';
                        }
                        if (window.rulerTempLine && map) {
                            map.removeLayer(window.rulerTempLine);
                            window.rulerTempLine = null;
                        }
                    };

                    // --- AREA MEASURING POLYGON TOOL ---
                    window.isAreaMode = false;
                    window.areaPoints = [];
                    window.areaMarkers = [];
                    window.areaPolygon = null;
                    window.areaTempPolygon = null;

                    window.toggleAreaMode = function() {
                        if (window.isRulerMode) {
                            window.toggleRulerMode();
                        }
                        window.isAreaMode = !window.isAreaMode;
                        var btn = document.getElementById('area-btn');
                        if (window.isAreaMode) {
                            if (btn) {
                                btn.style.background = '$scaleBorderColor';
                                btn.style.color = (typeof isOutdoorMode !== 'undefined' && isOutdoorMode) ? '#ffffff' : '#0F172A';
                            }
                            if (map && map.getContainer()) {
                                map.getContainer().style.cursor = 'crosshair';
                            }
                            var clearBtn = document.getElementById('clear-ruler-btn');
                            if (clearBtn) clearBtn.style.display = 'flex';
                            window.showToast("📐 Area tool active. Tap boundary vertices on the map.");
                        } else {
                            window.resetAreaModeUI();
                        }
                    };

                    window.resetAreaModeUI = function() {
                        window.isAreaMode = false;
                        var btn = document.getElementById('area-btn');
                        if (btn) {
                            btn.style.background = '$scaleBg';
                            btn.style.color = '$scaleTextColor';
                        }
                        if (map && map.getContainer()) {
                            map.getContainer().style.cursor = '';
                        }
                        if (window.areaTempPolygon && map) {
                            map.removeLayer(window.areaTempPolygon);
                            window.areaTempPolygon = null;
                        }
                    };

                    window.clearMeasurements = function() {
                        // Clear distance ruler
                        window.rulerPoints = [];
                        if (map) {
                            window.rulerMarkers.forEach(function(m) { map.removeLayer(m); });
                            if (window.rulerPolyline) { map.removeLayer(window.rulerPolyline); }
                            if (window.rulerTempLine) { map.removeLayer(window.rulerTempLine); }
                        }
                        window.rulerMarkers = [];
                        window.rulerPolyline = null;
                        window.rulerTempLine = null;

                        // Clear area polygon
                        window.areaPoints = [];
                        if (map) {
                            window.areaMarkers.forEach(function(m) { map.removeLayer(m); });
                            if (window.areaPolygon) { map.removeLayer(window.areaPolygon); }
                            if (window.areaTempPolygon) { map.removeLayer(window.areaTempPolygon); }
                        }
                        window.areaMarkers = [];
                        window.areaPolygon = null;
                        window.areaTempPolygon = null;
                        
                        var clearBtn = document.getElementById('clear-ruler-btn');
                        if (clearBtn) clearBtn.style.display = 'none';
                        var distDisplay = document.getElementById('ruler-distance-display');
                        if (distDisplay) distDisplay.style.display = 'none';
                        
                        window.resetRulerModeUI();
                        window.resetAreaModeUI();
                        window.showToast("🧹 All distance & area measurements cleared.");
                    };

                    window.updateRulerDistance = function() {
                        if (window.rulerPoints.length < 2) return;
                        var totalDist = 0;
                        for (var i = 0; i < window.rulerPoints.length - 1; i++) {
                            totalDist += window.rulerPoints[i].distanceTo(window.rulerPoints[i+1]);
                        }
                        var displayStr = "";
                        if (totalDist < 1000) {
                            displayStr = "Distance: " + Math.round(totalDist).toLocaleString() + " m";
                        } else {
                            var km = (totalDist / 1000).toFixed(2);
                            displayStr = "Distance: " + parseFloat(km).toLocaleString() + " km (" + Math.round(totalDist).toLocaleString() + " m)";
                        }
                        var displayDiv = document.getElementById('ruler-distance-display');
                        if (displayDiv) {
                            displayDiv.innerText = displayStr;
                            displayDiv.style.display = 'block';
                        }
                    };

                    function calculatePolygonArea(latlngs) {
                        if (latlngs.length < 3) return 0;
                        var utmPoints = latlngs.map(function(ll) {
                            return latLngToUtm(ll.lat, ll.lng);
                        });
                        var area = 0;
                        var j = utmPoints.length - 1;
                        for (var i = 0; i < utmPoints.length; i++) {
                            area += (utmPoints[j].easting + utmPoints[i].easting) * (utmPoints[j].northing - utmPoints[i].northing);
                            j = i;
                        }
                        return Math.abs(area / 2.0);
                    }

                    window.updateAreaCalculation = function() {
                        var displayDiv = document.getElementById('ruler-distance-display');
                        if (!displayDiv) return;
                        
                        if (window.areaPoints.length < 3) {
                            displayDiv.innerText = "📐 Boundary Points: " + window.areaPoints.length + " (min 3 required)";
                            displayDiv.style.display = 'block';
                            return;
                        }
                        
                        var areaSqMeters = calculatePolygonArea(window.areaPoints);
                        var displayStr = "";
                        if (areaSqMeters < 10000) {
                            displayStr = "Area: " + Math.round(areaSqMeters).toLocaleString() + " m²";
                        } else {
                            var hectares = (areaSqMeters / 10000).toFixed(2);
                            var sqKm = (areaSqMeters / 1000000).toFixed(4);
                            displayStr = "Area: " + parseFloat(hectares).toLocaleString() + " ha (" + parseFloat(sqKm).toLocaleString() + " km²)";
                        }
                        displayDiv.innerText = displayStr;
                        displayDiv.style.display = 'block';
                    };

                    map.on('click', function(e) {
                        if (window.isRulerMode) {
                            var latlng = e.latlng;
                            window.rulerPoints.push(latlng);

                            var marker = L.circleMarker(latlng, {
                                radius: 6,
                                fillColor: '$scaleBorderColor',
                                color: '#ffffff',
                                weight: 2,
                                opacity: 1,
                                fillOpacity: 0.9
                            }).addTo(map);

                            window.rulerMarkers.push(marker);

                            if (window.rulerPoints.length > 1) {
                                if (window.rulerPolyline) {
                                    window.rulerPolyline.setLatLngs(window.rulerPoints);
                                } else {
                                    window.rulerPolyline = L.polyline(window.rulerPoints, {
                                        color: '$scaleBorderColor',
                                        weight: 3.5,
                                        dashArray: '6, 6'
                                    }).addTo(map);
                                }
                            }
                            window.updateRulerDistance();
                        } else if (window.isAreaMode) {
                            var latlng = e.latlng;
                            window.areaPoints.push(latlng);

                            var marker = L.circleMarker(latlng, {
                                radius: 6,
                                fillColor: '#ff3d00',
                                color: '#ffffff',
                                weight: 2,
                                opacity: 1,
                                fillOpacity: 0.9
                            }).addTo(map);

                            window.areaMarkers.push(marker);

                            if (window.areaPoints.length > 1) {
                                if (window.areaPolygon) {
                                    window.areaPolygon.setLatLngs(window.areaPoints);
                                } else {
                                    window.areaPolygon = L.polygon(window.areaPoints, {
                                        color: '#ff3d00',
                                        fillColor: '#ff3d00',
                                        weight: 3,
                                        fillOpacity: 0.25
                                    }).addTo(map);
                                }
                            }
                            window.updateAreaCalculation();
                        }
                    });

                    map.on('mousemove', function(e) {
                        if (window.isRulerMode && window.rulerPoints.length > 0) {
                            var latlng = e.latlng;
                            if (window.rulerTempLine) {
                                window.rulerTempLine.setLatLngs([window.rulerPoints[window.rulerPoints.length - 1], latlng]);
                            } else {
                                window.rulerTempLine = L.polyline([window.rulerPoints[window.rulerPoints.length - 1], latlng], {
                                    color: '$scaleBorderColor',
                                    weight: 2,
                                    dashArray: '3, 6',
                                    opacity: 0.6
                                }).addTo(map);
                            }
                        } else if (window.isAreaMode && window.areaPoints.length > 0) {
                            var latlng = e.latlng;
                            var tempPts = window.areaPoints.concat([latlng]);
                            if (window.areaTempPolygon) {
                                window.areaTempPolygon.setLatLngs(tempPts);
                            } else {
                                window.areaTempPolygon = L.polygon(tempPts, {
                                    color: '#ff3d00',
                                    fillColor: '#ff3d00',
                                    weight: 1.5,
                                    dashArray: '3, 5',
                                    fillOpacity: 0.1,
                                    opacity: 0.5
                                }).addTo(map);
                            }
                        }
                    });

                function resolveSubdomainsFor(u) {
                    var lu = String(u || '').toLowerCase();
                    if (lu.indexOf('mt{s}.google') !== -1) return ['0', '1', '2', '3'];
                    if (lu.indexOf('sat0{s}.maps.yandex') !== -1) return ['1', '2', '3', '4'];
                    if (lu.indexOf('virtualearth.net') !== -1) return ['0', '1', '2', '3'];
                    if (lu.indexOf('basemaps.cartocdn.com') !== -1) return ['a', 'b', 'c', 'd'];
                    if (lu.indexOf('{s}.tile.openstreetmap') !== -1 || lu.indexOf('{s}.tile.opentopomap') !== -1) return ['a', 'b', 'c'];
                    return ['a', 'b', 'c'];
                }

                var primaryTileUrl = '${escapeJsJson(tileUrl)}';
                var autoFailoverChain = [
                    { name: 'Primary', url: primaryTileUrl, maxNativeZoom: $baseMaxNativeZoom },
                    { name: 'Esri Sat', url: 'https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}', maxNativeZoom: 19 },
                    { name: 'CARTO', url: 'https://a.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}.png', maxNativeZoom: 19 },
                    { name: 'OSM', url: 'https://tile.openstreetmap.org/{z}/{x}/{y}.png', maxNativeZoom: 19 },
                    { name: 'Esri Topo', url: 'https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/{z}/{y}/{x}', maxNativeZoom: 19 },
                    { name: 'Google Road', url: 'https://mt1.google.com/vt/lyrs=m&x={x}&y={y}&z={z}', maxNativeZoom: 20 },
                    { name: 'Proxy Esri', url: 'https://sas.local/sas_esri_sat/{z}/{x}/{y}.tile', maxNativeZoom: 19 }
                ];
                var activeFailoverIdx = 0;
                var baseTileLoadedCount = 0;
                var baseTileErrorCount = 0;
                var lastTileStatusPush = 0;
                function reportTileStatus(force) {
                    var now = Date.now();
                    if (!force && now - lastTileStatusPush < 400) return;
                    lastTileStatusPush = now;
                    if (window.AndroidInterface && window.AndroidInterface.onTileLoadStatus) {
                        window.AndroidInterface.onTileLoadStatus(baseTileLoadedCount, baseTileErrorCount);
                    }
                }

                function mountBaseLayer(idx) {
                    if (window.baseTileLayer && map.hasLayer(window.baseTileLayer)) {
                        map.removeLayer(window.baseTileLayer);
                    }
                    var spec = autoFailoverChain[idx] || autoFailoverChain[0];
                    baseTileLoadedCount = 0;
                    baseTileErrorCount = 0;
                    window.baseTileLayer = L.tileLayer(spec.url, {
                        maxZoom: 21,
                        maxNativeZoom: spec.maxNativeZoom || 19,
                        subdomains: resolveSubdomainsFor(spec.url),
                        opacity: $baseMapOpacity,
                        updateWhenIdle: false,
                        keepBuffer: 2
                    });
                    window.baseTileLayer.on('tileload', function() {
                        baseTileLoadedCount++;
                        reportTileStatus(baseTileLoadedCount === 1);
                    });
                    window.baseTileLayer.on('tileerror', function() {
                        baseTileErrorCount++;
                        if (!$offlineModeForce && baseTileLoadedCount === 0 && baseTileErrorCount >= 4 && activeFailoverIdx < autoFailoverChain.length - 1) {
                            activeFailoverIdx++;
                            while (activeFailoverIdx < autoFailoverChain.length && autoFailoverChain[activeFailoverIdx].url === primaryTileUrl) {
                                activeFailoverIdx++;
                            }
                            if (activeFailoverIdx < autoFailoverChain.length) {
                                if (window.showToast) {
                                    window.showToast("Switching map server to " + autoFailoverChain[activeFailoverIdx].name + "...");
                                }
                                mountBaseLayer(activeFailoverIdx);
                                return;
                            }
                        }
                        reportTileStatus(baseTileErrorCount <= 3 || activeFailoverIdx >= autoFailoverChain.length - 1);
                    });
                    window.baseTileLayer.addTo(map);
                }

                mountBaseLayer(0);
                window.retryBaseTiles = function() {
                    activeFailoverIdx = 0;
                    mountBaseLayer(0);
                    reportTileStatus(true);
                };

                // Add active SAS.Planet transparent overlay layers (asLayer=1)
                var sasOverlays = $sasOverlaysJson;
                sasOverlays.forEach(function(ov) {
                    L.tileLayer('https://sas.local/' + encodeURIComponent(ov.id) + '/{z}/{x}/{y}.tile', {
                        maxZoom: 21,
                        maxNativeZoom: ov.maxNativeZoom || 19,
                        opacity: ov.opacity,
                        zIndex: 90
                    }).addTo(map);
                });

                // Add active MBTiles overlays
                var activeMbtiles = $activeMbtilesJson;
                activeMbtiles.forEach(function(item) {
                    L.tileLayer('https://mbtiles.local/' + encodeURIComponent(item.name) + '/{z}/{x}/{y}.png', {
                        maxZoom: 21,
                        maxNativeZoom: item.maxNativeZoom || 19,
                        opacity: item.opacity,
                        zIndex: 100
                    }).addTo(map);
                });

                // Add active Calibrated Geological Map Overlays (Ground Overlays)
                var calibratedMaps = $calibratedMapsJson;
                calibratedMaps.forEach(function(cm) {
                    var bounds = [[cm.southLat, cm.westLon], [cm.northLat, cm.eastLon]];
                    L.imageOverlay('https://georef.local/' + encodeURIComponent(cm.fileName), bounds, {
                        opacity: cm.opacity,
                        zIndex: 105,
                        interactive: false
                    }).addTo(map);
                });

                if ($offlineModeForce) {
                    var banner = document.createElement('div');
                    banner.style.position = 'absolute';
                    banner.style.top = '10px';
                    banner.style.left = '50%';
                    banner.style.transform = 'translateX(-50%)';
                    banner.style.background = 'rgba(255, 167, 38, 0.95)';
                    banner.style.color = '#000000';
                    banner.style.padding = '4px 10px';
                    banner.style.borderRadius = '20px';
                    banner.style.fontSize = '9px';
                    banner.style.fontWeight = 'bold';
                    banner.style.fontFamily = 'monospace';
                    banner.style.zIndex = '1000';
                    banner.style.border = '1px solid #ff9100';
                    banner.innerText = '⚠️ OFFLINE COGNIZANCE SAFE WORKSPACE ACTIVE';
                    document.body.appendChild(banner);
                }

                if ($showOfflineBoundaries) {
                    var boundsList = $downloadedRegionsJson;
                    boundsList.forEach(function(reg) {
                        var bounds = [[reg.minLat, reg.minLon], [reg.maxLat, reg.maxLon]];
                        L.rectangle(bounds, {
                            color: "#15803D",
                            weight: 1.8,
                            dashArray: "4, 4",
                            fillColor: "rgba(21,128,61,0.08)",
                            fill: true,
                            interactive: false
                        }).addTo(map);
                    });
                }

                var targetHalos = $targetHalosJson;
                targetHalos.forEach(function(th) {
                    L.circleMarker([th.lat, th.lon], {
                        radius: th.score >= 65 ? 22 : 16,
                        color: th.color,
                        weight: 2.5,
                        opacity: 0.9,
                        fillColor: th.color,
                        fillOpacity: 0.18,
                        interactive: false
                    }).addTo(map);
                });

                var soilPoints = $soilGridJson;
                soilPoints.forEach(function(sp) {
                    var sm = L.circleMarker([sp.lat, sp.lon], {
                        radius: 6,
                        color: '#FFFFFF',
                        weight: 1.8,
                        fillColor: sp.color,
                        fillOpacity: 0.95
                    }).addTo(map);
                    var pop = "<b>Soil " + escapeHtml(sp.code) + "</b> (" + escapeHtml(sp.grid) + ")<br>Status: <b>" + escapeHtml(sp.status) + "</b><br>Horizon: " + escapeHtml(sp.horizon);
                    if (sp.assay && sp.assay.length > 0) {
                        pop += "<br>Assay: <b>" + escapeHtml(sp.assay) + "</b>";
                    }
                    sm.bindPopup(pop);
                });

                // Boreholes & Azimuth Drill Traces
                var boreholePoints = $boreholesJson;
                boreholePoints.forEach(function(bh) {
                    if (bh.endLat !== bh.lat || bh.endLon !== bh.lon) {
                        L.polyline([[bh.lat, bh.lon], [bh.endLat, bh.endLon]], {
                            color: '#7C3AED',
                            weight: 3,
                            dashArray: '6,5',
                            opacity: 0.9
                        }).addTo(map);
                        L.circleMarker([bh.endLat, bh.endLon], {
                            radius: 3.5,
                            color: '#7C3AED',
                            fillColor: '#DDD6FE',
                            fillOpacity: 1
                        }).addTo(map);
                    }
                    var bhIcon = L.divIcon({
                        className: 'bh-collar-icon',
                        html: '<div style="position:relative;display:flex;align-items:center;gap:3px;">' +
                            '<div style="width:14px;height:14px;border-radius:7px;background:#7C3AED;border:2px solid #fff;box-shadow:0 1px 4px rgba(0,0,0,0.5);"></div>' +
                            '<span style="background:rgba(76,29,149,0.9);color:#fff;font-size:9.5px;font-weight:bold;padding:0 4px;border-radius:3px;white-space:nowrap;">BH ' + escapeHtml(bh.code) + '</span>' +
                            '</div>',
                        iconSize: [14, 14],
                        iconAnchor: [7, 7]
                    });
                    var bm = L.marker([bh.lat, bh.lon], { icon: bhIcon }).addTo(map);
                    var bPop = "<b>Borehole " + escapeHtml(bh.code) + "</b><br>" +
                        "Az/Dip: " + bh.az.toFixed(0) + "° / " + bh.dip.toFixed(0) + "° | Elev: " + bh.elev.toFixed(0) + "m<br>" +
                        "Depth: " + bh.logged.toFixed(1) + " / " + bh.planned.toFixed(1) + " m<br>" +
                        "Recovery: <b>" + escapeHtml(bh.rec) + "</b> | RQD: <b>" + escapeHtml(bh.rqd) + "</b>";
                    if (bh.lith) bPop += "<br>Lithology: " + escapeHtml(bh.lith);
                    if (bh.min) bPop += "<br>Mineralization: " + escapeHtml(bh.min);
                    bPop += "<br><button onclick=\"if(window.AndroidInterface && window.AndroidInterface.onBoreholeClicked){window.AndroidInterface.onBoreholeClicked(" + bh.id + ");}\" style=\"margin-top:6px;padding:4px 10px;background:#7C3AED;color:#fff;border:none;border-radius:6px;font-weight:bold;cursor:pointer;\">Open Borehole Log</button>";
                    bm.bindPopup(bPop);
                });

                // Samples (Diamond SVG markers colored by assay status)
                var samplePoints = $samplesJson;
                samplePoints.forEach(function(smp, idx) {
                    var offsetLat = smp.fallback ? (smp.lat + 0.00008 + (idx % 3) * 0.00004) : smp.lat;
                    var offsetLon = smp.fallback ? (smp.lon + 0.00008) : smp.lon;
                    var smpIcon = L.divIcon({
                        className: 'sample-diamond-icon',
                        html: '<svg width="16" height="16" viewBox="0 0 16 16"><polygon points="8,1 15,8 8,15 1,8" fill="' + smp.color + '" stroke="#fff" stroke-width="1.5"/></svg>',
                        iconSize: [16, 16],
                        iconAnchor: [8, 8]
                    });
                    var sMark = L.marker([offsetLat, offsetLon], { icon: smpIcon }).addTo(map);
                    var sPop = "<b>Sample " + escapeHtml(smp.code) + "</b><br>" +
                        "Type: " + escapeHtml(smp.type) + "<br>" +
                        "Assay Status: <b>" + escapeHtml(smp.status) + "</b>";
                    if (smp.weight) sPop += "<br>Weight: " + escapeHtml(smp.weight);
                    if (smp.storage) sPop += "<br>Storage: " + escapeHtml(smp.storage);
                    if (smp.station) sPop += "<br>Station: " + escapeHtml(smp.station) + (smp.fallback ? " (station coord)" : "");
                    sMark.bindPopup(sPop);
                });

                // Compass Log structural readings (Cyan ticks)
                var compassPts = $compassJson;
                compassPts.forEach(function(cp) {
                    var cRot = cp.dipDir - 180;
                    var cIcon = L.divIcon({
                        className: 'compass-log-icon',
                        html: '<svg width="26" height="26" viewBox="0 0 26 26" style="overflow:visible;">' +
                            '<g transform="rotate(' + cRot + ',13,13)">' +
                            '<line x1="3" y1="13" x2="23" y2="13" stroke="#0891B2" stroke-width="2.2" stroke-dasharray="3,2"/>' +
                            '<line x1="13" y1="13" x2="13" y2="21" stroke="#0891B2" stroke-width="2.2"/>' +
                            '</g></svg>',
                        iconSize: [26, 26],
                        iconAnchor: [13, 13]
                    });
                    var cm = L.marker([cp.lat, cp.lon], { icon: cIcon }).addTo(map);
                    var cPop = "<b>Compass Log</b> (" + escapeHtml(cp.station) + ")<br>" +
                        "Structure: <b>" + escapeHtml(cp.type || 'Reading') + "</b><br>" +
                        "Strike: " + cp.strike.toFixed(0) + "° | Dip: " + cp.dip.toFixed(0) + "° → " + cp.dipDir.toFixed(0) + "°";
                    if (cp.form) cPop += "<br>Formation: " + escapeHtml(cp.form);
                    if (cp.notes) cPop += "<br>" + escapeHtml(cp.notes);
                    cm.bindPopup(cPop);
                });

                // Rock Mechanics Evaluation Badges (RMR/GSI/MRMR/RMi)
                var rmPts = $rockMechJson;
                rmPts.forEach(function(rm) {
                    var rmIcon = L.divIcon({
                        className: 'rockmech-badge-icon',
                        html: '<div style="background:' + rm.color + ';color:#fff;font-size:9px;font-weight:bold;padding:1px 5px;border-radius:6px;border:1.2px solid #fff;box-shadow:0 1px 3px rgba(0,0,0,0.45);white-space:nowrap;transform:translate(10px,-22px);">' + escapeHtml(rm.badge) + '</div>',
                        iconSize: [12, 12],
                        iconAnchor: [6, 6]
                    });
                    var rmMark = L.marker([rm.lat, rm.lon], { icon: rmIcon }).addTo(map);
                    var rmPop = "<b>Rock Mechanics: " + escapeHtml(rm.loc) + "</b> (" + escapeHtml(rm.type) + ")<br>";
                    if (rm.rmr > 0) rmPop += "RMR: <b>" + rm.rmr.toFixed(1) + "</b> (" + escapeHtml(rm.rmrClass) + ")<br>";
                    if (rm.gsi > 0) rmPop += "GSI: <b>" + rm.gsi.toFixed(1) + "</b><br>";
                    if (rm.mrmr > 0) rmPop += "MRMR: <b>" + rm.mrmr.toFixed(1) + "</b><br>";
                    if (rm.rmi > 0) rmPop += "RMi: <b>" + rm.rmi.toFixed(2) + "</b>";
                    rmMark.bindPopup(rmPop);
                });

                var stations = $stationsJson;
                stations.forEach(function(st) {
                    var markerIcon;
                    if (st.strike >= 0 && st.dip >= 0) {
                        var rotation = st.dipDir - 180;
                        var color = "#F59E0B"; // Bedding (high-contrast amber)
                        var svgSymbol = '<line x1="8" y1="20" x2="32" y2="20" stroke="' + color + '" stroke-width="3" />' +
                                        '<line x1="20" y1="20" x2="20" y2="30" stroke="' + color + '" stroke-width="3" />';

                        var obsLower = String(st.type || "").toLowerCase();
                        if (obsLower.includes("fault") || obsLower === "fault") {
                            color = "#DC2626"; // Fault (Red)
                            svgSymbol = '<line x1="8" y1="20" x2="32" y2="20" stroke="' + color + '" stroke-width="3.5" />' +
                                        '<line x1="12" y1="16" x2="16" y2="24" stroke="' + color + '" stroke-width="2.5" />' +
                                        '<line x1="24" y1="16" x2="28" y2="24" stroke="' + color + '" stroke-width="2.5" />';
                        } else if (obsLower.includes("joint") || obsLower === "joint") {
                            color = "#15803D"; // Joint (Forest Green)
                            svgSymbol = '<line x1="8" y1="20" x2="32" y2="20" stroke="' + color + '" stroke-width="3" />' +
                                        '<line x1="20" y1="14" x2="20" y2="26" stroke="' + color + '" stroke-width="3" />';
                        } else if (obsLower.includes("structure") || obsLower.includes("foliation") || obsLower.includes("cleavage")) {
                            color = "#9333EA"; // Foliation/Cleavage (Purple)
                            svgSymbol = '<line x1="8" y1="20" x2="32" y2="20" stroke="' + color + '" stroke-width="2.5" />' +
                                        '<line x1="14" y1="17" x2="26" y2="17" stroke="' + color + '" stroke-width="1.5" />' +
                                        '<line x1="11" y1="23" x2="29" y2="23" stroke="' + color + '" stroke-width="1.5" />';
                        } else if (obsLower.includes("vein")) {
                            color = "#0D47A1"; // Vein (Cobalt)
                            svgSymbol = '<line x1="8" y1="17" x2="32" y2="17" stroke="' + color + '" stroke-width="2" />' +
                                        '<line x1="8" y1="23" x2="32" y2="23" stroke="' + color + '" stroke-width="2" />';
                        }

                        var svgHtml = '<div style="position: relative; width: 40px; height: 40px; left: -14px; top: -14px;">' +
                            '<svg width="40" height="40" viewBox="0 0 40 40" style="overflow: visible;">' +
                            '  <g transform="rotate(' + rotation + ', 20, 20)">' +
                            svgSymbol +
                            '  </g>' +
                            '  <text x="28" y="38" fill="' + color + '" font-size="11" font-weight="bold" font-family="sans-serif" style="text-shadow: 1px 1px 1px black;">' + st.dip + '</text>' +
                            '</svg>' +
                            '<div style="position: absolute; left: 26px; top: -12px; color: #FFFFFF; background: rgba(15,23,42,0.75); padding: 0 3px; border-radius: 3px; font-weight: bold; font-size: 10px; white-space: nowrap;">' + escapeHtml(st.code) + '</div>' +
                            '</div>';
                        markerIcon = L.divIcon({
                            className: 'custom-struct-icon',
                            html: svgHtml,
                            iconSize: [40, 40],
                            iconAnchor: [20, 20]
                        });
                    } else {
                        markerIcon = L.divIcon({
                            className: 'custom-div-icon',
                            html: '<div style="position: absolute; left: 16px; top: -6px; color: #ffeb3b; font-weight: bold; font-size: 11px; text-shadow: 1px 1px 2px black; white-space: nowrap;">' + escapeHtml(st.code) + '</div>',
                            iconSize: [12, 12]
                        });
                    }
                    var marker = L.marker([st.lat, st.lon], { icon: markerIcon }).addTo(map);
                    var popupText = "<b>" + escapeHtml(st.code) + "</b><br>Lat: " + st.lat.toFixed(5) + "<br>Lon: " + st.lon.toFixed(5);
                    if (st.strike >= 0 && st.dip >= 0) {
                        popupText += "<br><b>Structure Type: " + escapeHtml(st.type) + "</b><br>Strike: " + st.strike + "°<br>Dip: " + st.dip + "° (Dir: " + st.dipDir + "°)";
                    }
                    if (st.id) {
                        popupText += "<br><button onclick=\"if(window.AndroidInterface && window.AndroidInterface.onStationClicked){window.AndroidInterface.onStationClicked(" + st.id + ");}\" style=\"margin-top:6px;padding:4px 10px;background:#0D47A1;color:#fff;border:none;border-radius:6px;font-weight:bold;cursor:pointer;\">Open Station Details</button>";
                    }
                    marker.bindPopup(popupText);
                });

                // Display recorded paths
                var trackPoints = $trackJson;
                window.activeTrackPolyline = null;
                
                window.updateLiveTrackPoints = function(points, color, weight) {
                    if (window.activeTrackPolyline) {
                        map.removeLayer(window.activeTrackPolyline);
                        window.activeTrackPolyline = null;
                    }
                    if (points && points.length > 1) {
                        var latlngs = points.map(function(pt) { return [pt.lat, pt.lon]; });
                        window.activeTrackPolyline = L.polyline(latlngs, {
                            color: color || '#ff3d00',
                            weight: weight || 4.5,
                            opacity: 0.9,
                            lineCap: 'round',
                            lineJoin: 'round'
                        }).addTo(map);
                    }
                };
                
                if (trackPoints.length > 1) {
                    window.updateLiveTrackPoints(trackPoints);
                }

                // Display saved tracks with custom styling
                var savedTracks = $savedTracksJson;
                window.savedTrackPolylines = [];
                savedTracks.forEach(function(track) {
                    if (track.points && track.points.length > 1) {
                        var latlngs = track.points.map(function(pt) { return [pt[0], pt[1]]; });
                        var poly = L.polyline(latlngs, {
                            color: track.color || '#ff3d00',
                            weight: track.weight || 4.5,
                            opacity: 0.85,
                            lineCap: 'round',
                            lineJoin: 'round'
                        }).addTo(map);
                        poly.bindPopup("<b>" + escapeHtml(track.name) + "</b><br>Length: " + Math.round(track.lengthMeters || 0) + " m");
                        window.savedTrackPolylines.push(poly);
                    }
                });

                // Display geological contacts list
                var contacts = $contactsJson;
                contacts.forEach(function(c) {
                    if (c.latlngs && c.latlngs.length > 1) {
                        var dashStyle = null;
                        if (c.type === 'FAULT_CONTACT') {
                            dashStyle = '10, 8';
                        } else if (c.type === 'GRADATIONAL_CONTACT') {
                            dashStyle = '3, 6';
                        }
                        var poly = L.polyline(c.latlngs, {
                            color: c.color,
                            weight: c.type === 'FAULT_CONTACT' ? 4 : 3,
                            dashArray: dashStyle
                        }).addTo(map);
                        poly.bindPopup("<b>" + escapeHtml(c.name) + "</b><br>Line Type: " + escapeHtml(String(c.type || '').replace(/_/g, ' ')));
                    }
                });

                // Display imported KML/KMZ features
                var importedFeatures = $importedJson;
                importedFeatures.forEach(function(feat) {
                    if (feat.coords && feat.coords.length > 0) {
                        if (feat.type === 'Point') {
                            var pt = feat.coords[0];
                            var pinIcon = L.divIcon({
                                className: 'custom-kml-icon',
                                html: '<div style="position: absolute; left: 16px; top: -6px; color: #ffeb3b; font-weight: bold; font-size: 11px; text-shadow: 1px 1px 2px black; white-space: nowrap;">📌 ' + escapeHtml(feat.name) + '</div>',
                                iconSize: [12, 12]
                            });
                            L.marker([pt[0], pt[1]], { icon: pinIcon }).addTo(map)
                             .bindPopup("<b>📌 " + escapeHtml(feat.name) + "</b><br>" + escapeHtml(feat.desc));
                        } else {
                            var polyOpts = {
                                color: feat.color,
                                weight: 3.5,
                                opacity: 0.85
                            };
                            if (feat.type === 'Polygon') {
                                polyOpts.fillColor = feat.color;
                                polyOpts.fillOpacity = 0.25;
                                L.polygon(feat.coords, polyOpts).addTo(map)
                                 .bindPopup("<b>Polygon: " + escapeHtml(feat.name) + "</b><br>" + escapeHtml(feat.desc));
                            } else {
                                L.polyline(feat.coords, polyOpts).addTo(map)
                                 .bindPopup("<b>Path: " + escapeHtml(feat.name) + "</b><br>" + escapeHtml(feat.desc));
                            }
                        }
                    }
                });

                // GPS pulse accuracy and location dot
                var liveAccuracyCircle = null;
                var liveMarkerPoint = null;

                window.updateLiveLocation = function(lat, lon, accuracy, isRealPos, lockCenter, leafZoom) {
                    var markerColor = isRealPos ? '#0D47A1' : '#EA580C';
                    var accuracyColor = isRealPos ? '#2563EB' : '#F59E0B';
                    var popupMsg = isRealPos ? "GNSS Tracker Target Locked" : "Position Simulator Active";

                    if (!liveAccuracyCircle) {
                        liveAccuracyCircle = L.circle([lat, lon], {
                            color: accuracyColor,
                            fillColor: accuracyColor,
                            fillOpacity: isRealPos ? 0.15 : 0.08,
                            weight: 1,
                            radius: isRealPos ? accuracy : 10
                        }).addTo(map);
                    } else {
                        liveAccuracyCircle.setLatLng([lat, lon]);
                        liveAccuracyCircle.setRadius(isRealPos ? accuracy : 10);
                        liveAccuracyCircle.setStyle({
                            color: accuracyColor,
                            fillColor: accuracyColor,
                            fillOpacity: isRealPos ? 0.15 : 0.08
                        });
                    }

                    if (!liveMarkerPoint) {
                        liveMarkerPoint = L.circleMarker([lat, lon], {
                            color: '#ffffff',
                            fillColor: markerColor,
                            fillOpacity: 0.9,
                            weight: 2,
                            radius: 7
                        }).addTo(map);
                        liveMarkerPoint.bindPopup(popupMsg);
                    } else {
                        liveMarkerPoint.setLatLng([lat, lon]);
                        liveMarkerPoint.setStyle({
                            fillColor: markerColor
                        });
                        liveMarkerPoint.setPopupContent(popupMsg);
                    }

                    if (lockCenter) {
                        var curC = map.getCenter();
                        var curZ = map.getZoom();
                        var moved = Math.abs(curC.lat - lat) > 0.00005 || Math.abs(curC.lng - lon) > 0.00005;
                        if (moved || curZ !== leafZoom) {
                            map.setView([lat, lon], leafZoom);
                        }
                    }
                };

                var navLine = null;
                window.updateNavigationLine = function(sLat, sLon, dLat, dLon, show) {
                    if (navLine) {
                        map.removeLayer(navLine);
                        navLine = null;
                    }
                    if (show) {
                        navLine = L.polyline([[sLat, sLon], [dLat, dLon]], {
                            color: '#e040fb',
                            weight: 3.5,
                            dashArray: '6, 8',
                            opacity: 0.9
                        }).addTo(map);
                    }
                };

                window.panToLocation = function(lat, lon, targetZoom) {
                    if (targetZoom && targetZoom > 0) {
                        map.setView([lat, lon], targetZoom);
                    } else {
                        map.panTo([lat, lon]);
                    }
                };

                window.fitMapBounds = function(south, west, north, east) {
                    if (south < north && west < east) {
                        map.fitBounds([[south, west], [north, east]], { padding: [24, 24], maxZoom: 18 });
                    }
                };

                var rulerLine = null;
                var rulerAnchorMarker = null;
                window.updateRulerLine = function(anchorLat, anchorLon, targetLat, targetLon, show) {
                    if (rulerLine) {
                        map.removeLayer(rulerLine);
                        rulerLine = null;
                    }
                    if (rulerAnchorMarker) {
                        map.removeLayer(rulerAnchorMarker);
                        rulerAnchorMarker = null;
                    }
                    if (show) {
                        rulerLine = L.polyline([[anchorLat, anchorLon], [targetLat, targetLon]], {
                            color: '#0D47A1',
                            weight: 3.0,
                            dashArray: '5, 5',
                            opacity: 0.95
                        }).addTo(map);

                        rulerAnchorMarker = L.circleMarker([anchorLat, anchorLon], {
                            radius: 6,
                            color: '#0D47A1',
                            fillColor: '#FFFFFF',
                            fillOpacity: 0.95,
                            weight: 2.5
                        }).addTo(map);
                    }
                };

                var sectionLine = null;
                var sectionStartMarker = null;
                var sectionEndMarker = null;
                window.updateSectionLine = function(aLat, aLon, bLat, bLon, show) {
                    if (sectionLine) { map.removeLayer(sectionLine); sectionLine = null; }
                    if (sectionStartMarker) { map.removeLayer(sectionStartMarker); sectionStartMarker = null; }
                    if (sectionEndMarker) { map.removeLayer(sectionEndMarker); sectionEndMarker = null; }
                    if (show) {
                        sectionLine = L.polyline([[aLat, aLon], [bLat, bLon]], {
                            color: '#FF6D00',
                            weight: 4.0,
                            dashArray: '8, 6',
                            opacity: 0.95
                        }).addTo(map);
                        sectionStartMarker = L.circleMarker([aLat, aLon], {
                            radius: 7,
                            color: '#FFFFFF',
                            fillColor: '#FF6D00',
                            fillOpacity: 1.0,
                            weight: 2
                        }).bindTooltip("A", { permanent: true, direction: 'top', offset: [0, -6] }).addTo(map);
                        sectionEndMarker = L.circleMarker([bLat, bLon], {
                            radius: 7,
                            color: '#FFFFFF',
                            fillColor: '#FF6D00',
                            fillOpacity: 1.0,
                            weight: 2
                        }).bindTooltip("A'", { permanent: true, direction: 'top', offset: [0, -6] }).addTo(map);
                    }
                };

                map.on('moveend', function() {
                    var center = map.getCenter();
                    if (window.AndroidInterface && window.AndroidInterface.onCenterChanged) {
                        window.AndroidInterface.onCenterChanged(center.lat, center.lng);
                    }
                    var currentZoom = map.getZoom();
                    if (window.AndroidInterface && window.AndroidInterface.onZoomChanged) {
                        window.AndroidInterface.onZoomChanged(currentZoom);
                    }
                });

                map.on('zoomend', function() {
                    var currentZoom = map.getZoom();
                    if (window.AndroidInterface && window.AndroidInterface.onZoomChanged) {
                        window.AndroidInterface.onZoomChanged(currentZoom);
                    }
                });

                // --- UTM Grid Overlay Implementation ---
                var utmGridLayer = L.layerGroup().addTo(map);
                var utmGridEnabled = true;
                window.utmGridSpacingSetting = $gridSizeSetting;
                window.utmGridColorSetting = '${escapeJsJson(gridColorSetting)}';

                window.setUtmGridStyle = function(spacing, color) {
                    window.utmGridSpacingSetting = spacing;
                    window.utmGridColorSetting = color;
                    updateUtmGrid();
                };

                function updateUtmGrid() {
                    utmGridLayer.clearLayers();
                    if (!utmGridEnabled) return;

                    var zoom = map.getZoom();
                    if (zoom < 3) return;

                    var bounds = map.getBounds();
                    var sw = bounds.getSouthWest();
                    var ne = bounds.getNorthEast();

                    var spacing = window.utmGridSpacingSetting || 0;
                    if (spacing <= 0) {
                        if (zoom >= 18) {
                            spacing = 100;
                        } else if (zoom >= 16) {
                            spacing = 500;
                        } else if (zoom >= 14) {
                            spacing = 1000;
                        } else if (zoom >= 11) {
                            spacing = 5000;
                        } else if (zoom >= 9) {
                            spacing = 10000;
                        } else if (zoom >= 7) {
                            spacing = 50000;
                        } else if (zoom >= 5) {
                            spacing = 100000;
                        } else {
                            spacing = 500000;
                        }
                    }

                    var swUtm = latLngToUtm(sw.lat, sw.lng);
                    var neUtm = latLngToUtm(ne.lat, ne.lng);

                    var utmZone = swUtm.zone;
                    var isSouthern = sw.lat < 0;

                    var eStart = Math.floor(Math.min(swUtm.easting, neUtm.easting) / spacing) * spacing;
                    var eEnd = Math.ceil(Math.max(swUtm.easting, neUtm.easting) / spacing) * spacing;
                    var nStart = Math.floor(Math.min(swUtm.northing, neUtm.northing) / spacing) * spacing;
                    var nEnd = Math.ceil(Math.max(swUtm.northing, neUtm.northing) / spacing) * spacing;

                    if (isNaN(eStart) || isNaN(eEnd) || isNaN(nStart) || isNaN(nEnd) || eEnd - eStart <= 0 || nEnd - nStart <= 0) return;
                    if ((eEnd - eStart) / spacing > 120 || (nEnd - nStart) / spacing > 120) return;

                    var defaultColor = '${if (isOutdoorMode) "#0D47A1" else "#38BDF8"}';
                    var activeColor = window.utmGridColorSetting || defaultColor;

                    var lineStyle = {
                        color: activeColor,
                        weight: 1.2,
                        opacity: ${if (isOutdoorMode) "0.85" else "0.75"},
                        dashArray: '',
                        interactive: false
                    };

                    var stepN = (nEnd - nStart) / 4;
                    if (stepN > 0 && isFinite(stepN) && spacing > 0) {
                        for (var e = eStart; e <= eEnd; e += spacing) {
                            var latlngs = [];
                            for (var n = nStart; n <= nEnd; n += stepN) {
                                var pt = utmToLatLng(e, n, utmZone, isSouthern);
                                latlngs.push([pt.lat, pt.lon]);
                            }
                            L.polyline(latlngs, lineStyle).addTo(utmGridLayer);

                            var lblPt = utmToLatLng(e, nStart + (nEnd - nStart) * 0.1, utmZone, isSouthern);
                            if (lblPt.lat >= sw.lat && lblPt.lat <= ne.lat && lblPt.lon >= sw.lng && lblPt.lon <= ne.lng) {
                                var text = (e / 1000).toFixed(0) + "k E";
                                L.marker([lblPt.lat, lblPt.lon], {
                                    icon: L.divIcon({
                                        className: 'utm-grid-label',
                                        html: '<div style="color: ' + activeColor + '; font-family: monospace; font-size: 8px; background: ${if (isOutdoorMode) "rgba(255,255,255,0.92)" else "rgba(15,23,42,0.85)"}; border: 1.5px solid ' + (window.utmGridColorSetting ? (activeColor + "66") : '${if (isOutdoorMode) "rgba(13,71,161,0.35)" else "rgba(56,189,248,0.4)"}') + '; padding: 1.5px 4px; border-radius: 2px; white-space: nowrap; font-weight: bold; box-shadow: 0 1px 3px rgba(0,0,0,0.1);">' + text + '</div>',
                                        iconSize: [45, 14],
                                        iconAnchor: [22, 7]
                                    }),
                                    interactive: false
                                }).addTo(utmGridLayer);
                            }
                        }
                    }

                    var stepE = (eEnd - eStart) / 4;
                    if (stepE > 0 && isFinite(stepE) && spacing > 0) {
                        for (var n = nStart; n <= nEnd; n += spacing) {
                            var latlngs = [];
                            for (var e = eStart; e <= eEnd; e += stepE) {
                                var pt = utmToLatLng(e, n, utmZone, isSouthern);
                                latlngs.push([pt.lat, pt.lon]);
                            }
                            L.polyline(latlngs, lineStyle).addTo(utmGridLayer);

                            var lblPt = utmToLatLng(eStart + (eEnd - eStart) * 0.1, n, utmZone, isSouthern);
                            if (lblPt.lat >= sw.lat && lblPt.lat <= ne.lat && lblPt.lon >= sw.lng && lblPt.lon <= ne.lng) {
                                var text = (n / 1000).toFixed(0) + "k N";
                                L.marker([lblPt.lat, lblPt.lon], {
                                    icon: L.divIcon({
                                        className: 'utm-grid-label',
                                        html: '<div style="color: ' + activeColor + '; font-family: monospace; font-size: 8px; background: ${if (isOutdoorMode) "rgba(255,255,255,0.92)" else "rgba(15,23,42,0.85)"}; border: 1.5px solid ' + (window.utmGridColorSetting ? (activeColor + "66") : '${if (isOutdoorMode) "rgba(13,71,161,0.35)" else "rgba(56,189,248,0.4)"}') + '; padding: 1.5px 4px; border-radius: 2px; white-space: nowrap; font-weight: bold; box-shadow: 0 1px 3px rgba(0,0,0,0.1);">' + text + '</div>',
                                        iconSize: [45, 14],
                                        iconAnchor: [22, 7]
                                    }),
                                    interactive: false
                                }).addTo(utmGridLayer);
                            }
                        }
                    }
                }

                window.setUtmGridVisible = function(visible) {
                    utmGridEnabled = visible;
                    if (!visible) {
                        utmGridLayer.clearLayers();
                    } else {
                        updateUtmGrid();
                    }
                };

                map.on('moveend', updateUtmGrid);
                map.on('zoomend', updateUtmGrid);
                updateUtmGrid();

                window.updateLiveLocation($safeCurrentLat, $safeCurrentLon, $safeGpsAccuracy, $isRealPos, $lockGpsCenter, $leafZoom);

                // Lock tracking camera logic
                if (!$isRealPos) {
                    if (stations.length > 0) {
                        var markersGroup = stations.map(function(st) { return L.marker([st.lat, st.lon]); });
                        if (markersGroup.length > 0) {
                            var group = new L.featureGroup(markersGroup);
                            map.fitBounds(group.getBounds());
                        }
                    } else if (window.activeTrackPolyline) {
                        map.fitBounds(window.activeTrackPolyline.getBounds());
                    } else if (window.savedTrackPolylines && window.savedTrackPolylines.length > 0) {
                        var trackGroup = new L.featureGroup(window.savedTrackPolylines);
                        map.fitBounds(trackGroup.getBounds());
                    }
                }
                }
            </script>
        </body>
        </html>
    """.trimIndent()
}
