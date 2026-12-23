package com.returnvault.offline.ui.settings

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.returnvault.offline.data.local.entity.CustomCategoryEntity
import com.returnvault.offline.data.local.entity.FamilyMemberEntity
import com.returnvault.offline.data.preferences.ThemeMode
import com.returnvault.offline.data.preferences.UserPreferences
import com.returnvault.offline.platform.billing.ProProduct
import com.returnvault.offline.ui.components.AddCustomCategoryDialog
import com.returnvault.offline.ui.components.ReturnVaultLogo
import com.returnvault.offline.ui.theme.ReturnVaultTheme

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    openPaywallInitially: Boolean = false
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val members by viewModel.familyMembers.collectAsStateWithLifecycle()
    val customCategories by viewModel.customCategories.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val msg by viewModel.message.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(msg) {
        msg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> pendingExportUri = uri }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> pendingRestoreUri = uri }

    SettingsScreen(
        preferences = prefs,
        familyMembers = members,
        customCategories = customCategories,
        isPro = isPro,
        proProducts = viewModel.proProducts,
        openPaywallInitially = openPaywallInitially,
        snackbarHostState = snackbarHostState,
        onThemeModeChange = viewModel::setThemeMode,
        onDynamicColorChange = viewModel::setUseDynamicColor,
        onAnalyticsOptOutChange = viewModel::setAnalyticsOptOut,
        onBiometricLockChange = viewModel::setBiometricLock,
        onAddFamilyMember = viewModel::addFamilyMember,
        onAddCustomCategory = viewModel::addCustomCategory,
        onDeleteCustomCategory = viewModel::deleteCustomCategory,
        onReplayOnboarding = viewModel::replayOnboarding,
        onStartExportBackup = { exportZipLauncher.launch("returnvault_backup.zip") },
        onStartImportBackup = { importZipLauncher.launch(arrayOf("application/zip")) },
        onPaywallViewed = viewModel::logPaywallViewed,
        onPurchasePro = viewModel::purchasePro
    )

    if (pendingExportUri != null) {
        PasswordDialog(
            title = "Encrypt Local Backup",
            confirmLabel = "Export ZIP",
            onDismiss = { pendingExportUri = null },
            onConfirm = { pw ->
                viewModel.exportBackup(pendingExportUri!!, pw)
                pendingExportUri = null
            }
        )
    }

    if (pendingRestoreUri != null) {
        PasswordDialog(
            title = "Restore Encrypted Backup",
            confirmLabel = "Restore",
            onDismiss = { pendingRestoreUri = null },
            onConfirm = { pw ->
                viewModel.importBackup(pendingRestoreUri!!, pw)
                pendingRestoreUri = null
            }
        )
    }
}

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    familyMembers: List<FamilyMemberEntity>,
    customCategories: List<CustomCategoryEntity> = emptyList(),
    isPro: Boolean,
    proProducts: List<ProProduct>,
    openPaywallInitially: Boolean = false,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onDynamicColorChange: (Boolean) -> Unit = {},
    onAnalyticsOptOutChange: (Boolean) -> Unit = {},
    onBiometricLockChange: (Boolean) -> Unit = {},
    onAddFamilyMember: (String, String) -> Unit = { _, _ -> },
    onAddCustomCategory: (String, Boolean, Int?) -> Unit = { _, _, _ -> },
    onDeleteCustomCategory: (CustomCategoryEntity) -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    onStartExportBackup: () -> Unit = {},
    onStartImportBackup: () -> Unit = {},
    onPaywallViewed: () -> Unit = {},
    onPurchasePro: (String) -> Unit = {}
) {
    var showPaywall by remember { mutableStateOf(openPaywallInitially) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var newMemberName by remember { mutableStateOf("") }

    LaunchedEffect(showPaywall) {
        if (showPaywall) onPaywallViewed()
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Settings") }) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Pro Upgrade card
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isPro) "ReturnVault Pro Active" else "Upgrade to ReturnVault Pro",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isPro) {
                                "Ad-free, unlimited receipts, multi-family HSA exports, and encrypted ZIP backups unlocked."
                            } else {
                                "Remove ads, unlock unlimited receipts (free tier: 25), bulk IRS PDF packets, and encrypted local backups."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!isPro) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(onClick = { showPaywall = true }) {
                                Text("View Pro Plans")
                            }
                        }
                    }
                }

                // Appearance (Light / Dark / System + Dynamic Color)
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Appearance", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = preferences.themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    label = { Text(mode.label.substringBefore(" ")) }
                                )
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Use Wallpaper Colors", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Off uses ReturnVault Deep Emerald Brand Theme",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = preferences.useDynamicColor,
                                    onCheckedChange = onDynamicColorChange
                                )
                            }
                        }
                    }
                }

                // Privacy & Security
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Privacy & Security", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Biometric HSA/FSA Lock", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Require biometrics & FLAG_SECURE inside vault",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.biometricVaultLockEnabled,
                                onCheckedChange = onBiometricLockChange
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Opt out of anonymous analytics", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Receipt OCR text, amounts & HSA notes are never sent",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.analyticsOptOut,
                                onCheckedChange = onAnalyticsOptOutChange
                            )
                        }
                    }
                }

                // Zero-Cloud Encrypted Backup
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Zero-Cloud Encrypted Backup", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Export or restore your local Room database and receipt images in an AES-256 password-protected .zip file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onStartExportBackup, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Outlined.Backup, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export")
                            }
                            OutlinedButton(onClick = onStartImportBackup, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Outlined.Restore, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restore")
                            }
                        }
                    }
                }

                // Family Members for HSA/FSA
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("HSA / FSA Family Members (${familyMembers.size})", style = MaterialTheme.typography.titleMedium)
                        familyMembers.forEach { member ->
                            Text("• ${member.name} (${member.relationship})", style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newMemberName,
                                onValueChange = { newMemberName = it },
                                label = { Text("Add member name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                onAddFamilyMember(newMemberName, "Dependent")
                                newMemberName = ""
                            }) {
                                Text("Add")
                            }
                        }
                    }
                }

                // Custom Categories Management
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Custom Categories (${customCategories.size})", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { showAddCategoryDialog = true }) {
                                Icon(Icons.Outlined.Add, contentDescription = null)
                                Text("Add")
                            }
                        }
                        if (customCategories.isEmpty()) {
                            Text(
                                text = "Add any missing receipt or HSA/FSA categories (e.g., Baby Gear, Pet Meds, Power Tools).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            customCategories.forEach { cat ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val meta = buildList {
                                        if (cat.isHsaEligible) add("HSA/FSA")
                                        cat.defaultReturnDays?.let { add("${it}d return") }
                                    }.joinToString(" · ")
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cat.name, style = MaterialTheme.typography.bodyMedium)
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDeleteCustomCategory(cat) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ${cat.name}")
                                    }
                                }
                            }
                        }
                    }
                }

                // About Card with ReturnVaultLogo + Replay Welcome Walkthrough
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ReturnVaultLogo(size = 48.dp)
                            Column {
                                Text("ReturnVault Offline", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    text = "v1.0.0 · 2026–2027 US Retailer Rules\nAll receipts & OCR stay 100% on-device.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onReplayOnboarding,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Replay Welcome Walkthrough")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showAddCategoryDialog) {
        AddCustomCategoryDialog(
            onDismiss = { showAddCategoryDialog = false },
            onAdd = { name, hsaEligible, returnDays ->
                onAddCustomCategory(name, hsaEligible, returnDays)
                showAddCategoryDialog = false
            }
        )
    }

    if (showPaywall) {
        AlertDialog(
            onDismissRequest = { showPaywall = false },
            title = { Text("ReturnVault Pro") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Unlock unlimited receipts, ad-free experience, multi-member HSA exports & AES-256 backups.")
                    proProducts.forEach { product ->
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(product.title, style = MaterialTheme.typography.titleSmall)
                                    Text(product.priceDisplay, style = MaterialTheme.typography.bodySmall)
                                }
                                Button(onClick = {
                                    onPurchasePro(product.id)
                                    showPaywall = false
                                }) {
                                    Text("Unlock")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPaywall = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun PasswordDialog(
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Backup Password (min 6 chars)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password) },
                enabled = password.length >= 6
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@PreviewScreenSizes
@Composable
private fun SettingsPreview() {
    ReturnVaultTheme {
        SettingsScreen(
            preferences = UserPreferences(),
            familyMembers = listOf(FamilyMemberEntity(1, "Me", "Self")),
            isPro = false,
            proProducts = listOf(
                ProProduct("life", "Pro Lifetime", "$14.99 one-time"),
                ProProduct("annual", "Pro Annual", "$9.99/yr · 7-day trial")
            )
        )
    }
}
