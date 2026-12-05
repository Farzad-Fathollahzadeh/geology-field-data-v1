package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

// ==========================================================
// 6. GEOLOGY TRANSLATING DICTIONARY AUTO-SUGGEST & FORM WIDGETS
// ==========================================================
val GeologyDictionary = listOf(
    "basalt" to "Basalt",
    "andesite" to "Andesite",
    "fault" to "Fault",
    "quartz" to "Quartz",
    "granite" to "Granite",
    "tuff" to "Tuff",
    "diorite" to "Diorite",
    "limestone" to "Limestone",
    "schist" to "Schist",
    "vein" to "Vein",
    "joint" to "Joint",
    "strike" to "Strike",
    "dip" to "Dip",
    "alteration" to "Alteration",
    "argillic" to "Argillic",
    "potassic" to "Potassic",
    "propyllitic" to "Propyllitic",
    "phylic" to "Phylic",
    "chalcocite" to "Chalcocite",
    "chalcopyrite" to "Chalcopyrite",
    "pyrite" to "Pyrite",
    "magnetite" to "Magnetite",
    "hematite" to "Hematite",
    "malachite" to "Malachite",
    "porphyry" to "Porphyry"
)

@Composable
fun GeologyDictionaryAutoSuggest(
    query: String,
    onSuggestSelected: (String) -> Unit
) {
    if (query.trim().isEmpty()) return
    
    val matches = remember(query) {
        val q = query.lowercase(Locale.US).trim()
        GeologyDictionary.filter { (eng, per) ->
            eng.contains(q) || per.contains(q)
        }.take(3)
    }
    
    if (matches.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.MenuBook, 
                contentDescription = "Dictionary",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Auto-Suggest:", 
                fontSize = 11.sp, 
                fontWeight = FontWeight.Bold, 
                color = MaterialTheme.colorScheme.primary
            )
            matches.forEach { (eng, per) ->
                AssistChip(
                    onClick = { onSuggestSelected("$eng ($per)") },
                    label = { Text("$eng / $per", fontSize = 10.sp) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoCompleteTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    suggestions: List<String>,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    testTag: String = ""
) {
    var expanded by remember { mutableStateOf(false) }
    val filteredSuggestions = remember(value, suggestions) {
        if (value.trim().isEmpty()) {
            suggestions.take(6)
        } else {
            suggestions.filter { it.contains(value, ignoreCase = true) }.take(6)
        }
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                onValueChange(it)
                expanded = true
            },
            label = { Text(label) },
            placeholder = { if (placeholder.isNotEmpty()) Text(placeholder) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryEditable)
                .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )

        if (filteredSuggestions.isNotEmpty()) {
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(MaterialTheme.colorScheme.surface)
            ) {
                filteredSuggestions.forEach { suggestion ->
                    DropdownMenuItem(
                        text = { Text(suggestion, fontWeight = FontWeight.Medium, fontSize = 13.sp) },
                        onClick = {
                            onValueChange(suggestion)
                            expanded = false
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                    )
                }
            }
        }
    }
}
