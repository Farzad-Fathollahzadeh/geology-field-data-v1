package com.example

import java.util.Locale

object UtmConverter {
    data class UtmResult(
        val easting: Double,
        val northing: Double,
        val zoneNumber: Int,
        val zoneChar: Char
    ) {
        val zoneString: String get() = "$zoneNumber$zoneChar"
        
        override fun toString(): String {
            return "${String.format(Locale.US, "%.3f", easting)} E, ${String.format(Locale.US, "%.3f", northing)} N, Zone $zoneNumber$zoneChar"
        }
    }

    data class LatLngResult(
        val latitude: Double,
        val longitude: Double
    ) {
        override fun toString(): String {
            return String.format(Locale.US, "%.6f° N, %.6f° E", latitude, longitude)
        }
    }

    private fun normalizeLongitude(longitude: Double): Double {
        if (!longitude.isFinite()) return 0.0
        val mod = ((longitude + 180.0) % 360.0 + 360.0) % 360.0
        return mod - 180.0
    }

    fun convertLatLngToUtm(latitude: Double, longitude: Double, forcedZoneString: String? = null): UtmResult {
        val safeLat = if (latitude.isFinite()) latitude else 0.0
        val adjustedLon = normalizeLongitude(longitude)

        // Clamp latitude to standard UTM limits (-80 to 84) to prevent projection distortions
        val adjustedLat = safeLat.coerceIn(-80.0, 84.0)

        val latRad = Math.toRadians(adjustedLat)
        val lonRad = Math.toRadians(adjustedLon)

        var zoneNumber = (((adjustedLon + 180) / 6).toInt() % 60) + 1
        if (zoneNumber <= 0) zoneNumber = 1
        if (zoneNumber > 60) zoneNumber = 60
        
        val parsedDigits = forcedZoneString?.filter { it.isDigit() } ?: ""
        val parsedLetters = forcedZoneString?.filter { it.isLetter() } ?: ""
        val parsedZoneNumber = parsedDigits.toIntOrNull()
        val parsedZoneChar = parsedLetters.firstOrNull()?.uppercaseChar()

        val actualZoneNumber = parsedZoneNumber ?: if (adjustedLat >= 56.0 && adjustedLat < 64.0 && adjustedLon >= 3.0 && adjustedLon < 12.0) {
            32
        } else if (adjustedLat >= 72.0 && adjustedLat < 84.0) {
            if (adjustedLon >= 0.0 && adjustedLon < 9.0) 31
            else if (adjustedLon >= 9.0 && adjustedLon < 21.0) 33
            else if (adjustedLon >= 21.0 && adjustedLon < 33.0) 35
            else if (adjustedLon >= 33.0 && adjustedLon < 42.0) 37
            else zoneNumber
        } else {
            zoneNumber
        }

        val lonOrigin = (actualZoneNumber - 1) * 6 - 180 + 3
        val lonOriginRad = Math.toRadians(lonOrigin.toDouble())

        val utmLetterDesignator = parsedZoneChar ?: getUtmLetterDesignator(adjustedLat)

        // WGS84 Ellipsoid constants
        val a = 6378137.0
        val eccSquared = 0.00669437999013
        val k0 = 0.9996

        val eccPrimeSquared = eccSquared / (1 - eccSquared)
        val n = a / Math.sqrt(1 - eccSquared * Math.sin(latRad) * Math.sin(latRad))
        val t = Math.tan(latRad) * Math.tan(latRad)
        val c = eccPrimeSquared * Math.cos(latRad) * Math.cos(latRad)
        val aCoeff = Math.cos(latRad) * (lonRad - lonOriginRad)

        val m = a * ((1 - eccSquared / 4 - 3 * eccSquared * eccSquared / 64 - 5 * eccSquared * eccSquared * eccSquared / 256) * latRad
                - (3 * eccSquared / 8 + 3 * eccSquared * eccSquared / 32 + 45 * eccSquared * eccSquared * eccSquared / 1024) * Math.sin(2 * latRad)
                + (15 * eccSquared * eccSquared / 256 + 45 * eccSquared * eccSquared * eccSquared / 1024) * Math.sin(4 * latRad)
                - (35 * eccSquared * eccSquared * eccSquared / 3072) * Math.sin(6 * latRad))

        val easting = k0 * n * (aCoeff + (1 - t + c) * aCoeff * aCoeff * aCoeff / 6
                + (5 - 18 * t + t * t + 72 * c - 58 * eccPrimeSquared) * aCoeff * aCoeff * aCoeff * aCoeff * aCoeff / 120) + 500000.0

        var northing = k0 * (m + n * Math.tan(latRad) * (aCoeff * aCoeff / 2 + (5 - t + 9 * c + 4 * c * c) * aCoeff * aCoeff * aCoeff * aCoeff / 24
                + (61 - 58 * t + t * t + 600 * c - 330 * eccPrimeSquared) * aCoeff * aCoeff * aCoeff * aCoeff * aCoeff * aCoeff / 720))

        val isSouthern = if (parsedZoneChar != null) {
            parsedZoneChar in 'C'..'M'
        } else {
            latitude < 0
        }

        if (isSouthern) {
            northing += 10000000.0
        }

        return UtmResult(easting, northing, actualZoneNumber, utmLetterDesignator)
    }

