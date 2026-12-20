package com.example

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh

/**
 * SAS.Planet-compatible projection modes (matching params.txt `projection=` values in sasgis/sas.planet.src).
 */
enum class SasProjection(val code: Int, val label: String) {
    SPHERICAL_MERCATOR(1, "EPSG:3857 (Web Mercator)"),
    ELLIPTICAL_MERCATOR(2, "EPSG:3395 (Elliptical / Yandex)"),
    LON_LAT(3, "EPSG:4326 (Geographic Lon/Lat)");

    companion object {
        fun fromCode(code: Int): SasProjection = entries.find { it.code == code } ?: SPHERICAL_MERCATOR
    }
}

/**
 * Tile addressing schemes supported by SAS.Planet ZMP providers.
 */
enum class SasTileAddressing {
    XYZ,
    TMS,
    QUADKEY,
    Z_PLUS_1
}

/**
 * Represents a map or overlay source following the SAS.Planet ZMP (params.txt + GetUrlScript.txt) model.
 */
data class SasMapSource(
    val id: String,
    val name: String,
    val category: String = "Satellite",
    val urlTemplate: String,
    val subdomains: List<String> = emptyList(),
    val projection: SasProjection = SasProjection.SPHERICAL_MERCATOR,
    val addressing: SasTileAddressing = SasTileAddressing.XYZ,
    val isOverlay: Boolean = false,
    val minZoom: Int = 1,
    val maxZoom: Int = 20,
    val referer: String? = null,
    val userAgent: String? = null,
    val contentType: String = "image/png",
    val isBuiltIn: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("category", category)
        put("urlTemplate", urlTemplate)
        put("subdomains", JSONArray(subdomains))
        put("projection", projection.code)
        put("addressing", addressing.name)
        put("isOverlay", isOverlay)
        put("minZoom", minZoom)
        put("maxZoom", maxZoom)
        if (referer != null) put("referer", referer)
        if (userAgent != null) put("userAgent", userAgent)
        put("contentType", contentType)
        put("isBuiltIn", isBuiltIn)
    }

    companion object {
        fun fromJson(obj: JSONObject): SasMapSource {
            val subsArray = obj.optJSONArray("subdomains")
            val subs = mutableListOf<String>()
            if (subsArray != null) {
                for (i in 0 until subsArray.length()) {
                    val s = subsArray.optString(i)
                    if (s.isNotBlank()) subs.add(s)
                }
            }
            val addrName = obj.optString("addressing", SasTileAddressing.XYZ.name)
            val addr = try { SasTileAddressing.valueOf(addrName) } catch (_: Exception) { SasTileAddressing.XYZ }
            return SasMapSource(
                id = obj.optString("id", UUID.randomUUID().toString()),
                name = obj.optString("name", "Custom SAS Map"),
                category = obj.optString("category", "Custom ZMP"),
                urlTemplate = obj.optString("urlTemplate", ""),
                subdomains = subs,
                projection = SasProjection.fromCode(obj.optInt("projection", 1)),
                addressing = addr,
                isOverlay = obj.optBoolean("isOverlay", false),
                minZoom = obj.optInt("minZoom", 1),
                maxZoom = obj.optInt("maxZoom", 20),
                referer = obj.optString("referer", "").takeIf { it.isNotBlank() },
                userAgent = obj.optString("userAgent", "").takeIf { it.isNotBlank() },
                contentType = obj.optString("contentType", "image/png"),
                isBuiltIn = obj.optBoolean("isBuiltIn", false)
            )
        }
    }
}

/**
 * Built-in catalog of SAS.Planet (sas.maps) base maps and transparent overlays.
 */
object SasPlanetCatalog {
    val builtInBaseMaps: List<SasMapSource> = listOf(
        SasMapSource(
            id = "sas_google_sat",
            name = "Google Satellite",
            category = "Satellite",
            urlTemplate = "https://mt{s}.google.com/vt/lyrs=s&x={x}&y={y}&z={z}",
            subdomains = listOf("0", "1", "2", "3"),
            maxZoom = 21,
            contentType = "image/jpeg",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_google_hybrid",
            name = "Google Hybrid",
            category = "Satellite",
            urlTemplate = "https://mt{s}.google.com/vt/lyrs=y&x={x}&y={y}&z={z}",
            subdomains = listOf("0", "1", "2", "3"),
            maxZoom = 21,
            contentType = "image/jpeg",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_bing_sat",
            name = "Bing Maps Satellite",
            category = "Satellite",
            urlTemplate = "https://ecn.t{s}.tiles.virtualearth.net/tiles/a{q}.jpeg?g=14571",
            subdomains = listOf("0", "1", "2", "3"),
            addressing = SasTileAddressing.QUADKEY,
            maxZoom = 20,
            contentType = "image/jpeg",
            referer = "https://www.bing.com/maps",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_esri_sat",
            name = "Esri World Imagery",
            category = "Satellite",
            urlTemplate = "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}",
            maxZoom = 19,
            contentType = "image/jpeg",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_yandex_sat",
            name = "Yandex Satellite (EPSG:3395)",
            category = "Satellite",
            urlTemplate = "https://sat0{s}.maps.yandex.net/tiles?l=sat&x={x}&y={y}&z={z}",
            subdomains = listOf("1", "2", "3", "4"),
            projection = SasProjection.ELLIPTICAL_MERCATOR,
            maxZoom = 19,
            contentType = "image/jpeg",
            referer = "https://yandex.com/maps/",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_opentopomap",
            name = "OpenTopoMap",
            category = "Topo",
            urlTemplate = "https://{s}.tile.opentopomap.org/{z}/{x}/{y}.png",
            subdomains = listOf("a", "b", "c"),
            maxZoom = 17,
            contentType = "image/png",
            referer = "https://opentopomap.org/",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_google_terrain",
            name = "Google Terrain / Topo",
            category = "Topo",
            urlTemplate = "https://mt{s}.google.com/vt/lyrs=p&x={x}&y={y}&z={z}",
            subdomains = listOf("0", "1", "2", "3"),
            maxZoom = 18,
            contentType = "image/jpeg",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_esri_topo",
            name = "Esri World Topo",
            category = "Topo",
            urlTemplate = "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/{z}/{y}/{x}",
            maxZoom = 19,
            contentType = "image/jpeg",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_macrostrat_base",
            name = "Macrostrat Geology Map",
            category = "Geology",
            urlTemplate = "https://tiles.macrostrat.org/carto/{z}/{x}/{y}.png",
            maxZoom = 16,
            contentType = "image/png",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_osm",
            name = "OpenStreetMap Standard",
            category = "Street",
            urlTemplate = "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png",
            subdomains = listOf("a", "b", "c"),
            maxZoom = 19,
            contentType = "image/png",
            referer = "https://www.openstreetmap.org/",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_google_roadmap",
            name = "Google Roadmap",
            category = "Street",
            urlTemplate = "https://mt{s}.google.com/vt/lyrs=m&x={x}&y={y}&z={z}",
            subdomains = listOf("0", "1", "2", "3"),
            maxZoom = 20,
            contentType = "image/png",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_bing_hybrid",
            name = "Bing Maps Hybrid",
            category = "Satellite",
            urlTemplate = "https://ecn.t{s}.tiles.virtualearth.net/tiles/h{q}.jpeg?g=14571",
            subdomains = listOf("0", "1", "2", "3"),
            addressing = SasTileAddressing.QUADKEY,
            maxZoom = 20,
            contentType = "image/jpeg",
            referer = "https://www.bing.com/maps",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_sentinel2_cloudless",
            name = "Sentinel-2 Cloudless (EOX)",
            category = "Geology",
            urlTemplate = "https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-2021_3857/default/g/{z}/{y}/{x}.jpg",
            maxZoom = 15,
            contentType = "image/jpeg",
            isBuiltIn = true
        )
    )

