package com.example.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.*

private data class FeatureTourItem(
    val id: String,
    val badge: String,
    val titleFa: String,
    val titleEn: String,
    val summaryFa: String,
    val summaryEn: String,
    val detailsFa: List<String>,
    val detailsEn: List<String>,
    val actionLabelFa: String,
    val actionLabelEn: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun SampleProjectTourDialog(
    viewModel: GeologyViewModel,
    context: Context,
    isFarsiMode: Boolean,
    onNavigateToTab: (MainTab) -> Unit,
    onDismiss: () -> Unit
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val sampleProject = remember(projects) { SampleProjectSeeder.findExistingSampleProject(projects) }
    var isSeeding by remember { mutableStateOf(false) }
    var expandedCardId by remember { mutableStateOf<String?>("overview") }

    val features = remember {
        listOf(
            FeatureTourItem(
                id = "overview",
                badge = "01",
                titleFa = "پروژه، ایستگاه‌ها و فرهنگ لغت کنترل‌شده (Picklists)",
                titleEn = "Project Structure, Stations & Controlled Picklists",
                summaryFa = "مدیریت متمرکز ایستگاه‌های برداشت با تبدیل خودکار مختصات GPS به UTM و استانداردسازی نام سنگ‌ها.",
                summaryEn = "Centralized field stations with auto UTM conversion and standardized lithology/alteration vocabularies.",
                detailsFa = listOf(
                    "در پروژه نمونه ۶ ایستگاه (SG-01 تا SG-06) با مختصات دقیق UTM زون 38N ثبت شده است.",
                    "فرهنگ لغت کنترل‌شده پروژه از ورود اسامی متناقض (مثلاً Granite و گرانیت) توسط اعضای تیم جلوگیری می‌کند و کد رنگی هر واحد را ثابت نگه می‌دارد.",
                    "حالت ثبت سریع صحرایی با دکمه‌های درشت (Glove Mode) و پیش‌فرض هوشمند بر اساس آخرین ایستگاه برای سرعت بیشتر زیر نور خورشید طراحی شده است."
                ),
                detailsEn = listOf(
                    "Includes 6 stations (SG-01 to SG-06) with exact UTM Zone 38N coordinates across a 1.4 km porphyry corridor.",
                    "Controlled Picklists enforce standardized lithology, formation, alteration, and mineralization codes across the team.",
                    "Includes Glove Field Mode and smart defaults from your previous station for rapid one-handed logging."
                ),
                actionLabelFa = "باز کردن داشبورد پروژه نمونه",
                actionLabelEn = "Open Sample Project Dashboard",
                icon = Icons.Default.FolderSpecial,
                accent = Color(0xFF0D47A1)
            ),
            FeatureTourItem(
                id = "annotator",
                badge = "02",
                titleFa = "ثبت مشاهدات، نمونه‌ها و اسکچ مستقیم روی عکس رخنمون",
                titleEn = "Observations, Samples & Outcrop Photo Sketch Editor",
                summaryFa = "ثبت لایه‌بندی، گسل، درزه، دگرسانی، نمونه سنگی و کشیدن خط گسل یا مقیاس روی عکس صحرایی.",
                summaryEn = "Log bedding, faults, veins, samples, and annotate structural lines directly on outcrop photos.",
                detailsFa = listOf(
                    "در ایستگاه‌های SG-01 و SG-02 عکس‌های رخنمون با خطوط گسل، لایه‌بندی (S0) و خط‌کش مقیاس ذخیره شده‌اند.",
                    "با لمس تصویر در صفحه جزئیات ایستگاه می‌توانید ویرایشگر اسکچ را باز کرده، با انگشت خط لایه‌بندی، گسل یا برچسب بکشید و آزیموت دوربین را ذخیره کنید.",
                    "نمونه‌های دستی و شیاری (SG-01-HS و SG-05-CH) همراه با وزن، شماره سینی/کیسه و وضعیت آزمایشگاه متصل هستند."
                ),
                detailsEn = listOf(
                    "Stations SG-01 and SG-02 contain annotated outcrop photos showing fault traces, S0 bedding, and scale bars.",
                    "Tap any outcrop photo to open the built-in sketch editor, draw fault/bedding vectors, and save camera azimuth.",
                    "Physical samples (SG-01-HS, SG-05-CH) track weight, storage tray/bag, and laboratory assay status."
                ),
                actionLabelFa = "مشاهده ایستگاه SG-02 و عکس اسکچ‌شده",
                actionLabelEn = "Open Station SG-02 & Photo Sketch",
                icon = Icons.Default.Draw,
                accent = Color(0xFFB45309)
            ),
            FeatureTourItem(
                id = "gis_map",
                badge = "03",
                titleFa = "نقشه آفلاین GIS، مرزهای زمین‌شناسی و مسیرهای پیمایش",
                titleEn = "Interactive Offline GIS Map, Contacts & Tracks",
                summaryFa = "نمایش سمبل‌های شیب و امتداد، خطوط گسل و تماس سازندی، شبکه UTM و کش آفلاین نقشه‌های ماهواره‌ای.",
                summaryEn = "Strike/dip symbols, fault/formation contacts, UTM grid, GPS traverse tracks, and offline tile caching.",
                detailsFa = listOf(
                    "در پروژه نمونه ۲ مرز ساختاری (گسل اصلی سونگون و تماس اسکارن) و یک مسیر پیمایش ۱۶۸۰ متری روی نقشه ترسیم شده است.",
                    "پشتیبانی از موتور نقشه آنلاین و آفلاین (MBTiles، تصاویر ژئورفرنس‌شده با UTM، لایه‌های KML/GeoJSON و دانلود محدوده با منابع SAS.Planet).",
                    "قفل هدف (Crosshair) مختصات را هم‌زمان در ۵ فرمت UTM، WGS84، DMS، DDM و MGRS به همراه ارتفاع‌سنج نمایش می‌دهد."
                ),
                detailsEn = listOf(
                    "Displays 2 geological contacts (Main Shear Fault & Porphyry-Skarn Contact) plus a 1,680 m GPS traverse track.",
                    "Supports offline MBTiles, UTM-calibrated geological map scans, KML/GeoJSON/GPX overlays, and SAS.Planet area caching.",
                    "Crosshair inspector displays live coordinates in UTM, WGS84, DMS, DDM, and MGRS alongside resolved elevation."
                ),
                actionLabelFa = "نمایش ایستگاه‌ها و مرزها روی نقشه",
                actionLabelEn = "Show Sample Project on Map",
                icon = Icons.Default.Map,
                accent = Color(0xFF0277BD)
            ),
            FeatureTourItem(
                id = "stereonet",
                badge = "04",
                titleFa = "استریونت ۲بعدی و تحلیل پایداری در صحرا",
                titleEn = "2D Structural Stereonet & Kinematic Hazard Check",
                summaryFa = "ترسیم خودکار دایره‌های عظیمه، قطب صفحات، خطوط هم‌چگالی (Contours) و کنترل خطای قانون دست راست (RHR).",
                summaryEn = "Instant equal-area/equal-angle projection of bedding, faults, and joints directly from field stations.",
                detailsFa = listOf(
                    "دوقطبی بودن یال غربی (SG-03: 155/42 SW) و یال شرقی (SG-04: 330/38 NE) به همراه گسل و ۳ دسته درزه (J1, J2, J3) در پروژه نمونه آماده است.",
                    "با بررسی فوری استریونت در صحرا می‌توانید جهت یال‌های چین، گوه ناپایدار شیب و خطای احتمالی قانون دست راست را همان لحظه تشخیص دهید.",
                    "امکان فیلتر مستقیم از روی نقشه و ارسال تنها ایستگاه‌های منتخب به استریونت بدون ورود مجدد وجود دارد."
                ),
                detailsEn = listOf(
                    "Ready with West/East fold limbs (SG-03 & SG-04), reverse fault, and 3 joint sets (J1, J2, J3).",
                    "Spot Right-Hand Rule (RHR) errors, fold axis geometry, and planar/wedge slope failure hazards right in the field.",
                    "Send filtered map stations directly to Stereonet with one tap—no manual re-entry needed."
                ),
                actionLabelFa = "باز کردن استریونت پروژه نمونه",
                actionLabelEn = "Plot Sample Data in Stereonet",
                icon = Icons.Default.DonutLarge,
                accent = Color(0xFF6A1B9A)
            ),
            FeatureTourItem(
                id = "cross_section",
                badge = "05",
                titleFa = "رسم خودکار نیمرخ زمین‌شناسی (Cross-Section)",
                titleEn = "Automated Geological Cross-Section Profile",
                summaryFa = "تبدیل شیب ظاهری، موقعیت ایستگاه‌ها و گسل‌های خط برش به مقطع عرضی شماتیک.",
                summaryEn = "Project station dips, topographic relief, and faults onto a live cross-section slice.",
                detailsFa = listOf(
                    "کافی است روی نقشه خط برش بکشید یا مستقیم وارد ماژول نیمرخ شوید تا شیب لایه‌های یال غربی و شرقی چین روی مقطع نمایش داده شود.",
                    "محاسبه خودکار شیب ظاهری (Apparent Dip) بر اساس زاویه بین امتداد لایه و آزیموت خط نیمرخ انجام می‌شود."
                ),
                detailsEn = listOf(
                    "Draw any section line on the map or open the module directly to project fold limbs and fault planes.",
                    "Automatically computes apparent dip from true dip and section azimuth."
                ),
                actionLabelFa = "رسم نیمرخ عرضی روی چین نمونه",
                actionLabelEn = "Launch Sample Fold Cross-Section",
                icon = Icons.Default.Terrain,
                accent = Color(0xFF880E4F)
            ),
            FeatureTourItem(
                id = "borehole",
                badge = "06",
                titleFa = "لاگ حفاری گمانه، گزارش شیفت و محاسبه RQD",
                titleEn = "Borehole Drilling Logger & Core Run RQD",
                summaryFa = "مدیریت مشخصات گمانه، گزارش روزانه دستگاه حفاری و نمودار بازیابی مغزه و RQD بر حسب عمق.",
                summaryEn = "Manage drillhole collars, daily shift logs, core recovery, RQD%, lithology, and UCS vs depth.",
                detailsFa = listOf(
                    "گمانه BH-SG-01 (آزیموت ۱۳۵°، شیب -۶۵°، عمق طراحی ۱۲۰ متر) با ۲ گزارش شیفت و ۴ ران مغزه (۰ تا ۴۸ متر) ثبت شده است.",
                    "ران شماره ۳ در زون پتاسیک دارای RQD=86% و ران شماره ۴ در پهنه خردشده گسلی دارای RQD=38% است تا تغییرات کیفی مغزه را به‌صورت گرافیکی ببینید."
                ),
                detailsEn = listOf(
                    "Includes drillhole BH-SG-01 (Az 135°, Dip -65°, 120m planned) with 2 shift reports and 4 core runs (0–48 m).",
                    "Run #3 shows 86% RQD in potassic porphyry, contrasting with 38% RQD in the fault gouge zone (Run #4)."
                ),
                actionLabelFa = "باز کردن لاگ گمانه BH-SG-01",
                actionLabelEn = "Open Drillhole BH-SG-01",
                icon = Icons.Default.Layers,
                accent = Color(0xFF0D47A1)
            ),
            FeatureTourItem(
                id = "rock_mechanics",
                badge = "07",
                titleFa = "مکانیک سنگ مهندسی و برآورد پایداری توده سنگ",
                titleEn = "Rock Mechanics Suite (RMR, Q, Hoek-Brown, MRMR)",
                summaryFa = "محاسبه دقیق شاخص‌های RMR بینیاوسکی، Barton Q، معیار هوک-براون، MRMR، RMi و تبدیل عدد چکش اشمیت.",
                summaryEn = "Full geotechnical calculations for RMR, Barton Q-System, Hoek-Brown, MRMR, RMi, and Schmidt Hammer.",
                detailsFa = listOf(
                    "در پروژه نمونه ۲ ارزیابی ذخیره‌شده قرار دارد: ارزیابی RMR پورتال تونل (امتیاز ۶۴ - سنگ خوب کلاس II) و ارزیابی Hoek-Brown دیواره شرقی پیت (GSI=58).",
                    "خروجی شامل کلاس توده سنگ، پیشنهاد سیستم نگهداری (راک‌بولت/شاتکریت) و پارامترهای مقاومتی mb و s است."
                ),
                detailsEn = listOf(
                    "Pre-loaded with 2 saved evaluations: Adit Portal RMR (Score 64, Class II) and East Pit Hoek-Brown (GSI=58).",
                    "Computes rock mass class, support pressure, bolt spacing recommendations, and Hoek-Brown strength parameters."
                ),
                actionLabelFa = "مشاهده ارزیابی‌های مکانیک سنگ",
                actionLabelEn = "Open Rock Mechanics Suite",
                icon = Icons.Default.Assessment,
                accent = Color(0xFF9A3412)
            ),
            FeatureTourItem(
                id = "tools_export",
                badge = "08",
                titleFa = "ابزارهای صحرایی و خروجی یکپارچه GIS به دفتر (ZIP/Excel)",
                titleEn = "Field Compass, Mineral Keys & Field-to-Office ZIP Export",
                summaryFa = "قطب‌نمای زمین‌شناسی برانتون، کلید شناسایی کانی‌ها و خروجی بسته‌بندی‌شده آماده باز شدن در QGIS و ArcGIS.",
                summaryEn = "Brunton digital compass, mineral/rock ID keys, and one-tap ZIP package (GeoJSON+KML+CSV+Photos).",
                detailsFa = listOf(
                    "بسته خروجی ZIP تمام فایل‌های GeoJSON، KML، جداول رابطه‌دار CSV (ایستگاه‌ها، مشاهدات، نمونه‌ها، گمانه‌ها، پیک‌لیست) و پوشه عکس‌های نام‌گذاری‌شده را یک‌جا تولید می‌کند.",
                    "ابزارهای صحرایی شامل قطب‌نمای سه‌محوره کالیبره‌شده، راهنمای سریع تشخیص کانی‌ها و سنگ‌ها، مبدل UTM و محاسبه‌گر اقتصاد معدن است."
                ),
                detailsEn = listOf(
                    "One-click ZIP package bundles GeoJSON, KML, relational CSV tables, and station-linked outcrop photos for QGIS/ArcGIS.",
                    "Includes digital Brunton compass/clinometer, quick mineral & rock identification keys, UTM converter, and mining economics."
                ),
                actionLabelFa = "تولید خروجی ZIP پروژه نمونه",
                actionLabelEn = "Export Sample GIS ZIP Package",
                icon = Icons.Default.Archive,
                accent = Color(0xFF0A2E6E)
            )
        )
    }

    fun ensureLoadedAndRun(forceReload: Boolean = false, onReady: (SampleSeedResult?) -> Unit) {
        if (isSeeding) return
        isSeeding = true
        viewModel.loadOrCreateSampleProject(context, forceReload = forceReload) { result ->
            isSeeding = false
            onReady(result)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 18.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = if (isFarsiMode) "پروژه نمونه و راهنمای جامع امکانات" else "Sample Project & Complete Feature Guide",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = if (isFarsiMode) "مس پورفیری سونگون • ۶ ایستگاه، گمانه، RMR و استریونت" else "Sungun Porphyry Demo • 6 Stations, Core Log, RMR & Stereonet",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("close_sample_tour_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Status + Load/Reload Banner
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (sampleProject != null) Icons.Default.CheckCircle else Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (sampleProject != null) {
                                        if (isFarsiMode) "پروژه نمونه در پایگاه‌داده آماده است؛ هر بخش زیر را لمس کنید تا مستقیم تست شود:"
                                        else "Sample project is active in your database. Tap any module below to test it live:"
                                    } else {
                                        if (isFarsiMode) "پروژه نمونه هنوز بارگذاری نشده؛ با یک لمس تمام داده‌های آموزشی را اضافه کنید:"
                                        else "Sample project is not loaded yet. Tap below to seed the full interactive demo:"
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 16.sp
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        ensureLoadedAndRun(forceReload = sampleProject == null) { res ->
                                            if (res != null) {
                                                Toast.makeText(
                                                    context,
                                                    if (isFarsiMode) "پروژه نمونه فعال شد!" else "Sample project ready!",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    },
                                    enabled = !isSeeding,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("load_sample_project_tour_btn"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    if (isSeeding) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(Modifier.width(8.dp))
                                    } else {
                                        Icon(
                                            imageVector = if (sampleProject != null) Icons.Default.PlayArrow else Icons.Default.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = if (sampleProject != null) {
                                            if (isFarsiMode) "فعال‌سازی پروژه نمونه" else "Activate Sample Project"
                                        } else {
                                            if (isFarsiMode) "بارگذاری پروژه نمونه کامل" else "Load Full Sample Project"
                                        },
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (sampleProject != null) {
                                    OutlinedButton(
                                        onClick = {
                                            ensureLoadedAndRun(forceReload = true) { res ->
                                                if (res != null) {
                                                    Toast.makeText(
                                                        context,
                                                        if (isFarsiMode) "پروژه نمونه با تمام داده‌ها بازسازی شد!" else "Fresh sample project reloaded!",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        },
                                        enabled = !isSeeding,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (isFarsiMode) "بازسازی" else "Reload",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Interactive Feature Walkthrough Cards
                    features.forEach { item ->
                        val isExpanded = expandedCardId == item.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                width = if (isExpanded) 1.5.dp else 1.dp,
                                color = if (isExpanded) item.accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedCardId = if (isExpanded) null else item.id
                                    }
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(item.accent.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = item.accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .background(item.accent, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = item.badge,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White
                                                )
                                            }
                                            Text(
                                                text = if (isFarsiMode) item.titleFa else item.titleEn,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = if (isFarsiMode) item.summaryFa else item.summaryEn,
                                            fontSize = 10.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 14.sp
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = item.accent
                                    )
                                }

                                if (isExpanded) {
                                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                                    val bullets = if (isFarsiMode) item.detailsFa else item.detailsEn
                                    bullets.forEach { bullet ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(top = 6.dp)
                                                    .size(6.dp)
                                                    .background(item.accent, CircleShape)
                                            )
                                            Text(
                                                text = bullet,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                lineHeight = 16.sp,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(4.dp))
                                    Button(
                                        onClick = {
                                            ensureLoadedAndRun(forceReload = false) { seedRes ->
                                                if (seedRes == null) return@ensureLoadedAndRun
                                                when (item.id) {
                                                    "overview" -> {
                                                        viewModel.loadProject(seedRes.projectId)
                                                        viewModel.navigateTo(Screen.ProjectDashboard(seedRes.projectId))
                                                        onNavigateToTab(MainTab.GeologicalMapping)
                                                        onDismiss()
                                                    }
                                                    "annotator" -> {
                                                        viewModel.loadStation(seedRes.faultStationId)
                                                        viewModel.navigateTo(Screen.StationDetail(seedRes.faultStationId))
                                                        onNavigateToTab(MainTab.GeologicalMapping)
                                                        onDismiss()
                                                    }
                                                    "gis_map" -> {
                                                        viewModel.openSampleProjectOnMap(seedRes.projectId)
                                                        onNavigateToTab(MainTab.Map)
                                                        onDismiss()
                                                    }
                                                    "stereonet" -> {
                                                        viewModel.loadProject(seedRes.projectId)
                                                        viewModel.clearStereonetFilter()
                                                        onNavigateToTab(MainTab.Stereonet)
                                                        onDismiss()
                                                    }
                                                    "cross_section" -> {
                                                        viewModel.openSampleCrossSection(seedRes.projectId)
                                                        onNavigateToTab(MainTab.Tools)
                                                        onDismiss()
                                                    }
                                                    "borehole" -> {
                                                        viewModel.loadProject(seedRes.projectId)
                                                        viewModel.setActiveBorehole(seedRes.boreholeId)
                                                        onNavigateToTab(MainTab.BoreholeLogging)
                                                        onDismiss()
                                                    }
                                                    "rock_mechanics" -> {
                                                        viewModel.loadProject(seedRes.projectId)
                                                        onNavigateToTab(MainTab.RockMechanics)
                                                        onDismiss()
                                                    }
                                                    "tools_export" -> {
                                                        viewModel.exportProjectZip(context, seedRes.projectId)
                                                    }
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = item.accent,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("tour_action_${item.id}")
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (isFarsiMode) item.actionLabelFa else item.actionLabelEn,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    if (item.id == "tools_export") {
                                        OutlinedButton(
                                            onClick = {
                                                ensureLoadedAndRun(forceReload = false) {
                                                    onNavigateToTab(MainTab.Tools)
                                                    onDismiss()
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (isFarsiMode) "باز کردن قطب‌نما و ابزارهای صحرایی" else "Open Compass & Field Tools",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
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
    }
}