    private fun getUtmLetterDesignator(lat: Double): Char {
        return when {
            lat >= 84 || lat < -80 -> 'Z'
            lat >= 72 -> 'X'
            lat >= 64 -> 'W'
            lat >= 56 -> 'V'
            lat >= 48 -> 'U'
            lat >= 40 -> 'T'
            lat >= 32 -> 'S'
            lat >= 24 -> 'R'
            lat >= 16 -> 'Q'
            lat >= 8 -> 'P'
            lat >= 0 -> 'N'
            lat >= -8 -> 'M'
            lat >= -16 -> 'L'
            lat >= -24 -> 'K'
            lat >= -32 -> 'J'
            lat >= -40 -> 'H'
            lat >= -48 -> 'G'
            lat >= -56 -> 'F'
            lat >= -64 -> 'E'
            lat >= -72 -> 'D'
            else -> 'C'
        }
    }

    fun formatDMS(value: Double, isLat: Boolean): String {
        val safeVal = if (value.isFinite()) value else 0.0
        val direction = if (isLat) {
            if (safeVal >= 0) "N" else "S"
        } else {
            if (safeVal >= 0) "E" else "W"
        }
        val totalTenthsSec = Math.round(Math.abs(safeVal) * 36000.0)
        val degrees = totalTenthsSec / 36000L
        val remAfterDeg = totalTenthsSec % 36000L
        val minutes = remAfterDeg / 600L
        val seconds = (remAfterDeg % 600L) / 10.0
        return String.format(Locale.US, "%d°%02d'%04.1f\"%s", degrees, minutes, seconds, direction)
    }

    fun formatDDM(value: Double, isLat: Boolean): String {
        val safeVal = if (value.isFinite()) value else 0.0
        val direction = if (isLat) {
            if (safeVal >= 0) "N" else "S"
        } else {
            if (safeVal >= 0) "E" else "W"
        }
        val totalTenThousandthsMin = Math.round(Math.abs(safeVal) * 600000.0)
        val degrees = totalTenThousandthsMin / 600000L
        val minutes = (totalTenThousandthsMin % 600000L) / 10000.0
        return String.format(Locale.US, "%d°%07.4f'%s", degrees, minutes, direction)
    }

    fun formatMGRS(latitude: Double, longitude: Double): String {
        return try {
            val utmCoord = convertLatLngToUtm(latitude, longitude)
            val z = utmCoord.zoneNumber
            val band = utmCoord.zoneChar
            
            // 100km column letters (standard 24-letter MGRS sequence excluding I and O)
            val colLetters = "ABCDEFGHJKLMNPQRSTUVWXYZ"
            val colIndex = (utmCoord.easting / 100000.0).toInt()
            val colOffset = ((z - 1) % 3) * 8
            val colIdx = (((colIndex - 1 + colOffset) % colLetters.length) + colLetters.length) % colLetters.length
            val colLetter = colLetters[colIdx]
            
            // 100km row letters (excluding I and O)
            val rowLetters = "ABCDEFGHJKLMNPQRSTUV"
            val rawRowIndex = (utmCoord.northing / 100000.0).toInt()
            val rowOffset = if (z % 2 != 0) 0 else 5
            val rowIdx = (((rawRowIndex + rowOffset) % rowLetters.length) + rowLetters.length) % rowLetters.length
            val rowLetter = rowLetters[rowIdx]
            
            val eastMeters = (((utmCoord.easting % 100000.0) + 100000.0) % 100000.0).toInt().coerceIn(0, 99999)
            val northMeters = (((utmCoord.northing % 100000.0) + 100000.0) % 100000.0).toInt().coerceIn(0, 99999)
            
            val eStr = String.format(Locale.US, "%05d", eastMeters)
            val nStr = String.format(Locale.US, "%05d", northMeters)
            
            "$z$band $colLetter$rowLetter $eStr $nStr"
        } catch (e: Exception) {
            val zoneNum = getUtmZoneForLongitude(longitude)
            "${zoneNum}N AA 00000 00000"
        }
    }

