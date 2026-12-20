package com.example

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

/**
 * Data model for a georeferenced/calibrated geological map scan or aerial photo.
 * Projected as a high-performance Leaflet GroundOverlay directly on top of GPS telemetry.
 */
data class CalibratedMap(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val fileName: String,
    val northLat: Double,
    val southLat: Double,
    val eastLon: Double,
    val westLon: Double,
    val opacity: Float = 0.85f,
    val isVisible: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    val centerLat: Double get() = (northLat + southLat) / 2.0
    val centerLon: Double get() = (eastLon + westLon) / 2.0

    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("name", name)
            put("fileName", fileName)
            put("northLat", northLat)
            put("southLat", southLat)
            put("eastLon", eastLon)
            put("westLon", westLon)
            put("opacity", opacity.toDouble())
            put("isVisible", isVisible)
            put("createdAt", createdAt)
        }
    }

    companion object {
        fun fromJson(obj: JSONObject): CalibratedMap {
            return CalibratedMap(
                id = obj.optString("id", UUID.randomUUID().toString()),
                name = obj.optString("name", "Map Overlay"),
                fileName = obj.optString("fileName", ""),
                northLat = obj.optDouble("northLat", 0.0),
                southLat = obj.optDouble("southLat", 0.0),
                eastLon = obj.optDouble("eastLon", 0.0),
                westLon = obj.optDouble("westLon", 0.0),
                opacity = obj.optDouble("opacity", 0.85).toFloat(),
                isVisible = obj.optBoolean("isVisible", true),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }
}

/**
 * Central manager for all user-imported maps:
 * 1. Calibrated Geological Map Scans (JPG/PNG/WebP with UTM or Lat/Lon bounds)
 * 2. Offline MBTiles packages (.mbtiles, .sqlite from SAS Planet, QGIS, MOBAC)
 * 3. Vector Layers (KML, KMZ, GPX, GeoJSON)
 */
object UserMapManager {

    private const val PREFS_NAME = "user_maps_storage_prefs"
    private const val KEY_CALIBRATED_MAPS = "calibrated_maps_json"
    private const val KEY_ACTIVE_MBTILES = "active_mbtiles_json"

    fun getGeorefDir(context: Context): File {
        val dir = File(context.filesDir, "georef_maps")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getMbtilesDir(context: Context): File {
        val dir = File(context.filesDir, "mbtiles")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    // --- CALIBRATED MAP IMAGES MANAGEMENT ---

    fun getCalibratedMaps(context: Context): List<CalibratedMap> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CALIBRATED_MAPS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<CalibratedMap>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                list.add(CalibratedMap.fromJson(obj))
            }
            list
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    private fun saveCalibratedMaps(context: Context, maps: List<CalibratedMap>) {
        val array = JSONArray()
        maps.forEach { array.put(it.toJson()) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CALIBRATED_MAPS, array.toString())
            .apply()
    }

    fun addCalibratedMap(context: Context, map: CalibratedMap) {
        val current = getCalibratedMaps(context).toMutableList()
        current.removeAll { it.id == map.id }
        current.add(0, map)
        saveCalibratedMaps(context, current)
    }

    fun deleteCalibratedMap(context: Context, id: String) {
        val current = getCalibratedMaps(context).toMutableList()
        val toRemove = current.find { it.id == id }
        if (toRemove != null) {
            val file = File(getGeorefDir(context), toRemove.fileName)
            if (file.exists()) file.delete()
            current.remove(toRemove)
            saveCalibratedMaps(context, current)
        }
    }

    fun toggleCalibratedMapVisibility(context: Context, id: String, isVisible: Boolean) {
        val current = getCalibratedMaps(context).map {
            if (it.id == id) it.copy(isVisible = isVisible) else it
        }
        saveCalibratedMaps(context, current)
    }

    fun updateCalibratedMapOpacity(context: Context, id: String, opacity: Float) {
        val current = getCalibratedMaps(context).map {
            if (it.id == id) it.copy(opacity = opacity.coerceIn(0.05f, 1.0f)) else it
        }
        saveCalibratedMaps(context, current)
    }

    /**
     * Imports an image file from URI and calibrates it into a CalibratedMap.
     */
    fun importAndCalibrateImage(
        context: Context,
        uri: Uri,
        name: String,
        northLat: Double,
        southLat: Double,
        eastLon: Double,
        westLon: Double,
        opacity: Float = 0.85f
    ): Result<CalibratedMap> {
        return try {
            val extension = getExtensionFromUri(context, uri) ?: "jpg"
            val sanitizedBase = name.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(30)
            val fileName = "georef_${sanitizedBase}_${System.currentTimeMillis()}.$extension"
            val destFile = File(getGeorefDir(context), fileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return Result.failure(Exception("Cannot open image input stream"))

            val calibrated = CalibratedMap(
                id = UUID.randomUUID().toString(),
                name = name.ifBlank { "Geological Map Image" },
                fileName = fileName,
                northLat = maxOf(northLat, southLat),
                southLat = minOf(northLat, southLat),
                eastLon = maxOf(eastLon, westLon),
                westLon = minOf(eastLon, westLon),
                opacity = opacity,
                isVisible = true
            )
            addCalibratedMap(context, calibrated)
            Result.success(calibrated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- MBTILES & SAS.PLANET SQLITEDB OVERLAYS MANAGEMENT ---

    data class MbtilesFileInfo(
        val tileCount: Int,
        val minZoom: Int,
        val maxZoom: Int
    )

    fun getImportedMbtilesFiles(context: Context): List<File> {
        val dir = getMbtilesDir(context)
        val files = dir.listFiles { _, name ->
            name.endsWith(".mbtiles", ignoreCase = true) ||
                name.endsWith(".sqlite", ignoreCase = true) ||
                name.endsWith(".sqlitedb", ignoreCase = true)
        }
        return files?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    fun getActiveMbtiles(context: Context): Map<String, Float> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ACTIVE_MBTILES, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, Float>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optDouble(k, 1.0).toFloat()
            }
            map
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun saveActiveMbtiles(context: Context, map: Map<String, Float>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v.toDouble()) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_MBTILES, obj.toString())
            .apply()
    }

    fun toggleMbtilesActive(context: Context, fileName: String, isActive: Boolean) {
        val current = getActiveMbtiles(context).toMutableMap()
        if (isActive) {
            if (!current.containsKey(fileName)) current[fileName] = 0.95f
        } else {
            current.remove(fileName)
        }
        saveActiveMbtiles(context, current)
    }

    fun setMbtilesOpacity(context: Context, fileName: String, opacity: Float) {
        val current = getActiveMbtiles(context).toMutableMap()
        current[fileName] = opacity.coerceIn(0.05f, 1.0f)
        saveActiveMbtiles(context, current)
    }

    fun deleteMbtilesFile(context: Context, fileName: String) {
        val file = File(getMbtilesDir(context), fileName)
        MbtilesDatabaseCache.closeDatabase(file)
        if (file.exists()) file.delete()
        toggleMbtilesActive(context, fileName, false)
    }

    fun exportMbtilesToUri(context: Context, file: File, destUri: Uri): Result<Long> {
        return try {
            if (!file.exists()) return Result.failure(Exception("Map file not found."))
            context.contentResolver.openOutputStream(destUri)?.use { output ->
                file.inputStream().use { input ->
                    input.copyTo(output)
                }
            } ?: return Result.failure(Exception("Cannot write to the selected destination."))
            Result.success(file.length())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun importMbtilesFromUri(
        context: Context,
        uri: Uri,
        onProgress: (Float, String) -> Unit
    ): Result<File> {
        return try {
            onProgress(0.1f, "Preparing offline map file...")
            val rawName = queryFileName(context, uri) ?: "imported_map_${System.currentTimeMillis()}.mbtiles"
            val sanitized = rawName.replace(Regex("[^a-zA-Z0-9_\\-\\.]"), "_")
            val finalName = if (sanitized.endsWith(".mbtiles", true) ||
                sanitized.endsWith(".sqlite", true) ||
                sanitized.endsWith(".sqlitedb", true)
            ) {
                sanitized
            } else {
                "$sanitized.mbtiles"
            }

            val destFile = File(getMbtilesDir(context), finalName)
            MbtilesDatabaseCache.closeDatabase(destFile)
            onProgress(0.3f, "Copying map tile database...")

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                    }
                }
            } ?: return Result.failure(Exception("Cannot open MBTiles stream"))

            onProgress(0.85f, "Validating map database integrity...")
            val db = MbtilesDatabaseCache.getDatabase(destFile)
            val hasTilesTable = try {
                db?.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name='tiles'", null)?.use { c ->
                    c.moveToFirst()
                } ?: false
            } catch (_: Exception) {
                false
            }
            if (db == null || !hasTilesTable) {
                MbtilesDatabaseCache.closeDatabase(destFile)
                destFile.delete()
                return Result.failure(Exception("Invalid MBTiles / SQLite file or missing 'tiles' table."))
            }

            // Set active by default
            toggleMbtilesActive(context, finalName, true)
            onProgress(1.0f, "Offline map loaded and activated!")
            Result.success(destFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isSqlitedbBigPlanetInverted(db: android.database.sqlite.SQLiteDatabase, rawMinZ: Int, rawMaxZ: Int): Boolean {
        if (rawMinZ < 0) return true
        try {
            db.rawQuery("SELECT tilenumbering FROM info LIMIT 1", null).use { c ->
                if (c.moveToFirst() && !c.isNull(0)) {
                    return c.getString(0).equals("BigPlanet", ignoreCase = true)
                }
            }
        } catch (_: Exception) {}
        return rawMaxZ <= 7 && rawMinZ >= 0
    }

    fun getMbtilesInfo(file: File): MbtilesFileInfo? {
        return try {
            val db = MbtilesDatabaseCache.getDatabase(file) ?: return null
            try {
                db.rawQuery("SELECT COUNT(*), MIN(zoom_level), MAX(zoom_level) FROM tiles", null).use { c ->
                    if (c.moveToFirst()) {
                        val cnt = c.getInt(0)
                        if (cnt <= 0 || c.isNull(1) || c.isNull(2)) return null
                        return MbtilesFileInfo(
                            tileCount = cnt,
                            minZoom = c.getInt(1).coerceIn(0, 21),
                            maxZoom = c.getInt(2).coerceIn(0, 21)
                        )
                    }
                }
            } catch (_: Exception) {
                // RMaps / SAS.Planet .sqlitedb schema: tiles(x, y, z, s, image)
                db.rawQuery("SELECT COUNT(*), MIN(z), MAX(z) FROM tiles", null).use { c ->
                    if (c.moveToFirst()) {
                        val cnt = c.getInt(0)
                        if (cnt <= 0 || c.isNull(1) || c.isNull(2)) return null
                        val rawMin = c.getInt(1)
                        val rawMax = c.getInt(2)
                        val inverted = isSqlitedbBigPlanetInverted(db, rawMin, rawMax)
                        val (minZ, maxZ) = if (inverted) {
                            Pair((17 - rawMax).coerceIn(0, 21), (17 - rawMin).coerceIn(0, 21))
                        } else {
                            Pair(rawMin.coerceIn(0, 21), rawMax.coerceIn(0, 21))
                        }
                        return MbtilesFileInfo(cnt, minOf(minZ, maxZ), maxOf(minZ, maxZ))
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun getMbtilesBounds(file: File): DoubleArray? {
        // Returns [minLon, minLat, maxLon, maxLat] from metadata or calculated from tiles table
        return try {
            val db = MbtilesDatabaseCache.getDatabase(file) ?: return null
            try {
                db.rawQuery("SELECT value FROM metadata WHERE name = 'bounds'", null).use { cursor ->
                    if (cursor.moveToFirst()) {
                        val parts = cursor.getString(0)?.split(",")?.mapNotNull { it.trim().toDoubleOrNull() }
                        if (parts != null && parts.size >= 4 &&
                            parts[0] < parts[2] && parts[1] < parts[3] &&
                            parts[0] >= -180.0 && parts[2] <= 180.0 &&
                            parts[1] >= -90.0 && parts[3] <= 90.0
                        ) {
                            return doubleArrayOf(parts[0], parts[1], parts[2], parts[3])
                        }
                    }
                }
            } catch (_: Exception) {}

            // Fallback: compute bounds from tiles table at max available zoom
            try {
                db.rawQuery(
                    "SELECT zoom_level, MIN(tile_column), MAX(tile_column), MIN(tile_row), MAX(tile_row) " +
                        "FROM tiles WHERE zoom_level = (SELECT MAX(zoom_level) FROM tiles)",
                    null
                ).use { c ->
                    if (c.moveToFirst() && !c.isNull(0) && !c.isNull(1) && !c.isNull(2) && !c.isNull(3) && !c.isNull(4)) {
                        val z = c.getInt(0).coerceIn(0, 21)
                        val minX = c.getInt(1)
                        val maxX = c.getInt(2)
                        val minTmsY = c.getInt(3)
                        val maxTmsY = c.getInt(4)
                        val n = (1 shl z).toDouble()
                        val minLon = minX / n * 360.0 - 180.0
                        val maxLon = (maxX + 1) / n * 360.0 - 180.0
                        val minY = (1 shl z) - 1 - maxTmsY
                        val maxY = (1 shl z) - 1 - minTmsY
                        val maxLat = Math.toDegrees(kotlin.math.atan(kotlin.math.sinh(Math.PI * (1.0 - 2.0 * minY / n))))
                        val minLat = Math.toDegrees(kotlin.math.atan(kotlin.math.sinh(Math.PI * (1.0 - 2.0 * (maxY + 1) / n))))
                        return doubleArrayOf(minLon, minLat, maxLon, maxLat)
                    }
                }
            } catch (_: Exception) {}

            try {
                var minZ = 0
                var maxZ = 0
                var hasRange = false
                db.rawQuery("SELECT MIN(z), MAX(z) FROM tiles", null).use { rc ->
                    if (rc.moveToFirst() && !rc.isNull(0) && !rc.isNull(1)) {
                        minZ = rc.getInt(0)
                        maxZ = rc.getInt(1)
                        hasRange = true
                    }
                }
                if (hasRange) {
                    val inverted = isSqlitedbBigPlanetInverted(db, minZ, maxZ)
                    val targetRawZ = if (inverted) minZ else maxZ
                    db.rawQuery(
                        "SELECT z, MIN(x), MAX(x), MIN(y), MAX(y) FROM tiles WHERE z = ?",
                        arrayOf(targetRawZ.toString())
                    ).use { c ->
                        if (c.moveToFirst() && !c.isNull(0) && !c.isNull(1) && !c.isNull(2) && !c.isNull(3) && !c.isNull(4)) {
                            val rawZ = c.getInt(0)
                            val z = (if (inverted) 17 - rawZ else rawZ).coerceIn(0, 21)
                            val minX = c.getInt(1)
                            val maxX = c.getInt(2)
                            val minY = c.getInt(3)
                            val maxY = c.getInt(4)
                            val n = (1 shl z).toDouble()
                            val minLon = minX / n * 360.0 - 180.0
                            val maxLon = (maxX + 1) / n * 360.0 - 180.0
                            val maxLat = Math.toDegrees(kotlin.math.atan(kotlin.math.sinh(Math.PI * (1.0 - 2.0 * minY / n))))
                            val minLat = Math.toDegrees(kotlin.math.atan(kotlin.math.sinh(Math.PI * (1.0 - 2.0 * (maxY + 1) / n))))
                            return doubleArrayOf(minLon, minLat, maxLon, maxLat)
                        }
                    }
                }
            } catch (_: Exception) {}

            null
        } catch (e: Exception) {
            null
        }
    }

    private fun getExtensionFromUri(context: Context, uri: Uri): String? {
        val mime = context.contentResolver.getType(uri)
        return when (mime) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> {
                val path = (uri.path ?: "").substringBefore("?")
                val dot = path.lastIndexOf('.')
                if (dot >= 0 && dot + 1 < path.length) path.substring(dot + 1).takeIf { it.isNotBlank() } else null
            }
        }
    }

    private fun queryFileName(context: Context, uri: Uri): String? {
        var name: String? = null
        try {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0) {
                        name = it.getString(nameIndex)
                    }
                }
            }
        } catch (e: Exception) {}
        return name
    }
}
