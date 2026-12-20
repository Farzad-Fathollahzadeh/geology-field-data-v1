package com.example.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.GeologyViewModel
import com.example.MainTab
import com.example.Project
import java.util.Locale

import androidx.activity.compose.BackHandler

@Composable
fun SettingsHubScreen(
    viewModel: GeologyViewModel,
    projectList: List<Project>,
    context: Context,
    onNavigateToTab: (MainTab) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val themeSetting by viewModel.themeSetting.collectAsStateWithLifecycle()
    val fontSizeSetting by viewModel.fontSizeSetting.collectAsStateWithLifecycle()
    val coordSystemSetting by viewModel.coordSystemSetting.collectAsStateWithLifecycle()
    val customEpsgCode by viewModel.customEpsgCode.collectAsStateWithLifecycle()
    val gpsIntervalSetting by viewModel.gpsIntervalSetting.collectAsStateWithLifecycle()
    val gpsAccuracyLimit by viewModel.gpsAccuracyLimit.collectAsStateWithLifecycle()
    val gpsMinDisplacement by viewModel.gpsMinDisplacement.collectAsStateWithLifecycle()
    val isKalmanSmoothingEnabled by viewModel.isKalmanSmoothingEnabled.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Language & Appearance Card
        item {
            Text(
                text = "Appearance, Language & Outdoor Readability",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Language indicator (English)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Interface Language",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "English (LTR • International Geological Standard)",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AssistChip(
                            onClick = {},
                            enabled = false,
                            label = { Text("English", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))

                    // Theme selector
                    Text("App Theme (Outdoor Optimized):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Light" to "Light",
                            "HighContrast" to "Sunlight",
                            "Silver" to "Silver",
                            "Dark" to "Dark"
                        ).forEach { (themeId, label) ->
                            val isSelected = themeSetting == themeId
                            Button(
                                onClick = { viewModel.setThemeSetting(themeId) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }

                    // Font Size selector
                    Text("Font Size:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Standard" to "Standard",
                            "Large" to "Large",
                            "Huge" to "Huge"
                        ).forEach { (sizeId, label) ->
                            val isSelected = fontSizeSetting == sizeId
                            Button(
                                onClick = { viewModel.setFontSizeSetting(sizeId) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // GPS & Coordinate System Card
        item {
            Text(
                text = "GPS Telemetry & Coordinate System",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "GPS Battery Save & Update Mode:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "BatterySaver" to "Saver",
                            "Balanced" to "Balanced",
                            "UltraPrecise" to "Precise"
                        ).forEach { (modeId, label) ->
                            val isSelected = gpsIntervalSetting == modeId
                            Button(
                                onClick = { viewModel.setGpsIntervalSetting(modeId, context) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Text(
                        text = when (gpsIntervalSetting) {
                            "BatterySaver" -> "Max Battery Life (10s updates). Ideal for long traverses."
                            "UltraPrecise" -> "High Accuracy (1s updates). Stronger battery draw."
                            else -> "Optimal Balance (2.5s updates + distance filter). Recommended."
                        },
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kalman Filter Smoothing",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Removes sudden GPS jitter and drift",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isKalmanSmoothingEnabled,
                            onCheckedChange = { viewModel.setKalmanSmoothingEnabled(it) }
                        )
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Max Signal Error Limit:",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${gpsAccuracyLimit.toInt()} m",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = gpsAccuracyLimit,
                            onValueChange = { viewModel.setGpsAccuracyLimit(it) },
                            valueRange = 5f..50f
                        )
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Min Displacement Filter:",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.1f", gpsMinDisplacement)} m",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = gpsMinDisplacement,
                            onValueChange = { viewModel.setGpsMinDisplacement(it) },
                            valueRange = 0.5f..10.0f
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))

                    Text(
                        text = "Display Coordinate System:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )

                    val coordOptions = listOf(
                        "WGS84_DECIMAL" to "WGS84 (Lat/Lon Decimal)",
                        "WGS84_DMS" to "WGS84 (Degrees Min Sec)",
                        "WGS84_DDM" to "WGS84 (Degrees Dec Min)",
                        "UTM" to "UTM (Zone / Easting / Northing)",
                        "MGRS" to "MGRS (Military Grid)",
                        "WEB_MERCATOR" to "Web Mercator (EPSG:3857)",
                        "CUSTOM_EPSG" to "Custom EPSG Code"
                    )
                    coordOptions.forEach { (coordId, label) ->
                        val isSelected = coordSystemSetting == coordId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setCoordSystemSetting(coordId) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { viewModel.setCoordSystemSetting(coordId) }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (coordSystemSetting == "CUSTOM_EPSG") {
                        OutlinedTextField(
                            value = customEpsgCode,
                            onValueChange = { viewModel.setCustomEpsgCode(it) },
                            label = { Text("Custom EPSG Code") },
                            placeholder = { Text("e.g. 32639") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Sample Project & Database Tools
        item {
            Text(
                text = "Sample Project & Database Tools",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onNavigateToTab(MainTab.SampleTour) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Open Complete Sample Project Tour",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.loadOrCreateSampleProject(context, forceReload = true) { res ->
                                if (res != null) {
                                    Toast.makeText(
                                        context,
                                        "Full Sungun Sample Project (6 stations, borehole, RMR, stereonet) loaded!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Reload Full Sungun Sample Project",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    FilledTonalButton(
                        onClick = { viewModel.seedDemoDataset(context) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Seed Exploratory Demo Dataset",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Export & Share Hub across all projects
        item {
            Text(
                text = "Project Export & Share Hub",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (projectList.isEmpty()) {
            item {
                Text(
                    text = "No projects found to export or share.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(projectList, key = { it.id }) { proj ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = proj.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text(text = "Date: ${proj.date}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { viewModel.exportProjectData(context, proj.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F)),
                                modifier = Modifier.weight(1f).heightIn(min = 38.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("Excel", fontSize = 9.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { viewModel.exportPdfReport(context, proj.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                                modifier = Modifier.weight(1f).heightIn(min = 38.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("PDF", fontSize = 9.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { viewModel.exportCsv(context, proj.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100)),
                                modifier = Modifier.weight(1f).heightIn(min = 38.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("CSV", fontSize = 9.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { viewModel.exportProjectZip(context, proj.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                                modifier = Modifier.weight(1f).heightIn(min = 38.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("GIS ZIP", fontSize = 9.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { viewModel.exportKml(context, proj.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE91E63)),
                                modifier = Modifier.weight(1f).heightIn(min = 38.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("KML", fontSize = 9.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { viewModel.exportKmz(context, proj.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9C27B0)),
                                modifier = Modifier.weight(1f).heightIn(min = 38.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("KMZ + Photos", fontSize = 9.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { viewModel.exportProjectAgs(context, proj.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D47A1)),
                                modifier = Modifier.weight(1f).heightIn(min = 38.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("AGS v4", fontSize = 9.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { viewModel.exportProjectSurpacCsv(context, proj.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7E57C2)),
                                modifier = Modifier.weight(1f).heightIn(min = 38.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("3D CSV", fontSize = 9.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // About & Back footer
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("GeoField Pro • Offline Geological Field & GIS Platform", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Sponsor & Developer: Farzad Fathollahzadeh (v${com.example.BuildConfig.VERSION_NAME})", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_back_footer_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Return", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private data class ExportOptionMeta(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit
)

@Composable
fun ExportProjectScreen(
    project: Project?,
    viewModel: GeologyViewModel,
    context: Context,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val activeProjId = project?.id
    if (activeProjId == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No active project selected")
        }
        return
    }

    val options = listOf(
        ExportOptionMeta(
            title = "Complete GIS ZIP Package",
            description = "Field-to-Office QGIS/ArcGIS bundle: GeoJSON, KML, relational CSV tables, annotated & raw photos, and QGIS import guide.",
            icon = Icons.Default.Archive,
            tint = MaterialTheme.colorScheme.primary,
            onClick = { viewModel.exportProjectZip(context, activeProjId) }
        ),
        ExportOptionMeta(
            title = "Excel Workbook (.xlsx)",
            description = "Multi-sheet spreadsheet format with structural tables, lithology, and samples.",
            icon = Icons.Default.TableChart,
            tint = MaterialTheme.colorScheme.primary,
            onClick = { viewModel.exportProjectData(context, activeProjId) }
        ),
        ExportOptionMeta(
            title = "Comprehensive PDF Field Report",
            description = "Formatted printable geological summary report with project stations and logs.",
            icon = Icons.Default.Assessment,
            tint = Color(0xFFC62828),
            onClick = { viewModel.exportPdfReport(context, activeProjId) }
        ),
        ExportOptionMeta(
            title = "KML GIS Vector Map File",
            description = "Standard KML file with styled geological points categorized by lithology for Google Earth and QGIS.",
            icon = Icons.Default.Map,
            tint = MaterialTheme.colorScheme.primary,
            onClick = { viewModel.exportKml(context, activeProjId) }
        ),
        ExportOptionMeta(
            title = "KMZ Interactive Tour Map Package",
            description = "Rich KMZ archive containing styled database and embedded field/sample photos inside popup markers.",
            icon = Icons.Default.PhotoLibrary,
            tint = Color(0xFF9C27B0),
            onClick = { viewModel.exportKmz(context, activeProjId) }
        ),
        ExportOptionMeta(
            title = "AGS v4 Geotechnical Transfer (.ags)",
            description = "International industry-standard format for transferring ground investigation, borehole, and lab data.",
            icon = Icons.Default.Schema,
            tint = Color(0xFF0D47A1),
            onClick = { viewModel.exportProjectAgs(context, activeProjId) }
        ),
        ExportOptionMeta(
            title = "Leapfrog / Surpac 3D Import Tables (.zip)",
            description = "Generates Collar and Interval CSV tables for rapid import into 3D geological modeling software.",
            icon = Icons.Default.Dashboard,
            tint = Color(0xFF7E57C2),
            onClick = { viewModel.exportProjectSurpacCsv(context, activeProjId) }
        )
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = project.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Choose an export format below. All datasets are packaged offline directly from device storage.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        items(options) { option ->
            Card(
                onClick = option.onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(option.tint.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = null,
                            tint = option.tint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = option.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = option.description,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 15.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_screen_back_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Back to Project Dashboard", fontWeight = FontWeight.Bold)
            }
        }
    }
}
