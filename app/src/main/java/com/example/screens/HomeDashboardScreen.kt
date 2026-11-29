package com.example

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// =========================================================================
// NEW PLATFORM TABS IMPLEMENTATION (HOME, BOREHOLE, ROCK MECHANICS, GIS MAP)
// =========================================================================

// SHARE EXPORT FILE HELPER
fun shareFileWithApps(context: Context, fileName: String, mimeType: String, content: String) {
    try {
        val cacheDir = context.cacheDir
        val file = File(cacheDir, fileName)
        file.writeText(content)
        val fileUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, fileUri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Recorded Route Information File"))
    } catch (e: Exception) {
        Toast.makeText(context, "Error sharing file: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

fun shareKmzFileWithApps(context: Context, fileName: String, kmlContent: String) {
    try {
        val cacheDir = context.cacheDir
        val kmzFile = File(cacheDir, fileName)
        ZipOutputStream(FileOutputStream(kmzFile)).use { zos ->
            val entry = ZipEntry("doc.kml")
            zos.putNextEntry(entry)
            zos.write(kmlContent.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        val fileUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", kmzFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.google-earth.kmz"
            putExtra(Intent.EXTRA_STREAM, fileUri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Recorded Route KMZ File"))
    } catch (e: Exception) {
        Toast.makeText(context, "Error sharing KMZ file: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

// -------------------------------------------------------------------------
// 1. HOME TAB: STATS OVERVIEW & GENERAL DASHBOARD
// -------------------------------------------------------------------------
@Composable
fun HomeDashboardContent(
    projectsCount: Int,
    stationsCount: Int,
    observationsCount: Int,
    samplesCount: Int,
    allObservations: List<Observation> = emptyList(),
    viewModel: GeologyViewModel,
    context: Context,
    onNavigateToTab: (MainTab) -> Unit
) {
    val scrollState = rememberScrollState()
    var isGuideExpanded by remember { mutableStateOf(false) }
    var activeStep by remember { mutableIntStateOf(1) }
    var homeSubTab by remember { mutableIntStateOf(0) } // 0: Guided Assistant, 1: Active Workspaces, 2: Reference & Links
    var showSampleTourDialog by remember { mutableStateOf(false) }
    val isFarsiMode by viewModel.isFarsiModeSetting.collectAsStateWithLifecycle()
    val projectList by viewModel.projects.collectAsStateWithLifecycle()
    val existingSampleProj = remember(projectList) { SampleProjectSeeder.findExistingSampleProject(projectList) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(scrollState)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Premium Technology & Geology Branding Header with New Logo
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Logo Container with shadow/border to blend with White style
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = "GeoField Pro Logo",
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Fit
                    )
                }

                // Title and tagline
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GeoField Pro",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = if (isFarsiMode) "سامانه تخصصی زمین‌شناسی و ژئوتکنیک" else "Advanced GIS & Geotechnical Logger",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )
                        Text(
                            text = if (isFarsiMode) "سنسورهای کالیبره و فیلتر هموارساز کالمن" else "Calibrated Sensors & GPS Kalman Smoothing",
                            fontSize = 8.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }

                // High-fidelity instant EN/FA Toggle Button
                Button(
                    onClick = {
                        viewModel.setFarsiMode(!isFarsiMode)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = "Change Language",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isFarsiMode) "English" else "فارسی",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Clean Modern Segmented Capsule Tab Bar to prevent cognitive overwhelm (Decluttering)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple(0, if (isFarsiMode) "دستیار گام‌به‌گام" else "Field Wizard", Icons.Default.Terrain),
                    Triple(1, if (isFarsiMode) "ماژول‌های فعال" else "Workspaces", Icons.Default.Assignment),
                    Triple(2, if (isFarsiMode) "منابع و راهنما" else "Knowledge", Icons.Default.Assessment)
                ).forEach { (idx, label, icon) ->
                    val isSelected = homeSubTab == idx
                    val bg = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                    val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(bg)
                            .clickable { homeSubTab = idx }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = contentColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = contentColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Animated Tab Content View
        when (homeSubTab) {
            0 -> {
                // TAB 0: Guided Assistant / Field Wizard
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Hero Card: Sample Project & Complete Feature Walkthrough
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                        ),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isFarsiMode) "پروژه نمونه آموزشی و معرفی کامل امکانات" else "Interactive Sample Project & Feature Guide",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (isFarsiMode) {
                                            "۶ ایستگاه سونگون، عکس اسکچ‌شده، استریونت، نیمرخ، گمانه RQD و مکانیک سنگ با توضیحات کامل"
                                        } else {
                                            "6 Sungun stations, outcrop sketch, stereonet, cross-section, borehole RQD & RMR guide"
                                        },
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 14.sp
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showSampleTourDialog = true },
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .heightIn(min = 48.dp)
                                        .testTag("open_sample_tour_home_btn"),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isFarsiMode) "تور و توضیحات کامل" else "Full Feature Tour",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.loadOrCreateSampleProject(context, forceReload = false) { res ->
                                            if (res != null) {
                                                viewModel.loadProject(res.projectId)
                                                viewModel.navigateTo(Screen.ProjectDashboard(res.projectId))
                                                onNavigateToTab(MainTab.GeologicalMapping)
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("open_sample_project_home_btn"),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (existingSampleProj != null) {
                                            if (isFarsiMode) "ورود به پروژه نمونه" else "Open Demo"
                                        } else {
                                            if (isFarsiMode) "بارگذاری نمونه" else "Load Demo"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Section Title: Stats (Field statistics summary parameters)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isFarsiMode) "خلاصه آمار صحرایی" else "Field Statistics Overview",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "GPS / RTK: ACTIVE",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    // High visibility, clean unified statistics panel
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple(if (isFarsiMode) "پروژه‌ها" else "Projects", projectsCount, Color(0xFF0D47A1)),
                            Triple(if (isFarsiMode) "ایستگاه‌ها" else "Stations", stationsCount, Color(0xFFB45309)),
                            Triple(if (isFarsiMode) "مشاهدات" else "Observations", observationsCount, Color(0xFF880E4F)),
                            Triple(if (isFarsiMode) "نمونه‌ها" else "Samples", samplesCount, Color(0xFF0277BD))
                        ).forEach { (label, count, color) ->
                            Card(
                                modifier = Modifier.weight(1f),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(1.dp, color.copy(alpha = 0.25f)),
                                shape = RoundedCornerShape(12.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .padding(vertical = 10.dp, horizontal = 4.dp)
                                        .fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = count.toString(),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = color
                                    )
                                    Text(
                                        text = label,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Section: Interactive Step-by-Step Guided Field Assistant Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.12f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            // Header
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isFarsiMode) "دستیار هوشمند صحرایی" else "Smart Field Assistant",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "${if (isFarsiMode) "گام" else "Step"} $activeStep/4",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Steps indicator row
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                for (i in 1..4) {
                                    val isCurrent = activeStep == i
                                    val isPassed = activeStep > i
                                    val circleColor = if (isCurrent) {
                                        MaterialTheme.colorScheme.primary
                                    } else if (isPassed) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }

                                    val textColor = if (isCurrent || isPassed) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(circleColor)
                                            .clickable { activeStep = i },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isPassed) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = textColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        } else {
                                            Text(
                                                text = i.toString(),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = textColor
                                            )
                                        }
                                    }

                                    if (i < 4) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(2.dp)
                                                .background(
                                                    if (activeStep > i) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                                    else MaterialTheme.colorScheme.outlineVariant
                                                )
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Current Step Content Card
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    val stepTitle = when (activeStep) {
                                        1 -> if (isFarsiMode) "۱. تعریف و انتخاب پروژه" else "1. Project Management"
                                        2 -> if (isFarsiMode) "۲. ثبت ایستگاه نقشه‌برداری" else "2. Create Survey Station"
                                        3 -> if (isFarsiMode) "۳. ثبت مشاهدات زمین‌شناسی" else "3. Log Geological Observations"
                                        else -> if (isFarsiMode) "۴. تحلیل داده‌ها و نقشه آفلاین" else "4. Analyze & Offline Mapping"
                                    }

                                    val stepDesc = when (activeStep) {
                                        1 -> if (isFarsiMode) 
                                            "هر کمپین صحرایی با ایجاد یک پروژه آغاز می‌شود. در این بخش می‌توانید سیستم مختصات UTM را تنظیم کرده و پروژه‌های قبلی خود را مدیریت کنید."
                                        else 
                                            "Every campaign begins with a project. Configure your coordination system (UTM/WGS84), keep track of survey metrics, and easily manage campaigns."
                                        2 -> if (isFarsiMode)
                                            "پس از تعریف پروژه، به صحرا رفته و مکان دقیق ایستگاه‌های برداشت خود را از طریق GPS متصل یا وارد کردن مختصات ثبت نمایید."
                                        else
                                            "Once inside an active campaign, register observation stations using high-precision Fused GPS/RTK or enter local UTM grid positions."
                                        3 -> if (isFarsiMode)
                                            "در این گام می‌توانید انواع ساختارهای زمین‌شناسی (مانند شیب و امتداد لایه‌بندی، درزه‌ها، گسل‌ها) و نمونه سنگ‌ها را با ثبت جزئیات یادداشت کنید."
                                        else
                                            "At any active station, collect fracture/joint structural parameters, classify lithology/mineralization, and capture geotechnical notes with photos."
                                        else -> if (isFarsiMode)
                                            "بر روی نقشه آفلاین ایستگاه‌های خود را بررسی کرده، از استریونت برای پایداری شیب سنگ استفاده نمایید یا گزارش‌های RMR و Q-system تهیه کنید."
                                        else
                                            "Track survey coordinates on an interactive offline mbtiles map, calculate structural stereonet patterns, or compute rock Barton-Q and RMR ratings."
                                    }

                                    val actionText = when (activeStep) {
                                        1 -> if (isFarsiMode) "رفتن به مدیریت پروژه‌ها" else "Go to Project Manager"
                                        2 -> if (isFarsiMode) "ایجاد یا انتخاب ایستگاه" else "Go to Station Logs"
                                        3 -> if (isFarsiMode) "ثبت مشاهده در ایستگاه فعال" else "Go to Observation Logging"
                                        else -> if (isFarsiMode) "باز کردن نقشه و ابزارها" else "Go to Maps & Tools"
                                    }

                                    val stepIcon = when (activeStep) {
                                        1 -> Icons.Default.Folder
                                        2 -> Icons.Default.MyLocation
                                        3 -> Icons.Default.Terrain
                                        else -> Icons.Default.Map
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = stepIcon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = stepTitle,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = stepDesc,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 16.sp
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // Action button inside the guide step
                                    Button(
                                        onClick = {
                                            when (activeStep) {
                                                1 -> {
                                                    viewModel.navigateTo(Screen.ProjectList)
                                                    onNavigateToTab(MainTab.GeologicalMapping)
                                                }
                                                2 -> {
                                                    val activeProjId = viewModel.activeProject.value?.id
                                                    if (activeProjId != null) {
                                                        viewModel.navigateTo(Screen.ProjectDashboard(activeProjId))
                                                    } else {
                                                        viewModel.navigateTo(Screen.ProjectList)
                                                    }
                                                    onNavigateToTab(MainTab.GeologicalMapping)
                                                }
                                                3 -> {
                                                    val activeStatId = viewModel.activeStation.value?.id
                                                    if (activeStatId != null) {
                                                        viewModel.navigateTo(Screen.StationDetail(activeStatId))
                                                    } else {
                                                        val activeProjId = viewModel.activeProject.value?.id
                                                        if (activeProjId != null) {
                                                            viewModel.navigateTo(Screen.ProjectDashboard(activeProjId))
                                                        } else {
                                                            viewModel.navigateTo(Screen.ProjectList)
                                                        }
                                                    }
                                                    onNavigateToTab(MainTab.GeologicalMapping)
                                                }
                                                4 -> {
                                                    onNavigateToTab(MainTab.Map)
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().height(36.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(text = actionText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                // TAB 1: Workspaces Grid & Recent Journal Timeline
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Section Title: Workspaces
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isFarsiMode) "کارپوشه‌های تخصصی" else "Active Workspaces",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Hero Card: User Map Import & Calibration Center
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.requestOpenUserMapCenter()
                                onNavigateToTab(MainTab.Map)
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                        ),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudUpload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isFarsiMode) "مرکز ورود نقشه‌های اختصاصی کاربر" else "User Map Import & Calibration",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isFarsiMode) "ایمپورت MBTiles آفلاین، تصاویر کالیبره زمین‌شناسی با UTM، لایه‌های KML/GPX" else "Import offline MBTiles, UTM-calibrated geological scans & KML/GPX",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 14.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Dynamic localized active workspace shortcuts
                    val workspaces = listOf(
                        Triple(
                            if (isFarsiMode) "مدیریت پروژه‌ها" else "Project Manager",
                            if (isFarsiMode) "لیست کمپین‌های صحرایی" else "Projects List",
                            Icons.Default.Folder
                        ) to MainTab.GeologicalMapping,
                        Triple(
                            if (isFarsiMode) "نقشه‌برداری صحرایی" else "Field Mapping",
                            if (isFarsiMode) "ثبت ساختارهای زمین‌شناسی" else "Geological Observations",
                            Icons.Default.Terrain
                        ) to MainTab.GeologicalMapping,
                        Triple(
                            if (isFarsiMode) "لاگ حفاری و گمانه" else "Borehole Core Logging",
                            if (isFarsiMode) "ثبت نمونه مغزه‌های حفاری" else "Core Runs Log",
                            Icons.Default.Layers
                        ) to MainTab.BoreholeLogging,
                        Triple(
                            if (isFarsiMode) "مکانیک سنگ و RMR" else "Rock Mechanics & RMR",
                            if (isFarsiMode) "ارزیابی ژئوتکنیکی توده سنگ" else "Geotech Rate assessment",
                            Icons.Default.Assessment
                        ) to MainTab.RockMechanics,
                        Triple(
                            if (isFarsiMode) "نقشه آفلاین وب" else "Interactive Web Map",
                            if (isFarsiMode) "سیستم اطلاعات جغرافیایی GIS" else "Spatial GPS GIS Map",
                            Icons.Default.Map
                        ) to MainTab.Map,
                        Triple(
                            if (isFarsiMode) "ابزارهای صحرایی" else "Geotech Field Tools",
                            if (isFarsiMode) "کانی‌شناسی و مبدل‌های تخصصی" else "Mineralogy, Rocks, Converters",
                            Icons.Default.Build
                        ) to MainTab.Tools
                    )

                    // Grid Item Rows
                    for (rowIdx in 0..2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val items = listOf(workspaces[rowIdx * 2], workspaces[rowIdx * 2 + 1])
                            items.forEach { (meta, targetTab) ->
                                val (title, sub, icon) = meta
                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onNavigateToTab(targetTab) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = title,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = sub,
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            lineHeight = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Recent Field Journal Timeline
                    RecentObservationsTimeline(allObservations, onNavigateToTab)
                }
            }
            else -> {
                // TAB 2: Knowledge Base & Reference & Links
                var isLithologyExpanded by remember { mutableStateOf(false) }
                var isQSystemExpanded by remember { mutableStateOf(false) }
                var isSymbolsExpanded by remember { mutableStateOf(false) }

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // 1. Expandable Guidelines Accordion Panel
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.animateContentSize()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isGuideExpanded = !isGuideExpanded }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Assessment,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isFarsiMode) "راهنمای کاربری نرم‌افزار" else "Software User Operations Guide",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(
                                    imageVector = if (isGuideExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (isGuideExpanded) {
                                Column(
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                                    GuideBullet(
                                        number = "1",
                                        title = if (isFarsiMode) "نقشه‌برداری زمین‌شناسی صحرایی" else "Geological Field Mapping",
                                        desc = if (isFarsiMode) 
                                            "آغاز کمپین نقشه‌برداری، ثبت مختصات موقعیت، توصیف مشخصات لیتولوژی، زون آلتراسیون و امتداد/شیب ساختار زمین‌شناسی."
                                        else 
                                            "Initialize mapping campaigns, record coordinates, describe primary lithology attributes (Texture, Mineralogy), alterations index, and structure strike/dip angles."
                                    )
                                    GuideBullet(
                                        number = "2",
                                        title = if (isFarsiMode) "لاگر پیشرفته مغزه حفاری" else "Drilling Borehole Core Logger",
                                        desc = if (isFarsiMode)
                                            "ثبت پیوسته عملیات گمانه‌زنی و لاگ مغزه. ثبت فواصل ابتدا/انتها و مقدار بازیابی مغزه برای محاسبه در لحظه RQD و نرخ بازیابی."
                                        else
                                            "Maintain continuous core runs and daily drilling metrics. Input From/To core run intervals and total core recovered to compute recovery and Rock Quality Designation (RQD) instantly."
                                    )
                                    GuideBullet(
                                        number = "3",
                                        title = if (isFarsiMode) "مکانیک سنگ ژئوتکنیکی" else "Rock Geotechnical Mechanics",
                                        desc = if (isFarsiMode)
                                            "ارزیابی توده سنگ با استفاده از شاخص تجربی RMR دوسویه. طبقه‌بندی مقاومت فشاری سنگ، فاصله درزه‌ها، آب زیرزمینی و جهت‌گیری گمانه‌ها."
                                        else
                                            "Assess rock masses using the Bieniawski RMR Index. Grade UCS, RQD, joint apertures, roughness, ground water inflows, and tunnels lineation orientations"
                                    )
                                }
                            }
                        }
                    }

                    // 2. Expandable Lithology Quick Identifier Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.animateContentSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isLithologyExpanded = !isLithologyExpanded }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Category,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isFarsiMode) "راهنمای سریع رده‌بندی سنگ‌ها (لیتولوژی)" else "Quick Lithology Classification Reference",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(
                                    imageVector = if (isLithologyExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (isLithologyExpanded) {
                                Column(
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                                    Text(
                                        text = if (isFarsiMode) "رده‌بندی صحرایی بر اساس بافت و خاستگاه سنگ:" else "Field Identification based on Origin and Texture:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    
                                    // Lithology Types Table
                                    listOf(
                                        Triple(
                                            if (isFarsiMode) "آذرین (Igneous)" else "Igneous Rocks",
                                            if (isFarsiMode) "بافت بلورین (درشت/ریز بلور)، دانه دانه. اسیدی تا بازی." else "Crystalline texture (coarse/fine). Silicic to mafic range.",
                                            if (isFarsiMode) "گرانیت، بازالت، دیوریت، آندزیت" else "Granite, Basalt, Diorite, Andesite"
                                        ),
                                        Triple(
                                            if (isFarsiMode) "رسوبی (Sedimentary)" else "Sedimentary Rocks",
                                            if (isFarsiMode) "لایه لایه، بافت آواری یا شیمیایی/آلی، حاوی فسیل." else "Layered clastic/chemical/organic, fossiliferous matrices.",
                                            if (isFarsiMode) "سنگ آهک، ماسه سنگ، کنگلومرا، شیل" else "Limestone, Sandstone, Conglomerate, Shale"
                                        ),
                                        Triple(
                                            if (isFarsiMode) "دگرگونی (Metamorphic)" else "Metamorphic Rocks",
                                            if (isFarsiMode) "دارای ساختار فولیاسیون، تورق، نواربندی موازی دانه ها." else "Foliated, schistose, or banded alignment of minerals.",
                                            if (isFarsiMode) "شیست، گنیس، مرمر، کوارتزیت" else "Schist, Gneiss, Marble, Quartzite"
                                        )
                                    ).forEach { (rockClass, textures, examples) ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                                .padding(10.dp)
                                        ) {
                                            Text(rockClass, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
                                            Spacer(Modifier.height(2.dp))
                                            Text(textures, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "${if (isFarsiMode) "نمونه‌ها: " else "Examples: "} $examples",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Expandable Barton Q-System Guide Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.animateContentSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isQSystemExpanded = !isQSystemExpanded }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Calculate,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isFarsiMode) "راهنمای فرمول شاخص کیفی Barton Q" else "Barton Q-System Rating Reference",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(
                                    imageVector = if (isQSystemExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (isQSystemExpanded) {
                                Column(
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                                    
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                            .padding(12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Q = (RQD / Jn) × (Jr / Ja) × (Jw / SRF)",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }

                                    listOf(
                                        Triple(
                                            "RQD / Jn",
                                            if (isFarsiMode) "اندازه بلوک‌های سنگ (RQD: شاخص کیفیت، Jn: عدد درزه‌داری)" else "Block size index (RQD: Rock Quality, Jn: Joint sets)",
                                            if (isFarsiMode) "Jn از 0.5 (سنگ بدون درزه) تا 20 (سنگ خرد شده)" else "Jn ranges from 0.5 (massive) to 20 (crushed rock)"
                                        ),
                                        Triple(
                                            "Jr / Ja",
                                            if (isFarsiMode) "مقاومت برشی درزه‌ها (Jr: زبری درزه، Ja: هوازدگی/پرشدگی)" else "Joint shear strength (Jr: Roughness, Ja: Alteration/Infill)",
                                            if (isFarsiMode) "سطح زبر ناهموار با پرشدگی کلسیتی مقاومت بهتری دارد." else "Rough, undulating surfaces with hard mineral infills are optimal."
                                        ),
                                        Triple(
                                            "Jw / SRF",
                                            if (isFarsiMode) "فشار فعال آب و تنش مؤثره (Jw: کاهش آب، SRF: کاهش تنش)" else "Active stress / flow (Jw: Water reduction, SRF: Stress reduction)",
                                            if (isFarsiMode) "Jw از 1.0 (خشک) تا 0.1 (جریان پرفشار آب گسل)" else "Jw ranges from 1.0 (dry) to 0.1 (high pressure flow)"
                                        )
                                    ).forEach { (term, formulaDesc, valueGuide) ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                                .padding(8.dp)
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .background(MaterialTheme.colorScheme.secondary, RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(term, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondary, fontFamily = FontFamily.Monospace)
                                                }
                                                Text(formulaDesc, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(valueGuide, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Expandable Geological Structural Symbols Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.animateContentSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isSymbolsExpanded = !isSymbolsExpanded }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Map,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isFarsiMode) "علائم اختصاری نقشه‌برداری زمین‌شناسی" else "Structural Mapping Symbols",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(
                                    imageVector = if (isSymbolsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (isSymbolsExpanded) {
                                Column(
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                                    
                                    listOf(
                                        Triple("LITH", if (isFarsiMode) "لیتولوژی / واحد سنگ‌شناسی اصلی" else "Primary lithology geological rock formation unit", Color(0xFF1E88E5)),
                                        Triple("ALT", if (isFarsiMode) "زون دگرسانی / آلتراسیون معدنی" else "Mineral alteration zone index mapping", Color(0xFFE57373)),
                                        Triple("FLT", if (isFarsiMode) "گسل‌ها / پهنه‌های برشی ساختاری" else "Fault structures and shear deformation zone boundaries", Color(0xFFD32F2F)),
                                        Triple("STR", if (isFarsiMode) "لایه‌بندی و شیب ساختاری (Bedding)" else "Bedding planes strike and dip measurement", Color(0xFF388E3C)),
                                        Triple("SMP", if (isFarsiMode) "نقطه نمونه‌برداری صحرایی" else "Field rock chip / grab core sampling location", Color(0xFFF57C00))
                                    ).forEach { (code, desc, color) ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                                .padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp, 24.dp)
                                                    .background(color.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                                    .border(1.dp, color, RoundedCornerShape(4.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(code, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color, fontFamily = FontFamily.Monospace)
                                            }
                                            Text(desc, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    Text(
                        text = if (isFarsiMode) 
                            "GeoField Pro یک ابزار ماژولار و بسیار دقیق برای برداشت اطلاعات آفلاین زمین‌شناسی صحرایی و مهندسی است که جهت استفاده زمین‌شناسان، مهندسین معدن و کارشناسان اکتشاف توسعه یافته است."
                        else 
                            "GeoField Pro is a modular, high-precision offline GIS logging and geotech analyzer tool engineered for field geologists, mining engineers, and exploration geophysicists.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                    )

                    val uriHandler = LocalUriHandler.current
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssistChip(
                            onClick = { uriHandler.openUri("https://github.com/farzadf7/geofield-pro") },
                            label = { Text("GitHub Repo", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                            leadingIcon = { Icon(Icons.Default.Code, contentDescription = "GitHub", modifier = Modifier.size(12.dp)) },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        )
                        AssistChip(
                            onClick = { uriHandler.openUri("https://t.me/geofield_pro") },
                            label = { Text("Telegram Support", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                            leadingIcon = { Icon(Icons.Default.Send, contentDescription = "Telegram", modifier = Modifier.size(12.dp)) },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        )
                    }
                }
            }
        }
    }

    if (showSampleTourDialog) {
        com.example.screens.SampleProjectTourDialog(
            viewModel = viewModel,
            context = context,
            isFarsiMode = isFarsiMode,
            onNavigateToTab = onNavigateToTab,
            onDismiss = { showSampleTourDialog = false }
        )
    }
}

@Composable
fun StatCard(
    title: String,
    count: String,
    unit: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(text = title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = count, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(text = unit, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun GuideBullet(number: String, title: String, desc: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(text = number, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(text = desc, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 15.sp)
        }
    }
}
