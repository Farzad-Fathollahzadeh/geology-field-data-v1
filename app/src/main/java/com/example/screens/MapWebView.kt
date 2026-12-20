package com.example

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
    // 24 MB in-memory LRU cache for MBTiles/SQLiteDB tiles to avoid repeated disk SQLite lookups during pan/zoom
    private val tileMemCache = object : android.util.LruCache<String, ByteArray>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size.coerceAtLeast(1)
    }

    fun getDatabase(file: java.io.File): android.database.sqlite.SQLiteDatabase? {
        val path = file.absolutePath
        openDbs[path]?.let { existing -> if (existing.isOpen) return existing }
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
            tileMemCache.evictAll()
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
        val safeZ = z.coerceIn(0, 22)
        val cacheKey = "${file.absolutePath}|$safeZ|$x|$y"
        tileMemCache.get(cacheKey)?.let { return it }

        val db = getDatabase(file) ?: return null
        val tmsY = (1 shl safeZ) - 1 - y
        var cursor: android.database.Cursor? = null
        try {
            cursor = db.rawQuery(
                "SELECT tile_data FROM tiles WHERE zoom_level = ? AND tile_column = ? AND tile_row = ?",
                arrayOf(safeZ.toString(), x.toString(), tmsY.toString())
            )
            if (cursor.moveToFirst()) {
                val bytes = cursor.getBlob(0)
                if (bytes != null) tileMemCache.put(cacheKey, bytes)
                return bytes
            }
        } catch (_: Exception) {
            // Fallback for SAS.Planet / RMaps / OsmAnd .sqlitedb schema: tiles(x, y, z, s, image)
            cursor?.close()
            cursor = null
            try {
                val inverted = isInvertedSqlitedb(file.absolutePath, db)
                val targetZ = if (inverted) (17 - safeZ) else safeZ
                cursor = db.rawQuery(
                    "SELECT image FROM tiles WHERE x = ? AND y = ? AND z = ?",
                    arrayOf(x.toString(), y.toString(), targetZ.toString())
                )
                if (cursor.moveToFirst()) {
                    val bytes = cursor.getBlob(0)
                    if (bytes != null) tileMemCache.put(cacheKey, bytes)
                    return bytes
                }
            } catch (_: Exception) {
            }
        } finally {
            try { cursor?.close() } catch (_: Exception) {}
        }
        return null
    }
}

private class MapJsDispatchCache {
    var htmlHash: Int = 0
    var isPageReady: Boolean = false
    var lastLocationSig: String = ""
    var lastTrackJson: String = ""
    var lastGridVisible: Boolean? = null
    var lastGridStyleSig: String = ""
    var lastNavSig: String = ""
    var lastRulerSig: String = ""
    var lastSectionSig: String = ""
    var lastPanSeq: Long = 0L

