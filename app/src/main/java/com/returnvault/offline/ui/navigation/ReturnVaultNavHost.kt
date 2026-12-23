package com.returnvault.offline.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import com.returnvault.offline.ui.home.HomeHubRoute
import com.returnvault.offline.ui.home.HomeHubViewModel
import com.returnvault.offline.ui.hsa.HsaVaultRoute
import com.returnvault.offline.ui.hsa.HsaVaultViewModel
import com.returnvault.offline.ui.scan.ScanReceiptRoute
import com.returnvault.offline.ui.scan.ScanReceiptViewModel
import com.returnvault.offline.ui.settings.SettingsRoute
import com.returnvault.offline.ui.settings.SettingsViewModel

enum class TopLevelDestination(val label: String, val icon: ImageVector) {
    HOME("Returns", Icons.Outlined.Home),
    HSA("HSA / FSA", Icons.Outlined.MedicalServices),
    SETTINGS("Settings", Icons.Outlined.Settings)
}

/**
 * Adaptive root navigation shell using Material 3 NavigationSuiteScaffold:
 * - Compact (< 600dp phones): Bottom Navigation Bar
 * - Medium / Expanded (>= 600dp tablets, foldables, landscape): Side Navigation Rail
 */
@Composable
fun ReturnVaultAppShell(
    deepLinkRoute: String? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    var currentTab by rememberSaveable { mutableStateOf(TopLevelDestination.HOME) }
    var isShowingScan by rememberSaveable { mutableStateOf(false) }
    var openPaywallOnSettings by rememberSaveable { mutableStateOf(false) }
    var deepLinkReceiptId by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(deepLinkRoute) {
        when {
            deepLinkRoute == null -> Unit
            deepLinkRoute.startsWith("returnvault://scan") -> {
                isShowingScan = true
                onDeepLinkConsumed()
            }
            deepLinkRoute.startsWith("returnvault://hsa") -> {
                isShowingScan = false
                currentTab = TopLevelDestination.HSA
                onDeepLinkConsumed()
            }
            deepLinkRoute.startsWith("returnvault://receipt/") -> {
                val id = deepLinkRoute.removePrefix("returnvault://receipt/").toLongOrNull()
                if (id != null) {
                    isShowingScan = false
                    currentTab = TopLevelDestination.HOME
                    deepLinkReceiptId = id
                }
                onDeepLinkConsumed()
            }
            else -> onDeepLinkConsumed()
        }
    }

    if (isShowingScan) {
        val scanVm: ScanReceiptViewModel = hiltViewModel()
        ScanReceiptRoute(
            viewModel = scanVm,
            onBack = { isShowingScan = false },
            onSaved = { newId ->
                isShowingScan = false
                currentTab = TopLevelDestination.HOME
                deepLinkReceiptId = newId
            },
            onOpenPaywall = {
                isShowingScan = false
                openPaywallOnSettings = true
                currentTab = TopLevelDestination.SETTINGS
            }
        )
        return
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopLevelDestination.entries.forEach { dest ->
                item(
                    selected = currentTab == dest,
                    onClick = {
                        openPaywallOnSettings = false
                        currentTab = dest
                    },
                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                    label = { Text(dest.label) }
                )
            }
        }
    ) {
        when (currentTab) {
            TopLevelDestination.HOME -> {
                val vm: HomeHubViewModel = hiltViewModel()
                HomeHubRoute(
                    viewModel = vm,
                    deepLinkReceiptId = deepLinkReceiptId,
                    onDeepLinkConsumed = { deepLinkReceiptId = null },
                    onNavigateToScan = { isShowingScan = true }
                )
            }
            TopLevelDestination.HSA -> {
                val vm: HsaVaultViewModel = hiltViewModel()
                HsaVaultRoute(viewModel = vm)
            }
            TopLevelDestination.SETTINGS -> {
                val vm: SettingsViewModel = hiltViewModel()
                SettingsRoute(
                    viewModel = vm,
                    openPaywallInitially = openPaywallOnSettings
                )
            }
        }
    }
}