    fun formatCoordinateDisplay(
        lat: Double,
        lon: Double,
        utmZone: String,
        utmEasting: Double,
        utmNorthing: Double,
        coordSystemSetting: String,
        customEpsg: String = "32639"
    ): String {
        return when (coordSystemSetting) {
            "WGS84_DECIMAL" -> {
                String.format(Locale.US, "%.8f° N, %.8f° E", lat, lon)
            }
            "WGS84_DMS" -> {
                "${formatDMS(lat, true)}, ${formatDMS(lon, false)}"
            }
            "WGS84_DDM" -> {
                "${formatDDM(lat, true)}, ${formatDDM(lon, false)}"
            }
            "MGRS" -> {
                formatMGRS(lat, lon)
            }
            "WEB_MERCATOR" -> {
                val r = 6378137.0
                val x = r * Math.toRadians(lon)
                val latRad = Math.toRadians(lat.coerceIn(-85.05112878, 85.05112878))
                val y = r * Math.log(Math.tan(Math.PI / 4.0 + latRad / 2.0))
                String.format(Locale.US, "X: %.1f m, Y: %.1f m", x, y)
            }
            "CUSTOM_EPSG" -> {
                val digits = customEpsg.filter { it.isDigit() }
                when {
                    digits == "3857" -> {
                        val r = 6378137.0
                        val x = r * Math.toRadians(lon)
                        val latRad = Math.toRadians(lat.coerceIn(-85.05112878, 85.05112878))
                        val y = r * Math.log(Math.tan(Math.PI / 4.0 + latRad / 2.0))
                        String.format(Locale.US, "EPSG:3857 | X: %.1f m, Y: %.1f m", x, y)
                    }
                    digits == "4326" -> {
                        String.format(Locale.US, "EPSG:4326 | %.8f° N, %.8f° E", lat, lon)
                    }
                    digits.length == 5 && (digits.startsWith("326") || digits.startsWith("327")) -> {
                        val zone = digits.substring(3, 5).toIntOrNull() ?: 39
                        val isNorth = digits.startsWith("326")
                        val forcedZone = "$zone${if (isNorth) 'N' else 'S'}"
                        try {
                            val utm = convertLatLngToUtm(lat, lon, forcedZone)
                            String.format(Locale.US, "EPSG:%s | %.1f E, %.1f N", digits, utm.easting, utm.northing)
                        } catch (e: Exception) {
                            String.format(Locale.US, "EPSG:%s | %.6f°, %.6f°", digits, lat, lon)
                        }
                    }
                    else -> {
                        String.format(Locale.US, "EPSG:%s | %.6f°, %.6f°", digits, lat, lon)
                    }
                }
            }
            else -> { // "UTM"
                "Zone $utmZone | ${String.format(Locale.US, "%.0f E, %.0f N", utmEasting, utmNorthing)}"
            }
        }
    }

    fun estimateElevationFromUtm(lat: Double, lon: Double): Double {
        val utm = convertLatLngToUtm(lat, lon)
        val easting = utm.easting
        val northing = utm.northing
        val zone = utm.zoneNumber

        val angle = if (zone in 38..40) -45.0 else 0.0
        val rad = Math.toRadians(angle)
        val rotatedX = easting * Math.cos(rad) - northing * Math.sin(rad)
        val rotatedY = easting * Math.sin(rad) + northing * Math.cos(rad)

        val wave1 = Math.sin(rotatedX / 12000.0) * 550.0
        val wave2 = Math.cos(rotatedY / 18000.0) * 700.0
        val valleys = Math.abs(Math.sin(rotatedX / 4000.0)) * -300.0
        val thrust1 = Math.sin(rotatedX / 2500.0) * Math.cos(rotatedY / 2000.0) * 120.0
        val erosion1 = Math.sin(rotatedX / 600.0) * 35.0
        val erosion2 = Math.cos(rotatedY / 350.0) * 15.0
        
        val baseEle = when (zone) {
            38 -> 1350.0
            39 -> 1750.0
            40 -> 1100.0
            else -> 1200.0
        }
        
        return baseEle + wave1 + wave2 + valleys + thrust1 + erosion1 + erosion2
    }