    val builtInOverlays: List<SasMapSource> = listOf(
        SasMapSource(
            id = "sas_ov_macrostrat",
            name = "Macrostrat Geology Overlay",
            category = "Geology Overlay",
            urlTemplate = "https://tiles.macrostrat.org/carto/{z}/{x}/{y}.png",
            isOverlay = true,
            maxZoom = 16,
            contentType = "image/png",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_ov_esri_hillshade",
            name = "Esri World Hillshade",
            category = "Terrain Overlay",
            urlTemplate = "https://services.arcgisonline.com/arcgis/rest/services/Elevation/World_Hillshade/MapServer/tile/{z}/{y}/{x}",
            isOverlay = true,
            maxZoom = 18,
            contentType = "image/jpeg",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_ov_google_labels",
            name = "Google Roads & Labels",
            category = "Labels Overlay",
            urlTemplate = "https://mt{s}.google.com/vt/lyrs=h&x={x}&y={y}&z={z}",
            subdomains = listOf("0", "1", "2", "3"),
            isOverlay = true,
            maxZoom = 20,
            contentType = "image/png",
            isBuiltIn = true
        ),
        SasMapSource(
            id = "sas_ov_esri_boundaries",
            name = "Esri Places & Boundaries",
            category = "Labels Overlay",
            urlTemplate = "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/{z}/{y}/{x}",
            isOverlay = true,
            maxZoom = 18,
            contentType = "image/png",
            isBuiltIn = true
        )
    )

    fun allBuiltIn(): List<SasMapSource> = builtInBaseMaps + builtInOverlays
}

/**
 * Persistent storage for user-imported SAS.Planet ZMP sources.
 */
object SasZmpStorage {
    private const val PREFS_NAME = "sas_planet_zmp_prefs"
    private const val KEY_ZMP_SOURCES = "sas_zmp_sources_json"
    private const val KEY_CUSTOM_XYZ_SOURCE = "sas_custom_xyz_source_json"

    fun getCustomSources(context: Context): List<SasMapSource> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ZMP_SOURCES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<SasMapSource>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val src = SasMapSource.fromJson(obj)
                if (src.id != "custom_xyz_server") list.add(src)
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveCustomSources(context: Context, sources: List<SasMapSource>) {
        val arr = JSONArray()
        sources.filter { it.id != "custom_xyz_server" }.forEach { arr.put(it.toJson()) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ZMP_SOURCES, arr.toString())
            .apply()
    }

    fun saveCustomXyzSource(context: Context, source: SasMapSource) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_XYZ_SOURCE, source.toJson().toString())
            .apply()
    }

    fun getCustomXyzSource(context: Context): SasMapSource? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_XYZ_SOURCE, null) ?: return null
        return try {
            SasMapSource.fromJson(JSONObject(raw))
        } catch (_: Exception) {
            null
        }
    }

    fun addOrUpdateSource(context: Context, source: SasMapSource) {
        if (source.id == "custom_xyz_server") {
            saveCustomXyzSource(context, source)
            return
        }
        val current = getCustomSources(context).toMutableList()
        current.removeAll { it.id == source.id }
        current.add(0, source)
        saveCustomSources(context, current)
    }

    fun deleteSource(context: Context, id: String) {
        if (id == "custom_xyz_server") {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().remove(KEY_CUSTOM_XYZ_SOURCE).apply()
            return
        }
        val current = getCustomSources(context).toMutableList()
        current.removeAll { it.id == id }
        saveCustomSources(context, current)
    }

    fun findSourceById(context: Context, id: String): SasMapSource? {
        if (id == "custom_xyz_server") {
            getCustomXyzSource(context)?.let { return it }
        }
        return SasPlanetCatalog.allBuiltIn().find { it.id == id }
            ?: getCustomSources(context).find { it.id == id }
            ?: getCustomXyzSource(context)?.takeIf { it.id == id }
    }
}

/**
 * Parses SAS.Planet `.zmp` archives (ZIP containing `params.txt` & optional `GetUrlScript.txt`)
 * or standalone `params.txt` files directly from Android URIs.
 */
object SasZmpParser {

    fun importFromUri(context: Context, uri: Uri): Result<SasMapSource> {
        return try {
            var paramsText: String? = null
            var scriptText: String? = null

            val fileName = queryFileName(context, uri) ?: "custom.zmp"
            val isTxt = fileName.endsWith(".txt", ignoreCase = true)

            if (isTxt) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    paramsText = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                }
            } else {
                // Try reading as ZIP (.zmp)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val zis = ZipInputStream(stream)
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val entryName = entry.name.lowercase()
                        if (!entry.isDirectory) {
                            if (entryName == "params.txt" || entryName.endsWith("/params.txt")) {
                                paramsText = zis.readBytes().toString(Charsets.UTF_8)
                            } else if (entryName == "geturlscript.txt" || entryName.endsWith("/geturlscript.txt")) {
                                scriptText = zis.readBytes().toString(Charsets.UTF_8)
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                // Fallback: if not a zip, try reading raw text as params.txt
                if (paramsText == null) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                        if (text.contains("[PARAMS]", ignoreCase = true) || text.contains("DefURLBase", ignoreCase = true)) {
                            paramsText = text
                        }
                    }
                }
            }

