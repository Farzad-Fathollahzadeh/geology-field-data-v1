package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.GeologyViewModel
import com.example.SoilGridSampleEntity
import com.example.Station
import java.util.Locale

private enum class SoilStatusOption(
    val code: String,
    val label: String,
    val badgeColor: Color
) {
    PLANNED("PLANNED", "Planned", Color(0xFF0284C7)),
    COLLECTED("COLLECTED", "Collected", Color(0xFFD97706)),
    SENT_TO_LAB("SENT_TO_LAB", "Sent to Lab", Color(0xFF7C3AED)),
    ASSAYED("ASSAYED", "Assayed", Color(0xFF059669));

    companion object {
        fun fromCode(code: String): SoilStatusOption =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PLANNED
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoilSamplingGridScreen(
    viewModel: GeologyViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val allProjects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val stations by viewModel.activeProjectStations.collectAsStateWithLifecycle()
    val soilSamples by viewModel.activeProjectSoilGridSamples.collectAsStateWithLifecycle()
    val gps by viewModel.gpsState.collectAsStateWithLifecycle()
    val showGridOnMap by viewModel.showSoilGridOnMap.collectAsStateWithLifecycle()

    var selectedGridFilter by remember { mutableStateOf("ALL") }
    var selectedStatusFilter by remember { mutableStateOf("ALL") }
    var showGeneratorPanel by remember { mutableStateOf(false) }
    var showProjectSwitcher by remember { mutableStateOf(false) }
    var editingSample by remember { mutableStateOf<SoilGridSampleEntity?>(null) }
    var pendingDeleteGridName by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activeProject?.id, allProjects) {
        if (activeProject == null && allProjects.isNotEmpty()) {
            viewModel.loadProject(allProjects.first().id)
        }
    }

    // Generator form state
    var gridNameInput by remember { mutableStateOf("Geochem-Grid-01") }
    var samplePrefixInput by remember { mutableStateOf("SGS") }
    var rowsInput by remember { mutableStateOf("4") }
    var colsInput by remember { mutableStateOf("4") }
    var spacingInput by remember { mutableStateOf("100") }
    var azimuthInput by remember { mutableStateOf("0") }
    var defaultHorizon by remember { mutableStateOf("B-Horizon") }
    var anchorStationId by remember { mutableStateOf<Int?>(null) }
    var showAnchorMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = editingSample != null || showGeneratorPanel) {
        if (editingSample != null) {
            editingSample = null
        } else {
            showGeneratorPanel = false
        }
    }

    val campaignNames = remember(soilSamples) {
        soilSamples.map { it.gridName }.distinct().sorted()
    }

    val filteredSamples = remember(soilSamples, selectedGridFilter, selectedStatusFilter) {
        soilSamples.filter { s ->
            val gridOk = selectedGridFilter == "ALL" || s.gridName == selectedGridFilter
            val statusOk = selectedStatusFilter == "ALL" || s.status == selectedStatusFilter
            gridOk && statusOk
        }
    }

    val sampleToEdit = editingSample
    if (sampleToEdit != null) {
        SoilSampleEditFullScreen(
            sample = sampleToEdit,
            onDismiss = { editingSample = null },
            onSave = { updated ->
                viewModel.updateSoilGridSample(updated)
                Toast.makeText(context, "Updated ${updated.sampleCode}", Toast.LENGTH_SHORT).show()
                editingSample = null
            },
            onDelete = { id ->
                viewModel.deleteSoilGridSample(id)
                editingSample = null
            }
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Project Header & Primary Controls
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        TextButton(
                            onClick = { if (allProjects.isNotEmpty()) showProjectSwitcher = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = activeProject?.name ?: "No Active Project Selected",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (allProjects.size > 1) {
                                        Icon(
                                            Icons.Default.ArrowDropDown,
                                            contentDescription = "Switch project",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Text(
                                    text = "${soilSamples.size} soil grid points • ${campaignNames.size} campaign(s)",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showProjectSwitcher,
                            onDismissRequest = { showProjectSwitcher = false }
                        ) {
                            allProjects.forEach { proj ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = proj.name,
                                            fontWeight = if (proj.id == activeProject?.id) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = {
                                        if (proj.id == activeProject?.id) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    },
                                    onClick = {
                                        viewModel.loadProject(proj.id)
                                        selectedGridFilter = "ALL"
                                        showProjectSwitcher = false
                                    }
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Map Overlay",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = showGridOnMap,
                            onCheckedChange = { viewModel.setShowSoilGridOnMap(it) },
                            modifier = Modifier.testTag("soil_grid_map_overlay_switch")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showGeneratorPanel = !showGeneratorPanel },
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("soil_grid_toggle_generator_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (showGeneratorPanel) Icons.Default.ExpandLess else Icons.Default.GridOn,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (showGeneratorPanel) "Hide Generator" else "New UTM Grid",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val pid = activeProject?.id ?: return@OutlinedButton
                            val gridFilter = selectedGridFilter.takeUnless { it == "ALL" }
                            viewModel.exportSoilGridCsv(context, pid, gridFilter)
                        },
                        enabled = activeProject != null && soilSamples.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("soil_grid_export_csv_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                }
            }
        }

        // Expandable UTM Grid Generator Card
        AnimatedVisibility(visible = showGeneratorPanel) {
            val anchorStation = stations.firstOrNull { it.id == anchorStationId }
            val resolvedLat = anchorStation?.latitude
                ?: if (gps.isCaptured && gps.latitude != 0.0) gps.latitude
                else stations.firstOrNull()?.latitude ?: 38.685
            val resolvedLon = anchorStation?.longitude
                ?: if (gps.isCaptured && gps.longitude != 0.0) gps.longitude
                else stations.firstOrNull()?.longitude ?: 46.715

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Metric UTM Sampling Grid Generator",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = gridNameInput,
                            onValueChange = { gridNameInput = it },
                            label = { Text("Campaign Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = samplePrefixInput,
                            onValueChange = { samplePrefixInput = it },
                            label = { Text("Code Prefix") },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                    }

                    // Anchor Source Selector
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showAnchorMenu = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            val anchorDesc = anchorStation?.let { "Anchor: Station ${it.stationCode}" }
                                ?: if (gps.isCaptured) "Anchor: Live GPS (${String.format(Locale.US, "%.4f, %.4f", resolvedLat, resolvedLon)})"
                                else "Anchor: Project Centroid (${String.format(Locale.US, "%.4f, %.4f", resolvedLat, resolvedLon)})"
                            Text(anchorDesc, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(
                            expanded = showAnchorMenu,
                            onDismissRequest = { showAnchorMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Live GPS / Project Area Center") },
                                onClick = {
                                    anchorStationId = null
                                    showAnchorMenu = false
                                }
                            )
                            stations.forEach { st: Station ->
                                DropdownMenuItem(
                                    text = { Text("Center on Station ${st.stationCode}") },
                                    onClick = {
                                        anchorStationId = st.id
                                        showAnchorMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = rowsInput,
                            onValueChange = { rowsInput = it.filter(Char::isDigit) },
                            label = { Text("Rows (N-S)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = colsInput,
                            onValueChange = { colsInput = it.filter(Char::isDigit) },
                            label = { Text("Cols (E-W)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = spacingInput,
                            onValueChange = { spacingInput = it.filter(Char::isDigit) },
                            label = { Text("Spacing m") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = azimuthInput,
                            onValueChange = { azimuthInput = it.filter(Char::isDigit) },
                            label = { Text("Azim °") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Horizon preset chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("A-Horizon", "B-Horizon", "C-Horizon", "Regolith", "Stream Sed").forEach { h ->
                            FilterChip(
                                selected = defaultHorizon == h,
                                onClick = { defaultHorizon = h },
                                label = { Text(h, fontSize = 11.5.sp) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    val rCount = (rowsInput.toIntOrNull() ?: 4).coerceIn(1, 20)
                    val cCount = (colsInput.toIntOrNull() ?: 4).coerceIn(1, 20)
                    Button(
                        onClick = {
                            val pid = activeProject?.id
                            if (pid == null) {
                                Toast.makeText(context, "Select or open a project first.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            viewModel.generateAndSaveSoilGrid(
                                projectId = pid,
                                gridName = gridNameInput,
                                samplePrefix = samplePrefixInput,
                                centerLat = resolvedLat,
                                centerLon = resolvedLon,
                                rows = rCount,
                                cols = cCount,
                                spacingMeters = (spacingInput.toDoubleOrNull() ?: 100.0).coerceIn(10.0, 2000.0),
                                azimuthDeg = (azimuthInput.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 359.0),
                                defaultHorizon = defaultHorizon
                            ) { count ->
                                Toast.makeText(context, "Generated $count soil grid sample points.", Toast.LENGTH_SHORT).show()
                                selectedGridFilter = gridNameInput.trim().ifBlank { "ALL" }
                                showGeneratorPanel = false
                            }
                        },
                        enabled = activeProject != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("soil_grid_generate_submit_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generate ${rCount * cCount} UTM Points", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Campaign Progress KPIs + Segmented Completion Bar
        val plannedCount = soilSamples.count { it.status == "PLANNED" }
        val collectedCount = soilSamples.count { it.status == "COLLECTED" }
        val labCount = soilSamples.count { it.status == "SENT_TO_LAB" }
        val assayedCount = soilSamples.count { it.status == "ASSAYED" }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SoilKpiTile("Total", soilSamples.size, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            SoilKpiTile("Planned", plannedCount, SoilStatusOption.PLANNED.badgeColor, Modifier.weight(1f))
            SoilKpiTile("Collected", collectedCount, SoilStatusOption.COLLECTED.badgeColor, Modifier.weight(1f))
            SoilKpiTile("Lab", labCount, SoilStatusOption.SENT_TO_LAB.badgeColor, Modifier.weight(1f))
            SoilKpiTile("Assayed", assayedCount, SoilStatusOption.ASSAYED.badgeColor, Modifier.weight(1f))
        }
        if (soilSamples.isNotEmpty()) {
            val totalF = soilSamples.size.toFloat().coerceAtLeast(1f)
            val sampledPct = (((collectedCount + labCount + assayedCount) / totalF) * 100f).toInt()
            val assayedPct = ((assayedCount / totalF) * 100f).toInt()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$sampledPct% Field Sampled",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$assayedPct% Assayed",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SoilStatusOption.ASSAYED.badgeColor
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(SoilStatusOption.PLANNED.badgeColor.copy(alpha = 0.25f))
                ) {
                    if (assayedCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(assayedCount.toFloat())
                                .fillMaxHeight()
                                .background(SoilStatusOption.ASSAYED.badgeColor)
                        )
                    }
                    if (labCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(labCount.toFloat())
                                .fillMaxHeight()
                                .background(SoilStatusOption.SENT_TO_LAB.badgeColor)
                        )
                    }
                    if (collectedCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(collectedCount.toFloat())
                                .fillMaxHeight()
                                .background(SoilStatusOption.COLLECTED.badgeColor)
                        )
                    }
                    if (plannedCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(plannedCount.toFloat())
                                .fillMaxHeight()
                                .background(SoilStatusOption.PLANNED.badgeColor.copy(alpha = 0.3f))
                        )
                    }
                }
            }
        }

        // Grid Campaign Selector Strip
        if (campaignNames.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedGridFilter == "ALL",
                    onClick = { selectedGridFilter = "ALL" },
                    label = { Text("All Grids (${soilSamples.size})") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                campaignNames.forEach { gName ->
                    FilterChip(
                        selected = selectedGridFilter == gName,
                        onClick = { selectedGridFilter = gName },
                        label = { Text(gName, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                if (selectedGridFilter != "ALL" && activeProject != null) {
                    IconButton(
                        onClick = { pendingDeleteGridName = selectedGridFilter }
                    ) {
                        Icon(
                            Icons.Default.DeleteSweep,
                            contentDescription = "Delete selected grid campaign",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Status Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedStatusFilter == "ALL",
                onClick = { selectedStatusFilter = "ALL" },
                label = { Text("All Status") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            SoilStatusOption.entries.forEach { stOpt ->
                FilterChip(
                    selected = selectedStatusFilter == stOpt.code,
                    onClick = { selectedStatusFilter = stOpt.code },
                    label = { Text(stOpt.label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        if (filteredSamples.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.GridOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = if (activeProject == null) "Open a project to manage geochemical soil grids" else "No soil grid points match the filter",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap 'New UTM Grid' above to generate systematic sample points across your target zone.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val matrixCampaign = if (selectedGridFilter != "ALL") selectedGridFilter else campaignNames.firstOrNull()
            val matrixSamples = remember(soilSamples, matrixCampaign) {
                if (matrixCampaign == null) emptyList() else soilSamples.filter { it.gridName == matrixCampaign }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (matrixCampaign != null && matrixSamples.size > 1) {
                    item(key = "matrix_$matrixCampaign") {
                        SoilGridMatrixCard(
                            campaignName = matrixCampaign,
                            samples = matrixSamples,
                            onSelectSample = { editingSample = it }
                        )
                    }
                }
                items(filteredSamples, key = { it.id }) { sample ->
                    val statusMeta = SoilStatusOption.fromCode(sample.status)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("soil_sample_card_${sample.sampleCode}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(statusMeta.badgeColor)
                                    )
                                    Text(
                                        text = sample.sampleCode,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "• ${sample.horizon}",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = statusMeta.badgeColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = statusMeta.label.uppercase(Locale.US),
                                        color = statusMeta.badgeColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = "UTM ${sample.utmZone}  E ${String.format(Locale.US, "%.0f", sample.utmEasting)}  N ${String.format(Locale.US, "%.0f", sample.utmNorthing)}  •  ${sample.elevation.toInt()} m",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (sample.assayAuPpm != null || sample.assayCuPpm != null || sample.soilColor.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (sample.assayAuPpm != null) {
                                        AssayBadge("Au", "${String.format(Locale.US, "%.2f", sample.assayAuPpm)} ppm", Color(0xFFD97706))
                                    }
                                    if (sample.assayCuPpm != null) {
                                        AssayBadge("Cu", "${sample.assayCuPpm.toInt()} ppm", Color(0xFF0284C7))
                                    }
                                    if (sample.soilColor.isNotBlank()) {
                                        Text(
                                            text = sample.soilColor,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.openSoilPointOnMap(sample, navigate = false) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Locate", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.openSoilPointOnMap(sample, navigate = true) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Walk To", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (sample.status != "PLANNED") {
                                        Button(
                                            onClick = { editingSample = sample },
                                            modifier = Modifier
                                                .weight(1.1f)
                                                .heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Log / Assay", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                if (sample.status == "PLANNED") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilledTonalButton(
                                            onClick = {
                                                viewModel.updateSoilGridSample(
                                                    sample.copy(
                                                        status = "COLLECTED",
                                                        collectedAt = sample.collectedAt ?: System.currentTimeMillis()
                                                    )
                                                )
                                                Toast.makeText(context, "Marked ${sample.sampleCode} Collected", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("soil_quick_collect_${sample.sampleCode}"),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Mark Collected", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Button(
                                            onClick = { editingSample = sample },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Log / Assay", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val targetGrid = pendingDeleteGridName
    val currentProject = activeProject
    if (targetGrid != null && currentProject != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteGridName = null },
            title = { Text("Delete Soil Grid Campaign?") },
            text = { Text("Remove all sample points in '$targetGrid'? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSoilGridCampaign(currentProject.id, targetGrid)
                        if (selectedGridFilter == targetGrid) selectedGridFilter = "ALL"
                        pendingDeleteGridName = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteGridName = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SoilGridMatrixCard(
    campaignName: String,
    samples: List<SoilGridSampleEntity>,
    onSelectSample: (SoilGridSampleEntity) -> Unit
) {
    val rows = remember(samples) {
        samples.groupBy { it.rowLabel }.entries
            .sortedBy { it.key }
            .map { (rowLbl, rowItems) -> rowLbl to rowItems.sortedBy { it.colIndex } }
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("soil_grid_matrix_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$campaignName • Grid Matrix",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Tap cell to log/assay",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rows.forEach { (_, rowCells) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowCells.forEach { cell ->
                            val statusMeta = SoilStatusOption.fromCode(cell.status)
                            val isAnomaly = (cell.assayAuPpm ?: 0.0) >= 0.3 || (cell.assayCuPpm ?: 0.0) >= 400.0
                            val borderColor = if (isAnomaly) Color(0xFFD97706) else statusMeta.badgeColor.copy(alpha = 0.65f)
                            val bgAlpha = when {
                                isAnomaly -> 0.28f
                                cell.status == "PLANNED" -> 0.10f
                                else -> 0.22f
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = statusMeta.badgeColor.copy(alpha = bgAlpha),
                                border = BorderStroke(if (isAnomaly) 2.dp else 1.dp, borderColor),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(width = 52.dp, height = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectSample(cell) }
                                    .testTag("soil_matrix_cell_${cell.rowLabel}${cell.colIndex}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 3.dp, vertical = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "${cell.rowLabel}${cell.colIndex}",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    val subLabel = when {
                                        cell.assayAuPpm != null -> "${String.format(Locale.US, "%.2f", cell.assayAuPpm)}"
                                        cell.assayCuPpm != null -> "${cell.assayCuPpm.toInt()}"
                                        else -> statusMeta.label.take(3).uppercase(Locale.US)
                                    }
                                    Text(
                                        text = subLabel,
                                        fontSize = 9.5.sp,
                                        fontWeight = if (isAnomaly) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (isAnomaly) Color(0xFFB45309) else statusMeta.badgeColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoilKpiTile(label: String, count: Int, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = accent
            )
            Text(
                text = label,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AssayBadge(element: String, value: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = "$element: $value",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SoilSampleEditFullScreen(
    sample: SoilGridSampleEntity,
    onDismiss: () -> Unit,
    onSave: (SoilGridSampleEntity) -> Unit,
    onDelete: (Int) -> Unit
) {
    var status by remember(sample.id) { mutableStateOf(sample.status) }
    var horizon by remember(sample.id) { mutableStateOf(sample.horizon) }
    var soilColor by remember(sample.id) { mutableStateOf(sample.soilColor) }
    var moisture by remember(sample.id) { mutableStateOf(sample.moisture) }
    var weightInput by remember(sample.id) { mutableStateOf(if (sample.weightKg > 0.0) sample.weightKg.toString() else "1.2") }
    var auInput by remember(sample.id) { mutableStateOf(sample.assayAuPpm?.toString() ?: "") }
    var cuInput by remember(sample.id) { mutableStateOf(sample.assayCuPpm?.toString() ?: "") }
    var notes by remember(sample.id) { mutableStateOf(sample.notes) }

    BackHandler(onBack = onDismiss)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back to soil grid")
                    }
                    Column {
                        Text(
                            text = "Log Sample ${sample.sampleCode}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${sample.gridName} • Row ${sample.rowLabel} Col ${sample.colIndex}",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { onDelete(sample.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete soil sample", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        item {
            Text("Campaign Status", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SoilStatusOption.entries.forEach { opt ->
                    FilterChip(
                        selected = status == opt.code,
                        onClick = { status = opt.code },
                        label = { Text(opt.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        item {
            Text("Soil Horizon & Moisture", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("A-Horizon", "B-Horizon", "C-Horizon", "Regolith", "Stream Sed").forEach { h ->
                    FilterChip(
                        selected = horizon == h,
                        onClick = { horizon = h },
                        label = { Text(h) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Dry", "Damp", "Wet").forEach { m ->
                    FilterChip(
                        selected = moisture == m,
                        onClick = { moisture = m },
                        label = { Text(m) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = soilColor,
                    onValueChange = { soilColor = it },
                    label = { Text("Soil Color / Limonitic Staining") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = weightInput,
                    onValueChange = { weightInput = it },
                    label = { Text("Bag Weight (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = auInput,
                    onValueChange = { auInput = it },
                    label = { Text("Assay Au (ppm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = cuInput,
                    onValueChange = { cuInput = it },
                    label = { Text("Assay Cu (ppm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Field Geochemical Notes") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        sample.copy(
                            status = status,
                            horizon = horizon,
                            soilColor = soilColor.trim(),
                            moisture = moisture,
                            weightKg = weightInput.toDoubleOrNull() ?: sample.weightKg,
                            assayAuPpm = auInput.toDoubleOrNull(),
                            assayCuPpm = cuInput.toDoubleOrNull(),
                            notes = notes.trim(),
                            collectedAt = if (status != "PLANNED" && sample.collectedAt == null) now else sample.collectedAt
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("soil_sample_save_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Soil Sample Record", fontWeight = FontWeight.Bold)
            }
        }
    }
}
