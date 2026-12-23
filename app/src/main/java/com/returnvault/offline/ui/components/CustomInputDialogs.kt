package com.returnvault.offline.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

val suggestedCustomFieldLabels = listOf(
    "Serial Number",
    "Store Location",
    "Warranty Plan #",
    "Card Last 4",
    "Provider / Rx #",
    "Gift Recipient",
    "Tracking #"
)

@Composable
fun AddCustomCategoryDialog(
    defaultHsaEligible: Boolean = false,
    onDismiss: () -> Unit,
    onAdd: (name: String, isHsaEligible: Boolean, defaultReturnDays: Int?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var isHsaEligible by remember { mutableStateOf(defaultHsaEligible) }
    var returnDaysText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Create any missing return or HSA/FSA category (e.g., Baby Gear, Pet Meds, Chiropractic, Power Tools).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = returnDaysText,
                    onValueChange = { returnDaysText = it.filter { c -> c.isDigit() } },
                    label = { Text("Default Return Days (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("HSA / FSA Eligible", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = isHsaEligible,
                        onCheckedChange = { isHsaEligible = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val days = returnDaysText.toIntOrNull()?.takeIf { it > 0 }
                    onAdd(name.trim(), isHsaEligible, days)
                },
                enabled = name.isNotBlank()
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddCustomFieldDialog(
    onDismiss: () -> Unit,
    onAdd: (label: String, value: String) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Field") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Add any missing detail to this receipt. Pick a suggestion or enter your own.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(suggestedCustomFieldLabels) { suggestion ->
                        FilterChip(
                            selected = label.equals(suggestion, ignoreCase = true),
                            onClick = { label = suggestion },
                            label = { Text(suggestion) }
                        )
                    }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Field Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("Value") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(label.trim(), value.trim()) },
                enabled = label.isNotBlank() && value.isNotBlank()
            ) {
                Text("Add Field")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
