package com.returnvault.offline.ui.hsa

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.returnvault.offline.R
import com.returnvault.offline.data.local.dao.ReceiptWithItems
import com.returnvault.offline.data.local.entity.FamilyMemberEntity
import com.returnvault.offline.data.local.entity.HsaReimbursementStatus
import com.returnvault.offline.data.local.entity.ReceiptEntity
import com.returnvault.offline.platform.export.ExportSummary
import com.returnvault.offline.platform.security.BiometricLockHelper
import com.returnvault.offline.ui.components.AdaptiveBannerAd
import com.returnvault.offline.ui.components.ReceiptUrgencyCard
import com.returnvault.offline.ui.detail.ReceiptDetailPane
import com.returnvault.offline.ui.theme.ReturnVaultTheme
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private val currencyFmt = NumberFormat.getCurrencyInstance(Locale.US)

@Composable
fun HsaVaultRoute(viewModel: HsaVaultViewModel) {
    val context = LocalContext.current
    val activity = context as? Activity
    val fragmentActivity = context as? FragmentActivity

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val receipts by viewModel.receipts.collectAsStateWithLifecycle()
    val members by viewModel.familyMembers.collectAsStateWithLifecycle()
    val selectedChip by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val taxYear by viewModel.selectedTaxYear.collectAsStateWithLifecycle()
    val selectedMemberId by viewModel.selectedMemberId.collectAsStateWithLifecycle()
    val selectedReceiptId by viewModel.selectedReceiptId.collectAsStateWithLifecycle()
    val selectedDetail by viewModel.selectedDetail.collectAsStateWithLifecycle()
    val exportResult by viewModel.exportResult.collectAsStateWithLifecycle()
    val exportMessage by viewModel.exportMessage.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val showAds by viewModel.shouldShowAds.collectAsStateWithLifecycle()
    val isRewardedReady by viewModel.isRewardedReady.collectAsStateWithLifecycle()

    var isUnlocked by remember { mutableStateOf(!prefs.biometricVaultLockEnabled) }

    // Apply FLAG_SECURE while viewing sensitive HSA/FSA Vault
    DisposableEffect(activity) {
        BiometricLockHelper.setWindowSecure(activity, true)
        onDispose { BiometricLockHelper.setWindowSecure(activity, false) }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) viewModel.exportCsv(uri) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> if (uri != null) viewModel.exportPdf(uri) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(exportMessage) {
        exportMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    if (prefs.biometricVaultLockEnabled && !isUnlocked) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text("HSA / FSA Vault Locked", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Authenticate to access tax-ready medical receipts.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = {
                    if (fragmentActivity != null && BiometricLockHelper.canAuthenticate(fragmentActivity)) {
                        BiometricLockHelper.authenticate(
                            activity = fragmentActivity,
                            onSuccess = { isUnlocked = true },
                            onError = { /* Stay locked */ }
                        )
                    } else {
                        isUnlocked = true
                    }
                }
            ) {
                Text("Unlock Vault")
            }
        }
        return
    }

    HsaVaultScreen(
        receipts = receipts,
        members = members,
        selectedChip = selectedChip,
        selectedTaxYear = taxYear,
        selectedMemberId = selectedMemberId,
        selectedReceiptId = selectedReceiptId,
        selectedDetail = selectedDetail,
        exportResult = exportResult,
        showAdsOnExportResult = showAds && !isPro,
        canOfferRewardedPdf = !isPro && isRewardedReady && activity != null,
        snackbarHostState = snackbarHostState,
        onSelectChip = viewModel::selectFilter,
        onSelectTaxYear = viewModel::selectTaxYear,
        onSelectMember = viewModel::selectMember,
        onSelectReceipt = viewModel::selectReceipt,
        onUpdateHsaStatus = viewModel::updateHsaStatus,
        onExportCsv = { csvLauncher.launch("returnvault_hsa_${taxYear}.csv") },
        onExportPdf = { pdfLauncher.launch("returnvault_hsa_packet_${taxYear}.pdf") },
        onWatchAdAndExportPdf = {
            if (activity != null) {
                viewModel.triggerRewardedAdForExport(activity) {
                    pdfLauncher.launch("returnvault_hsa_packet_${taxYear}.pdf")
                }
            }
        },
        onDismissExportResult = viewModel::dismissExportResult,
        onAddCustomField = viewModel::addCustomField,
        onDeleteCustomField = viewModel::deleteCustomField
    )
}

