package com.returnvault.offline

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.returnvault.offline.data.preferences.UserPreferences
import com.returnvault.offline.data.preferences.UserPreferencesRepository
import com.returnvault.offline.platform.security.SecurityChecker
import com.returnvault.offline.platform.update.InAppUpdateManager
import com.returnvault.offline.ui.components.SecurityWarningDialog
import com.returnvault.offline.ui.navigation.ReturnVaultAppShell
import com.returnvault.offline.ui.onboarding.OnboardingScreen
import com.returnvault.offline.ui.theme.ReturnVaultTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Single-activity edge-to-edge host (Android 16 / API 36 compliant).
 * Extends FragmentActivity to support BiometricPrompt cleanly.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var prefsRepository: UserPreferencesRepository
    @Inject lateinit var securityChecker: SecurityChecker
    @Inject lateinit var inAppUpdateManager: InAppUpdateManager

    private var deepLinkState = mutableStateOf<String?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Gracefully continue regardless of choice */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        deepLinkState.value = intent?.dataString
        requestNotificationPermissionIfNeeded()

        val rootCheck = securityChecker.checkDeviceIntegrity()
        inAppUpdateManager.registerListener()
        inAppUpdateManager.checkForUpdates(this)

        setContent {
            val prefs by prefsRepository.preferences.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val updateDownloaded by inAppUpdateManager.isFlexibleUpdateDownloaded.collectAsStateWithLifecycle()
            var showRootWarning by remember { mutableStateOf(rootCheck.isRooted) }
            val rootSnackbarHost = remember { SnackbarHostState() }

            LaunchedEffect(updateDownloaded) {
                if (updateDownloaded) {
                    val result = rootSnackbarHost.showSnackbar(
                        message = "Update downloaded — Restart to apply",
                        actionLabel = "Restart",
                        duration = SnackbarDuration.Indefinite
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        inAppUpdateManager.completeFlexibleUpdate()
                    }
                }
            }

            ReturnVaultTheme(
                themeMode = prefs.themeMode,
                useDynamicColor = prefs.useDynamicColor
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!prefs.hasSeenOnboarding) {
                        OnboardingScreen(
                            onFinished = {
                                lifecycleScope.launch {
                                    prefsRepository.setHasSeenOnboarding(true)
                                }
                            }
                        )
                    } else {
                        ReturnVaultAppShell(
                            deepLinkRoute = deepLinkState.value,
                            onDeepLinkConsumed = { deepLinkState.value = null }
                        )
                    }

                    if (updateDownloaded) {
                        Scaffold(
                            snackbarHost = { SnackbarHost(rootSnackbarHost) },
                            containerColor = androidx.compose.ui.graphics.Color.Transparent
                        ) { padding ->
                            Box(modifier = Modifier.padding(padding))
                        }
                    }

                    if (showRootWarning) {
                        SecurityWarningDialog(
                            reasons = rootCheck.reasons,
                            initialRestrictBiometrics = prefs.restrictBiometricsOnRooted,
                            onContinue = { restrictBio ->
                                showRootWarning = false
                                lifecycleScope.launch {
                                    prefsRepository.setRestrictBiometricsOnRooted(restrictBio)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        inAppUpdateManager.checkStalledUpdates(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        inAppUpdateManager.unregisterListener()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deepLinkState.value = intent.dataString
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
