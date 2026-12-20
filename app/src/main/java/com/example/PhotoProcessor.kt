package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Environment
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PhotoProcessor {

    data class ImageMetadata(
        val latitude: Double? = null,
        val longitude: Double? = null,
        val elevation: Double? = null,
        val timestamp: Long? = null,
        val azimuth: Int? = null
    )

    data class OverlaySettings(
        val isOverlayEnabled: Boolean = true,
        val overlayPosition: String = "BOTTOM_LEFT"
    )

    fun getCompassDirection(azimuth: Int): String {
        val degrees = (azimuth % 360 + 360) % 360
        return when (degrees) {
            in 0..22 -> "N"
            in 23..67 -> "NE"
            in 68..112 -> "E"
            in 113..157 -> "SE"
            in 158..202 -> "S"
            in 203..247 -> "SW"
            in 248..292 -> "W"
            in 293..337 -> "NW"
            else -> "N"
        }
    }

    fun getCompassDirection(azimuth: Double): String {
        return getCompassDirection(azimuth.toInt())
    }

    fun readImageExif(context: Context, uri: Uri): ImageMetadata {
        try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val exifInterface = ExifInterface(inputStream)
                val latLong = FloatArray(2)
                val hasLatLong = exifInterface.getLatLong(latLong)
                val lat = if (hasLatLong) latLong[0].toDouble() else null
                val lon = if (hasLatLong) latLong[1].toDouble() else null

                val altAttr = exifInterface.getAttribute(ExifInterface.TAG_GPS_ALTITUDE)
                val altRefAttr = exifInterface.getAttribute(ExifInterface.TAG_GPS_ALTITUDE_REF)
                var elevation: Double? = null
                if (altAttr != null) {
                    val altRatio = altAttr.split("/")
                    if (altRatio.size == 2) {
                        val num = altRatio[0].trim().toDoubleOrNull()
                        val den = altRatio[1].trim().toDoubleOrNull()
                        if (num != null && den != null && den != 0.0) {
                            val value = num / den
                            if (value.isFinite()) {
                                elevation = if (altRefAttr == "1") -value else value
                            }
                        }
                    } else {
                        elevation = altAttr.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
                    }
                }

                val dateAttr = exifInterface.getAttribute(ExifInterface.TAG_DATETIME)
                var timestamp: Long? = null
                if (dateAttr != null) {
                    try {
                        val sdf = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
                        timestamp = sdf.parse(dateAttr)?.time
                    } catch (e: Exception) {
                        // fallback
                    }
                }
                val dirAttr = exifInterface.getAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION)
                var azimuth: Int? = null
                if (dirAttr != null) {
                    val dirRatio = dirAttr.split("/")
                    azimuth = if (dirRatio.size == 2) {
                        val num = dirRatio[0].trim().toDoubleOrNull()
                        val den = dirRatio[1].trim().toDoubleOrNull() ?: 1.0
                        if (num != null && den != 0.0) {
                            val deg = num / den
                            if (deg.isFinite()) ((deg.toInt() % 360) + 360) % 360 else null
                        } else null
                    } else {
                        dirAttr.trim().toDoubleOrNull()?.takeIf { it.isFinite() }?.toInt()?.let { ((it % 360) + 360) % 360 }
                    }
                }

                return ImageMetadata(
                    latitude = lat,
                    longitude = lon,
                    elevation = elevation,
                    timestamp = timestamp,
                    azimuth = azimuth
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return ImageMetadata()
    }

    private fun decimalDegreesToExifDms(coord: Double): String {
        val absCoord = kotlin.math.abs(coord)
        val deg = absCoord.toInt()
        val minFloat = (absCoord - deg) * 60.0
        val min = minFloat.toInt()
        val secThousandths = kotlin.math.round((minFloat - min) * 60.0 * 1000.0).toLong()
        return "$deg/1,$min/1,$secThousandths/1000"
    }

    fun writeExifGeotagAndDirection(
        filePath: String,
        lat: Double?,
        lon: Double?,
        elevation: Double?,
        azimuthDeg: Int?,
        timestamp: Long = System.currentTimeMillis(),
        description: String? = null
    ) {
        try {
            val exif = ExifInterface(filePath)
            if (lat != null && lon != null && kotlin.math.abs(lat) > 1e-6 && kotlin.math.abs(lon) > 1e-6) {
                exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, decimalDegreesToExifDms(lat))
                exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, if (lat >= 0.0) "N" else "S")
                exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, decimalDegreesToExifDms(lon))
                exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, if (lon >= 0.0) "E" else "W")
            }
            if (elevation != null) {
                val altCm = kotlin.math.round(kotlin.math.abs(elevation) * 100.0).toLong()
                exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, "$altCm/100")
                exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE_REF, if (elevation < 0.0) "1" else "0")
            }
            if (azimuthDeg != null) {
                val normAz = ((azimuthDeg % 360) + 360) % 360
                exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION, "$normAz/1")
                exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION_REF, "T")
            }
            val exifDate = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date(timestamp))
            exif.setAttribute(ExifInterface.TAG_DATETIME, exifDate)
            exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, exifDate)
            if (!description.isNullOrBlank()) {
                exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, description)
            }
            exif.saveAttributes()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun decodeSampledBitmap(context: Context, uri: Uri, maxDimension: Int = 2048): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            var sampleSize = 1
            while ((boundsOpts.outWidth / sampleSize) > maxDimension ||
                (boundsOpts.outHeight / sampleSize) > maxDimension
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val orientation = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }

            val rotationDeg = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (rotationDeg == 0f) return decoded

            val matrix = Matrix().apply { postRotate(rotationDeg) }
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated != decoded) decoded.recycle()
            rotated
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun saveAnnotatedImage(
        context: Context,
        baseBitmap: Bitmap,
        stationCode: String,
        lat: Double,
        lon: Double,
        elevation: Double,
        utmZone: String,
        utmEasting: Double,
        utmNorthing: Double,
        azimuth: Int,
        timestamp: Long,
        settings: OverlaySettings
    ): String? {
        try {
            val width = baseBitmap.width
            val height = baseBitmap.height
            val annotatedBitmap = baseBitmap.copy(Bitmap.Config.ARGB_8888, true) ?: return null
            val canvas = Canvas(annotatedBitmap)

            if (settings.isOverlayEnabled) {
                // Scaled sizes based on photo resolution for crisp display across all device sensors
                val scaleFactor = (width.coerceAtLeast(height) / 1000f).coerceIn(1f, 4f)
                val fontSize = 14f * scaleFactor
                val padding = 12f * scaleFactor
                val lineSpacing = 6f * scaleFactor

                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = fontSize
                    style = Paint.Style.FILL
                    setShadowLayer(2f, 1f, 1f, Color.BLACK)
                }

                val labelDate = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(timestamp))
                val notesLines = listOf(
                    "STATION: $stationCode",
                    "COORD: ${String.format(Locale.US, "%.6f", lat)}, ${String.format(Locale.US, "%.6f", lon)}",
                    "UTM: WGS84 Z$utmZone, E ${String.format(Locale.US, "%.1f", utmEasting)}, N ${String.format(Locale.US, "%.1f", utmNorthing)}",
                    "ELEV: ${String.format(Locale.US, "%.1f", elevation)}m",
                    "BEARING: $azimuth° (${getCompassDirection(azimuth)})",
                    "CAPTURED: $labelDate"
                )

                // Measure total text boundaries to draw a sleek semi-transparent background plate
                var maxWidth = 0f
                var totalHeight = 0f
                val textBounds = Rect()
                for (line in notesLines) {
                    paint.getTextBounds(line, 0, line.length, textBounds)
                    if (textBounds.width() > maxWidth) {
                        maxWidth = textBounds.width().toFloat()
                    }
                    totalHeight += fontSize + lineSpacing
                }
                totalHeight -= lineSpacing // remove trailing spacing

                // Calculate overlay plate coordinates based on selection settings
                val plateW = maxWidth + padding * 2
                val plateH = totalHeight + padding * 2

                val maxLeft = (width - plateW - padding).coerceAtLeast(padding)
                val maxTop = (height - plateH - padding).coerceAtLeast(padding)
                val plateLeft: Float
                val plateTop: Float

                when (settings.overlayPosition) {
                    "TOP_LEFT" -> {
                        plateLeft = padding
                        plateTop = padding
                    }
                    "TOP_RIGHT" -> {
                        plateLeft = maxLeft
                        plateTop = padding
                    }
                    "BOTTOM_RIGHT" -> {
                        plateLeft = maxLeft
                        plateTop = maxTop
                    }
                    else -> { // "BOTTOM_LEFT" as generic industry standard
                        plateLeft = padding
                        plateTop = maxTop
                    }
                }

                val plateRight = plateLeft + plateW
                val plateBottom = plateTop + plateH

                // Draw background plate
                val bgPaint = Paint().apply {
                    color = Color.parseColor("#991A2421") // transluscent brand slate for ultimate sunlight contrast
                    style = Paint.Style.FILL
                }
                canvas.drawRect(plateLeft, plateTop, plateRight, plateBottom, bgPaint)

                // Draw solid aesthetic color side stripe representing professional active instrument
                val stripePaint = Paint().apply {
                    color = Color.parseColor("#FF10B981") // solid green stripe
                    style = Paint.Style.FILL
                }
                canvas.drawRect(plateLeft, plateTop, plateLeft + 4f * scaleFactor, plateBottom, stripePaint)

                // Draw overlay texts line-by-line
                var drawY = plateTop + padding + fontSize - 2f
                for (line in notesLines) {
                    canvas.drawText(line, plateLeft + padding + (4f * scaleFactor), drawY, paint)
                    drawY += fontSize + lineSpacing
                }
            }

            // Save annotated image to pictures directory or app cache
            val pictureDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.cacheDir
            if (!pictureDir.exists()) {
                pictureDir.mkdirs()
            }
            val filename = "GEOP_IMG_${System.currentTimeMillis()}.jpg"
            val file = File(pictureDir, filename)

            FileOutputStream(file).use { outStream ->
                annotatedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, outStream)
            }
            annotatedBitmap.recycle() // Release native memory immediately to prevent OOM
            writeExifGeotagAndDirection(
                filePath = file.absolutePath,
                lat = lat,
                lon = lon,
                elevation = elevation,
                azimuthDeg = azimuth,
                timestamp = timestamp,
                description = "GeoField Pro | Station $stationCode | Azimuth $azimuth° (${getCompassDirection(azimuth)}) | UTM ${utmZone} E${String.format(Locale.US, "%.0f", utmEasting)} N${String.format(Locale.US, "%.0f", utmNorthing)}"
            )
            return file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }
}
