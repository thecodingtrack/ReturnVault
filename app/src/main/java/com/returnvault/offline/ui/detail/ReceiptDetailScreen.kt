package com.returnvault.offline.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.returnvault.offline.data.local.dao.ReceiptWithItems
import com.returnvault.offline.data.local.entity.HsaReimbursementStatus
import com.returnvault.offline.data.local.entity.ReceiptCustomFieldEntity
import com.returnvault.offline.data.local.entity.ReceiptEntity
import com.returnvault.offline.data.local.entity.ReturnStatus
import com.returnvault.offline.domain.rules.ReturnWindowCalculator
import com.returnvault.offline.ui.components.AddCustomFieldDialog
import com.returnvault.offline.ui.theme.ReturnVaultTheme
import java.io.File
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val currencyFmt = NumberFormat.getCurrencyInstance(Locale.US)
private val fullDateFmt = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US)

@Composable
fun ReceiptDetailPane(
    data: ReceiptWithItems?,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onUpdateReturnStatus: (ReceiptEntity, ReturnStatus) -> Unit = { _, _ -> },
    onUpdateHsaStatus: (ReceiptEntity, HsaReimbursementStatus) -> Unit = { _, _ -> },
    onDelete: (ReceiptEntity) -> Unit = {},
    onAddCustomField: (Long, String, String) -> Unit = { _, _, _ -> },
    onDeleteCustomField: (ReceiptCustomFieldEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showReturnDeskMode by rememberSaveable { mutableStateOf(false) }
    var showAddFieldDialog by rememberSaveable { mutableStateOf(false) }

    if (data == null) {
        Box(
            modifier = modifier.fillMaxSize().padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Outlined.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Select a receipt to inspect return deadlines, OCR text, or open Return Desk Mode.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val receipt = data.receipt
    val purchaseDate = LocalDate.ofEpochDay(receipt.purchaseDateEpochDay)
    val deadline = receipt.returnDeadlineEpochDay?.let { LocalDate.ofEpochDay(it) }
    val warrantyEnd = receipt.warrantyEndEpochDay?.let { LocalDate.ofEpochDay(it) }
    val daysLeft = ReturnWindowCalculator.daysRemaining(deadline)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Column {
                        Text(
                            text = receipt.retailerName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = receipt.title,
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                }
                IconButton(onClick = { onDelete(receipt) }) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete receipt",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Instant Return Desk Mode button — zero ads!
            Button(
                onClick = { showReturnDeskMode = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.QrCode2, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Return Desk Mode")
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Key dates & totals card
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailRow("Total Amount", currencyFmt.format(receipt.totalAmountCents / 100.0), bold = true)
                    DetailRow("Order / Receipt #", receipt.orderNumber.ifBlank { "Not captured" })
                    DetailRow("Purchase Date", purchaseDate.format(fullDateFmt))
                    DetailRow(
                        "Return Cutoff",
                        when {
                            receipt.isOpenEndedReturn -> "Open-ended guarantee"
                            deadline != null -> "${deadline.format(fullDateFmt)} (${daysLeft ?: 0}d left)"
                            else -> "None"
                        }
                    )
                    if (warrantyEnd != null) {
                        DetailRow("Warranty Ends", warrantyEnd.format(fullDateFmt))
                    }
                    if (receipt.ruleExplanation.isNotBlank()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = receipt.ruleExplanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Return status quick toggles
            Text("Return Status", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ReturnStatus.ACTIVE, ReturnStatus.RETURNED, ReturnStatus.KEEPING).forEach { status ->
                    FilterChip(
                        selected = receipt.returnStatus == status,
                        onClick = { onUpdateReturnStatus(receipt, status) },
                        label = { Text(status.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            // HSA / FSA reimbursement state tracking if eligible
            if (receipt.isHsaEligible) {
                Spacer(modifier = Modifier.height(16.dp))
                Text("HSA / FSA Reimbursement", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        HsaReimbursementStatus.UNCLAIMED to "Unclaimed",
                        HsaReimbursementStatus.PARTIALLY_REIMBURSED to "Partial",
                        HsaReimbursementStatus.FULLY_REIMBURSED to "Reimbursed"
                    ).forEach { (status, label) ->
                        FilterChip(
                            selected = receipt.hsaReimbursementStatus == status,
                            onClick = { onUpdateHsaStatus(receipt, status) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Itemized Line-Item Splits
            if (data.items.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Itemized Splits (${data.items.size})", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.description, style = MaterialTheme.typography.bodyLarge)
                                    val tag = if (item.isHsaEligible) "HSA/FSA · ${item.hsaCategory.label}" else item.category
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = currencyFmt.format(item.amountCents / 100.0),
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }

            // Receipt Photo preview if present
            val imageFile = receipt.imagePath?.let { File(it) }
            if (imageFile != null && imageFile.exists()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Captured Receipt", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                AsyncImage(
                    model = imageFile,
                    contentDescription = "Receipt photo",
                    modifier = Modifier.fillMaxWidth().height(260.dp)
                )
            }

            // On-device OCR raw text
            if (receipt.ocrRawText.isNotBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Indexed OCR Text (Local FTS4)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = receipt.ocrRawText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // User-defined Custom Fields
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Custom Fields", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showAddFieldDialog = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text("Add Field")
                }
            }
            if (data.customFields.isEmpty()) {
                Text(
                    text = "Add any missing detail like Serial Number, Store Location, Warranty Plan #, or Provider.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        data.customFields.forEach { field ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = field.fieldLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = field.fieldValue,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                IconButton(onClick = { onDeleteCustomField(field) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Remove ${field.fieldLabel}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    if (showAddFieldDialog) {
        AddCustomFieldDialog(
            onDismiss = { showAddFieldDialog = false },
            onAdd = { label, value ->
                onAddCustomField(receipt.id, label, value)
                showAddFieldDialog = false
            }
        )
    }

    if (showReturnDeskMode) {
        ReturnDeskDialog(
            receipt = receipt,
            onDismiss = { showReturnDeskMode = false }
        )
    }
}

@Composable
private fun ReturnDeskDialog(
    receipt: ReceiptEntity,
    onDismiss: () -> Unit
) {
    val purchaseDate = LocalDate.ofEpochDay(receipt.purchaseDateEpochDay)
    val deadline = receipt.returnDeadlineEpochDay?.let { LocalDate.ofEpochDay(it) }

    // High-contrast, ad-free customer service desk view
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.White,
            contentColor = Color.Black
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RETURN DESK MODE",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF006B5E)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close Return Desk", tint = Color.Black)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = receipt.retailerName.uppercase(Locale.US),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = receipt.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.DarkGray,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))

                // Prominent Order / Receipt Number box for associate scanning/typing
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp)
                        .background(Color(0xFFF2F5F4), MaterialTheme.shapes.medium)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "ORDER / RECEIPT NUMBER",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = receipt.orderNumber.ifBlank { "MANUAL RECEIPT" },
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.Black,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Purchase Date: ${purchaseDate.format(fullDateFmt)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (receipt.isOpenEndedReturn) {
                        "Policy: Open-ended Satisfaction Guarantee"
                    } else {
                        "Return Cutoff: ${deadline?.format(fullDateFmt) ?: "N/A"}"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF006B5E)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Total Paid: ${currencyFmt.format(receipt.totalAmountCents / 100.0)}",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.Black
                )

                val imageFile = receipt.imagePath?.let { File(it) }
                if (imageFile != null && imageFile.exists()) {
                    Spacer(modifier = Modifier.height(20.dp))
                    AsyncImage(
                        model = imageFile,
                        contentDescription = "High-res receipt for return desk",
                        modifier = Modifier.fillMaxWidth().height(280.dp)
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))
                OutlinedButton(onClick = onDismiss) {
                    Text("Done", color = Color(0xFF006B5E))
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (bold) {
                MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ReceiptDetailPreview() {
    ReturnVaultTheme {
        ReceiptDetailPane(
            data = ReceiptWithItems(
                receipt = ReceiptEntity(
                    id = 1,
                    title = "Sony WH-1000XM5",
                    retailerId = "best_buy",
                    retailerName = "Best Buy",
                    orderNumber = "BBY01-806944210",
                    purchaseDateEpochDay = LocalDate.now().minusDays(10).toEpochDay(),
                    returnDeadlineEpochDay = LocalDate.now().plusDays(5).toEpochDay(),
                    totalAmountCents = 32999,
                    ruleExplanation = "Best Buy standard 15-day return window."
                ),
                items = emptyList()
            ),
            showBackButton = true
        )
    }
}
