package com.example

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun QAPFClassifierPanel() {
    var isExpanded by remember { mutableStateOf(false) }
    var activeClassifierTab by remember { mutableStateOf(0) } // 0 = Plutonic (QAP), 1 = Volcanic (QAP), 2 = Sandstone (QFL), 3 = Mixed (QCC), 4 = Limestone (Dunham), 5 = Metamorphic

    // QAP Inputs
    var qInput by remember { mutableStateOf(35f) }
    var aInput by remember { mutableStateOf(40f) }
    var pInput by remember { mutableStateOf(25f) }

    // Volcanic QAP Inputs
    var volqInput by remember { mutableStateOf(20f) }
    var volaInput by remember { mutableStateOf(30f) }
    var volpInput by remember { mutableStateOf(50f) }

    // QFL Inputs
    var qflQInput by remember { mutableStateOf(80f) }
    var qflFInput by remember { mutableStateOf(15f) }
    var qflLInput by remember { mutableStateOf(5f) }

    // QCC Inputs
    var qccQInput by remember { mutableStateOf(40f) }
    var qccCInput by remember { mutableStateOf(30f) }
    var qccClayInput by remember { mutableStateOf(30f) }

    // Carbonate Dunham Inputs
    var carbonateGrainInput by remember { mutableStateOf(40f) }
    var carbonateMudInput by remember { mutableStateOf(60f) }
    var carbonateBoundOrganic by remember { mutableStateOf(false) }
    var carbonateCrystalline by remember { mutableStateOf(false) }

    // Metamorphic Inputs
    var metamorphicTempInput by remember { mutableStateOf(400f) }
    var metamorphicDepthInput by remember { mutableStateOf(12f) }
    var metamorphicProtolithSelected by remember { mutableStateOf("Shale") }

    // Normalize QAP
    val sum = qInput + aInput + pInput
    val qNorm = if (sum > 0) (qInput / sum) * 100f else 33.3f
    val aNorm = if (sum > 0) (aInput / sum) * 100f else 33.3f
    val pNorm = if (sum > 0) (pInput / sum) * 100f else 33.3f

    // Normalize Volcanic QAP
    val volSum = volqInput + volaInput + volpInput
    val volqNorm = if (volSum > 0) (volqInput / volSum) * 100f else 33.3f
    val volaNorm = if (volSum > 0) (volaInput / volSum) * 100f else 33.3f
    val volpNorm = if (volSum > 0) (volpInput / volSum) * 100f else 33.3f

    // Normalize QFL
    val qflSum = qflQInput + qflFInput + qflLInput
    val qflQNorm = if (qflSum > 0) (qflQInput / qflSum) * 100f else 33.3f
    val qflFNorm = if (qflSum > 0) (qflFInput / qflSum) * 100f else 33.3f
    val qflLNorm = if (qflSum > 0) (qflLInput / qflSum) * 100f else 33.3f

    // Normalize QCC
    val qccSum = qccQInput + qccCInput + qccClayInput
    val qccQNorm = if (qccSum > 0) (qccQInput / qccSum) * 100f else 33.3f
    val qccCNorm = if (qccSum > 0) (qccCInput / qccSum) * 100f else 33.3f
    val qccClayNorm = if (qccSum > 0) (qccClayInput / qccSum) * 100f else 33.3f

    // Normalize Carbonates
    val carbonateSum = carbonateGrainInput + carbonateMudInput
    val carbGrainNorm = if (carbonateSum > 0) (carbonateGrainInput / carbonateSum) * 100f else 50f
    val carbMudNorm = if (carbonateSum > 0) (carbonateMudInput / carbonateSum) * 100f else 50f

    val classifiedName = remember(qNorm, aNorm, pNorm) {
        classifyPlutonicQAP(qNorm, aNorm, pNorm)
    }

    val classifiedVolcanicName = remember(volqNorm, volaNorm, volpNorm) {
        classifyVolcanicQAP(volqNorm, volaNorm, volpNorm)
    }

    val classifiedSandstoneName = remember(qflQNorm, qflFNorm, qflLNorm) {
        classifySandstoneQFL(qflQNorm, qflFNorm, qflLNorm)
    }

    val classifiedQccName = remember(qccQNorm, qccCNorm, qccClayNorm) {
        classifySedimentaryMixedQCC(qccQNorm, qccCNorm, qccClayNorm)
    }

    val classifiedDunhamName = remember(carbGrainNorm, carbMudNorm, carbonateBoundOrganic, carbonateCrystalline) {
        classifyCarbonateDunham(carbGrainNorm, carbMudNorm, carbonateBoundOrganic, carbonateCrystalline)
    }

    val classifiedMetamorphicName = remember(metamorphicTempInput, metamorphicDepthInput, metamorphicProtolithSelected) {
        classifyMetamorphic(metamorphicTempInput, metamorphicDepthInput, metamorphicProtolithSelected)
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("qapf_classifier_card"),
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
                    .clickable { isExpanded = !isExpanded }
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
                        contentDescription = "QAPF Chart",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "IUGS Multi-Ternary Rock Classifier",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Box(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 2.5.dp)
                ) {
                    Text(
                        when (activeClassifierTab) {
                            0 -> "PLUTONIC (QAP)"
                            1 -> "VOLCANIC (QAP)"
                            2 -> "SEDIMENTARY (QFL)"
                            3 -> "SEDIMENTARY (QCC)"
                            4 -> "LIMESTONE (DUNHAM)"
                            else -> "METAMORPHIC"
                        },
                        fontSize = 8.5.sp, 
                        fontWeight = FontWeight.Bold, 
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            if (isExpanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                // Selector tabs for Igneous vs Sedimentary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(0.4f), RoundedCornerShape(8.dp))
                        .padding(4.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Plutonic (QAP)", "Volcanic (QAP)", "Sandstone (QFL)", "Mixed (QCC)", "Limestone (Dunham)", "Metamorphic").forEachIndexed { index, title ->
                        Button(
                            onClick = { activeClassifierTab = index },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (activeClassifierTab == index) MaterialTheme.colorScheme.primary else Color.Transparent,
                                contentColor = if (activeClassifierTab == index) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(title, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeClassifierTab == 0) {
                        // Plutonic Igneous QAP Tab
                        Text(
                            text = "Interactive plot for plutonic rocks based on Normalized Quartz (Q), Alkali Feldspar (A), and Plagioclase (P) percentages (IUGS standard). Drag sliders or tap directly on the vector triangle.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 14.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Triangle Plotter Canvas
                            Box(
                                modifier = Modifier
                                    .size(145.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(0.2f), RoundedCornerShape(8.dp))
                                    .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(0.4f), RoundedCornerShape(8.dp))
                                    .pointerInput(Unit) {
                                        detectTapGestures { offset ->
                                            val w = size.width.toFloat()
                                            val h = size.height.toFloat()
                                            val xQ = w / 2f
                                            val yQ = 12f
                                            val xA = 12f
                                            val yA = h - 12f
                                            val xP = w - 12f
                                            val yP = h - 12f

                                            val det = (xA - xP) * (yQ - yP) - (xQ - xP) * (yA - yP)
                                            if (det != 0f) {
                                                val u = ((yQ - yP) * (offset.x - xP) + (xP - xQ) * (offset.y - yP)) / det
                                                val v = ((yP - yA) * (offset.x - xP) + (xA - xP) * (offset.y - yP)) / det
                                                val wr = 1f - u - v
                                                if (u >= -0.05f && v >= -0.05f && wr >= -0.05f) {
                                                    val uClamp = u.coerceIn(0f, 1f)
                                                    val vClamp = v.coerceIn(0f, 1f)
                                                    val wrClamp = (1f - uClamp - vClamp).coerceIn(0f, 1f)
                                                    qInput = vClamp * 100f
                                                    aInput = uClamp * 100f
                                                    pInput = wrClamp * 100f
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val xQ = w / 2f
                                    val yQ = 12f
                                    val xA = 12f
                                    val yA = h - 12f
                                    val xP = w - 12f
                                    val yP = h - 12f

                                    // Geological Fields Division lines (Better visual appearance!)
                                    val granitePath = Path().apply {
                                        moveTo(xQ, yQ)
                                        lineTo(xA + 0.1f * (xQ - xA), yQ + 0.9f * (yA - yQ))
                                        lineTo(xP - 0.1f * (xP - xQ), yQ + 0.9f * (yP - yQ))
                                        close()
                                    }
                                    drawPath(path = granitePath, color = Color(0xFFFFCC80).copy(0.12f))

                                    // Field division lines
                                    val y90 = yQ + 0.9f * (yA - yQ)
                                    val xL90 = xA + 0.1f * (xQ - xA)
                                    val xR90 = xP - 0.1f * (xP - xQ)
                                    drawLine(color = Color.LightGray.copy(0.4f), start = Offset(xL90, y90), end = Offset(xR90, y90), strokeWidth = 1f)

                                    val y60 = yQ + 0.6f * (yA - yQ)
                                    val xL60 = xA + 0.4f * (xQ - xA)
                                    val xR60 = xP - 0.4f * (xP - xQ)
                                    drawLine(color = Color.LightGray.copy(0.4f), start = Offset(xL60, y60), end = Offset(xR60, y60), strokeWidth = 1.2f)

                                    val y20 = yQ + 0.2f * (yA - yQ)
                                    val xL20 = xA + 0.8f * (xQ - xA)
                                    val xR20 = xP - 0.8f * (xP - xQ)
                                    drawLine(color = Color(0xFF64B5F6).copy(0.6f), start = Offset(xL20, y20), end = Offset(xR20, y20), strokeWidth = 1.5f)

                                    val y5 = yQ + 0.05f * (yA - yQ)
                                    val xL5 = xA + 0.95f * (xQ - xA)
                                    val xR5 = xP - 0.95f * (xP - xQ)
                                    drawLine(color = Color.LightGray.copy(0.4f), start = Offset(xL5, y5), end = Offset(xR5, y5), strokeWidth = 1f)

                                    val ticks = listOf(0.1f, 0.35f, 0.65f, 0.9f)
                                    ticks.forEach { t ->
                                        val xAP = xA + t * (xP - xA)
                                        val yAP = yA
                                        drawLine(color = Color.Gray.copy(0.2f), start = Offset(xQ, yQ), end = Offset(xAP, yAP), strokeWidth = 0.8f)
                                    }

                                    drawLine(color = Color.Gray, start = Offset(xQ, yQ), end = Offset(xA, yA), strokeWidth = 1.5f)
                                    drawLine(color = Color.Gray, start = Offset(xA, yA), end = Offset(xP, yP), strokeWidth = 1.5f)
                                    drawLine(color = Color.Gray, start = Offset(xP, yP), end = Offset(xQ, yQ), strokeWidth = 1.5f)

                                    drawContext.canvas.nativeCanvas.apply {
                                        val paint = android.graphics.Paint().apply {
                                            color = android.graphics.Color.GRAY
                                            textSize = 18f
                                            textAlign = android.graphics.Paint.Align.CENTER
                                            typeface = android.graphics.Typeface.DEFAULT_BOLD
                                        }
                                        drawText("Q", xQ, yQ - 2f, paint)
                                        drawText("A", xA - 5f, yA + 6f, paint)
                                        drawText("P", xP + 7f, yP + 6f, paint)
                                    }

                                    val px = (aNorm * xA + pNorm * xP + qNorm * xQ) / 100f
                                    val py = (aNorm * yA + pNorm * yP + qNorm * yQ) / 100f

                                    drawCircle(color = Color(0xFFE53935).copy(0.3f), radius = 11f, center = Offset(px, py))
                                    drawCircle(color = Color(0xFFE53935), radius = 4.5f, center = Offset(px, py))
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(text = "Quartz (Q): ${qNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = qInput,
                                    onValueChange = { qInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )

                                Text(text = "Alkali Feld. (A): ${aNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = aInput,
                                    onValueChange = { aInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )

                                Text(text = "Plagioclase (P): ${pNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = pInput,
                                    onValueChange = { pInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )
                            }
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "IUGS Igneous Classification Result:",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = classifiedName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Normalized ratio: Q: ${qNorm.toInt()}%  A: ${aNorm.toInt()}%  P: ${pNorm.toInt()}%",
                                    fontSize = 8.5.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(0.75f)
                                )
                            }
                        }
                    } else if (activeClassifierTab == 1) {
                        // Volcanic Igneous QAP Tab
                        Text(
                            text = "Interactive plot for volcanic rocks based on Normalized Quartz (Q), Alkali Feldspar (A), and Plagioclase (P) percentages. Drag sliders or tap directly on the vector triangle.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 14.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Triangle Plotter Canvas
                            Box(
                                modifier = Modifier
                                    .size(145.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(0.2f), RoundedCornerShape(8.dp))
                                    .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(0.4f), RoundedCornerShape(8.dp))
                                    .pointerInput(Unit) {
                                        detectTapGestures { offset ->
                                            val w = size.width.toFloat()
                                            val h = size.height.toFloat()
                                            val xQ = w / 2f
                                            val yQ = 12f
                                            val xA = 12f
                                            val yA = h - 12f
                                            val xP = w - 12f
                                            val yP = h - 12f

                                            val det = (xA - xP) * (yQ - yP) - (xQ - xP) * (yA - yP)
                                            if (det != 0f) {
                                                val u = ((yQ - yP) * (offset.x - xP) + (xP - xQ) * (offset.y - yP)) / det
                                                val v = ((yP - yA) * (offset.x - xP) + (xA - xP) * (offset.y - yP)) / det
                                                val wr = 1f - u - v
                                                if (u >= -0.05f && v >= -0.05f && wr >= -0.05f) {
                                                    val uClamp = u.coerceIn(0f, 1f)
                                                    val vClamp = v.coerceIn(0f, 1f)
                                                    val wrClamp = (1f - uClamp - vClamp).coerceIn(0f, 1f)
                                                    volqInput = vClamp * 100f
                                                    volaInput = uClamp * 100f
                                                    volpInput = wrClamp * 100f
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val xQ = w / 2f
                                    val yQ = 12f
                                    val xA = 12f
                                    val yA = h - 12f
                                    val xP = w - 12f
                                    val yP = h - 12f

                                    // Geological Fields Division lines
                                    val volcanicPath = Path().apply {
                                        moveTo(xQ, yQ)
                                        lineTo(xA + 0.2f * (xQ - xA), yQ + 0.8f * (yA - yQ))
                                        lineTo(xP - 0.2f * (xP - xQ), yQ + 0.8f * (yP - yQ))
                                        close()
                                    }
                                    drawPath(path = volcanicPath, color = Color(0xFFCE93D8).copy(0.12f))

                                    // Field division lines
                                    val y90 = yQ + 0.9f * (yA - yQ)
                                    val xL90 = xA + 0.1f * (xQ - xA)
                                    val xR90 = xP - 0.1f * (xP - xQ)
                                    drawLine(color = Color.LightGray.copy(0.4f), start = Offset(xL90, y90), end = Offset(xR90, y90), strokeWidth = 1f)

                                    val y60 = yQ + 0.6f * (yA - yQ)
                                    val xL60 = xA + 0.4f * (xQ - xA)
                                    val xR60 = xP - 0.4f * (xP - xQ)
                                    drawLine(color = Color.LightGray.copy(0.4f), start = Offset(xL60, y60), end = Offset(xR60, y60), strokeWidth = 1.2f)

                                    val y20 = yQ + 0.2f * (yA - yQ)
                                    val xL20 = xA + 0.8f * (xQ - xA)
                                    val xR20 = xP - 0.8f * (xP - xQ)
                                    drawLine(color = Color(0xFF64B5F6).copy(0.6f), start = Offset(xL20, y20), end = Offset(xR20, y20), strokeWidth = 1.5f)

                                    drawLine(color = Color.Gray, start = Offset(xQ, yQ), end = Offset(xA, yA), strokeWidth = 1.5f)
                                    drawLine(color = Color.Gray, start = Offset(xA, yA), end = Offset(xP, yP), strokeWidth = 1.5f)
                                    drawLine(color = Color.Gray, start = Offset(xP, yP), end = Offset(xQ, yQ), strokeWidth = 1.5f)

                                    drawContext.canvas.nativeCanvas.apply {
                                        val paint = android.graphics.Paint().apply {
                                            color = android.graphics.Color.GRAY
                                            textSize = 18f
                                            textAlign = android.graphics.Paint.Align.CENTER
                                            typeface = android.graphics.Typeface.DEFAULT_BOLD
                                        }
                                        drawText("Q", xQ, yQ - 2f, paint)
                                        drawText("A", xA - 5f, yA + 6f, paint)
                                        drawText("P", xP + 7f, yP + 6f, paint)
                                    }

                                    val px = (volaNorm * xA + volpNorm * xP + volqNorm * xQ) / 100f
                                    val py = (volaNorm * yA + volpNorm * yP + volqNorm * yQ) / 100f

                                    drawCircle(color = Color(0xFF9C27B0).copy(0.3f), radius = 11f, center = Offset(px, py))
                                    drawCircle(color = Color(0xFF9C27B0), radius = 4.5f, center = Offset(px, py))
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(text = "Quartz (Q): ${volqNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = volqInput,
                                    onValueChange = { volqInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )

                                Text(text = "Alkali Feld. (A): ${volaNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = volaInput,
                                    onValueChange = { volaInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )

                                Text(text = "Plagioclase (P): ${volpNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = volpInput,
                                    onValueChange = { volpInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )
                            }
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "IUGS Volcanic Classification Result:",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = classifiedVolcanicName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "Normalized ratio: Q: ${volqNorm.toInt()}%  A: ${volaNorm.toInt()}%  P: ${volpNorm.toInt()}%",
                                    fontSize = 8.5.sp,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(0.75f)
                                )
                            }
                        }
                    } else if (activeClassifierTab == 2) {
                        // Sandstone Sedimentary QFL Tab
                        Text(
                            text = "Folk & Pettijohn standard Sandstone classification based on normalized Quartz grains (Q), Feldspar (F), and Lithic rock fragments (L) ratios. Tap directly on the triangle or adjust raw inputs below.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 14.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Sedimentary Triangle Canvas
                            Box(
                                modifier = Modifier
                                    .size(145.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(0.2f), RoundedCornerShape(8.dp))
                                    .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(0.4f), RoundedCornerShape(8.dp))
                                    .pointerInput(Unit) {
                                        detectTapGestures { offset ->
                                            val w = size.width.toFloat()
                                            val h = size.height.toFloat()
                                            val xQ = w / 2f
                                            val yQ = 12f
                                            val xF = 12f
                                            val yF = h - 12f
                                            val xL = w - 12f
                                            val yL = h - 12f

                                            val det = (xF - xL) * (yQ - yL) - (xQ - xL) * (yF - yL)
                                            if (det != 0f) {
                                                val u = ((yQ - yL) * (offset.x - xL) + (xL - xQ) * (offset.y - yL)) / det
                                                val v = ((yL - yF) * (offset.x - xL) + (xF - xL) * (offset.y - yL)) / det
                                                val wr = 1f - u - v
                                                if (u >= -0.05f && v >= -0.05f && wr >= -0.05f) {
                                                    val uClamp = u.coerceIn(0f, 1f)
                                                    val vClamp = v.coerceIn(0f, 1f)
                                                    val wrClamp = (1f - uClamp - vClamp).coerceIn(0f, 1f)
                                                    qflQInput = vClamp * 100f
                                                    qflFInput = uClamp * 100f
                                                    qflLInput = wrClamp * 100f
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val xQ = w / 2f
                                    val yQ = 12f
                                    val xF = 12f
                                    val yF = h - 12f
                                    val xL = w - 12f
                                    val yL = h - 12f

                                    // Outer triangle boundary
                                    drawLine(color = Color.Gray, start = Offset(xQ, yQ), end = Offset(xF, yF), strokeWidth = 1.5f)
                                    drawLine(color = Color.Gray, start = Offset(xF, yF), end = Offset(xL, yL), strokeWidth = 1.5f)
                                    drawLine(color = Color.Gray, start = Offset(xL, yL), end = Offset(xQ, yQ), strokeWidth = 1.5f)

                                    // Draw Q = 95% line
                                    val y95 = yQ + 0.95f * (yF - yQ)
                                    val xLF95 = xF + 0.05f * (xQ - xF)
                                    val xLL95 = xL - 0.05f * (xL - xQ)
                                    drawLine(color = Color(0xFF15803D).copy(0.65f), start = Offset(xLF95, y95), end = Offset(xLL95, y95), strokeWidth = 1.4f)

                                    // Draw Q = 75% line
                                    val y75 = yQ + 0.75f * (yF - yQ)
                                    val xLF75 = xF + 0.25f * (xQ - xF)
                                    val xLL75 = xL - 0.25f * (xL - xQ)
                                    drawLine(color = Color(0xFFFF9800).copy(0.6f), start = Offset(xLF75, y75), end = Offset(xLL75, y75), strokeWidth = 1.2f)

                                    // Draw vertical sector dividing line (Feldspar vs Lithic ratio division) at 50%
                                    val xMidBase = xF + 0.5f * (xL - xF)
                                    drawLine(color = Color.Gray.copy(0.4f), start = Offset(xQ, yQ), end = Offset(xMidBase, yF), strokeWidth = 1f)

                                    drawContext.canvas.nativeCanvas.apply {
                                        val paint = android.graphics.Paint().apply {
                                            color = android.graphics.Color.GRAY
                                            textSize = 18f
                                            textAlign = android.graphics.Paint.Align.CENTER
                                            typeface = android.graphics.Typeface.DEFAULT_BOLD
                                        }
                                        drawText("Q", xQ, yQ - 2f, paint)
                                        drawText("F", xF - 5f, yF + 6f, paint)
                                        drawText("L", xL + 7f, yL + 6f, paint)
                                    }

                                    // Plot dynamic normalized point marker
                                    val px = (qflFNorm * xF + qflLNorm * xL + qflQNorm * xQ) / 100f
                                    val py = (qflFNorm * yF + qflLNorm * yL + qflQNorm * yQ) / 100f

                                    drawCircle(color = Color(0xFF15803D).copy(0.3f), radius = 11f, center = Offset(px, py))
                                    drawCircle(color = Color(0xFF15803D), radius = 4.5f, center = Offset(px, py))
                                }
                            }

                            // Sliders for QFL values
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(text = "Quartz (Q): ${qflQNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = qflQInput,
                                    onValueChange = { qflQInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )

                                Text(text = "Feldspar (F): ${qflFNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = qflFInput,
                                    onValueChange = { qflFInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )

                                Text(text = "Lithic Frags (L): ${qflLNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = qflLInput,
                                    onValueChange = { qflLInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )
                            }
                        }

                        // Sandstone classification result
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "IUGS Sandstone Classification Result:",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = classifiedSandstoneName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Normalized ratio: Q: ${qflQNorm.toInt()}%  F: ${qflFNorm.toInt()}%  L: ${qflLNorm.toInt()}%",
                                    fontSize = 8.5.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(0.75f)
                                )
                            }
                        }
                    } else if (activeClassifierTab == 3) {
                        // Mixed Clay-Lime-Silica QCC Tab
                        Text(
                            text = "Ternary classification for mixed sedimentary rocks based on normalized Quartz grains (Q), Carbonate / Lime (C), and Clay / Mud (Clay) content. Tap directly on the triangle or adjust inputs below.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 14.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Sedimentary QCC Triangle Canvas
                            Box(
                                modifier = Modifier
                                    .size(145.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(0.2f), RoundedCornerShape(8.dp))
                                    .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(0.4f), RoundedCornerShape(8.dp))
                                    .pointerInput(Unit) {
                                        detectTapGestures { offset ->
                                            val w = size.width.toFloat()
                                            val h = size.height.toFloat()
                                            val xQ = w / 2f
                                            val yQ = 12f
                                            val xC = 12f
                                            val yC = h - 12f
                                            val xClay = w - 12f
                                            val yClay = h - 12f

                                            val det = (xC - xClay) * (yQ - yClay) - (xQ - xClay) * (yC - yClay)
                                            if (det != 0f) {
                                                val u = ((yQ - yClay) * (offset.x - xClay) + (xClay - xQ) * (offset.y - yClay)) / det
                                                val v = ((yClay - yC) * (offset.x - xClay) + (xC - xClay) * (offset.y - yClay)) / det
                                                val wr = 1f - u - v
                                                if (u >= -0.05f && v >= -0.05f && wr >= -0.05f) {
                                                    val uClamp = u.coerceIn(0f, 1f)
                                                    val vClamp = v.coerceIn(0f, 1f)
                                                    val wrClamp = (1f - uClamp - vClamp).coerceIn(0f, 1f)
                                                    qccQInput = vClamp * 100f
                                                    qccCInput = uClamp * 100f
                                                    qccClayInput = wrClamp * 100f
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val xQ = w / 2f
                                    val yQ = 12f
                                    val xC = 12f
                                    val yC = h - 12f
                                    val xClay = w - 12f
                                    val yClay = h - 12f

                                    // Outer triangle boundary
                                    drawLine(color = Color.Gray, start = Offset(xQ, yQ), end = Offset(xC, yC), strokeWidth = 1.5f)
                                    drawLine(color = Color.Gray, start = Offset(xC, yC), end = Offset(xClay, yClay), strokeWidth = 1.5f)
                                    drawLine(color = Color.Gray, start = Offset(xClay, yClay), end = Offset(xQ, yQ), strokeWidth = 1.5f)

                                    // Draw Q = 50% line
                                    val y50 = yQ + 0.5f * (yC - yQ)
                                    val xLC50 = xC + 0.5f * (xQ - xC)
                                    val xLClay50 = xClay - 0.5f * (xClay - xQ)
                                    drawLine(color = Color(0xFF673AB7).copy(0.6f), start = Offset(xLC50, y50), end = Offset(xLClay50, y50), strokeWidth = 1.2f)

                                    drawContext.canvas.nativeCanvas.apply {
                                        val paint = android.graphics.Paint().apply {
                                            color = android.graphics.Color.GRAY
                                            textSize = 18f
                                            textAlign = android.graphics.Paint.Align.CENTER
                                            typeface = android.graphics.Typeface.DEFAULT_BOLD
                                        }
                                        drawText("Q", xQ, yQ - 2f, paint)
                                        drawText("C", xC - 5f, yC + 6f, paint)
                                        drawText("Clay", xClay + 7f, yClay + 6f, paint)
                                    }

                                    // Plot dynamic normalized point marker
                                    val px = (qccCNorm * xC + qccClayNorm * xClay + qccQNorm * xQ) / 100f
                                    val py = (qccCNorm * yC + qccClayNorm * yClay + qccQNorm * yQ) / 100f

                                    drawCircle(color = Color(0xFFFF5722).copy(0.3f), radius = 11f, center = Offset(px, py))
                                    drawCircle(color = Color(0xFFFF5722), radius = 4.5f, center = Offset(px, py))
                                }
                            }

                            // Sliders for QCC values
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(text = "Quartz (Q): ${qccQNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = qccQInput,
                                    onValueChange = { qccQInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )

                                Text(text = "Carbonate (C): ${qccCNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = qccCInput,
                                    onValueChange = { qccCInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )

                                Text(text = "Clay / Mud: ${qccClayNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = qccClayInput,
                                    onValueChange = { qccClayInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )
                            }
                        }

                        // QCC classification result
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "Sedimentary QCC Classification Result:",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = classifiedQccName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = "Normalized ratio: Q: ${qccQNorm.toInt()}%  C: ${qccCNorm.toInt()}%  Clay: ${qccClayNorm.toInt()}%",
                                    fontSize = 8.5.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(0.75f)
                                )
                            }
                        }
                    } else if (activeClassifierTab == 4) {
                        // Limestone Dunham Classification
                        Text(
                            text = "Dunham classification for carbonate rocks based on matrix mud abundance vs grain support, or secondary textures.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 14.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1.2f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(text = "Carbonate Grains (Allochems): ${carbGrainNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = carbonateGrainInput,
                                    onValueChange = { carbonateGrainInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )

                                Text(text = "Lime Mud Matrix (Micrite): ${carbMudNorm.toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = carbonateMudInput,
                                    onValueChange = { carbonateMudInput = it },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.height(20.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(0.8f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Checkbox(
                                        checked = carbonateBoundOrganic,
                                        onCheckedChange = { carbonateBoundOrganic = it }
                                    )
                                    Text("Bound Organic", fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Checkbox(
                                        checked = carbonateCrystalline,
                                        onCheckedChange = { carbonateCrystalline = it }
                                    )
                                    Text("Crystalline", fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Dunham Classification Result:",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = classifiedDunhamName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "Matrix mud: ${carbMudNorm.toInt()}% | Grains: ${carbGrainNorm.toInt()}%",
                                    fontSize = 8.5.sp,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(0.75f)
                                )
                            }
                        }
                    } else {
                        // Metamorphic Grade & Facies Classification
                        Text(
                            text = "Metamorphic rock and metamorphic facies classifier based on protolith, temperature, and crustal depth.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 14.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1.1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(text = "Temperature: ${metamorphicTempInput.toInt()} °C", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = metamorphicTempInput,
                                    onValueChange = { metamorphicTempInput = it },
                                    valueRange = 0f..1000f,
                                    modifier = Modifier.height(20.dp)
                                )

                                Text(text = "Depth: ${metamorphicDepthInput.toInt()} km", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = metamorphicDepthInput,
                                    onValueChange = { metamorphicDepthInput = it },
                                    valueRange = 0f..50f,
                                    modifier = Modifier.height(20.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(0.9f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Protolith Stack:", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                listOf("Shale", "Basalt", "Limestone", "Sandstone", "Granite").forEach { protolith ->
                                    val isSelected = metamorphicProtolithSelected == protolith
                                    Button(
                                        onClick = { metamorphicProtolithSelected = protolith },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier.fillMaxWidth().height(26.dp),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(protolith, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Metamorphic Facies & Name Result:",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = classifiedMetamorphicName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                val pressureKbVal = metamorphicDepthInput * 0.27f
                                Text(
                                    text = "Estimated Pressure: ${String.format("%.2f", pressureKbVal)} kbar | Protolith: $metamorphicProtolithSelected",
                                    fontSize = 8.5.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(0.75f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
