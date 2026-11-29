package com.example.ui.gis

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.Sample
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

@Composable
fun SamplePointSheet(
    latitude: Double,
    longitude: Double,
    onDismiss: () -> Unit,
    onSave: (Sample) -> Unit,
    observationId: Int,
    modifier: Modifier = Modifier,
    isOutdoorMode: Boolean = false
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    // Core state forms conforming to specs
    var sampleIdInput by remember { mutableStateOf("SMP-C" + System.currentTimeMillis().toString().takeLast(4)) }
    var sampleType by remember { mutableStateOf("Hand Specimen") }
    var description by remember { mutableStateOf("") }
    var attachedPhotoPath by remember { mutableStateOf<String?>(null) }
    var showPhotoAnnotator by remember { mutableStateOf(false) }
    val liveCompassAzimuth by com.example.ui.rememberDeviceCompassAzimuth(180)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val dir = File(context.filesDir, "sample_photos").apply { if (!exists()) mkdirs() }
                val destFile = File(dir, "SMP_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }
                if (destFile.exists() && destFile.length() > 0L) {
                    attachedPhotoPath = destFile.absolutePath
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Could not load photo: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val sampleTypes = listOf("Hand Specimen", "Core Run Segment", "Soil Grid Sample", "Stream Sediment", "Channel Chip")

    val accentColor = if (isOutdoorMode) Color(0xFF007A78) else Color(0xFF109D96)
    val overlayBgColor = if (isOutdoorMode) Color(0xFFF9FBF9) else Color(0xFF141917)
    val cardBgColor = if (isOutdoorMode) Color.White else Color(0xFF1E2623)
    val textColor = if (isOutdoorMode) Color.Black else Color.White

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(overlayBgColor)
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Form Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "SPECIMEN SAMPLE CAPTURE FORM",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Text(
                    text = "Log Mining Sample Point",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss modal",
                    tint = textColor.copy(alpha = 0.6f)
                )
            }
        }

        Divider(color = textColor.copy(alpha = 0.1f))

        // Position Telemetry Tracker Display
        Card(
            colors = CardDefaults.cardColors(containerColor = cardBgColor),
            border = BorderStroke(1.dp, textColor.copy(alpha = 0.1f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CAPTURE LOCATION",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    Text(
                        text = "LAT: ${String.format(Locale.US, "%.5f", latitude)}° | LON: ${String.format(Locale.US, "%.5f", longitude)}°",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = textColor
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(accentColor.copy(alpha = 0.15f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "GPS LOCK",
                        fontSize = 9.sp,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // SPECIMEN IDENTIFIER
        Card(
            colors = CardDefaults.cardColors(containerColor = cardBgColor),
            border = BorderStroke(1.dp, textColor.copy(alpha = 0.1f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "METADATA DETAILS",
                    fontSize = 10.sp,
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = sampleIdInput,
                    onValueChange = { sampleIdInput = it },
                    label = { Text("Unique Sample Code / Tag ID") },
                    textStyle = LocalTextStyle.current.copy(color = textColor),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // SPECIMEN TYPE SELECTOR
        Card(
            colors = CardDefaults.cardColors(containerColor = cardBgColor),
            border = BorderStroke(1.dp, textColor.copy(alpha = 0.1f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "SPECIMEN COLLECTION METHOD",
                    fontSize = 10.sp,
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )

                sampleTypes.forEach { type ->
                    val isSel = sampleType == type
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSel) accentColor.copy(alpha = 0.1f) else Color.Transparent)
                            .clickable { sampleType = type }
                            .padding(vertical = 10.dp, horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSel,
                            onClick = { sampleType = type },
                            colors = RadioButtonDefaults.colors(selectedColor = accentColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = type,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }
                }
            }
        }

        // DESCRIPTION & REMARKS
        Card(
            colors = CardDefaults.cardColors(containerColor = cardBgColor),
            border = BorderStroke(1.dp, textColor.copy(alpha = 0.1f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "FIELD GEOLOGIST REMARKS",
                    fontSize = 10.sp,
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Lithology matrix, visible chalcopyrite, density, alteration, etc.") },
                    textStyle = LocalTextStyle.current.copy(color = textColor),
                    minLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor),
                    modifier = Modifier.fillMaxWidth()
                )

                // Specimen photo attachment via Android Photo Picker
                if (attachedPhotoPath != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    ) {
                        AsyncImage(
                            model = attachedPhotoPath,
                            contentDescription = "Sample specimen closeup photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                        )
                        IconButton(
                            onClick = { attachedPhotoPath = null },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(34.dp)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                .testTag("remove_sample_photo_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove sample photo",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        FilledTonalButton(
                            onClick = { showPhotoAnnotator = true },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.72f),
                                contentColor = Color(0xFF00E5FF)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                                .height(36.dp)
                                .testTag("annotate_sample_photo_btn")
                        ) {
                            Icon(Icons.Default.Draw, contentDescription = "Annotate sample photo", modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Annotate Sketch", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(textColor.copy(alpha = 0.05f))
                            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("add_sample_photo_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Default.AddAPhoto, contentDescription = "Add image", tint = accentColor)
                            Text("Attach Sample Specimen Closeup Photo", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                        }
                    }
                }
            }
        }

        // SUBMIT CORE FORM BUTTON
        Button(
            onClick = {
                val sampleObj = Sample(
                    observationId = observationId,
                    sampleCodeId = sampleIdInput,
                    sampleType = sampleType,
                    description = description,
                    photoPath = attachedPhotoPath
                )
                onSave(sampleObj)
            },
            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("commit_sample_btn")
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(imageVector = Icons.Default.Save, contentDescription = "Save sample button icon", tint = Color.Black)
                Text(
                    text = "COMMIT SAMPLE SPECIMEN RECORD",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }
    }

    if (showPhotoAnnotator && attachedPhotoPath != null) {
        com.example.ui.OutcropPhotoAnnotatorDialog(
            photoPath = attachedPhotoPath!!,
            initialAzimuthDeg = liveCompassAzimuth,
            isFarsiMode = false,
            onDismiss = { showPhotoAnnotator = false },
            onAnnotatedSaved = { newPath ->
                attachedPhotoPath = newPath
                showPhotoAnnotator = false
            }
        )
    }
}
