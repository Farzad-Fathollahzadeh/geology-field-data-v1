package com.example

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

object MbtilesDatabaseCache {
    private val openDbs = java.util.concurrent.ConcurrentHashMap<String, android.database.sqlite.SQLiteDatabase>()
    private val sqlitedbInvertedFlags = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    private val dbLock = Any()

    fun getDatabase(file: java.io.File): android.database.sqlite.SQLiteDatabase? {
        val path = file.absolutePath
        synchronized(dbLock) {
            var db = openDbs[path]
            if (db == null || !db.isOpen) {
                try {
                    db = android.database.sqlite.SQLiteDatabase.openDatabase(
                        path,
                        null,
                        android.database.sqlite.SQLiteDatabase.OPEN_READONLY or android.database.sqlite.SQLiteDatabase.NO_LOCALIZED_COLLATORS
                    )
                    openDbs[path] = db
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            return db
        }
    }

    fun closeDatabase(file: java.io.File) {
        val path = file.absolutePath
        synchronized(dbLock) {
            sqlitedbInvertedFlags.remove(path)
            val db = openDbs.remove(path)
            try {
                db?.close()
            } catch (_: Exception) {}
        }
    }

    private fun isInvertedSqlitedb(path: String, db: android.database.sqlite.SQLiteDatabase): Boolean {
        return sqlitedbInvertedFlags.getOrPut(path) {
            try {
                db.rawQuery("SELECT tilenumbering FROM info LIMIT 1", null).use { c ->
                    if (c.moveToFirst() && !c.isNull(0)) {
                        return@getOrPut c.getString(0).equals("BigPlanet", ignoreCase = true)
                    }
                }
            } catch (_: Exception) {}
            try {
                db.rawQuery("SELECT MIN(z), MAX(z) FROM tiles", null).use { c ->
                    if (c.moveToFirst() && !c.isNull(0) && !c.isNull(1)) {
                        val minZ = c.getInt(0)
                        val maxZ = c.getInt(1)
                        return@getOrPut minZ < 0 || (maxZ <= 7 && minZ >= 0)
                    }
                }
            } catch (_: Exception) {}
            false
        }
    }

    fun getTileBytesDirectly(file: java.io.File, z: Int, x: Int, y: Int): ByteArray? {
        val db = getDatabase(file) ?: return null
        val tmsY = (1 shl z) - 1 - y
        var cursor: android.database.Cursor? = null
        try {
            cursor = db.rawQuery(
                "SELECT tile_data FROM tiles WHERE zoom_level = ? AND tile_column = ? AND tile_row = ?",
                arrayOf(z.toString(), x.toString(), tmsY.toString())
            )
            if (cursor.moveToFirst()) {
                return cursor.getBlob(0)
            }
        } catch (_: Exception) {
            // Fallback for SAS.Planet / RMaps / OsmAnd .sqlitedb schema: tiles(x, y, z, s, image)
            cursor?.close()
            cursor = null
            try {
                val inverted = isInvertedSqlitedb(file.absolutePath, db)
                val targetZ = if (inverted) (17 - z) else z
                cursor = db.rawQuery(
                    "SELECT image FROM tiles WHERE x = ? AND y = ? AND z = ?",
                    arrayOf(x.toString(), y.toString(), targetZ.toString())
                )
                if (cursor.moveToFirst()) {
                    return cursor.getBlob(0)
                }
            } catch (_: Exception) {
            }
        } finally {
            try { cursor?.close() } catch (_: Exception) {}
        }
        return null
    }
}

@Composable
fun WebViewMap(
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
    mapboxToken: String,
    onCenterChanged: (Double, Double) -> Unit,
    onZoomChanged: (Int) -> Unit = {},
    navigationTargetStation: Station?,
    showUtmGrid: Boolean = true,
    isOutdoorMode: Boolean = false,
    baseMapOpacity: Float = 0.95f,
    offlineModeForce: Boolean = false,
    showOfflineBoundaries: Boolean = true,
    downloadedRegions: List<com.example.ui.gis.OfflineRegion> = emptyList(),
    importedFeatures: List<ImportedFeature> = emptyList(),
    rulerAnchor: MapCoordinate? = null,
    sectionAnchor: MapCoordinate? = null,
    pannedCenterLat: Double = 0.0,
    pannedCenterLon: Double = 0.0,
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
    baseTileRevision: Int = 0,
    panCommand: MapPanCommand? = null,
    onStationClicked: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val localCtx = androidx.compose.ui.platform.LocalContext.current
    val sasOverlayMaxZooms = remember(sasOverlayIds) {
        sasOverlayIds.associateWith { id ->
            (SasZmpStorage.findSourceById(localCtx, id)?.maxZoom ?: 19).coerceIn(5, 21)
        }
    }
    val mbtilesMaxZooms = remember(activeMbtilesList) {
        val dir = UserMapManager.getMbtilesDir(localCtx)
        activeMbtilesList.associate { (name, _) ->
            val file = java.io.File(dir, name)
            val info = if (file.exists()) UserMapManager.getMbtilesInfo(file) else null
            name to ((info?.maxZoom ?: 19).coerceIn(5, 21))
        }
    }

    val resolvedTileUrl = if (tileUrl.contains("{token}")) {
        tileUrl.replace("{token}", mapboxToken)
    } else {
        tileUrl
    }
    
    // Only lock to original coordinates until a real position is locked or panned, then preserve viewport on HTML reloads
    val isDefaultCoordinates = currentLat == 35.69439 && currentLon == 51.42151
    val initialLat = remember(isDefaultCoordinates) { currentLat }
    val initialLon = remember(isDefaultCoordinates) { currentLon }
    val reloadStartLat = if (!lockGpsCenter && pannedCenterLat != 0.0) pannedCenterLat else initialLat
    val reloadStartLon = if (!lockGpsCenter && pannedCenterLon != 0.0) pannedCenterLon else initialLon
    
    val htmlContent = remember(stations, observations, contactsList, resolvedTileUrl, isOutdoorMode, baseMapOpacity, offlineModeForce, showOfflineBoundaries, downloadedRegions, importedFeatures, savedTracks, showTracksOverlay, isSimpleMode, gridSizeSetting, gridColorSetting, activeMbtilesList, calibratedMapsList, sasOverlayIds, sasOverlayOpacity, baseMaxNativeZoom, baseTileRevision, sasOverlayMaxZooms, mbtilesMaxZooms) {
        generateLeafletHtml(
            stations = stations,
            observations = observations,
            trackPoints = trackPoints,
            contactsList = contactsList,
            isRealPos = isRealPos,
            currentLat = reloadStartLat,
            currentLon = reloadStartLon,
            zoom = zoom,
            tileUrl = resolvedTileUrl,
            gpsAccuracy = gpsAccuracy,
            lockGpsCenter = lockGpsCenter,
            isOutdoorMode = isOutdoorMode,
            baseMapOpacity = baseMapOpacity,
            offlineModeForce = offlineModeForce,
            showOfflineBoundaries = showOfflineBoundaries,
            downloadedRegions = downloadedRegions,
            importedFeatures = importedFeatures,
            savedTracks = savedTracks,
            showTracksOverlay = showTracksOverlay,
            isSimpleMode = isSimpleMode,
            gridSizeSetting = gridSizeSetting,
            gridColorSetting = gridColorSetting,
            activeMbtilesList = activeMbtilesList,
            calibratedMapsList = calibratedMapsList,
            sasOverlayIds = sasOverlayIds,
            sasOverlayOpacity = sasOverlayOpacity,
            baseMaxNativeZoom = baseMaxNativeZoom,
            sasOverlayMaxZooms = sasOverlayMaxZooms,
            mbtilesMaxZooms = mbtilesMaxZooms
        )
    }

    val leafZoom = zoom.coerceIn(3, 21)

    // Wrap in rememberUpdatedState to avoid stale variable captures in long-lived WebView callbacks
    val currentLatState = androidx.compose.runtime.rememberUpdatedState(currentLat)
    val currentLonState = androidx.compose.runtime.rememberUpdatedState(currentLon)
    val gpsAccuracyState = androidx.compose.runtime.rememberUpdatedState(gpsAccuracy)
    val isRealPosState = androidx.compose.runtime.rememberUpdatedState(isRealPos)
    val lockGpsCenterState = androidx.compose.runtime.rememberUpdatedState(lockGpsCenter)
    val leafZoomState = androidx.compose.runtime.rememberUpdatedState(leafZoom)
    val navigationTargetStationState = androidx.compose.runtime.rememberUpdatedState(navigationTargetStation)
    val showUtmGridState = androidx.compose.runtime.rememberUpdatedState(showUtmGrid)
    val rulerAnchorState = androidx.compose.runtime.rememberUpdatedState(rulerAnchor)
    val sectionAnchorState = androidx.compose.runtime.rememberUpdatedState(sectionAnchor)
    val pannedCenterLatState = androidx.compose.runtime.rememberUpdatedState(pannedCenterLat)
    val pannedCenterLonState = androidx.compose.runtime.rememberUpdatedState(pannedCenterLon)
    val offlineModeForceState = androidx.compose.runtime.rememberUpdatedState(offlineModeForce)
    val panCommandState = androidx.compose.runtime.rememberUpdatedState(panCommand)
    val onStationClickedState = androidx.compose.runtime.rememberUpdatedState(onStationClicked)
    var lastExecutedPanSeq by remember { mutableStateOf(0L) }

    val centerLat = if (pannedCenterLat != 0.0) pannedCenterLat else currentLatState.value
    val centerLon = if (pannedCenterLon != 0.0) pannedCenterLon else currentLonState.value

    Box(
        modifier = modifier
    ) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    addJavascriptInterface(object {
                        @android.webkit.JavascriptInterface
                        fun onCenterChanged(lat: Double, lon: Double) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                onCenterChanged(lat, lon)
                            }
                        }

                        @android.webkit.JavascriptInterface
                        fun onZoomChanged(lvl: Int) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                onZoomChanged(lvl)
                            }
                        }