            val rawParams = paramsText ?: return Result.failure(
                Exception("params.txt was not found inside the ZMP archive.")
            )

            val parsed = parseParamsAndScript(rawParams, scriptText, fileName)
            if (parsed.urlTemplate.isBlank()) {
                return Result.failure(Exception("Server URL (DefURLBase) in the ZMP file is invalid."))
            }
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun importFromUrl(rawUrl: String): Result<SasMapSource> {
        return try {
            val normalizedUrl = normalizeGitHubUrl(rawUrl.trim())
            if (normalizedUrl.endsWith(".zmp", ignoreCase = true)) {
                val connection = URL(normalizedUrl).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = 8000
                    connection.readTimeout = 8000
                    connection.setRequestProperty("User-Agent", "GeoFieldPro/${BuildConfig.VERSION_NAME}")
                    connection.connect()
                    if (connection.responseCode !in 200..299) {
                        return Result.failure(Exception("Failed to fetch ZMP file (HTTP ${connection.responseCode})"))
                    }
                    var paramsText: String? = null
                    var scriptText: String? = null
                    connection.inputStream.use { stream ->
                        val zis = ZipInputStream(stream)
                        var entry = zis.nextEntry
                        while (entry != null) {
                            val entryName = entry.name.lowercase()
                            if (!entry.isDirectory) {
                                if (entryName == "params.txt" || entryName.endsWith("/params.txt")) {
                                    paramsText = zis.readBytes().toString(Charsets.UTF_8)
                                } else if (entryName == "geturlscript.txt" || entryName.endsWith("/geturlscript.txt")) {
                                    scriptText = zis.readBytes().toString(Charsets.UTF_8)
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                    val rawParams = paramsText ?: return Result.failure(Exception("params.txt was not found in the ZMP archive."))
                    val parsed = parseParamsAndScript(rawParams, scriptText, normalizedUrl.substringAfterLast("/"))
                    if (parsed.urlTemplate.isBlank()) {
                        return Result.failure(Exception("DefURLBase in the ZMP file is invalid."))
                    }
                    Result.success(parsed)
                } finally {
                    connection.disconnect()
                }
            } else {
                val connection = URL(normalizedUrl).openConnection() as HttpURLConnection
                val paramsText = try {
                    connection.connectTimeout = 8000
                    connection.readTimeout = 8000
                    connection.setRequestProperty("User-Agent", "GeoFieldPro/${BuildConfig.VERSION_NAME}")
                    connection.connect()
                    if (connection.responseCode !in 200..299) {
                        return Result.failure(Exception("Failed to fetch params.txt (HTTP ${connection.responseCode})"))
                    }
                    connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } finally {
                    connection.disconnect()
                }
                val baseDirUrl = normalizedUrl.substringBeforeLast("/", "")
                val scriptText = if (baseDirUrl.isNotBlank() && normalizedUrl.endsWith("params.txt", ignoreCase = true)) {
                    var scConn: HttpURLConnection? = null
                    try {
                        scConn = URL("$baseDirUrl/GetUrlScript.txt").openConnection() as HttpURLConnection
                        scConn.connectTimeout = 4000
                        scConn.readTimeout = 4000
                        scConn.setRequestProperty("User-Agent", "GeoFieldPro/${BuildConfig.VERSION_NAME}")
                        if (scConn.responseCode == 200) {
                            scConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        } else null
                    } catch (_: Exception) {
                        null
                    } finally {
                        scConn?.disconnect()
                    }
                } else null

                val parsed = parseParamsAndScript(paramsText, scriptText, "GitHub ZMP")
                if (parsed.urlTemplate.isBlank()) {
                    return Result.failure(Exception("DefURLBase key was not found in params.txt."))
                }
                Result.success(parsed)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun normalizeGitHubUrl(url: String): String {
        // Convert GitHub blob URLs (e.g. https://github.com/sasgis/sas.planet.src/blob/...) to raw.githubusercontent.com
        return if (url.contains("github.com/") && url.contains("/blob/")) {
            url.replace("https://github.com/", "https://raw.githubusercontent.com/")
                .replace("/blob/", "/")
        } else {
            url
        }
    }

    fun parseParamsAndScript(
        paramsText: String,
        scriptText: String? = null,
        fallbackName: String = "SAS ZMP"
    ): SasMapSource {
        val map = mutableMapOf<String, String>()
        val cleanParams = paramsText.removePrefix("\uFEFF")
        for (line in cleanParams.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith(";") || trimmed.startsWith("#") || trimmed.startsWith("[")) {
                continue
            }
            val eqIdx = trimmed.indexOf('=')
            if (eqIdx > 0) {
                val key = trimmed.substring(0, eqIdx).trim().lowercase()
                val value = trimmed.substring(eqIdx + 1).trim()
                map[key] = value
            }
        }

        val guid = map["guid"]?.replace("{", "")?.replace("}", "")?.takeIf { it.isNotBlank() }
            ?: "zmp_${UUID.randomUUID().toString().take(8)}"
        val name = map["name_en"] ?: map["name"] ?: fallbackName.removeSuffix(".zmp")
        var defUrlBase = (map["defurlbase"] ?: "").trim().trim('"', '\'')
        val sradiusB = map["sradiusb"]?.toDoubleOrNull()
        val rawProjCode = map["projection"]?.toIntOrNull()
        val projCode = rawProjCode ?: if (sradiusB != null && sradiusB < 6360000.0) 2 else 1
        val isOverlay = (map["aslayer"]?.toIntOrNull() ?: 0) == 1
        val ext = (map["ext"]?.lowercase() ?: ".png").let { if (it.startsWith(".")) it else ".$it" }
        val contentType = if (ext.contains("jpg") || ext.contains("jpeg")) "image/jpeg" else "image/png"
        val rawMaxZoom = map["maxzoom"]?.toIntOrNull() ?: 20
        val rawMinZoom = map["minzoom"]?.toIntOrNull() ?: 1
        val minZoom = rawMinZoom.coerceIn(0, 21)
        val maxZoom = rawMaxZoom.coerceIn(minZoom, 21)

        // Parse RequestHead for Referer and User-Agent (do not split on ';' inside User-Agent!)
        val requestHead = map["requesthead"] ?: ""
        var referer: String? = null
        var userAgent: String? = null
        for (part in requestHead.split("\\r\\n", "\r\n", "\n")) {
            val p = part.trim()
            if (p.startsWith("Referer:", ignoreCase = true)) {
                referer = p.substringAfter(":").trim()
            } else if (p.startsWith("User-Agent:", ignoreCase = true)) {
                userAgent = p.substringAfter(":").trim()
            }
        }

        var addressing = SasTileAddressing.XYZ
        val subdomains = mutableListOf<String>()
        var isZyxOrder = false
        var isZMinusOne = false
        var isWmsBbox = false
        var isEpsg4326 = projCode == 3 || (map["epsg"]?.toIntOrNull() == 4326) || defUrlBase.contains("4326")
        var isQueryXyz = false

        // Analyze GetUrlScript.txt if present and DefURLBase doesn't already have {x}/{y}/{z}
        if (scriptText != null) {
            val lowerScript = scriptText.lowercase()
            if (lowerScript.contains("quadkey") || lowerScript.contains("getq")) {
                addressing = SasTileAddressing.QUADKEY
            } else if (lowerScript.contains("1 shl getz") || lowerScript.contains("tms")) {
                addressing = SasTileAddressing.TMS
            } else if (lowerScript.contains("getz+1") || lowerScript.contains("getz + 1")) {
                addressing = SasTileAddressing.Z_PLUS_1
            } else if (lowerScript.contains("getz-1") || lowerScript.contains("getz - 1")) {
                isZMinusOne = true
            }

            if (lowerScript.contains("getlmetr") || lowerScript.contains("getllon") || lowerScript.contains("bbox=")) {
                isWmsBbox = true
                if (lowerScript.contains("getllon") || lowerScript.contains("4326")) {
                    isEpsg4326 = true
                }
            }

            if (lowerScript.contains("x='+") || lowerScript.contains("&x=") || lowerScript.contains("?x=")) {
                isQueryXyz = true
            }

            // Detect ArcGIS/WMTS z/y/x ordering in GetUrlScript.txt
            val idxZ = lowerScript.indexOf("getz")
            val idxY = lowerScript.indexOf("gety")
            val idxX = lowerScript.indexOf("getx")
            if (idxZ >= 0 && idxY > idxZ && idxX > idxY) {
                isZyxOrder = true
            }

            // Detect common subdomain arrays in GetUrlScript.txt
            if (lowerScript.contains("'a'") && lowerScript.contains("'b'") && lowerScript.contains("'c'")) {
                subdomains.addAll(listOf("a", "b", "c"))
            } else if (lowerScript.contains("mt0") || lowerScript.contains("mt1")) {
                subdomains.addAll(listOf("0", "1", "2", "3"))
            }
        }

        // Normalize DefURLBase into a template if it doesn't contain placeholders yet
        var urlTemplate = defUrlBase
        if (urlTemplate.isNotBlank() &&
            !urlTemplate.contains("{x}", ignoreCase = true) &&
            !urlTemplate.contains("{q}", ignoreCase = true) &&
            !urlTemplate.contains("{bbox}", ignoreCase = true) &&
            !urlTemplate.contains("{bbox4326}", ignoreCase = true) &&
            !urlTemplate.contains("{bbox4326_yx}", ignoreCase = true)
        ) {
            val yToken = if (addressing == SasTileAddressing.TMS) "{-y}" else "{y}"
            val zToken = when {
                addressing == SasTileAddressing.Z_PLUS_1 -> "{z+1}"
                isZMinusOne -> "{z-1}"
                else -> "{z}"
            }
            if (isWmsBbox || urlTemplate.contains("request=getmap", ignoreCase = true)) {
                val sep = if (urlTemplate.contains("?")) "&" else "?"
                val isWms130 = urlTemplate.contains("version=1.3", ignoreCase = true)
                val bboxToken = when {
                    isEpsg4326 && isWms130 -> "{bbox4326_yx}"
                    isEpsg4326 -> "{bbox4326}"
                    else -> "{bbox}"
                }
                val hasBboxParam = urlTemplate.contains("bbox=", ignoreCase = true)
                urlTemplate = if (hasBboxParam) {
                    if (urlTemplate.endsWith("=")) "$urlTemplate$bboxToken" else urlTemplate
                } else {
                    "${urlTemplate}$sep" + "BBOX=$bboxToken&WIDTH=256&HEIGHT=256"
                }
            } else if (addressing == SasTileAddressing.QUADKEY) {
                urlTemplate = if (urlTemplate.contains("?") || urlTemplate.endsWith("=")) {
                    "$urlTemplate{q}"
                } else {
                    "${urlTemplate.trimEnd('/')}/{q}$ext"
                }
            } else if (isQueryXyz || urlTemplate.contains("?")) {
                val sep = if (urlTemplate.endsWith("?") || urlTemplate.endsWith("&")) "" else "&"
                urlTemplate = "${urlTemplate}$sep" + "x={x}&y=$yToken&z=$zToken"
            } else {
                urlTemplate = if (isZyxOrder || urlTemplate.contains("/MapServer/tile", ignoreCase = true)) {
                    "${urlTemplate.trimEnd('/')}/$zToken/$yToken/{x}"
                } else {
                    "${urlTemplate.trimEnd('/')}/$zToken/{x}/$yToken$ext"
                }
            }
        }

        return SasMapSource(
            id = guid,
            name = name,
            category = if (isOverlay) "Custom ZMP Overlay" else "Custom ZMP",
            urlTemplate = urlTemplate,
            subdomains = subdomains,
            projection = SasProjection.fromCode(projCode),
            addressing = addressing,
            isOverlay = isOverlay,
            minZoom = minZoom,
            maxZoom = maxZoom,
            referer = referer,
            userAgent = userAgent,
            contentType = contentType,
            isBuiltIn = false
        )
    }

    private fun queryFileName(context: Context, uri: Uri): String? {
        var name: String? = null
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = cursor.getString(idx)
                }
            }
        } catch (_: Exception) {}
        return name
    }
}

/**
 * SAS.Planet-inspired Tile Proxy & Coordinate Projection Engine.
 * Intercepts `https://sas.local/{sourceId}/{z}/{x}/{y}.tile` requests from Leaflet WebView,
 * handles Elliptical Mercator (EPSG:3395), Bing QuadKey, TMS Y-inversion, custom Referer/User-Agent headers,
 * and automatic SQLite offline tile caching.
 */
object SasTileProxy {
    private const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    private const val OSM_USER_AGENT =
        "GeoFieldPro/3.2 (Android Geological Mapping App)"
    private const val HOST_COOLDOWN_MS = 20_000L

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(7, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val hostFailureCount = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val hostCooldownUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()

    @Volatile
    var lastStatusMessage: String = ""
        private set

    @Volatile
    var lastSuccessfulSourceName: String = ""
        private set

    @Volatile
    var lastUsedFallback: Boolean = false
        private set

    @Volatile
    var lastErrorReason: String = ""
        private set

    fun resetHealthState() {
        hostFailureCount.clear()
        hostCooldownUntil.clear()
        lastErrorReason = ""
        lastStatusMessage = ""
        lastUsedFallback = false
    }

    fun buildLocalTileUrl(sourceId: String): String {
        val encoded = java.net.URLEncoder.encode(sourceId, "UTF-8")
        return "https://sas.local/$encoded/{z}/{x}/{y}.tile"
    }

    fun buildCorsHeaders(extra: Map<String, String> = emptyMap()): Map<String, String> {
        val map = LinkedHashMap<String, String>(extra.size + 2)
        map["Access-Control-Allow-Origin"] = "*"
        map["Access-Control-Allow-Methods"] = "GET, OPTIONS"
        map.putAll(extra)
        return map
    }

    fun buildBinaryResponse(mime: String, bytes: ByteArray, fromFallback: Boolean = false): WebResourceResponse {
        val headers = if (fromFallback) {
            buildCorsHeaders(mapOf("Cache-Control" to "public, max-age=86400", "X-Tile-Fallback" to "1"))
        } else {
            buildCorsHeaders(mapOf("Cache-Control" to "public, max-age=604800"))
        }
        return WebResourceResponse(mime, null, 200, "OK", headers, ByteArrayInputStream(bytes))
    }

    fun buildErrorResponse(code: Int = 502, reason: String = "Tile unavailable"): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            code,
            reason,
            buildCorsHeaders(mapOf("Cache-Control" to "no-store")),
            ByteArrayInputStream(ByteArray(0))
        )
    }

    fun isValidImageBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 32) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        // PNG: 89 50 4E 47
        if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47) return true
        // JPEG: FF D8 FF
        if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) return true
        // GIF: 47 49 46 38
        if (b0 == 0x47 && b1 == 0x49 && b2 == 0x46 && b3 == 0x38) return true
        // WEBP: RIFF....WEBP
        if (b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46 && bytes.size >= 12) {
            if (bytes[8].toInt() == 'W'.code && bytes[9].toInt() == 'E'.code &&
                bytes[10].toInt() == 'B'.code && bytes[11].toInt() == 'P'.code
            ) return true
        }
        return false
    }

    private fun extractHost(url: String): String {
        return try {
            URL(url).host.lowercase()
        } catch (_: Exception) {
            ""
        }
    }

    private fun isHostInCooldown(url: String): Boolean {
        val host = extractHost(url)
        if (host.isEmpty()) return false
        val until = hostCooldownUntil[host] ?: return false
        if (System.currentTimeMillis() < until) return true
        hostCooldownUntil.remove(host)
        return false
    }

    private fun recordHostSuccess(url: String) {
        val host = extractHost(url)
        if (host.isEmpty()) return
        hostFailureCount.remove(host)
        hostCooldownUntil.remove(host)
    }

    private fun recordHostFailure(url: String) {
        val host = extractHost(url)
        if (host.isEmpty()) return
        val count = (hostFailureCount[host] ?: 0) + 1
        hostFailureCount[host] = count
        if (count >= 2) {
            hostCooldownUntil[host] = System.currentTimeMillis() + HOST_COOLDOWN_MS
        }
    }

    private fun fallbackSourcesFor(primary: SasMapSource): List<SasMapSource> {
        if (primary.isOverlay) return emptyList()
        val preferredIds = when {
            primary.category.equals("Satellite", ignoreCase = true) ||
                primary.id.contains("sat", true) || primary.id.contains("hybrid", true) ->
                listOf("sas_esri_sat", "sas_sentinel2_cloudless", "sas_google_sat", "sas_osm")
            primary.category.equals("Topo", ignoreCase = true) ||
                primary.id.contains("topo", true) || primary.id.contains("terrain", true) ->
                listOf("sas_esri_topo", "sas_opentopomap", "sas_google_terrain", "sas_osm")
            else ->
                listOf("sas_esri_topo", "sas_osm", "sas_google_roadmap", "sas_esri_sat")
        }
        val all = SasPlanetCatalog.builtInBaseMaps
        return preferredIds
            .filter { it != primary.id }
            .mapNotNull { id -> all.find { it.id == id } }
    }

    private fun shortErrorLabel(e: Throwable): String {
        val cls = e.javaClass.simpleName
        return when {
            cls.contains("UnknownHost", true) -> "DNS"
            cls.contains("SocketTimeout", true) -> "Timeout"
            cls.contains("SSL", true) || cls.contains("Cert", true) -> "SSL"
            cls.contains("Connect", true) -> "Conn"
            else -> cls.removeSuffix("Exception").take(12)
        }
    }

    fun runNetworkSelfTest(): String {
        val probes = listOf(
            "G" to "https://mt1.google.com/vt/lyrs=s&x=10529&y=6456&z=14",
            "E" to "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/14/6456/10529",
            "C" to "https://a.basemaps.cartocdn.com/rastertiles/voyager/14/10529/6456.png",
            "O" to "https://tile.openstreetmap.org/14/10529/6456.png"
        )
        val probeClient = okHttpClient.newBuilder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()
        val parts = probes.map { (tag, url) ->
            val isOsm = url.contains("openstreetmap.org", true)
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", if (isOsm) OSM_USER_AGENT else DEFAULT_USER_AGENT)
                .header("Accept", "image/png,image/jpeg,image/*,*/*;q=0.8")
                .build()
            try {
                probeClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val bytes = resp.body?.bytes() ?: ByteArray(0)
                        if (isValidImageBytes(bytes)) "$tag:200" else "$tag:Bad"
                    } else {
                        "$tag:${resp.code}"
                    }
                }
            } catch (e: Exception) {
                "$tag:${shortErrorLabel(e)}"
            }
        }
        return parts.joinToString(" ")
    }

    fun fetchDirectUrl(
        remoteUrl: String,
        connectTimeoutMs: Int = 5000,
        readTimeoutMs: Int = 7000
    ): Pair<ByteArray, String>? {
        val isOsm = remoteUrl.contains("openstreetmap.org", true) || remoteUrl.contains("opentopomap.org", true)
        val fallbackSource = SasMapSource(
            id = "direct_fetch",
            name = extractHost(remoteUrl).ifEmpty { "Tile Server" },
            category = "Custom",
            urlTemplate = remoteUrl,
            userAgent = if (isOsm) OSM_USER_AGENT else DEFAULT_USER_AGENT,
            contentType = if (remoteUrl.contains(".jpg", true) || remoteUrl.contains(".jpeg", true)) "image/jpeg" else "image/png"
        )
        return fetchTileBytes(remoteUrl, fallbackSource, connectTimeoutMs, readTimeoutMs)
    }

    private fun fetchTileBytes(
        remoteUrl: String,
        source: SasMapSource,
        connectTimeoutMs: Int = 5000,
        readTimeoutMs: Int = 7000
    ): Pair<ByteArray, String>? {
        val isOsm = remoteUrl.contains("openstreetmap.org", true) || remoteUrl.contains("opentopomap.org", true)
        val ua = source.userAgent ?: if (isOsm) OSM_USER_AGENT else DEFAULT_USER_AGENT
        val reqBuilder = Request.Builder()
            .url(remoteUrl)
            .header("User-Agent", ua)
            .header("Accept", "image/avif,image/webp,image/png,image/jpeg,image/*,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
        if (!source.referer.isNullOrBlank()) {
            reqBuilder.header("Referer", source.referer)
        }
        val client = if (connectTimeoutMs == 5000 && readTimeoutMs == 7000) {
            okHttpClient
        } else {
            okHttpClient.newBuilder()
                .connectTimeout(connectTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
                .readTimeout(readTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
                .build()
        }
        return try {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val code = resp.code
                if (code == 200) {
                    val rawType = resp.header("Content-Type") ?: source.contentType
                    val contentType = rawType.substringBefore(";").trim().ifEmpty { source.contentType }
                    val bytes = resp.body?.bytes() ?: ByteArray(0)
                    if (isValidImageBytes(bytes)) {
                        val resolvedMime = when {
                            contentType.startsWith("image/", ignoreCase = true) -> contentType
                            (bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xFF) == 0xD8 -> "image/jpeg"
                            (bytes[0].toInt() and 0xFF) == 0x89 -> "image/png"
                            else -> source.contentType
                        }
                        recordHostSuccess(remoteUrl)
                        bytes to resolvedMime
                    } else {
                        lastErrorReason = "Invalid tile (${extractHost(remoteUrl)}, ${bytes.size}B)"
                        recordHostFailure(remoteUrl)
                        null
                    }
                } else {
                    lastErrorReason = "HTTP $code (${extractHost(remoteUrl)})"
                    if (code == 403 || code == 429 || code >= 500) {
                        recordHostFailure(remoteUrl)
                    }
                    null
                }
            }
        } catch (e: Exception) {
            lastErrorReason = "${shortErrorLabel(e)} (${extractHost(remoteUrl)})"
            recordHostFailure(remoteUrl)
            null
        }
    }

    /**
     * Converts standard Web Mercator (EPSG:3857) tile Y at zoom z to Elliptical Mercator (EPSG:3395, e.g. Yandex) tile Y.
     */
    fun webMercatorYToEllipticalY(z: Int, y3857: Int): Int {
        val n = (1 shl z).toDouble()
        val latRad = atan(sinh(PI * (1.0 - 2.0 * (y3857 + 0.5) / n)))
        val e = 0.08181919084262149 // WGS84 eccentricity
        val sinLat = sin(latRad)
        val eSinLat = e * sinLat
        val mercY = ln(
            kotlin.math.tan(PI / 4.0 + latRad / 2.0) *
                ((1.0 - eSinLat) / (1.0 + eSinLat)).pow(e / 2.0)
        )
        val yNorm = (1.0 - mercY / PI) / 2.0
        return (yNorm * n).toInt().coerceIn(0, (1 shl z) - 1)
    }

    /**
     * Converts tile (x, y, z) to Microsoft Bing Maps QuadKey string.
     */
    fun tileXYToQuadKey(x: Int, y: Int, z: Int): String {
        val quadKey = StringBuilder()
        for (i in z downTo 1) {
            var digit = '0'
            val mask = 1 shl (i - 1)
            if ((x and mask) != 0) digit++
            if ((y and mask) != 0) digit += 2
            quadKey.append(digit)
        }
        return quadKey.toString()
    }

    private fun tileToBbox3857(x: Int, y: Int, z: Int): String {
        val originShift = 20037508.342789244
        val n = (1 shl z).toDouble()
        val tileSize = (2.0 * originShift) / n
        val minX = -originShift + x * tileSize
        val maxX = -originShift + (x + 1) * tileSize
        val maxY = originShift - y * tileSize
        val minY = originShift - (y + 1) * tileSize
        return String.format(java.util.Locale.US, "%.4f,%.4f,%.4f,%.4f", minX, minY, maxX, maxY)
    }

    private fun tileToBbox4326(x: Int, y: Int, z: Int, yxAxisOrder: Boolean = false): String {
        val n = (1 shl z).toDouble()
        val minLon = x / n * 360.0 - 180.0
        val maxLon = (x + 1) / n * 360.0 - 180.0
        val maxLat = Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * y / n))))
        val minLat = Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * (y + 1) / n))))
        return if (yxAxisOrder) {
            String.format(java.util.Locale.US, "%.6f,%.6f,%.6f,%.6f", minLat, minLon, maxLat, maxLon)
        } else {
            String.format(java.util.Locale.US, "%.6f,%.6f,%.6f,%.6f", minLon, minLat, maxLon, maxLat)
        }
    }

    fun resolveRemoteUrl(source: SasMapSource, z: Int, x: Int, y: Int): String {
        val safeZ = z.coerceIn(0, 22)
        val n = 1 shl safeZ
        val safeX = ((x % n) + n) % n
        val safeY = y.coerceIn(0, n - 1)

        val effectiveY = when (source.projection) {
            SasProjection.ELLIPTICAL_MERCATOR -> webMercatorYToEllipticalY(safeZ, safeY)
            else -> safeY
        }
        val tmsY = (n - 1) - effectiveY
        val quadKey = tileXYToQuadKey(safeX, effectiveY, safeZ)
        val sub = if (source.subdomains.isNotEmpty()) {
            source.subdomains[((safeX + safeY).let { if (it < 0) -it else it }) % source.subdomains.size]
        } else {
            ""
        }

        var finalUrl = source.urlTemplate
        if (finalUrl.contains("{bbox}")) {
            finalUrl = finalUrl.replace("{bbox}", tileToBbox3857(safeX, effectiveY, safeZ))
        }
        if (finalUrl.contains("{bbox4326}")) {
            finalUrl = finalUrl.replace("{bbox4326}", tileToBbox4326(safeX, effectiveY, safeZ, yxAxisOrder = false))
        }
        if (finalUrl.contains("{bbox4326_yx}")) {
            finalUrl = finalUrl.replace("{bbox4326_yx}", tileToBbox4326(safeX, effectiveY, safeZ, yxAxisOrder = true))
        }
        finalUrl = finalUrl
            .replace("{z+1}", (safeZ + 1).toString())
            .replace("{z-1}", (safeZ - 1).coerceAtLeast(0).toString())
            .replace("{z}", safeZ.toString())
            .replace("{x}", safeX.toString())
            .replace("{-y}", tmsY.toString())
            .replace("{y}", if (source.addressing == SasTileAddressing.TMS) tmsY.toString() else effectiveY.toString())
            .replace("{q}", quadKey)
            .replace("{s}", sub)
        return finalUrl
    }

    fun interceptTileRequest(
        context: Context,
        requestUrl: String,
        offlineModeForce: Boolean
    ): WebResourceResponse? {
        if (!requestUrl.startsWith("https://sas.local/")) return null

        val path = requestUrl.substring("https://sas.local/".length)
        val parts = path.split("/")
        if (parts.size < 4) {
            return buildErrorResponse(400, "Invalid tile path")
        }

        val sourceId = try {
            java.net.URLDecoder.decode(parts[0], "UTF-8")
        } catch (_: Exception) {
            parts[0]
        }
        val z = parts[1].toIntOrNull() ?: -1
        val x = parts[2].toIntOrNull() ?: -1
        val yStr = parts[3].substringBefore("?").substringBefore(".")
        val y = yStr.toIntOrNull() ?: -1
        if (z !in 0..22 || x < 0 || y < 0) {
            return buildErrorResponse(400, "Invalid tile coords")
        }

        val source = try {
            SasZmpStorage.findSourceById(context, sourceId)
                ?: SasPlanetCatalog.builtInBaseMaps.firstOrNull()
        } catch (_: Exception) {
            SasPlanetCatalog.builtInBaseMaps.firstOrNull()
        } ?: return buildErrorResponse(404, "Source not found")

        val remoteUrl = resolveRemoteUrl(source, z, x, y)
        val helper = try { TileCacheDatabaseHelper.getInstance(context) } catch (_: Exception) { null }
        val cached = try { helper?.getTile(remoteUrl) } catch (_: Exception) { null }
        if (cached != null && isValidImageBytes(cached.data)) {
            lastSuccessfulSourceName = source.name
            lastUsedFallback = false
            return buildBinaryResponse(cached.contentType, cached.data, fromFallback = false)
        }

        if (offlineModeForce) {
            lastStatusMessage = "Offline mode active"
            return buildErrorResponse(503, "Offline mode")
        }

        // Primary fetch (skip temporarily if host recently failed repeatedly)
        if (!isHostInCooldown(remoteUrl)) {
            val fetched = fetchTileBytes(remoteUrl, source)
            if (fetched != null) {
                val (bytes, mime) = fetched
                try { helper?.putTile(remoteUrl, bytes, mime) } catch (_: Exception) {}
                lastSuccessfulSourceName = source.name
                lastUsedFallback = false
                lastStatusMessage = ""
                return buildBinaryResponse(mime, bytes, fromFallback = false)
            }
        }

        // Automatic fallback chain if primary tile server is blocked/unreachable on user's network
        for (fb in fallbackSourcesFor(source)) {
            if (z > fb.maxZoom) continue
            val fbUrl = resolveRemoteUrl(fb, z, x, y)
            val fbCached = try { helper?.getTile(fbUrl) } catch (_: Exception) { null }
            if (fbCached != null && isValidImageBytes(fbCached.data)) {
                lastSuccessfulSourceName = fb.name
                lastUsedFallback = true
                lastStatusMessage = "${source.name} unreachable — using ${fb.name}"
                return buildBinaryResponse(fbCached.contentType, fbCached.data, fromFallback = true)
            }
            if (isHostInCooldown(fbUrl)) continue
            val fbFetched = fetchTileBytes(fbUrl, fb, connectTimeoutMs = 3500, readTimeoutMs = 4500)
            if (fbFetched != null) {
                val (bytes, mime) = fbFetched
                try { helper?.putTile(fbUrl, bytes, mime) } catch (_: Exception) {}
                lastSuccessfulSourceName = fb.name
                lastUsedFallback = true
                lastStatusMessage = "${source.name} unreachable — using ${fb.name}"
                return buildBinaryResponse(mime, bytes, fromFallback = true)
            }
        }

        lastStatusMessage = if (lastErrorReason.isNotBlank()) lastErrorReason else "All tile servers unreachable"
        return buildErrorResponse(502, "Tile servers unreachable")
    }
}