@Composable
fun HsaVaultScreen(
    receipts: List<ReceiptEntity>,
    members: List<FamilyMemberEntity>,
    selectedChip: HsaFilterChip,
    selectedTaxYear: Int,
    selectedMemberId: Long?,
    selectedReceiptId: Long?,
    selectedDetail: ReceiptWithItems?,
    exportResult: ExportSummary? = null,
    showAdsOnExportResult: Boolean = false,
    canOfferRewardedPdf: Boolean = false,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onSelectChip: (HsaFilterChip) -> Unit,
    onSelectTaxYear: (Int) -> Unit,
    onSelectMember: (Long?) -> Unit,
    onSelectReceipt: (Long?) -> Unit,
    onUpdateHsaStatus: (ReceiptEntity, HsaReimbursementStatus) -> Unit = { _, _ -> },
    onExportCsv: () -> Unit = {},
    onExportPdf: () -> Unit = {},
    onWatchAdAndExportPdf: () -> Unit = {},
    onDismissExportResult: () -> Unit = {},
    onAddCustomField: (Long, String, String) -> Unit = { _, _, _ -> },
    onDeleteCustomField: (com.returnvault.offline.data.local.entity.ReceiptCustomFieldEntity) -> Unit = {}
) {
    val navigator = rememberListDetailPaneScaffoldNavigator<Long>()
    val scope = rememberCoroutineScope()

    val totalEligible = receipts.sumOf { it.totalAmountCents }
    val totalReimbursed = receipts.sumOf { it.reimbursedAmountCents }
    val unclaimed = (totalEligible - totalReimbursed).coerceAtLeast(0L)

    // NO ads inside HSA/FSA Vault!
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("HSA / FSA Vault") })
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        ListDetailPaneScaffold(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            directive = navigator.scaffoldDirective,
            value = navigator.scaffoldValue,
            listPane = {
                AnimatedPane {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Tax Year $selectedTaxYear Summary",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        SummaryMetric("Eligible", currencyFmt.format(totalEligible / 100.0))
                                        SummaryMetric("Reimbursed", currencyFmt.format(totalReimbursed / 100.0))
                                        SummaryMetric("Unclaimed", currencyFmt.format(unclaimed / 100.0))
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = onExportCsv, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Outlined.Download, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("CSV")
                                        }
                                        Button(onClick = onExportPdf, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("PDF Packet")
                                        }
                                    }
                                    if (canOfferRewardedPdf) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        TextButton(
                                            onClick = onWatchAdAndExportPdf,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Watch a short ad for an extra free PDF packet")
                                        }
                                    }
                                }
                            }
                        }

                        // Tax Year chips
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf(2027, 2026, 2025)) { year ->
                                    FilterChip(
                                        selected = selectedTaxYear == year,
                                        onClick = { onSelectTaxYear(year) },
                                        label = { Text("$year") }
                                    )
                                }
                                if (members.size > 1) {
                                    items(members) { member ->
                                        FilterChip(
                                            selected = selectedMemberId == member.id,
                                            onClick = {
                                                onSelectMember(if (selectedMemberId == member.id) null else member.id)
                                            },
                                            label = { Text(member.name) }
                                        )
                                    }
                                }
                            }
                        }

                        // Category / payment / documentation chips
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(HsaFilterChip.entries) { chip ->
                                    FilterChip(
                                        selected = selectedChip == chip,
                                        onClick = { onSelectChip(chip) },
                                        label = { Text(chip.label) }
                                    )
                                }
                            }
                        }

                        items(receipts, key = { it.id }) { receipt ->
                            ReceiptUrgencyCard(
                                receipt = receipt,
                                isSelected = selectedReceiptId == receipt.id,
                                onClick = {
                                    onSelectReceipt(receipt.id)
                                    scope.launch {
                                        navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, receipt.id)
                                    }
                                }
                            )
                        }

                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.hsa_disclaimer),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            },
            detailPane = {
                AnimatedPane {
                    ReceiptDetailPane(
                        data = selectedDetail,
                        showBackButton = navigator.canNavigateBack(),
                        onBack = { scope.launch { navigator.navigateBack() } },
                        onUpdateHsaStatus = onUpdateHsaStatus,
                        onAddCustomField = onAddCustomField,
                        onDeleteCustomField = onDeleteCustomField
                    )
                }
            }
        )
    }

    if (exportResult != null) {
        AlertDialog(
            onDismissRequest = onDismissExportResult,
            title = { Text("Export Ready") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Saved ${exportResult.receiptCount} receipts totaling ${currencyFmt.format(exportResult.totalCents / 100.0)} for tax year ${exportResult.taxYear}."
                    )
                    // Banner allowed ONLY on PDF Export result screen (never inside the Vault itself)
                    AdaptiveBannerAd(showAds = showAdsOnExportResult)
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissExportResult) { Text("Done") }
            }
        )
    }
}

@Composable
private fun SummaryMetric(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
    }
}

@PreviewScreenSizes
@Composable
private fun HsaVaultPreview() {
    ReturnVaultTheme {
        HsaVaultScreen(
            receipts = emptyList(),
            members = listOf(FamilyMemberEntity(1, "Me", "Self")),
            selectedChip = HsaFilterChip.ALL,
            selectedTaxYear = 2026,
            selectedMemberId = null,
            selectedReceiptId = null,
            selectedDetail = null,
            onSelectChip = {},
            onSelectTaxYear = {},
            onSelectMember = {},
            onSelectReceipt = {}
        )
    }
}
