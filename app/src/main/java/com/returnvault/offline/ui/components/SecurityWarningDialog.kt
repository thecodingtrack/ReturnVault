package com.returnvault.offline.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SecurityWarningDialog(
    reasons: List<String>,
    initialRestrictBiometrics: Boolean,
    onContinue: (restrictBiometrics: Boolean) -> Unit
) {
    var restrictBiometrics by remember { mutableStateOf(initialRestrictBiometrics) }

    AlertDialog(
        onDismissRequest = { onContinue(restrictBiometrics) },
        icon = {
            Icon(
                imageVector = Icons.Outlined.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary
            )
        },
        title = { Text("Device Security Notice") },
        text = {
            Column {
                Text(
                    text = "This device appears to be rooted or running a modified build. Local receipt and HSA/FSA storage encryption may be less secure on rooted devices.",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (reasons.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    reasons.forEach { reason ->
                        Text(
                            text = "• $reason",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = restrictBiometrics,
                        onCheckedChange = { restrictBiometrics = it }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Restrict biometric vault unlock on this device",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onContinue(restrictBiometrics) }) {
                Text("Continue at my own risk")
            }
        }
    )
}
