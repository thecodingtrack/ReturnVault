package com.returnvault.offline.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.returnvault.offline.data.local.dao.ReceiptWithItems
import com.returnvault.offline.data.local.entity.HsaReimbursementStatus
import com.returnvault.offline.data.local.entity.ReceiptEntity
import com.returnvault.offline.data.local.entity.ReturnStatus
import com.returnvault.offline.ui.components.AdaptiveBannerAd
import com.returnvault.offline.ui.components.ReceiptUrgencyCard
import com.returnvault.offline.ui.components.ReturnVaultLogo
import com.returnvault.offline.ui.detail.ReceiptDetailPane
import com.returnvault.offline.ui.theme.ReturnVaultTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun HomeHubRoute(
    viewModel: HomeHubViewModel,
    deepLinkReceiptId: Long? = null,
    onDeepLinkConsumed: () -> Unit = {},
    onNavigateToScan: () -> Unit
) {
    val receipts by viewModel.receipts.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedId by viewModel.selectedReceiptId.collectAsStateWithLifecycle()
    val selectedDetail by viewModel.selectedReceiptDetail.collectAsStateWithLifecycle()
    val showAds by viewModel.shouldShowAds.collectAsStateWithLifecycle()

    HomeHubScreen(
        receipts = receipts,
        searchQuery = query,
        selectedFilter = filter,
        selectedReceiptId = selectedId,
        selectedDetail = selectedDetail,
        showAds = showAds,
        deepLinkReceiptId = deepLinkReceiptId,
        onDeepLinkConsumed = onDeepLinkConsumed,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onFilterChange = viewModel::onFilterChange,
        onSelectReceipt = viewModel::selectReceipt,
        onNavigateToScan = onNavigateToScan,
        onUpdateReturnStatus = viewModel::updateReturnStatus,
        onUpdateHsaStatus = viewModel::updateHsaStatus,
        onDeleteReceipt = viewModel::deleteReceipt,
        onAddCustomField = viewModel::addCustomField,
        onDeleteCustomField = viewModel::deleteCustomField
    )
}

@Composable
fun HomeHubScreen(
    receipts: List<ReceiptEntity>,
    searchQuery: String,
    selectedFilter: HomeUrgencyFilter,
    selectedReceiptId: Long?,
    selectedDetail: ReceiptWithItems?,
    showAds: Boolean,
    deepLinkReceiptId: Long? = null,
    onDeepLinkConsumed: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (HomeUrgencyFilter) -> Unit,
    onSelectReceipt: (Long?) -> Unit,
    onNavigateToScan: () -> Unit,
    onUpdateReturnStatus: (ReceiptEntity, ReturnStatus) -> Unit = { _, _ -> },
    onUpdateHsaStatus: (ReceiptEntity, HsaReimbursementStatus) -> Unit = { _, _ -> },
    onDeleteReceipt: (ReceiptEntity) -> Unit = {},
    onAddCustomField: (Long, String, String) -> Unit = { _, _, _ -> },
    onDeleteCustomField: (com.returnvault.offline.data.local.entity.ReceiptCustomFieldEntity) -> Unit = {}
) {
    val navigator = rememberListDetailPaneScaffoldNavigator<Long>()
    val scope = rememberCoroutineScope()

    LaunchedEffect(deepLinkReceiptId) {
        if (deepLinkReceiptId != null) {
            onSelectReceipt(deepLinkReceiptId)
            navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, deepLinkReceiptId)
            onDeepLinkConsumed()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReturnVaultLogo(size = 30.dp)
                        Text("ReturnVault")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNavigateToScan,
                icon = { Icon(Icons.Outlined.DocumentScanner, contentDescription = null) },
                text = { Text("Scan Receipt") }
            )
        },
        bottomBar = {
            // Single compact adaptive banner only at bottom of Home Hub
            AdaptiveBannerAd(showAds = showAds)
        }
    ) { innerPadding ->
        ListDetailPaneScaffold(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            directive = navigator.scaffoldDirective,
            value = navigator.scaffoldValue,
            listPane = {
                AnimatedPane {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Search OCR text, store, order #…") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        )

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(HomeUrgencyFilter.entries) { filterOption ->
                                FilterChip(
                                    selected = selectedFilter == filterOption,
                                    onClick = { onFilterChange(filterOption) },
                                    label = { Text(filterOption.label) }
                                )
                            }
                        }

                        if (receipts.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "No receipts match this filter",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tap Scan Receipt to capture a receipt locally with on-device OCR.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 4.dp,
                                    bottom = 96.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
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
                        onUpdateReturnStatus = onUpdateReturnStatus,
                        onUpdateHsaStatus = onUpdateHsaStatus,
                        onDelete = { r ->
                            onDeleteReceipt(r)
                            if (navigator.canNavigateBack()) {
                                scope.launch { navigator.navigateBack() }
                            }
                        },
                        onAddCustomField = onAddCustomField,
                        onDeleteCustomField = onDeleteCustomField
                    )
                }
            }
        )
    }
}

@PreviewScreenSizes
@Composable
private fun HomeHubPreview() {
    val today = LocalDate.now()
    val sample = listOf(
        ReceiptEntity(
            id = 1,
            title = "Sony WH-1000XM5 Headphones",
            retailerId = "best_buy",
            retailerName = "Best Buy",
            purchaseDateEpochDay = today.minusDays(10).toEpochDay(),
            returnDeadlineEpochDay = today.plusDays(5).toEpochDay(),
            totalAmountCents = 32999
        ),
        ReceiptEntity(
            id = 2,
            title = "Apple AirPods Pro",
            retailerId = "target",
            retailerName = "Target",
            purchaseDateEpochDay = LocalDate.of(2026, 12, 10).toEpochDay(),
            returnDeadlineEpochDay = LocalDate.of(2027, 1, 8).toEpochDay(),
            totalAmountCents = 18999
        )
    )
    ReturnVaultTheme {
        HomeHubScreen(
            receipts = sample,
            searchQuery = "",
            selectedFilter = HomeUrgencyFilter.ALL,
            selectedReceiptId = 1,
            selectedDetail = ReceiptWithItems(sample.first(), emptyList()),
            showAds = false,
            onSearchQueryChange = {},
            onFilterChange = {},
            onSelectReceipt = {},
            onNavigateToScan = {}
        )
    }
}