data class SasDownloadProgress(
    val sourceId: String,
    val sourceName: String,
    val centerLat: Double,
    val centerLon: Double,
    val radiusKm: Double,
    val minZoom: Int,
    val maxZoom: Int,
    val totalTiles: Int,
    val completedTiles: Int,
    val skippedCached: Int,
    val failedTiles: Int,
    val isRunning: Boolean
)

/**
 * SAS.Planet-style Area Tile Pre-Downloader & MBTiles Exporter.
 * Pre-caches all tiles for a geographic radius around (centerLat, centerLon) across a zoom range
 * into TileCacheDatabaseHelper, and can export the downloaded area as a standard .mbtiles file.
 */
object SasAreaDownloader {
    private const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    fun computeBounds(centerLat: Double, centerLon: Double, radiusKm: Double): DoubleArray {
        val latDelta = radiusKm / 111.32
        val cosLat = kotlin.math.cos(Math.toRadians(centerLat)).coerceAtLeast(0.1)
        val lonDelta = radiusKm / (111.32 * cosLat)
        val minLat = (centerLat - latDelta).coerceIn(-85.0, 85.0)
        val maxLat = (centerLat + latDelta).coerceIn(-85.0, 85.0)
        val minLon = (centerLon - lonDelta).coerceIn(-180.0, 180.0)
        val maxLon = (centerLon + lonDelta).coerceIn(-180.0, 180.0)
        return doubleArrayOf(minLon, minLat, maxLon, maxLat)
    }