    fun resetForReload() {
        isPageReady = false
        lastLocationSig = ""
        lastTrackJson = ""
        lastGridVisible = null
        lastGridStyleSig = ""
        lastNavSig = ""
        lastRulerSig = ""
        lastSectionSig = ""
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
    downloadedRegions: List<OfflineRegion> = emptyList(),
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
    soilGridSamples: List<SoilGridSampleEntity> = emptyList(),
    showSoilGridOverlay: Boolean = true,
    targetRanks: List<StationTargetRank> = emptyList(),
    showTargetPriorityOverlay: Boolean = false,
    showStationsOverlay: Boolean = true,
    showSymbolsOverlay: Boolean = true,
    showContactsOverlay: Boolean = true,
    modifier: Modifier = Modifier
) {
    val localCtx = androidx.compose.ui.platform.LocalContext.current
    val sasOverlayMaxZooms by produceState<Map<String, Int>>(initialValue = emptyMap(), sasOverlayIds) {
        value = try {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                sasOverlayIds.associateWith { id ->
                    try {
                        (SasZmpStorage.findSourceById(localCtx, id)?.maxZoom ?: 19).coerceIn(5, 21)
                    } catch (_: Throwable) {
                        19
                    }
                }
            }
        } catch (_: Throwable) {
            emptyMap()
        }
    }
    val mbtilesMaxZooms by produceState<Map<String, Int>>(initialValue = emptyMap(), activeMbtilesList) {
        value = try {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val dir = UserMapManager.getMbtilesDir(localCtx)
                activeMbtilesList.associate { (name, _) ->
                    val maxZ = try {
                        val file = java.io.File(dir, name)
                        val info = if (file.exists()) UserMapManager.getMbtilesInfo(file) else null
                        (info?.maxZoom ?: 19).coerceIn(5, 21)
                    } catch (_: Throwable) {
                        19
                    }
                    name to maxZ
                }
            }
        } catch (_: Throwable) {
            emptyMap()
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
    
    val htmlContent = remember(stations, observations, contactsList, resolvedTileUrl, isOutdoorMode, baseMapOpacity, offlineModeForce, showOfflineBoundaries, downloadedRegions, importedFeatures, savedTracks, showTracksOverlay, isSimpleMode, gridSizeSetting, gridColorSetting, activeMbtilesList, calibratedMapsList, sasOverlayIds, sasOverlayOpacity, baseMaxNativeZoom, baseTileRevision, sasOverlayMaxZooms, mbtilesMaxZooms, soilGridSamples, showSoilGridOverlay, targetRanks, showTargetPriorityOverlay, showStationsOverlay, showSymbolsOverlay, showContactsOverlay) {
        try {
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
                mbtilesMaxZooms = mbtilesMaxZooms,
                soilGridSamples = soilGridSamples,
                showSoilGridOverlay = showSoilGridOverlay,
                targetRanks = targetRanks,
                showTargetPriorityOverlay = showTargetPriorityOverlay,
                showStationsOverlay = showStationsOverlay,
                showSymbolsOverlay = showSymbolsOverlay,
                showContactsOverlay = showContactsOverlay
            )
        } catch (_: Throwable) {
            "<!DOCTYPE html><html><body style=\"font-family:sans-serif;padding:24px;text-align:center;\"><h3>Map renderer fallback</h3><p>Unable to prepare interactive map layers.</p></body></html>"
        }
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
    val onCenterChangedState = androidx.compose.runtime.rememberUpdatedState(onCenterChanged)
    val onZoomChangedState = androidx.compose.runtime.rememberUpdatedState(onZoomChanged)
    val onStationClickedState = androidx.compose.runtime.rememberUpdatedState(onStationClicked)
    val trackPtsJsonState = androidx.compose.runtime.rememberUpdatedState(
        remember(trackPoints) {
            if (trackPoints.isEmpty()) "[]"
            else {
                val step = if (trackPoints.size > 1500) (trackPoints.size / 1500).coerceAtLeast(1) else 1
                val sb = StringBuilder((trackPoints.size / step + 2) * 38)
                sb.append('[')
                var first = true
                var i = 0
                while (i < trackPoints.size) {
                    val pt = trackPoints[i]
                    if (!first) sb.append(',')
                    first = false
                    sb.append("{\"lat\":").append(pt.lat).append(",\"lon\":").append(pt.lon).append('}')
                    i += step
                }
                if (step > 1 && (trackPoints.size - 1) % step != 0) {
                    val last = trackPoints.last()
                    sb.append(",{\"lat\":").append(last.lat).append(",\"lon\":").append(last.lon).append('}')
                }
                sb.append(']')
                sb.toString()
            }
        }
    )
    val trackPtsJson = trackPtsJsonState.value
    val gridSizeState = androidx.compose.runtime.rememberUpdatedState(gridSizeSetting)
    val gridColorState = androidx.compose.runtime.rememberUpdatedState(gridColorSetting)
    val jsDispatchCache = remember { MapJsDispatchCache() }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewFailed by remember { mutableStateOf(false) }
    var isWebViewDisposed by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        isWebViewDisposed = false
        onDispose {
            isWebViewDisposed = true
            try {
                webViewRef?.apply {
                    removeJavascriptInterface("AndroidInterface")
                    stopLoading()
                    loadUrl("about:blank")
                    clearHistory()
                    destroy()
                }
            } catch (_: Throwable) {}
            webViewRef = null
        }
    }

