package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.GeologyViewModel

@Composable
fun ProjectPicklistDialog(
    projectId: Int,
    projectName: String,
    viewModel: GeologyViewModel,
    isFarsiMode: Boolean,
    onDismiss: () -> Unit
) {
    val picklists by viewModel.activeProjectPicklists.collectAsStateWithLifecycle()
    val isEnforced by viewModel.isControlledPicklistEnforced.collectAsStateWithLifecycle()

    val categories = listOf(
        "LITHOLOGY" to (if (isFarsiMode) "سنگ‌شناسی" else "Lithology"),
        "FORMATION" to (if (isFarsiMode) "سازند" else "Formation"),
        "ALTERATION" to (if (isFarsiMode) "دگرسانی" else "Alteration"),
        "MINERALIZATION" to (if (isFarsiMode) "کانی‌سازی" else "Mineralization")
    )
    var selectedCategory by remember { mutableStateOf("LITHOLOGY") }
    var newLabel by remember { mutableStateOf("") }
    var newCode by remember { mutableStateOf("") }
    var selectedColorHex by remember { mutableStateOf("#64B5F6") }

    val colorChoices = listOf(
        "#64B5F6", "#FFD54F", "#A1887F", "#8D6E63",
        "#F06292", "#FF7043", "#66BB6A", "#26C6DA", "#AB47BC"
    )

    val filteredItems = remember(picklists, selectedCategory) {
        picklists.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFarsiMode) "فرهنگ لغت کنترل‌شده پروژه" else "Controlled Project Picklists",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = projectName,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Enforcement Switch + Seed Preset
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isFarsiMode) "الزام انتخاب از فهرست استاندارد" else "Enforce Controlled Vocabulary",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isFarsiMode) "جلوگیری از ثبت نام‌های پراکنده توسط اعضای تیم" else "Prevents inconsistent unit spellings across team logs",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isEnforced,
                            onCheckedChange = { viewModel.setControlledPicklistEnforced(it) },
                            modifier = Modifier.testTag("picklist_enforce_switch")
                        )
                    }
                }

                FilledTonalButton(
                    onClick = { viewModel.seedStandardProjectPicklists(projectId) },
                    modifier = Modifier.fillMaxWidth().height(44.dp).testTag("seed_picklists_btn"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isFarsiMode) "افزودن خودکار واحدها و کانی‌های استاندارد" else "Seed Standard Lithology & Alteration Preset",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Category Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { (catKey, catLabel) ->
                        FilterChip(
                            selected = selectedCategory == catKey,
                            onClick = { selectedCategory = catKey },
                            label = { Text(catLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        )
                    }
                }

                // Add Item Form
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        label = { Text(if (isFarsiMode) "نام واحد / کانی" else "Unit / Rock Label", fontSize = 10.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(2f).testTag("picklist_label_input"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = newCode,
                        onValueChange = { newCode = it },
                        label = { Text(if (isFarsiMode) "کد" else "Code", fontSize = 10.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("picklist_code_input"),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        colorChoices.forEach { hex ->
                            val swatch = try { Color(android.graphics.Color.parseColor(hex)) } catch (_: Exception) { Color.Gray }
                            val isSel = selectedColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (isSel) 2.5.dp else 1.dp,
                                        color = if (isSel) MaterialTheme.colorScheme.onSurface else Color.Gray.copy(0.4f),
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColorHex = hex }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (newLabel.isNotBlank()) {
                                viewModel.addProjectPicklistItem(
                                    projectId = projectId,
                                    category = selectedCategory,
                                    label = newLabel,
                                    code = newCode,
                                    colorHex = selectedColorHex
                                )
                                newLabel = ""
                                newCode = ""
                            }
                        },
                        enabled = newLabel.isNotBlank(),
                        modifier = Modifier.height(44.dp).testTag("picklist_add_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isFarsiMode) "افزودن" else "Add", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider()

                // List of items
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 230.dp)
                ) {
                    if (filteredItems.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isFarsiMode) "آیتمی در این دسته تعریف نشده است" else "No entries yet in this category",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredItems, key = { it.id }) { item ->
                                val itemColor = try { Color(android.graphics.Color.parseColor(item.colorHex)) } catch (_: Exception) { MaterialTheme.colorScheme.primary }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(itemColor)
                                        )
                                        if (item.code.isNotBlank()) {
                                            Surface(
                                                color = itemColor.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = item.code,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.label,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteProjectPicklistItem(item.id) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete picklist entry",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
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
