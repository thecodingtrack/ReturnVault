package com.returnvault.offline.platform.update

import android.app.Activity
import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InAppUpdateManager @Inject constructor(
    @ApplicationContext context: Context
) {
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(context)

    private val _isFlexibleUpdateDownloaded = MutableStateFlow(false)
    val isFlexibleUpdateDownloaded: StateFlow<Boolean> = _isFlexibleUpdateDownloaded.asStateFlow()

    private val installStateListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) {
            _isFlexibleUpdateDownloaded.value = true
        }
    }

    fun registerListener() {
        runCatching { appUpdateManager.registerListener(installStateListener) }
    }

    fun unregisterListener() {
        runCatching { appUpdateManager.unregisterListener(installStateListener) }
    }

    /**
     * Checks Play Core for updates.
     * - updatePriority >= 4 triggers IMMEDIATE update
     * - Otherwise triggers FLEXIBLE update
     */
    fun checkForUpdates(activity: Activity, requestCode: Int = REQUEST_CODE_UPDATE) {
        runCatching {
            appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
                handleAppUpdateInfo(activity, info, requestCode)
            }
        }
    }

    /**
     * Called from onResume to resume stalled Immediate updates or surface downloaded Flexible updates.
     */
    fun checkStalledUpdates(activity: Activity, requestCode: Int = REQUEST_CODE_UPDATE) {
        runCatching {
            appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
                if (info.installStatus() == InstallStatus.DOWNLOADED) {
                    _isFlexibleUpdateDownloaded.value = true
                } else if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
                    startUpdate(activity, info, AppUpdateType.IMMEDIATE, requestCode)
                }
            }
        }
    }

    fun completeFlexibleUpdate() {
        runCatching { appUpdateManager.completeUpdate() }
        _isFlexibleUpdateDownloaded.value = false
    }

    private fun handleAppUpdateInfo(activity: Activity, info: AppUpdateInfo, requestCode: Int) {
        if (info.updateAvailability() != UpdateAvailability.UPDATE_AVAILABLE) return
        val updateType = if (info.updatePriority() >= HIGH_PRIORITY_THRESHOLD &&
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
        ) {
            AppUpdateType.IMMEDIATE
        } else if (info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
            AppUpdateType.FLEXIBLE
        } else {
            return
        }
        startUpdate(activity, info, updateType, requestCode)
    }

    private fun startUpdate(activity: Activity, info: AppUpdateInfo, type: Int, requestCode: Int) {
        runCatching {
            appUpdateManager.startUpdateFlowForResult(
                info,
                activity,
                AppUpdateOptions.newBuilder(type).build(),
                requestCode
            )
        }
    }

    companion object {
        const val HIGH_PRIORITY_THRESHOLD = 4
        const val REQUEST_CODE_UPDATE = 9401
    }
}