    Box(
        modifier = modifier
    ) {
        if (webViewFailed) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                androidx.compose.material3.Text(
                    text = "Map WebView unavailable on this device",
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                )
                androidx.compose.material3.Text(
                    text = "Please update Android System WebView or switch to Offline mode.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Box
        }

        AndroidView(
            factory = { ctx ->
                // Capture applicationContext on the main thread; never call view.getContext() inside shouldInterceptRequest (IO thread)!
                val appContext = ctx.applicationContext
                val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
                try {
                WebView(ctx).apply {
                    webViewRef = this
                    addJavascriptInterface(object {
                        @android.webkit.JavascriptInterface
                        fun onCenterChanged(lat: Double, lon: Double) {
                            mainHandler.post {
                                onCenterChangedState.value(lat, lon)
                            }
                        }

                        @android.webkit.JavascriptInterface
                        fun onZoomChanged(lvl: Int) {
                            mainHandler.post {
                                onZoomChangedState.value(lvl)
                            }
                        }

                        @android.webkit.JavascriptInterface
                        fun onStationClicked(stationId: Int) {
                            mainHandler.post {
                                onStationClickedState.value(stationId)
                            }
                        }
                    }, "AndroidInterface")

                    webViewClient = object : WebViewClient() {
                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: android.webkit.RenderProcessGoneDetail?
                        ): Boolean {
                            mainHandler.post {
                                webViewFailed = true
                            }
                            return true
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: android.webkit.WebResourceRequest?
                        ): android.webkit.WebResourceResponse? {
                            return try {
                            val url = request?.url?.toString() ?: return null

                            // Serve bundled offline Leaflet library, styles, and marker icons directly from APK assets
                            if (url.startsWith("https://assets.local/")) {
                                val assetPath = url.substring("https://assets.local/".length)
                                    .substringBefore("?")
                                    .trimStart('/')
                                if (assetPath.isNotBlank() && !assetPath.contains("..")) {
                                    try {
                                        val mime = when {
                                            assetPath.endsWith(".js", true) -> "application/javascript"
                                            assetPath.endsWith(".css", true) -> "text/css"
                                            assetPath.endsWith(".png", true) -> "image/png"
                                            assetPath.endsWith(".svg", true) -> "image/svg+xml"
                                            else -> "application/octet-stream"
                                        }
                                        return android.webkit.WebResourceResponse(
                                            mime,
                                            "UTF-8",
                                            appContext.assets.open(assetPath)
                                        )
                                    } catch (_: Exception) {}
                                }
                            }

                            // Handle SAS.Planet ZMP & built-in providers (QuadKey, EPSG:3395, Headers, SQLite Cache)
                            if (url.startsWith("https://sas.local/")) {
                                return SasTileProxy.interceptTileRequest(appContext, url, offlineModeForceState.value)
                            }
                            
                            // Handle custom local mbtiles tiles directly from disk!
                            if (url.startsWith("https://mbtiles.local/")) {
                                val path = url.substring("https://mbtiles.local/".length)
                                val parts = path.split("/")
                                if (parts.size >= 4) {
                                    try {
                                        val fileName = java.net.URLDecoder.decode(parts[0], "UTF-8")
                                        val z = parts[1].toIntOrNull() ?: -1
                                        val x = parts[2].toIntOrNull() ?: -1
                                        val yStr = parts[3].substringBefore("?").substringBefore(".")
                                        val y = yStr.toIntOrNull() ?: -1
                                        if (z !in 0..22 || x < 0 || y < 0) {
                                            return android.webkit.WebResourceResponse("image/png", "UTF-8", java.io.ByteArrayInputStream(ByteArray(0)))
                                        }
                                        
                                        val mbtilesDir = java.io.File(appContext.filesDir, "mbtiles")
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
                                val rawName = url.substring("https://georef.local/".length).substringBefore("?")
                                try {
                                    val fileName = java.net.URLDecoder.decode(rawName, "UTF-8")
                                    val dir = UserMapManager.getGeorefDir(appContext)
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
                                val helper = try {
                                    com.example.TileCacheDatabaseHelper.getInstance(appContext)
                                } catch (_: Exception) {
                                    null
                                }
                                val cached = try { helper?.getTile(url) } catch (_: Exception) { null }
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
                                
                                var connection: java.net.HttpURLConnection? = null
                                try {
                                    connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                                    connection.connectTimeout = 6000
                                    connection.readTimeout = 6000
                                    connection.useCaches = false
                                    connection.instanceFollowRedirects = true
                                    connection.setRequestProperty(
                                        "User-Agent",
                                        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                                    )
                                    connection.connect()

                                    if (connection.responseCode == 200) {
                                        val contentType = connection.contentType?.substringBefore(";")?.trim()?.ifEmpty { "image/png" } ?: "image/png"
                                        val bytes = connection.inputStream.use { it.readBytes() }
                                        if (bytes.isNotEmpty() && (contentType.startsWith("image/", true) || (contentType.equals("application/octet-stream", true) && bytes.size > 64))) {
                                            val finalMime = if (contentType.startsWith("image/", true)) contentType else "image/png"
                                            try { helper?.putTile(url, bytes, finalMime) } catch (_: Exception) {}
                                            return android.webkit.WebResourceResponse(
                                                finalMime,
                                                "UTF-8",
                                                java.io.ByteArrayInputStream(bytes)
                                            )
                                        }
                                    }
                                } catch (_: Exception) {
                                    // Fail gracefully (e.g. no internet/timeout)
                                } finally {
                                    try { connection?.disconnect() } catch (_: Exception) {}
                                }
                            }
                            super.shouldInterceptRequest(view, request)
                            } catch (_: Throwable) {
                                null
                            }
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
                            val panScript = if (activePan != null) {
                                if (panIsBounds) {
                                    "if (typeof fitMapBounds !== 'undefined') { fitMapBounds(${activePan.south}, ${activePan.west}, ${activePan.north}, ${activePan.east}); }"
                                } else {
                                    "if (typeof panToLocation !== 'undefined') { panToLocation(${activePan.centerLat}, ${activePan.centerLon}, ${activePan.zoom ?: lz}); }"
                                }
                            } else ""

                            if (isWebViewDisposed || webViewRef == null) return
                            val tJson = trackPtsJsonState.value
                            val gSize = gridSizeState.value
                            val gColor = gridColorState.value.replace("'", "").replace("\\", "")

                            val jsCall = """
                                (function() {
                                    var attempts = 0;
                                    var r = function() {
                                        if (typeof updateLiveLocation !== 'undefined') {
                                            updateLiveLocation($lat, $lon, $accuracy, $realPos, $lock, $lz);
                                            if (typeof updateLiveTrackPoints !== 'undefined') { updateLiveTrackPoints($tJson); }
                                            if (typeof setUtmGridVisible !== 'undefined') { setUtmGridVisible($utmGrid); }
                                            if (typeof setUtmGridStyle !== 'undefined') { setUtmGridStyle($gSize, '$gColor'); }
                                            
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

                            jsDispatchCache.isPageReady = true
                            jsDispatchCache.lastLocationSig = "$lat,$lon,$accuracy,$realPos,$lock,$lz"
                            jsDispatchCache.lastTrackJson = tJson
                            jsDispatchCache.lastGridVisible = utmGrid
                            jsDispatchCache.lastGridStyleSig = "$gSize|$gColor"
                            jsDispatchCache.lastNavSig = if (hasNavTarget) "$lat,$lon,$navTargetLat,$navTargetLon,true" else "0,0,0,0,false"
                            jsDispatchCache.lastRulerSig = if (hasRuler) "$rxLat,$rxLon,$pLat,$pLon,true" else "0,0,0,0,false"
                            jsDispatchCache.lastSectionSig = if (hasSection) "$sxLat,$sxLon,$pLat,$pLon,true" else "0,0,0,0,false"
                            if (activePan != null) {
                                jsDispatchCache.lastPanSeq = activePan.seq
                            }
                            try {
                                view?.evaluateJavascript(jsCall, null)
                            } catch (_: Throwable) {}
                        }
                    }
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.setSupportZoom(true)
                    setBackgroundColor(android.graphics.Color.WHITE)
                    jsDispatchCache.htmlHash = htmlContent.hashCode()
                    jsDispatchCache.isPageReady = false
                    tag = htmlContent
                    loadDataWithBaseURL("https://localhost", htmlContent, "text/html", "UTF-8", null)
                }
                } catch (_: Throwable) {
                    mainHandler.post { webViewFailed = true }
                    android.view.View(ctx)
                }
            },
            update = { view ->
                if (isWebViewDisposed) return@AndroidView
                val webView = view as? WebView ?: return@AndroidView
                val newHash = htmlContent.hashCode()
                val oldHtml = webView.tag as? String
                if (jsDispatchCache.htmlHash != newHash || oldHtml != htmlContent) {
                    jsDispatchCache.htmlHash = newHash
                    jsDispatchCache.resetForReload()
                    webView.tag = htmlContent
                    try {
                        webView.loadDataWithBaseURL("https://localhost", htmlContent, "text/html", "UTF-8", null)
                    } catch (_: Throwable) {
                        webViewFailed = true
                    }
                    return@AndroidView
                }

                if (!jsDispatchCache.isPageReady) {
                    return@AndroidView
                }

                // Coalesce & diff only changed properties into a single evaluateJavascript IPC batch
                val jsBatch = StringBuilder()

                val locSig = "$currentLat,$currentLon,$gpsAccuracy,$isRealPos,$lockGpsCenter,$leafZoom"
                if (jsDispatchCache.lastLocationSig != locSig) {
                    jsDispatchCache.lastLocationSig = locSig
                    jsBatch.append("if(typeof updateLiveLocation!=='undefined'){updateLiveLocation($locSig);}")
                }

                if (jsDispatchCache.lastTrackJson != trackPtsJson) {
                    jsDispatchCache.lastTrackJson = trackPtsJson
                    jsBatch.append("if(typeof updateLiveTrackPoints!=='undefined'){updateLiveTrackPoints($trackPtsJson);}")
                }

                if (jsDispatchCache.lastGridVisible != showUtmGrid) {
                    jsDispatchCache.lastGridVisible = showUtmGrid
                    jsBatch.append("if(typeof setUtmGridVisible!=='undefined'){setUtmGridVisible($showUtmGrid);}")
                }

                val safeGridColor = gridColorSetting.replace("'", "").replace("\\", "")
                val gridStyleSig = "$gridSizeSetting|$safeGridColor"
                if (jsDispatchCache.lastGridStyleSig != gridStyleSig) {
                    jsDispatchCache.lastGridStyleSig = gridStyleSig
                    jsBatch.append("if(typeof setUtmGridStyle!=='undefined'){setUtmGridStyle($gridSizeSetting,'$safeGridColor');}")
                }

                val navTarget = navigationTargetStation
                val navSig = if (navTarget != null) "$currentLat,$currentLon,${navTarget.latitude},${navTarget.longitude},true" else "0,0,0,0,false"
                if (jsDispatchCache.lastNavSig != navSig) {
                    jsDispatchCache.lastNavSig = navSig
                    jsBatch.append("if(typeof updateNavigationLine!=='undefined'){updateNavigationLine($navSig);}")
                }

                val rx = rulerAnchor
                val rulerSig = if (rx != null) "${rx.lat},${rx.lon},$pannedCenterLat,$pannedCenterLon,true" else "0,0,0,0,false"
                if (jsDispatchCache.lastRulerSig != rulerSig) {
                    jsDispatchCache.lastRulerSig = rulerSig
                    jsBatch.append("if(typeof updateRulerLine!=='undefined'){updateRulerLine($rulerSig);}")
                }

                val sx = sectionAnchor
                val sectionSig = if (sx != null) "${sx.lat},${sx.lon},$pannedCenterLat,$pannedCenterLon,true" else "0,0,0,0,false"
                if (jsDispatchCache.lastSectionSig != sectionSig) {
                    jsDispatchCache.lastSectionSig = sectionSig
                    jsBatch.append("if(typeof updateSectionLine!=='undefined'){updateSectionLine($sectionSig);}")
                }

                if (panCommand != null && panCommand.seq != jsDispatchCache.lastPanSeq) {
                    jsDispatchCache.lastPanSeq = panCommand.seq
                    val s = panCommand.south
                    val w = panCommand.west
                    val n = panCommand.north
                    val e = panCommand.east
                    if (s != null && w != null && n != null && e != null) {
                        jsBatch.append("if(typeof fitMapBounds!=='undefined'){fitMapBounds($s,$w,$n,$e);}")
                    } else {
                        val z = panCommand.zoom ?: leafZoom
                        jsBatch.append("if(typeof panToLocation!=='undefined'){panToLocation(${panCommand.centerLat},${panCommand.centerLon},$z);}")
                    }
                }

                if (jsBatch.isNotEmpty()) {
                    try {
                        webView.evaluateJavascript(jsBatch.toString(), null)
                    } catch (_: Throwable) {}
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