    fun computeTileList(
        centerLat: Double,
        centerLon: Double,
        radiusKm: Double,
        minZoom: Int,
        maxZoom: Int,
        maxTilesCap: Int = 1200
    ): List<Triple<Int, Int, Int>> {
        val bounds = computeBounds(centerLat, centerLon, radiusKm)
        val minLon = bounds[0]
        val minLat = bounds[1]
        val maxLon = bounds[2]
        val maxLat = bounds[3]

        val result = mutableListOf<Triple<Int, Int, Int>>()
        for (z in minZoom..maxZoom) {
            val n = 1 shl z
            val xMin = (((minLon + 180.0) / 360.0) * n).toInt().coerceIn(0, n - 1)
            val xMax = (((maxLon + 180.0) / 360.0) * n).toInt().coerceIn(0, n - 1)
            val yMin = latToTileY(maxLat, z).coerceIn(0, n - 1)
            val yMax = latToTileY(minLat, z).coerceIn(0, n - 1)

            for (x in xMin..xMax) {
                for (y in yMin..yMax) {
                    result.add(Triple(z, x, y))
                    if (result.size >= maxTilesCap) return result
                }
            }
        }
        return result
    }

    private fun latToTileY(lat: Double, z: Int): Int {
        val latRad = Math.toRadians(lat)
        val n = (1 shl z).toDouble()
        return ((1.0 - ln(kotlin.math.tan(latRad) + 1.0 / kotlin.math.cos(latRad)) / PI) / 2.0 * n).toInt()
    }