                        @android.webkit.JavascriptInterface
                        fun onStationClicked(stationId: Int) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                onStationClickedState.value(stationId)
                            }
                        }
                    }, "AndroidInterface")

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: android.webkit.WebResourceRequest?
                        ): android.webkit.WebResourceResponse? {
                            val url = request?.url?.toString() ?: return null

                            // Handle SAS.Planet ZMP & built-in providers (QuadKey, EPSG:3395, Headers, SQLite Cache)
                            if (url.startsWith("https://sas.local/")) {
                                val ctx = view?.context ?: return null
                                return SasTileProxy.interceptTileRequest(ctx, url, offlineModeForceState.value)
                            }
                            
                            // Handle custom local mbtiles tiles directly from disk!
                            if (url.startsWith("https://mbtiles.local/")) {
                                val ctx = view?.context ?: return null
                                val path = url.substring("https://mbtiles.local/".length)
                                val parts = path.split("/")
                                if (parts.size >= 4) {
                                    try {
                                        val fileName = java.net.URLDecoder.decode(parts[0], "UTF-8")
                                        val z = parts[1].toIntOrNull() ?: 0
                                        val x = parts[2].toIntOrNull() ?: 0
                                        val yPart = parts[3]
                                        val yStr = if (yPart.contains(".")) yPart.substring(0, yPart.indexOf(".")) else yPart
                                        val y = yStr.toIntOrNull() ?: 0
                                        
                                        val mbtilesDir = java.io.File(ctx.filesDir, "mbtiles")
                                        val mbtilesFile = java.io.File(mbtilesDir, fileName)
                                        if (mbtilesFile.exists() && mbtilesFile.canonicalPath.startsWith(mbtilesDir.canonicalPath)) {
                                            val tileBytes = MbtilesDatabaseCache.getTileBytesDirectly(mbtilesFile, z, x, y)
                                            if (tileBytes != null) {
                                                val contentType = if (url.endsWith(".jpg") || url.endsWith(".jpeg")) "image/jpeg" else "image/png"
                                                return android.webkit.WebResourceResponse(
                                                    contentType,
                                                    "UTF-8",
                                                    java.io.ByteArrayInputStream(tileBytes)
                                                )
                                            }
                                        }
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                }
                                return android.webkit.WebResourceResponse("image/png", "UTF-8", java.io.ByteArrayInputStream(ByteArray(0)))
                            }

                            // Handle custom user-calibrated geological map image overlays
                            if (url.startsWith("https://georef.local/")) {
                                val ctx = view?.context ?: return null
                                val rawName = url.substring("https://georef.local/".length)
                                try {
                                    val fileName = java.net.URLDecoder.decode(rawName, "UTF-8")
                                    val dir = UserMapManager.getGeorefDir(ctx)
                                    val file = java.io.File(dir, fileName)
                                    if (file.exists() && file.canonicalPath.startsWith(dir.canonicalPath)) {
                                        val contentType = when {
                                            fileName.endsWith(".jpg", true) || fileName.endsWith(".jpeg", true) -> "image/jpeg"
                                            fileName.endsWith(".webp", true) -> "image/webp"
                                            else -> "image/png"
                                        }
                                        return android.webkit.WebResourceResponse(
                                            contentType,
                                            "UTF-8",
                                            java.io.FileInputStream(file)
                                        )
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                                return android.webkit.WebResourceResponse("image/png", "UTF-8", java.io.ByteArrayInputStream(ByteArray(0)))
                            }

                            if (url.contains("tile.opentopomap.org") ||
                                url.contains("tile.openstreetmap.org") ||
                                url.contains("ArcGIS/rest/services") ||
                                url.contains("google.com/vt") ||
                                url.contains("lyrs=s") ||
                                url.contains("MapServer/tile")
                            ) {
                                val ctx = view?.context ?: return null
                                val helper = com.example.TileCacheDatabaseHelper.getInstance(ctx)
                                val cached = helper.getTile(url)
                                if (cached != null) {
                                    return android.webkit.WebResourceResponse(
                                        cached.contentType,
                                        "UTF-8",
                                        java.io.ByteArrayInputStream(cached.data)
                                    )
                                }
                                
                                if (offlineModeForceState.value) {
                                    // If offline mode is forced, skip network requests entirely to avoid lags & timeouts
                                    return android.webkit.WebResourceResponse("image/png", "UTF-8", java.io.ByteArrayInputStream(ByteArray(0)))
                                }
                                
                                try {
                                    val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                                    connection.connectTimeout = 3000
                                    connection.readTimeout = 3000
                                    connection.useCaches = false
                                    connection.connect()
                                    
                                    if (connection.responseCode == 200) {
                                        val contentType = connection.contentType ?: "image/png"
                                        val bytes = connection.inputStream.use { it.readBytes() }
                                        helper.putTile(url, bytes, contentType)
                                        return android.webkit.WebResourceResponse(
                                            contentType,
                                            "UTF-8",
                                            java.io.ByteArrayInputStream(bytes)
                                        )
                                    }
                                } catch (e: Exception) {
                                    // Fail gracefully (e.g. no internet/timeout)
                                }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            val lat = currentLatState.value
                            val lon = currentLonState.value
                            val accuracy = gpsAccuracyState.value
                            val realPos = isRealPosState.value
                            val lock = lockGpsCenterState.value
                            val lz = leafZoomState.value
                            val utmGrid = showUtmGridState.value
                            val rx = rulerAnchorState.value
                            val sx = sectionAnchorState.value
                            val pLat = pannedCenterLatState.value
                            val pLon = pannedCenterLonState.value

                            val hasNavTarget = navigationTargetStationState.value != null
                            val navTargetLat = navigationTargetStationState.value?.latitude ?: 0.0
                            val navTargetLon = navigationTargetStationState.value?.longitude ?: 0.0

                            val hasRuler = rx != null
                            val rxLat = rx?.lat ?: 0.0
                            val rxLon = rx?.lon ?: 0.0

                            val hasSection = sx != null
                            val sxLat = sx?.lat ?: 0.0
                            val sxLon = sx?.lon ?: 0.0

                            val activePan = panCommandState.value
                            val hasPan = activePan != null
                            val panIsBounds = activePan?.south != null && activePan.west != null && activePan.north != null && activePan.east != null
                            val panScript = if (panIsBounds && activePan != null) {
                                "if (typeof fitMapBounds !== 'undefined') { fitMapBounds(${activePan.south}, ${activePan.west}, ${activePan.north}, ${activePan.east}); }"
                            } else if (activePan != null) {
                                "if (typeof panToLocation !== 'undefined') { panToLocation(${activePan.centerLat}, ${activePan.centerLon}, ${activePan.zoom ?: lz}); }"
                            } else ""

                            val jsCall = """
                                (function() {
                                    var attempts = 0;
                                    var r = function() {
                                        if (typeof updateLiveLocation !== 'undefined') {
                                            updateLiveLocation($lat, $lon, $accuracy, $realPos, $lock, $lz);
                                            if (typeof setUtmGridVisible !== 'undefined') { setUtmGridVisible($utmGrid); }
                                            
                                            if ($hasNavTarget) {
                                                if (typeof updateNavigationLine !== 'undefined') {
                                                    updateNavigationLine($lat, $lon, $navTargetLat, $navTargetLon, true);
                                                }
                                            }
                                            
                                            if (typeof updateRulerLine !== 'undefined') {
                                                if ($hasRuler) {
                                                    updateRulerLine($rxLat, $rxLon, $pLat, $pLon, true);
                                                } else {
                                                    updateRulerLine(0, 0, 0, 0, false);
                                                }
                                            }
                                            if (typeof updateSectionLine !== 'undefined') {
                                                if ($hasSection) {
                                                    updateSectionLine($sxLat, $sxLon, $pLat, $pLon, true);
                                                } else {
                                                    updateSectionLine(0, 0, 0, 0, false);
                                                }
                                            }
                                            if ($hasPan) {
                                                $panScript
                                            }
                                        } else if (attempts < 40) {
                                            attempts++;
                                            setTimeout(r, 150);
                                        }
                                    };
                                    r();
                                })();
                            """.trimIndent()

                            if (activePan != null) {
                                lastExecutedPanSeq = activePan.seq
                            }
                            view?.evaluateJavascript(jsCall, null)
                        }
                    }
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.setSupportZoom(true)
                    setBackgroundColor(android.graphics.Color.WHITE)
                    tag = htmlContent
                    loadDataWithBaseURL("https://localhost", htmlContent, "text/html", "UTF-8", null)
                }
            },
            update = { webView ->
                val oldHtml = webView.tag as? String
                if (oldHtml != htmlContent) {
                    webView.tag = htmlContent
                    webView.loadDataWithBaseURL("https://localhost", htmlContent, "text/html", "UTF-8", null)
                }
                webView.evaluateJavascript(
                    "if (typeof updateLiveLocation !== 'undefined') { updateLiveLocation($currentLat, $currentLon, $gpsAccuracy, $isRealPos, $lockGpsCenter, $leafZoom); }",
                    null
                )
                val trackPtsJson = trackPoints.joinToString(prefix = "[", postfix = "]") { pt ->
                    "{\"lat\": ${pt.lat}, \"lon\": ${pt.lon}}"
                }
                webView.evaluateJavascript(
                    "if (typeof updateLiveTrackPoints !== 'undefined') { updateLiveTrackPoints($trackPtsJson); }",
                    null
                )
                webView.evaluateJavascript(
                    "if (typeof setUtmGridVisible !== 'undefined') { setUtmGridVisible($showUtmGrid); }",
                    null
                )
                webView.evaluateJavascript(
                    "if (typeof setUtmGridStyle !== 'undefined') { setUtmGridStyle($gridSizeSetting, '$gridColorSetting'); }",
                    null
                )
                val navTarget = navigationTargetStation
                if (navTarget != null) {
                    webView.evaluateJavascript(
                        "if (typeof updateNavigationLine !== 'undefined') { updateNavigationLine($currentLat, $currentLon, ${navTarget.latitude}, ${navTarget.longitude}, true); }",
                        null
                    )
                } else {
                    webView.evaluateJavascript(
                        "if (typeof updateNavigationLine !== 'undefined') { updateNavigationLine(0, 0, 0, 0, false); }",
                        null
                    )
                }

                val rx = rulerAnchor
                if (rx != null) {
                    webView.evaluateJavascript(
                        "if (typeof updateRulerLine !== 'undefined') { updateRulerLine(${rx.lat}, ${rx.lon}, $pannedCenterLat, $pannedCenterLon, true); }",
                        null
                    )
                } else {
                    webView.evaluateJavascript(
                        "if (typeof updateRulerLine !== 'undefined') { updateRulerLine(0, 0, 0, 0, false); }",
                        null
                    )
                }

                val sx = sectionAnchor
                if (sx != null) {
                    webView.evaluateJavascript(
                        "if (typeof updateSectionLine !== 'undefined') { updateSectionLine(${sx.lat}, ${sx.lon}, $pannedCenterLat, $pannedCenterLon, true); }",
                        null
                    )
                } else {
                    webView.evaluateJavascript(
                        "if (typeof updateSectionLine !== 'undefined') { updateSectionLine(0, 0, 0, 0, false); }",
                        null
                    )
                }

                if (panCommand != null && panCommand.seq != lastExecutedPanSeq) {
                    lastExecutedPanSeq = panCommand.seq
                    val s = panCommand.south
                    val w = panCommand.west
                    val n = panCommand.north
                    val e = panCommand.east
                    val jsNav = if (s != null && w != null && n != null && e != null) {
                        "if (typeof fitMapBounds !== 'undefined') { fitMapBounds($s, $w, $n, $e); }"
                    } else {
                        val z = panCommand.zoom ?: leafZoom
                        "if (typeof panToLocation !== 'undefined') { panToLocation(${panCommand.centerLat}, ${panCommand.centerLon}, $z); }"
                    }
                    webView.evaluateJavascript(jsNav, null)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Precision Target Reticle/Crosshair in Center focus of Map View
        Canvas(
            modifier = Modifier
                .align(Alignment.Center)
                .size(44.dp)
        ) {
            val strokeThick = 2f
            val crosshairColor = if (isOutdoorMode) Color(0xCC0D47A1) else Color(0xCC109D96)

            // Draw concentric target circle
            drawCircle(
                color = crosshairColor,
                radius = size.width / 4,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeThick)
            )
            // Center plus crosshairs
            drawLine(
                color = crosshairColor,
                start = Offset(size.width / 2, 0f),
                end = Offset(size.width / 2, size.height),
                strokeWidth = strokeThick
            )
            drawLine(
                color = crosshairColor,
                start = Offset(0f, size.height / 2),
                end = Offset(size.width, size.height / 2),
                strokeWidth = strokeThick
            )
        }
    }
}

