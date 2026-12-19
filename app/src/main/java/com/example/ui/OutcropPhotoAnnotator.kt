package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Environment
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.PhotoProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

enum class SketchCategory(
    val labelEn: String,
    val colorLong: Long,
    val defaultTag: String
) {
    FAULT("Fault", 0xFFD50000, "Fault"),
    BEDDING("Bedding S0", 0xFFE65100, "S0"),
    VEIN("Vein", 0xFF0288D1, "Vein"),
    CONTACT("Contact", 0xFF6A1B9A, "Contact"),
    LABEL("Label", 0xFFFFFFFF, "S0 35/120")
}

data class SketchStroke(
    val category: SketchCategory,
    val points: List<Offset>, // normalized 0f..1f coordinates within bitmap bounds
    val label: String? = null
)

data class SketchTextPin(
    val normalizedPos: Offset,
    val text: String,
    val colorLong: Long
)

@Composable
fun rememberDeviceCompassAzimuth(initialAzimuth: Int = 180): State<Int> {
    val context = LocalContext.current
    val azimuthState = remember { mutableIntStateOf(((initialAzimuth % 360) + 360) % 360) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasMag = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        val rotMatrix = FloatArray(9)
                        val orientation = FloatArray(3)
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        SensorManager.getOrientation(rotMatrix, orientation)
                        val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).roundToInt()
                        azimuthState.intValue = deg % 360
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, minOf(event.values.size, 3))
                        hasGravity = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, minOf(event.values.size, 3))
                        hasMag = true
                    }
                }
                if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR && hasGravity && hasMag) {
                    val rot = FloatArray(9)
                    val inc = FloatArray(9)
                    if (SensorManager.getRotationMatrix(rot, inc, gravity, geomagnetic)) {
                        val orientation = FloatArray(3)
                        SensorManager.getOrientation(rot, orientation)
                        val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).roundToInt()
                        azimuthState.intValue = deg % 360
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (sensorManager != null) {
            if (rotationSensor != null) {
                sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            } else {
                if (accelSensor != null) sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                if (magSensor != null) sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    return azimuthState
}

data class PhotoAnnotationSession(
    val photoPath: String,
    val initialAzimuthDeg: Int = 180,
    val onDismiss: () -> Unit,
    val onAnnotatedSaved: (String) -> Unit
)

val LocalOpenPhotoAnnotator = staticCompositionLocalOf<((PhotoAnnotationSession) -> Unit)?> { null }

@Composable
fun OutcropPhotoAnnotatorScreen(
    photoPath: String,
    initialAzimuthDeg: Int = 180,
    onDismiss: () -> Unit,
    onAnnotatedSaved: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val liveCompassDeg by rememberDeviceCompassAzimuth(initialAzimuthDeg)

    var selectedAzimuth by remember(initialAzimuthDeg) { mutableIntStateOf(((initialAzimuthDeg % 360) + 360) % 360) }
    var activeCategory by remember { mutableStateOf(SketchCategory.FAULT) }
    var tagInput by remember { mutableStateOf("") }
    var strokes by remember { mutableStateOf<List<SketchStroke>>(emptyList()) }
    var currentStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var textPins by remember { mutableStateOf<List<SketchTextPin>>(emptyList()) }
    var isSaving by remember { mutableStateOf(false) }

    val loadedBitmap = remember(photoPath) {
        try {
            val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(photoPath, optsBounds)
            val maxDim = maxOf(optsBounds.outWidth, optsBounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 2048) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(photoPath, decodeOpts)
        } catch (_: Exception) {
            null
        }
    }

    val isDark = com.example.ui.theme.isAppDarkTheme()
    val dialogBg = if (isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val inkColor = if (isDark) Color.White else Color(0xFF0F172A)
    val chipBg = if (isDark) Color(0xFF1E293B) else Color(0xFFFFFFFF)
    val chipTextMuted = if (isDark) Color.LightGray else Color(0xFF334155)
    val accentBlue = if (isDark) Color(0xFF60A5FA) else Color(0xFF0D47A1)

    BackHandler(enabled = !isSaving) {
        onDismiss()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(dialogBg),
        color = dialogBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier
                            .size(48.dp)
                            .background(inkColor.copy(alpha = 0.08f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = inkColor
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Outcrop Sketch & Annotation",
                            color = inkColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Camera Look Azimuth: $selectedAzimuth° (${PhotoProcessor.getCompassDirection(selectedAzimuth)}) • Live: $liveCompassDeg°",
                            color = accentBlue,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                FilledTonalButton(
                    onClick = { selectedAzimuth = liveCompassDeg },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isDark) Color(0xFF1E3A5F) else Color(0xFFD6E4FF),
                        contentColor = accentBlue
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("annotator_sync_compass_btn")
                ) {
                    Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sync", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

                // Category toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SketchCategory.entries.forEach { cat ->
                        val selected = activeCategory == cat
                        val catColor = Color(cat.colorLong)
                        FilterChip(
                            selected = selected,
                            onClick = { activeCategory = cat },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(if (cat == SketchCategory.LABEL && !isDark) Color(0xFF0F172A) else catColor, CircleShape)
                                )
                            },
                            label = {
                                Text(
                                    text = cat.labelEn,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (cat == SketchCategory.LABEL && !isDark) Color(0xFFD6E4FF) else catColor.copy(alpha = 0.2f),
                                selectedLabelColor = inkColor,
                                containerColor = chipBg,
                                labelColor = chipTextMuted
                            ),
                            border = BorderStroke(
                                1.2.dp,
                                if (selected) (if (cat == SketchCategory.LABEL && !isDark) accentBlue else catColor) else inkColor.copy(alpha = 0.18f)
                            )
                        )
                    }
                }

                // Label input + Undo / Clear
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = tagInput,
                        onValueChange = { tagInput = it },
                        placeholder = {
                            Text(
                                text = if (activeCategory == SketchCategory.LABEL)
                                    "Label text (e.g. S0 35/120), tap photo to place"
                                else
                                    "Optional stroke label (e.g. F1, Qtz vein)",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(color = inkColor, fontSize = 12.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (activeCategory == SketchCategory.LABEL && !isDark) accentBlue else Color(activeCategory.colorLong),
                            unfocusedBorderColor = inkColor.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (activeCategory == SketchCategory.LABEL && textPins.isNotEmpty()) {
                                textPins = textPins.dropLast(1)
                            } else if (strokes.isNotEmpty()) {
                                strokes = strokes.dropLast(1)
                            } else if (textPins.isNotEmpty()) {
                                textPins = textPins.dropLast(1)
                            }
                        },
                        enabled = strokes.isNotEmpty() || textPins.isNotEmpty(),
                        modifier = Modifier
                            .size(48.dp)
                            .background(if (isDark) Color(0xFF1E293B) else Color(0xFFE2E8F0), RoundedCornerShape(10.dp))
                            .testTag("annotator_undo_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = inkColor)
                    }
                    IconButton(
                        onClick = {
                            strokes = emptyList()
                            textPins = emptyList()
                        },
                        enabled = strokes.isNotEmpty() || textPins.isNotEmpty(),
                        modifier = Modifier
                            .size(48.dp)
                            .background(if (isDark) Color(0xFF2B1A1A) else Color(0xFFFEE2E2), RoundedCornerShape(10.dp))
                            .testTag("annotator_clear_btn")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear", tint = Color(0xFFC62828))
                    }
                }

                // Drawing Canvas matched cleanly to image aspect ratio
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (loadedBitmap == null) {
                        Text(
                            text = "Unable to decode photo",
                            color = Color(0xFFFF8A80)
                        )
                    } else {
                        val ratio = (loadedBitmap.width.toFloat() / loadedBitmap.height.coerceAtLeast(1).toFloat())
                            .coerceIn(0.4f, 2.5f)
                        val imageBitmap = remember(loadedBitmap) { loadedBitmap.asImageBitmap() }

                        Box(
                            modifier = Modifier
                                .aspectRatio(ratio)
                                .fillMaxSize()
                        ) {
                            Image(
                                bitmap = imageBitmap,
                                contentDescription = "Outcrop photo base",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )

                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(activeCategory, tagInput) {
                                        if (activeCategory == SketchCategory.LABEL) {
                                            detectTapGestures { pos ->
                                                val norm = Offset(
                                                    (pos.x / size.width.coerceAtLeast(1)).coerceIn(0.02f, 0.98f),
                                                    (pos.y / size.height.coerceAtLeast(1)).coerceIn(0.05f, 0.95f)
                                                )
                                                val text = tagInput.trim().ifBlank { activeCategory.defaultTag }
                                                textPins = textPins + SketchTextPin(norm, text, activeCategory.colorLong)
                                            }
                                        } else {
                                            detectDragGestures(
                                                onDragStart = { start ->
                                                    val norm = Offset(
                                                        (start.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                                        (start.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    )
                                                    currentStrokePoints = listOf(norm)
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val norm = Offset(
                                                        (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                                        (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    )
                                                    currentStrokePoints = currentStrokePoints + norm
                                                },
                                                onDragEnd = {
                                                    if (currentStrokePoints.size >= 2) {
                                                        strokes = strokes + SketchStroke(
                                                            category = activeCategory,
                                                            points = currentStrokePoints,
                                                            label = tagInput.trim().ifBlank { null }
                                                        )
                                                    }
                                                    currentStrokePoints = emptyList()
                                                },
                                                onDragCancel = {
                                                    currentStrokePoints = emptyList()
                                                }
                                            )
                                        }
                                    }
                            ) {
                                val w = size.width
                                val h = size.height

                                fun drawNormPolyline(pts: List<Offset>, color: Color, strokeWidthPx: Float) {
                                    if (pts.size < 2) return
                                    val p = Path().apply {
                                        moveTo(pts.first().x * w, pts.first().y * h)
                                        for (i in 1 until pts.size) {
                                            lineTo(pts[i].x * w, pts[i].y * h)
                                        }
                                    }
                                    drawPath(
                                        path = p,
                                        color = color,
                                        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }

                                strokes.forEach { st ->
                                    drawNormPolyline(st.points, Color(st.category.colorLong), 6f)
                                }
                                if (currentStrokePoints.size >= 2) {
                                    drawNormPolyline(currentStrokePoints, Color(activeCategory.colorLong), 6f)
                                }
                                textPins.forEach { pin ->
                                    drawCircle(
                                        color = Color(pin.colorLong),
                                        radius = 8f,
                                        center = Offset(pin.normalizedPos.x * w, pin.normalizedPos.y * h)
                                    )
                                }
                            }

                            // Render live Compose label pills for crisp legibility
                            textPins.forEach { pin ->
                                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                    val xDp = maxWidth * pin.normalizedPos.x
                                    val yDp = maxHeight * pin.normalizedPos.y
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.78f),
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, Color(pin.colorLong)),
                                        modifier = Modifier.offset(x = (xDp - 24.dp).coerceAtLeast(4.dp), y = (yDp - 28.dp).coerceAtLeast(4.dp))
                                    ) {
                                        Text(
                                            text = pin.text,
                                            color = Color(pin.colorLong),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Legend hint overlay
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "Draw structures with finger • Look Azimuth: $selectedAzimuth° ${PhotoProcessor.getCompassDirection(selectedAzimuth)}",
                            color = Color.White,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Footer save / cancel buttons (>= 48.dp touch target)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, inkColor.copy(alpha = 0.35f))
                    ) {
                        Text("Cancel", color = inkColor, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val bmp = loadedBitmap ?: return@Button
                            isSaving = true
                            scope.launch {
                                val outPath = withContext(Dispatchers.IO) {
                                    renderAnnotatedOutcropBitmap(
                                        context = context,
                                        sourcePhotoPath = photoPath,
                                        source = bmp,
                                        strokes = strokes,
                                        pins = textPins,
                                        azimuthDeg = selectedAzimuth
                                    )
                                }
                                isSaving = false
                                if (outPath != null) {
                                    onAnnotatedSaved(outPath)
                                }
                            }
                        },
                        enabled = loadedBitmap != null && !isSaving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1.6f)
                            .height(52.dp)
                            .testTag("annotator_save_sketch_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Save Annotated Photo",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
        }
    }
}

private fun renderAnnotatedOutcropBitmap(
    context: Context,
    sourcePhotoPath: String,
    source: Bitmap,
    strokes: List<SketchStroke>,
    pins: List<SketchTextPin>,
    azimuthDeg: Int
): String? {
    return try {
        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = android.graphics.Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val scale = (maxOf(w, h) / 1000f).coerceIn(1f, 4f)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 5f * scale
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 16f * scale
            isFakeBoldText = true
        }
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(210, 15, 23, 42)
            style = Paint.Style.FILL
        }

        strokes.forEach { st ->
            if (st.points.size >= 2) {
                linePaint.color = Color(st.category.colorLong).toArgb()
                val androidPath = android.graphics.Path().apply {
                    moveTo(st.points.first().x * w, st.points.first().y * h)
                    for (i in 1 until st.points.size) {
                        lineTo(st.points[i].x * w, st.points[i].y * h)
                    }
                }
                canvas.drawPath(androidPath, linePaint)

                val labelText = st.label?.takeIf { it.isNotBlank() } ?: st.category.defaultTag
                val midPt = st.points[st.points.size / 2]
                val tx = (midPt.x * w).coerceIn(24f * scale, w - 120f * scale)
                val ty = (midPt.y * h - 10f * scale).coerceIn(26f * scale, h - 30f * scale)
                val tw = textPaint.measureText(labelText)
                val pad = 6f * scale
                canvas.drawRoundRect(
                    RectF(tx - pad, ty - 16f * scale - pad, tx + tw + pad, ty + pad),
                    6f * scale,
                    6f * scale,
                    boxPaint
                )
                textPaint.color = Color(st.category.colorLong).toArgb()
                canvas.drawText(labelText, tx, ty, textPaint)
            }
        }

        pins.forEach { pin ->
            val px = pin.normalizedPos.x * w
            val py = pin.normalizedPos.y * h
            val tw = textPaint.measureText(pin.text)
            val pad = 7f * scale
            val rect = RectF(
                (px - pad).coerceAtLeast(8f),
                (py - 20f * scale - pad).coerceAtLeast(8f),
                (px + tw + pad).coerceAtMost(w - 8f),
                (py + pad).coerceAtMost(h - 8f)
            )
            canvas.drawRoundRect(rect, 6f * scale, 6f * scale, boxPaint)
            textPaint.color = Color(pin.colorLong).toArgb()
            canvas.drawText(pin.text, rect.left + pad, rect.bottom - pad, textPaint)
        }

        // Azimuth sight badge top-left
        val dir = PhotoProcessor.getCompassDirection(azimuthDeg)
        val azBanner = "LOOK AZIMUTH: $azimuthDeg° ($dir) | SKETCH ANNOTATED"
        val bannerW = textPaint.measureText(azBanner)
        val bPad = 10f * scale
        canvas.drawRoundRect(
            RectF(12f * scale, 12f * scale, 12f * scale + bannerW + bPad * 2, 12f * scale + 20f * scale + bPad * 2),
            8f * scale,
            8f * scale,
            boxPaint
        )
        textPaint.color = android.graphics.Color.rgb(96, 165, 250)
        canvas.drawText(azBanner, 12f * scale + bPad, 12f * scale + 18f * scale + bPad * 0.5f, textPaint)

        val pictureDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.cacheDir
        if (!pictureDir.exists()) pictureDir.mkdirs()
        val destFile = File(pictureDir, "GEOP_SKETCH_${System.currentTimeMillis()}.jpg")
        FileOutputStream(destFile).use { fos ->
            out.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        out.recycle()
        val sourceExif = PhotoProcessor.readImageExif(context, android.net.Uri.fromFile(File(sourcePhotoPath)))
        PhotoProcessor.writeExifGeotagAndDirection(
            filePath = destFile.absolutePath,
            lat = sourceExif.latitude,
            lon = sourceExif.longitude,
            elevation = sourceExif.elevation,
            azimuthDeg = azimuthDeg,
            timestamp = sourceExif.timestamp ?: System.currentTimeMillis(),
            description = "GeoField Pro Annotated Outcrop | Look Azimuth $azimuthDeg° (${PhotoProcessor.getCompassDirection(azimuthDeg)})"
        )
        destFile.absolutePath
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}