    fun downloadSingleTile(
        context: Context,
        source: SasMapSource,
        z: Int,
        x: Int,
        y: Int
    ): Int {
        // Returns: 0 = skipped (already cached), 1 = downloaded, -1 = failed
        val remoteUrl = SasTileProxy.resolveRemoteUrl(source, z, x, y)
        val helper = TileCacheDatabaseHelper.getInstance(context)
        if (helper.getTile(remoteUrl) != null) return 0

        var connection: HttpURLConnection? = null
        return try {
            connection = URL(remoteUrl).openConnection() as HttpURLConnection
            connection.connectTimeout = 4500
            connection.readTimeout = 4500
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", source.userAgent ?: DEFAULT_USER_AGENT)
            if (!source.referer.isNullOrBlank()) {
                connection.setRequestProperty("Referer", source.referer)
            }
            connection.connect()
            if (connection.responseCode == 200) {
                val rawType = connection.contentType ?: source.contentType
                val contentType = rawType.substringBefore(";").trim().ifEmpty { source.contentType }
                if (contentType.startsWith("image/", ignoreCase = true)) {
                    val bytes = connection.inputStream.use { it.readBytes() }
                    if (bytes.isNotEmpty()) {
                        helper.putTile(remoteUrl, bytes, contentType)
                        1
                    } else -1
                } else -1
            } else -1
        } catch (_: Exception) {
            -1
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Packages all cached tiles for the specified area & source into a standard MBTiles 1.3 SQLite file.
     * Returns the number of tiles written into the MBTiles file.
     */
    fun exportAreaToMbtiles(
        context: Context,
        source: SasMapSource,
        mapTitle: String,
        centerLat: Double,
        centerLon: Double,
        radiusKm: Double,
        minZoom: Int,
        maxZoom: Int,
        outputFile: java.io.File
    ): Result<Int> {
        return try {
            MbtilesDatabaseCache.closeDatabase(outputFile)
            if (outputFile.exists()) outputFile.delete()
            val db = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(outputFile, null)
            val helper = TileCacheDatabaseHelper.getInstance(context)
            val tiles = computeTileList(centerLat, centerLon, radiusKm, minZoom, maxZoom)
            val bounds = computeBounds(centerLat, centerLon, radiusKm)
            val format = if (source.contentType.contains("jpeg", true) || source.contentType.contains("jpg", true)) "jpg" else "png"

            var writtenCount = 0
            db.beginTransaction()
            try {
                db.execSQL("CREATE TABLE IF NOT EXISTS metadata (name TEXT, value TEXT)")
                db.execSQL("CREATE TABLE IF NOT EXISTS tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS tile_index ON tiles (zoom_level, tile_column, tile_row)")

                val metaEntries = listOf(
                    "name" to mapTitle,
                    "type" to (if (source.isOverlay) "overlay" else "baselayer"),
                    "version" to "1.3",
                    "description" to "Exported from GeoField Pro (SAS.Planet Engine: ${source.name})",
                    "format" to format,
                    "bounds" to "${bounds[0]},${bounds[1]},${bounds[2]},${bounds[3]}",
                    "center" to "$centerLon,$centerLat,$maxZoom",
                    "minzoom" to minZoom.toString(),
                    "maxzoom" to maxZoom.toString()
                )
                for ((k, v) in metaEntries) {
                    val cv = android.content.ContentValues().apply {
                        put("name", k)
                        put("value", v)
                    }
                    db.insert("metadata", null, cv)
                }

                for ((z, x, y) in tiles) {
                    val remoteUrl = SasTileProxy.resolveRemoteUrl(source, z, x, y)
                    val cached = helper.getTile(remoteUrl) ?: continue
                    val tmsY = (1 shl z) - 1 - y
                    val cv = android.content.ContentValues().apply {
                        put("zoom_level", z)
                        put("tile_column", x)
                        put("tile_row", tmsY)
                        put("tile_data", cached.data)
                    }
                    db.insertWithOnConflict("tiles", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                    writtenCount++
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
                db.close()
            }

            if (writtenCount == 0) {
                outputFile.delete()
                return Result.failure(Exception("No downloaded tiles were found to export."))
            }
            Result.success(writtenCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