    /**
     * Converts UTM coordinates (Easting, Northing, Zone) to WGS84 Geodetic Coordinates (Latitude, Longitude).
     *
     * @param easting UTM Easting coordinate in meters
     * @param northing UTM Northing coordinate in meters
     * @param zoneNumber UTM Zone number (1 to 60)
     * @param zoneChar UTM Latitude Band character (e.g., 'N', 'S', 'T')
     * @param isSouthern Explicit flag for southern hemisphere if zoneChar is absent
     * @return LatLngResult containing decimal latitude and longitude
     */
    fun convertUtmToLatLng(
        easting: Double,
        northing: Double,
        zoneNumber: Int,
        zoneChar: Char? = 'N',
        isSouthern: Boolean? = null
    ): LatLngResult {
        // WGS84 Ellipsoid parameters
        val k0 = 0.9996
        val a = 6378137.0
        val eccSquared = 0.00669437999013
        val eccPrimeSquared = eccSquared / (1.0 - eccSquared)
        val e1 = (1.0 - Math.sqrt(1.0 - eccSquared)) / (1.0 + Math.sqrt(1.0 - eccSquared))

        if (!easting.isFinite() || !northing.isFinite()) {
            return LatLngResult(0.0, 0.0)
        }
        val safeZone = zoneNumber.coerceIn(1, 60)
        val x = easting - 500000.0 // Remove false easting
        val southern = isSouthern ?: (zoneChar != null && zoneChar in 'C'..'M')
        val y = if (southern) northing - 10000000.0 else northing // Remove false northing for southern hemisphere

        val lonOrigin = (safeZone - 1) * 6 - 180 + 3
        val lonOriginRad = Math.toRadians(lonOrigin.toDouble())

        val m = y / k0
        val mu = m / (a * (1.0 - eccSquared / 4.0 - 3.0 * eccSquared * eccSquared / 64.0 - 5.0 * Math.pow(eccSquared, 3.0) / 256.0))

        val phi1Rad = mu + (3.0 * e1 / 2.0 - 27.0 * Math.pow(e1, 3.0) / 32.0) * Math.sin(2.0 * mu) +
                (21.0 * e1 * e1 / 16.0 - 55.0 * Math.pow(e1, 4.0) / 32.0) * Math.sin(4.0 * mu) +
                (151.0 * Math.pow(e1, 3.0) / 96.0) * Math.sin(6.0 * mu) +
                (1097.0 * Math.pow(e1, 4.0) / 512.0) * Math.sin(8.0 * mu)

        val n1 = a / Math.sqrt(1.0 - eccSquared * Math.sin(phi1Rad) * Math.sin(phi1Rad))
        val t1 = Math.tan(phi1Rad) * Math.tan(phi1Rad)
        val c1 = eccPrimeSquared * Math.cos(phi1Rad) * Math.cos(phi1Rad)
        val r1 = a * (1.0 - eccSquared) / Math.pow(1.0 - eccSquared * Math.sin(phi1Rad) * Math.sin(phi1Rad), 1.5)
        val d = x / (n1 * k0)

        val latRad = phi1Rad - (n1 * Math.tan(phi1Rad) / r1) * (
                d * d / 2.0 -
                (5.0 + 3.0 * t1 + 10.0 * c1 - 4.0 * c1 * c1 - 9.0 * eccPrimeSquared) * Math.pow(d, 4.0) / 24.0 +
                (61.0 + 90.0 * t1 + 298.0 * c1 + 45.0 * t1 * t1 - 252.0 * eccPrimeSquared - 3.0 * c1 * c1) * Math.pow(d, 6.0) / 720.0
        )

        val lonRad = lonOriginRad + (
                d -
                (1.0 + 2.0 * t1 + c1) * Math.pow(d, 3.0) / 6.0 +
                (5.0 - 2.0 * c1 + 28.0 * t1 - 3.0 * c1 * c1 + 8.0 * eccPrimeSquared + 24.0 * t1 * t1) * Math.pow(d, 5.0) / 120.0
        ) / Math.cos(phi1Rad)

        return LatLngResult(
            latitude = Math.toDegrees(latRad),
            longitude = Math.toDegrees(lonRad)
        )
    }

    /**
     * Calculates central meridian longitude in degrees for a given UTM Zone number.
     */
    fun getCentralMeridian(zoneNumber: Int): Double {
        val validZone = zoneNumber.coerceIn(1, 60)
        return (validZone - 1) * 6.0 - 180.0 + 3.0
    }

    /**
     * Computes the standard UTM zone number (1 to 60) for a given longitude.
     */
    fun getUtmZoneForLongitude(longitude: Double): Int {
        val adjustedLon = normalizeLongitude(longitude)
        return (((adjustedLon + 180.0) / 6.0).toInt() % 60) + 1
    }

    /**
     * Calculates the UTM Grid Convergence angle (γ) in degrees for geological compass correction.
     * Convergence is the angle between True North and Grid North.
     */
    fun calculateGridConvergence(latitude: Double, longitude: Double): Double {
        val zone = getUtmZoneForLongitude(longitude)
        val cm = getCentralMeridian(zone)
        val deltaLonRad = Math.toRadians(longitude - cm)
        val latRad = Math.toRadians(latitude)
        val convergenceRad = Math.atan(Math.tan(deltaLonRad) * Math.sin(latRad))
        return Math.toDegrees(convergenceRad)
    }

    /**
     * Calculates planar Euclidean distance in meters between two UTM coordinates.
     */
    fun calculateUtmDistance(easting1: Double, northing1: Double, easting2: Double, northing2: Double): Double {
        val dx = easting2 - easting1
        val dy = northing2 - northing1
        return Math.sqrt(dx * dx + dy * dy)
    }
}

