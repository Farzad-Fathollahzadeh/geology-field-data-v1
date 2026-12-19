package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.CommodityMode
import com.example.ElevationProfileReport
import com.example.ExplorationIntelligence
import com.example.GeologyViewModel
import com.example.LithologyAnalyticsReport
import com.example.Station
import com.example.StationTargetRank
import com.example.TargetTier
import com.example.parsePointsJson
import java.util.Locale

private fun parseColorSafe(hex: String, fallback: Color): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

@Composable
fun ExplorationHubScreen(
    viewModel: GeologyViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val allProjects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val stations by viewModel.activeProjectStations.collectAsStateWithLifecycle()
    val observations by viewModel.allObservations.collectAsStateWithLifecycle()
    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val commodityMode by viewModel.commodityMode.collectAsStateWithLifecycle()
    val targetRanking by viewModel.activeTargetRanking.collectAsStateWithLifecycle()
    val analytics by viewModel.activeLithologyAnalytics.collectAsStateWithLifecycle()
    val pendingProfile by viewModel.pendingElevationProfile.collectAsStateWithLifecycle()
    val showTargetRings by viewModel.showTargetPriorityRingsOnMap.collectAsStateWithLifecycle()

    var activeTab by remember { mutableIntStateOf(0) }
    var activeElevationReport by remember { mutableStateOf<ElevationProfileReport?>(null) }
    var showProjectSwitcher by remember { mutableStateOf(false) }

    LaunchedEffect(activeProject?.id, allProjects) {
        if (activeProject == null && allProjects.isNotEmpty()) {
            viewModel.loadProject(allProjects.first().id)
        }
    }

    LaunchedEffect(pendingProfile) {
        pendingProfile?.let { incoming ->
            activeElevationReport = incoming
            activeTab = 2
            viewModel.consumePendingElevationProfile()
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header strip with project switcher
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    TextButton(
                        onClick = { if (allProjects.isNotEmpty()) showProjectSwitcher = true },
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = activeProject?.name ?: "Select a Project",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.5.sp,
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
                                text = "Mode: ${commodityMode.displayName}",
                                fontSize = 11.5.sp,
                                color = parseColorSafe(commodityMode.accentColorHex, MaterialTheme.colorScheme.primary),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                                    activeElevationReport = null
                                    showProjectSwitcher = false
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { viewModel.openToolTab(14) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("exploration_open_soil_grid_btn"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Soil Grid", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Sub-navigation Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple(0, "Target Ranking", Icons.Default.TrackChanges),
                Triple(1, "Litho Analytics", Icons.Default.PieChart),
                Triple(2, "Elev Profile", Icons.Default.Terrain)
            ).forEach { (idx, title, icon) ->
                val selected = activeTab == idx
                FilterChip(
                    selected = selected,
                    onClick = { activeTab = idx },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(title, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("exploration_hub_tab_$idx")
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when (activeTab) {
                0 -> TargetRankingTab(
                    commodityMode = commodityMode,
                    onCommoditySelected = { viewModel.setCommodityMode(it) },
                    rankings = targetRanking,
                    showPriorityRingsOnMap = showTargetRings,
                    onTogglePriorityRings = { viewModel.setShowTargetPriorityRingsOnMap(it) },
                    onExportCsv = { viewModel.exportTargetRankingCsv(context) },
                    onLocateStation = { viewModel.openStationOnMap(it) },
                    onOpenStationDetail = { viewModel.openStationDetailFromMap(it.id) }
                )
                1 -> LithoAnalyticsTab(
                    report = analytics,
                    onOpenSoilGrid = { viewModel.openToolTab(14) }
                )
                else -> ElevationProfileTab(
                    activeProjectId = activeProject?.id,
                    tracks = tracks,
                    stations = stations,
                    observations = observations,
                    currentReport = activeElevationReport,
                    onSelectReport = { activeElevationReport = it },
                    onLocateStation = { viewModel.openStationOnMap(it) }
                )
            }
        }
    }
}

@Composable
private fun TargetRankingTab(
    commodityMode: CommodityMode,
    onCommoditySelected: (CommodityMode) -> Unit,
    rankings: List<StationTargetRank>,
    showPriorityRingsOnMap: Boolean,
    onTogglePriorityRings: (Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onLocateStation: (Station) -> Unit,
    onOpenStationDetail: (Station) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val modeColor = parseColorSafe(commodityMode.accentColorHex, MaterialTheme.colorScheme.primary)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Commodity Target Model",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CommodityMode.entries.forEach { mode ->
                    val selected = mode == commodityMode
                    FilterChip(
                        selected = selected,
                        onClick = { onCommoditySelected(mode) },
                        label = { Text(mode.shortLabel, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("commodity_mode_${mode.id}")
                    )
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = modeColor.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, modeColor.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = commodityMode.displayName,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp,
                            color = modeColor
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Map Rings", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(4.dp))
                            Switch(checked = showPriorityRingsOnMap, onCheckedChange = onTogglePriorityRings)
                        }
                    }
                    Text(
                        text = commodityMode.depositSummary,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 15.sp
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        commodityMode.pathfinders.take(6).forEach { pf ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, modeColor.copy(alpha = 0.25f))
                            ) {
                                Text(
                                    text = pf,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = modeColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tier KPI Summary + Export
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ranked Target Shortlist (${rankings.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(
                        onClick = onExportCsv,
                        enabled = rankings.isNotEmpty(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("target_ranking_export_csv_btn"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export CSV", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val t1 = rankings.count { it.tier == TargetTier.TIER_1_DRILL }
                    val t2 = rankings.count { it.tier == TargetTier.TIER_2_TRENCH }
                    val t3 = rankings.count { it.tier == TargetTier.TIER_3_RECON }
                    TierKpiCard("Tier 1 Drill", t1, parseColorSafe(TargetTier.TIER_1_DRILL.colorHex, Color.Red), Modifier.weight(1f))
                    TierKpiCard("Tier 2 Trench", t2, parseColorSafe(TargetTier.TIER_2_TRENCH.colorHex, Color.Yellow), Modifier.weight(1f))
                    TierKpiCard("Tier 3 Recon", t3, parseColorSafe(TargetTier.TIER_3_RECON.colorHex, Color.Blue), Modifier.weight(1f))
                }
            }
        }

        if (rankings.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No stations found in the active project. Create field stations and observations to generate exploration target rankings.",
                        modifier = Modifier.padding(18.dp),
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(rankings, key = { it.station.id }) { rank ->
                val tierColor = parseColorSafe(rank.tier.colorHex, MaterialTheme.colorScheme.primary)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tierColor.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("target_rank_card_${rank.station.stationCode}")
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
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = rank.station.stationCode,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        color = tierColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = rank.tier.shortBadge,
                                            color = tierColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${rank.primaryLithology} • ${rank.primaryAlteration}",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = tierColor.copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, tierColor.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "${rank.score}",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 17.sp,
                                        color = tierColor
                                    )
                                    Text("SCORE", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = tierColor)
                                }
                            }
                        }

                        // 4-Factor Score Bars
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FactorMiniBar("Min", rank.breakdown.mineralizationPts, 35, Color(0xFFD97706), Modifier.weight(1f))
                            FactorMiniBar("Alt", rank.breakdown.alterationPts, 25, Color(0xFF7C3AED), Modifier.weight(1f))
                            FactorMiniBar("Struct", rank.breakdown.structureFaultPts, 20, Color(0xFFDC2626), Modifier.weight(1f))
                            FactorMiniBar("Geochem", rank.breakdown.sampleGeochemPts, 20, Color(0xFF059669), Modifier.weight(1f))
                        }

                        Text(
                            text = rank.reasonSummary,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 14.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onLocateStation(rank.station) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Locate", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val dossier = buildString {
                                        append("TARGET DOSSIER: ${rank.station.stationCode}\n")
                                        append("Commodity Model: ${commodityMode.displayName}\n")
                                        append("Score: ${rank.score}/100 (${rank.tier.label})\n")
                                        append("Lithology: ${rank.primaryLithology} | Alteration: ${rank.primaryAlteration}\n")
                                        append("Factors -> Min:${rank.breakdown.mineralizationPts}/35, Alt:${rank.breakdown.alterationPts}/25, Struct:${rank.breakdown.structureFaultPts}/20, Geochem:${rank.breakdown.sampleGeochemPts}/20\n")
                                        append("Coords: ${rank.station.latitude}, ${rank.station.longitude} (Elev ${rank.station.elevation.toInt()}m)\n")
                                        append("Summary: ${rank.reasonSummary}")
                                    }
                                    clipboard.setText(AnnotatedString(dossier))
                                    Toast.makeText(context, "Copied dossier for ${rank.station.stationCode}", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Dossier", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = { onOpenStationDetail(rank.station) },
                                modifier = Modifier
                                    .weight(1.1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Station", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TierKpiCard(title: String, count: Int, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(count.toString(), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = accent)
            Text(title, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun FactorMiniBar(label: String, pts: Int, maxPts: Int, color: Color, modifier: Modifier = Modifier) {
    val frac = (pts.toFloat() / maxPts.toFloat()).coerceIn(0f, 1f)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$pts/$maxPts", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = color)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}

@Composable
private fun LithoAnalyticsTab(
    report: LithologyAnalyticsReport,
    onOpenSoilGrid: () -> Unit
) {
    val unitPalette = listOf(
        Color(0xFF0D47A1),
        Color(0xFFD97706),
        Color(0xFF059669),
        Color(0xFF7C3AED),
        Color(0xFFDC2626),
        Color(0xFF0F766E)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TierKpiCard("Stations", report.totalStations, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                TierKpiCard("Observations", report.totalObservations, Color(0xFF0284C7), Modifier.weight(1f))
                TierKpiCard("Struct Reads", report.structuralReadings, Color(0xFF7C3AED), Modifier.weight(1f))
                TierKpiCard("Samples", report.sampleCount, Color(0xFF059669), Modifier.weight(1f))
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Structural & Core Summary", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        val strikeTxt = report.dominantStructuralStrikeDeg?.let { "${it}° axial mean" } ?: "N/A"
                        val rqdTxt = report.avgRqdPercent?.let { "${String.format(Locale.US, "%.1f", it)}% RQD" } ?: "No core"
                        val recTxt = report.avgRecoveryPercent?.let { "${String.format(Locale.US, "%.1f", it)}% Rec" } ?: "-"
                        Text(
                            text = "Mean Strike: $strikeTxt • Core (${report.boreholeCount} BH): $rqdTxt / $recTxt",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            val totalSoil = report.soilPlanned + report.soilCollected + report.soilSentToLab + report.soilAssayed
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Soil Geochem Campaign", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = if (totalSoil == 0) "No soil grid points generated yet"
                            else "Total $totalSoil • Planned ${report.soilPlanned} • Collected ${report.soilCollected} • Lab ${report.soilSentToLab} • Assayed ${report.soilAssayed}",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onOpenSoilGrid,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Open Grid", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text(
                text = "Lithology Unit Breakdown",
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (report.lithologies.isEmpty()) {
            item {
                Text(
                    text = "Log lithology observations or borehole core intervals to view unit distribution and structural statistics.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Unit Proportion Composition",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            report.lithologies.forEachIndexed { idx, unit ->
                                val w = unit.percentage.coerceAtLeast(1.5f)
                                Box(
                                    modifier = Modifier
                                        .weight(w)
                                        .fillMaxHeight()
                                        .background(unitPalette[idx % unitPalette.size])
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            report.lithologies.take(6).forEachIndexed { idx, unit ->
                                val c = unitPalette[idx % unitPalette.size]
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                    )
                                    Text(
                                        text = "${unit.name} (${String.format(Locale.US, "%.0f", unit.percentage)}%)",
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
            items(report.lithologies.size) { index ->
                val unit = report.lithologies[index]
                val color = unitPalette[index % unitPalette.size]
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, color.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(unit.name, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp)
                            Text(
                                text = "${String.format(Locale.US, "%.1f", unit.percentage)}%",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp,
                                color = color
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((unit.percentage / 100f).coerceIn(0.03f, 1f))
                                    .fillMaxHeight()
                                    .background(color)
                            )
                        }
                        val dipStr = unit.avgDip?.let { "Avg Dip ${it.toInt()}°" } ?: "Dip —"
                        val strikeStr = unit.dominantStrikeDeg?.let { "Strike ${it}°" } ?: "Strike —"
                        val coreStr = if (unit.coreIntervalMeters > 0) " • Core ${String.format(Locale.US, "%.1f", unit.coreIntervalMeters)}m" else ""
                        val altStr = unit.topAlteration?.let { " • Top Alt: $it" } ?: ""
                        Text(
                            text = "${unit.observationCount} obs$coreStr • $strikeStr / $dipStr$altStr",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (report.alterations.isNotEmpty()) {
            item {
                Text(
                    text = "Hydrothermal Alteration Footprint",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    report.alterations.forEach { alt ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(alt.name, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                Text(
                                    text = "${alt.count} hits (${String.format(Locale.US, "%.0f", alt.percentage)}%) • ${alt.strongCount} strong",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ElevationProfileTab(
    activeProjectId: Int?,
    tracks: List<com.example.Track>,
    stations: List<Station>,
    observations: List<com.example.Observation>,
    currentReport: ElevationProfileReport?,
    onSelectReport: (ElevationProfileReport) -> Unit,
    onLocateStation: (Station) -> Unit
) {
    val projectTracks = remember(tracks, activeProjectId) {
        if (activeProjectId == null) tracks else tracks.filter { it.projectId == activeProjectId }
    }
    var stationAId by remember(stations) { mutableStateOf(stations.firstOrNull()?.id) }
    var stationBId by remember(stations) { mutableStateOf(stations.lastOrNull()?.id) }
    var showMenuA by remember { mutableStateOf(false) }
    var showMenuB by remember { mutableStateOf(false) }

    LaunchedEffect(activeProjectId, stations.size, projectTracks.size) {
        if (currentReport == null) {
            when {
                projectTracks.isNotEmpty() -> {
                    val tr = projectTracks.first()
                    onSelectReport(
                        ExplorationIntelligence.buildTrackElevationProfile(
                            trackName = tr.name,
                            trackPoints = parsePointsJson(tr.pointsJson),
                            stations = stations,
                            observations = observations
                        )
                    )
                }
                stations.size >= 2 -> {
                    val a = stations.first()
                    val b = stations.last()
                    onSelectReport(
                        ExplorationIntelligence.buildCorridorElevationProfile(
                            title = "${a.stationCode} → ${b.stationCode} Transect",
                            startLat = a.latitude,
                            startLon = a.longitude,
                            endLat = b.latitude,
                            endLon = b.longitude,
                            stations = stations,
                            observations = observations
                        )
                    )
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Track selector + Station-to-Station Transect builder
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Select GPS Track or Station Transect",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (projectTracks.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            projectTracks.forEach { tr ->
                                FilterChip(
                                    selected = currentReport?.title == tr.name,
                                    onClick = {
                                        onSelectReport(
                                            ExplorationIntelligence.buildTrackElevationProfile(
                                                trackName = tr.name,
                                                trackPoints = parsePointsJson(tr.pointsJson),
                                                stations = stations,
                                                observations = observations
                                            )
                                        )
                                    },
                                    label = { Text(tr.name, fontSize = 11.5.sp) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    if (stations.size >= 2) {
                        val stA = stations.firstOrNull { it.id == stationAId } ?: stations.first()
                        val stB = stations.firstOrNull { it.id == stationBId } ?: stations.last()
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { showMenuA = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("A: ${stA.stationCode}", fontSize = 11.5.sp, maxLines = 1)
                                }
                                DropdownMenu(expanded = showMenuA, onDismissRequest = { showMenuA = false }) {
                                    stations.forEach { s ->
                                        DropdownMenuItem(
                                            text = { Text(s.stationCode) },
                                            onClick = {
                                                stationAId = s.id
                                                showMenuA = false
                                            }
                                        )
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { showMenuB = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("A': ${stB.stationCode}", fontSize = 11.5.sp, maxLines = 1)
                                }
                                DropdownMenu(expanded = showMenuB, onDismissRequest = { showMenuB = false }) {
                                    stations.forEach { s ->
                                        DropdownMenuItem(
                                            text = { Text(s.stationCode) },
                                            onClick = {
                                                stationBId = s.id
                                                showMenuB = false
                                            }
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    onSelectReport(
                                        ExplorationIntelligence.buildCorridorElevationProfile(
                                            title = "${stA.stationCode} → ${stB.stationCode} Transect",
                                            startLat = stA.latitude,
                                            startLon = stA.longitude,
                                            endLat = stB.latitude,
                                            endLon = stB.longitude,
                                            stations = stations,
                                            observations = observations
                                        )
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Plot", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        val rep = currentReport
        if (rep != null && rep.nodes.size >= 2) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(rep.title, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                        Text(rep.subtitle, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        val lineColor = MaterialTheme.colorScheme.primary
                        val stationDotColor = Color(0xFFD97706)
                        val peakDotColor = Color(0xFF059669)
                        val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        val axisTextColorArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
                        val badgeTextColorArgb = MaterialTheme.colorScheme.onSurface.toArgb()
                        val badgeBgColorArgb = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f).toArgb()

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                .padding(6.dp)
                        ) {
                            val leftPad = 46.dp.toPx()
                            val rightPad = 14.dp.toPx()
                            val topPad = 24.dp.toPx()
                            val bottomPad = 22.dp.toPx()
                            val plotW = (size.width - leftPad - rightPad).coerceAtLeast(10f)
                            val plotH = (size.height - topPad - bottomPad).coerceAtLeast(10f)

                            val totalDist = rep.totalDistanceMeters.coerceAtLeast(1.0)
                            val minE = rep.minElevationM - 15.0
                            val maxE = (rep.maxElevationM + 15.0).coerceAtLeast(minE + 20.0)
                            val rangeE = maxE - minE

                            val axisPaint = android.graphics.Paint().apply {
                                color = axisTextColorArgb
                                textSize = 10.sp.toPx()
                                isAntiAlias = true
                            }
                            val labelPaint = android.graphics.Paint().apply {
                                color = badgeTextColorArgb
                                textSize = 9.5.sp.toPx()
                                isFakeBoldText = true
                                isAntiAlias = true
                                textAlign = android.graphics.Paint.Align.CENTER
                            }
                            val bgPaint = android.graphics.Paint().apply {
                                color = badgeBgColorArgb
                                style = android.graphics.Paint.Style.FILL
                                isAntiAlias = true
                            }

                            // Horizontal elevation gridlines + Y-axis tick labels
                            for (i in 0..4) {
                                val frac = i / 4f
                                val y = topPad + plotH * frac
                                drawLine(
                                    color = gridColor,
                                    start = Offset(leftPad, y),
                                    end = Offset(leftPad + plotW, y),
                                    strokeWidth = 1f
                                )
                                val elevVal = maxE - rangeE * frac
                                drawIntoCanvas { canvas ->
                                    axisPaint.textAlign = android.graphics.Paint.Align.RIGHT
                                    canvas.nativeCanvas.drawText(
                                        "${elevVal.toInt()}m",
                                        leftPad - 6.dp.toPx(),
                                        y + 3.5.dp.toPx(),
                                        axisPaint
                                    )
                                }
                            }

                            val strokePath = Path()
                            val fillPath = Path()
                            rep.nodes.forEachIndexed { idx, node ->
                                val x = leftPad + ((node.distanceMeters / totalDist).toFloat() * plotW).coerceIn(0f, plotW)
                                val normY = ((node.elevationMeters - minE) / rangeE).toFloat().coerceIn(0f, 1f)
                                val y = topPad + plotH * (1f - normY)
                                if (idx == 0) {
                                    strokePath.moveTo(x, y)
                                    fillPath.moveTo(x, topPad + plotH)
                                    fillPath.lineTo(x, y)
                                } else {
                                    strokePath.lineTo(x, y)
                                    fillPath.lineTo(x, y)
                                }
                            }
                            fillPath.lineTo(leftPad + plotW, topPad + plotH)
                            fillPath.close()

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(lineColor.copy(alpha = 0.35f), lineColor.copy(alpha = 0.03f)),
                                    startY = topPad,
                                    endY = topPad + plotH
                                )
                            )
                            drawPath(
                                path = strokePath,
                                color = lineColor,
                                style = Stroke(width = 4f, cap = StrokeCap.Round)
                            )

                            // Peak elevation callout
                            val peakNode = rep.nodes.maxByOrNull { it.elevationMeters }
                            if (peakNode != null) {
                                val px = leftPad + ((peakNode.distanceMeters / totalDist).toFloat() * plotW).coerceIn(0f, plotW)
                                val py = topPad + plotH * (1f - ((peakNode.elevationMeters - minE) / rangeE).toFloat().coerceIn(0f, 1f))
                                drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(px, py))
                                drawCircle(color = peakDotColor, radius = 4.dp.toPx(), center = Offset(px, py))
                                drawIntoCanvas { canvas ->
                                    val txt = "Peak ${peakNode.elevationMeters.toInt()}m"
                                    val clampedX = px.coerceIn(leftPad + 28.dp.toPx(), leftPad + plotW - 28.dp.toPx())
                                    canvas.nativeCanvas.drawText(txt, clampedX, (py - 8.dp.toPx()).coerceAtLeast(12.dp.toPx()), labelPaint)
                                }
                            }

                            // Projected outcrop stations + code labels
                            rep.projectedStations.forEachIndexed { sIdx, ps ->
                                val x = leftPad + ((ps.distanceAlongM / totalDist).toFloat() * plotW).coerceIn(0f, plotW)
                                val normY = ((ps.elevationMeters - minE) / rangeE).toFloat().coerceIn(0f, 1f)
                                val y = topPad + plotH * (1f - normY)
                                drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(x, y))
                                drawCircle(color = stationDotColor, radius = 4.dp.toPx(), center = Offset(x, y))
                                drawIntoCanvas { canvas ->
                                    val code = ps.station.stationCode
                                    val textW = labelPaint.measureText(code)
                                    val labelY = if (sIdx % 2 == 0) (y - 10.dp.toPx()).coerceAtLeast(14.dp.toPx()) else (y + 18.dp.toPx()).coerceAtMost(topPad + plotH - 4.dp.toPx())
                                    val clampedX = x.coerceIn(leftPad + textW / 2f + 4f, leftPad + plotW - textW / 2f - 4f)
                                    canvas.nativeCanvas.drawRoundRect(
                                        clampedX - textW / 2f - 4.dp.toPx(),
                                        labelY - 10.dp.toPx(),
                                        clampedX + textW / 2f + 4.dp.toPx(),
                                        labelY + 3.dp.toPx(),
                                        4.dp.toPx(),
                                        4.dp.toPx(),
                                        bgPaint
                                    )
                                    canvas.nativeCanvas.drawText(code, clampedX, labelY, labelPaint)
                                }
                            }

                            // X-axis distance markers
                            drawIntoCanvas { canvas ->
                                val distEndLabel = if (rep.totalDistanceMeters >= 1000.0) {
                                    String.format(Locale.US, "%.2f km", rep.totalDistanceMeters / 1000.0)
                                } else "${rep.totalDistanceMeters.toInt()} m"
                                val midLabel = if (rep.totalDistanceMeters >= 2000.0) {
                                    String.format(Locale.US, "%.1f km", rep.totalDistanceMeters / 2000.0)
                                } else "${(rep.totalDistanceMeters / 2.0).toInt()} m"
                                val baselineY = size.height - 4.dp.toPx()
                                axisPaint.textAlign = android.graphics.Paint.Align.LEFT
                                canvas.nativeCanvas.drawText("0 m", leftPad, baselineY, axisPaint)
                                axisPaint.textAlign = android.graphics.Paint.Align.CENTER
                                canvas.nativeCanvas.drawText(midLabel, leftPad + plotW / 2f, baselineY, axisPaint)
                                axisPaint.textAlign = android.graphics.Paint.Align.RIGHT
                                canvas.nativeCanvas.drawText(distEndLabel, leftPad + plotW, baselineY, axisPaint)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val distTxt = if (rep.totalDistanceMeters >= 1000.0) {
                                String.format(Locale.US, "%.2f km", rep.totalDistanceMeters / 1000.0)
                            } else "${rep.totalDistanceMeters.toInt()} m"
                            ElevStatPill("Length", distTxt, Modifier.weight(1f))
                            ElevStatPill("Elev Span", "${rep.minElevationM.toInt()}–${rep.maxElevationM.toInt()}m", Modifier.weight(1f))
                            ElevStatPill("+Gain/-Loss", "+${rep.elevationGainM.toInt()}/-${rep.elevationLossM.toInt()}m", Modifier.weight(1f))
                            ElevStatPill("Max Slope", "${rep.maxSlopePercent.toInt()}%", Modifier.weight(1f))
                        }
                    }
                }
            }

            if (rep.projectedStations.isNotEmpty()) {
                item {
                    Text(
                        text = "Projected Corridor Stations (${rep.projectedStations.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(rep.projectedStations, key = { it.station.id }) { ps ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${ps.station.stationCode} • ${ps.lithology}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                val att = if (ps.strike != null && ps.dip != null) " • Str/Dip ${ps.strike}/${ps.dip}" else ""
                                Text(
                                    text = "Chainage ${ps.distanceAlongM.toInt()} m • Elev ${ps.elevationMeters.toInt()} m • Offset ${ps.offsetPerpM.toInt()} m$att",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { onLocateStation(ps.station) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Locate", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Record a GPS Track or pick two stations above to plot a topographic elevation profile with projected outcrop lithologies.",
                        modifier = Modifier.padding(18.dp),
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ElevStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