enum class MapLayerProvider(val label: String, val url: String) {
    ESRI_SATELLITE("Esri World Sat (No-Key)", "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"),
    GOOGLE_SATELLITE("Google Sat", "https://mt1.google.com/vt/lyrs=s&x={x}&y={y}&z={z}"),
    GOOGLE_HYBRID("Google Hybrid", "https://mt1.google.com/vt/lyrs=y&x={x}&y={y}&z={z}"),
    GOOGLE_TERRAIN("Google Terrain/Topo", "https://mt1.google.com/vt/lyrs=p&x={x}&y={y}&z={z}"),
    GOOGLE_ROADMAP("Google Roadmap", "https://mt1.google.com/vt/lyrs=m&x={x}&y={y}&z={z}"),
    MAPBOX_SAT_STREETS("Mapbox Satellite Streets", "https://api.mapbox.com/styles/v1/mapbox/satellite-streets-v11/tiles/{z}/{x}/{y}?access_token={token}"),
    MAPBOX_SATELLITE("Mapbox Pure Sat", "https://api.mapbox.com/styles/v1/mapbox/satellite-v9/tiles/{z}/{x}/{y}?access_token={token}"),
    MAPBOX_OUTDOORS("Mapbox Outdoors Topo", "https://api.mapbox.com/styles/v1/mapbox/outdoors-v11/tiles/{z}/{x}/{y}?access_token={token}"),
    OPEN_STREET_MAP("OSM Standard", "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"),
    OPEN_TOPO_MAP("OpenTopoMap", "https://{s}.tile.opentopomap.org/{z}/{x}/{y}.png")
}
