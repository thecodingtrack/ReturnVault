package com.returnvault.offline.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.returnvault.offline.data.local.entity.FamilyMemberEntity
import com.returnvault.offline.data.preferences.ThemeMode
import com.returnvault.offline.data.preferences.UserPreferences
import com.returnvault.offline.data.preferences.UserPreferencesRepository
import com.returnvault.offline.data.repository.ReceiptRepository
import com.returnvault.offline.platform.ads.AdManager
import com.returnvault.offline.platform.analytics.AnalyticsTracker
import com.returnvault.offline.platform.backup.EncryptedZipBackupManager
import com.returnvault.offline.platform.billing.BillingManager
import com.returnvault.offline.platform.billing.ProProduct
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefsRepository: UserPreferencesRepository,
    private val receiptRepository: ReceiptRepository,
    private val analyticsTracker: AnalyticsTracker,
    private val billingManager: BillingManager,
    private val adManager: AdManager,
    private val backupManager: EncryptedZipBackupManager
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = prefsRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val familyMembers: StateFlow<List<FamilyMemberEntity>> = receiptRepository.observeFamilyMembers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCategories: StateFlow<List<com.returnvault.offline.data.local.entity.CustomCategoryEntity>> =
        receiptRepository.observeCustomCategories()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isPro: StateFlow<Boolean> = billingManager.isPro
    val proProducts: List<ProProduct> = billingManager.products

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun clearMessage() { _message.value = null }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepository.setThemeMode(mode) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setUseDynamicColor(enabled) }
    }

    fun setAnalyticsOptOut(optOut: Boolean) {
        viewModelScope.launch {
            prefsRepository.setAnalyticsOptOut(optOut)
            analyticsTracker.setCollectionEnabled(!optOut)
        }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setBiometricVaultLockEnabled(enabled) }
    }

    fun addFamilyMember(name: String, relationship: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            receiptRepository.addFamilyMember(name.trim(), relationship.ifBlank { "Family" })
        }
    }

    fun addCustomCategory(name: String, isHsaEligible: Boolean, defaultReturnDays: Int?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            receiptRepository.addCustomCategory(name, isHsaEligible, defaultReturnDays)
            _message.value = "Added category \"$name\"."
        }
    }

    fun deleteCustomCategory(category: com.returnvault.offline.data.local.entity.CustomCategoryEntity) {
        viewModelScope.launch {
            receiptRepository.deleteCustomCategory(category)
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch {
            prefsRepository.setHasSeenOnboarding(false)
        }
    }

    fun exportBackup(uri: Uri, password: String) {
        viewModelScope.launch {
            backupManager.exportEncryptedBackup(uri, password)
                .onSuccess { _message.value = "Encrypted AES-256 backup saved." }
                .onFailure { _message.value = "Backup failed: ${it.message}" }
        }
    }

    fun importBackup(uri: Uri, password: String) {
        viewModelScope.launch {
            backupManager.importEncryptedBackup(uri, password)
                .onSuccess { _message.value = "Backup restored. Restart app to reload database." }
                .onFailure { _message.value = "Restore failed: ${it.message}" }
        }
    }

    fun logPaywallViewed() {
        analyticsTracker.logProPaywallViewed()
    }

    fun purchasePro(productId: String) {
        billingManager.purchaseProduct(productId) { success ->
            if (success) {
                viewModelScope.launch {
                    prefsRepository.setProUnlocked(true)
                    adManager.updateProStatus(true)
                    _message.value = "ReturnVault Pro unlocked!"
                }
            }
        }
    }
}
