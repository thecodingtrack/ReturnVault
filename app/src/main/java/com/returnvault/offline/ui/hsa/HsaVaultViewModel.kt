package com.returnvault.offline.ui.hsa

import android.app.Activity
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.returnvault.offline.data.local.dao.ReceiptWithItems
import com.returnvault.offline.data.local.entity.FamilyMemberEntity
import com.returnvault.offline.data.local.entity.HsaCategory
import com.returnvault.offline.data.local.entity.HsaPaymentSource
import com.returnvault.offline.data.local.entity.HsaReimbursementStatus
import com.returnvault.offline.data.local.entity.ReceiptCustomFieldEntity
import com.returnvault.offline.data.local.entity.ReceiptEntity
import com.returnvault.offline.data.preferences.UserPreferences
import com.returnvault.offline.data.preferences.UserPreferencesRepository
import com.returnvault.offline.data.repository.ReceiptRepository
import com.returnvault.offline.platform.ads.AdManager
import com.returnvault.offline.platform.analytics.AnalyticsTracker
import com.returnvault.offline.platform.billing.BillingManager
import com.returnvault.offline.platform.export.ExportSummary
import com.returnvault.offline.platform.export.HsaExportGenerator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class HsaFilterChip(val label: String) {
    ALL("All HSA/FSA"),
    HSA_PAID("HSA-Paid"),
    REIMBURSE_LATER("Reimburse Later"),
    PENDING_DOCS("Pending Docs"),
    VISION("Vision"),
    DENTAL("Dental"),
    OTC_MEDS("OTC Meds")
}

@HiltViewModel
class HsaVaultViewModel @Inject constructor(
    private val repository: ReceiptRepository,
    private val exportGenerator: HsaExportGenerator,
    private val prefsRepository: UserPreferencesRepository,
    private val analyticsTracker: AnalyticsTracker,
    private val adManager: AdManager,
    private val billingManager: BillingManager
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(HsaFilterChip.ALL)
    val selectedFilter: StateFlow<HsaFilterChip> = _selectedFilter

    private val _selectedTaxYear = MutableStateFlow(LocalDate.now().year)
    val selectedTaxYear: StateFlow<Int> = _selectedTaxYear

    private val _selectedMemberId = MutableStateFlow<Long?>(null)
    val selectedMemberId: StateFlow<Long?> = _selectedMemberId

    private val _selectedReceiptId = MutableStateFlow<Long?>(null)
    val selectedReceiptId: StateFlow<Long?> = _selectedReceiptId

    private val _exportResult = MutableStateFlow<ExportSummary?>(null)
    val exportResult: StateFlow<ExportSummary?> = _exportResult

    private val _exportMessage = MutableStateFlow<String?>(null)
    val exportMessage: StateFlow<String?> = _exportMessage

    val preferences: StateFlow<UserPreferences> = prefsRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val familyMembers: StateFlow<List<FamilyMemberEntity>> = repository.observeFamilyMembers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isPro: StateFlow<Boolean> = billingManager.isPro
    val shouldShowAds: StateFlow<Boolean> = adManager.shouldShowAds
    val isRewardedReady: StateFlow<Boolean> = adManager.isRewardedReady

    val receipts: StateFlow<List<ReceiptEntity>> = combine(
        repository.observeHsaReceipts(),
        _selectedFilter,
        _selectedTaxYear,
        _selectedMemberId
    ) { all, chip, year, memberId ->
        all.filter { r ->
            if (r.taxYear != year) return@filter false
            if (memberId != null && r.familyMemberId != memberId) return@filter false
            when (chip) {
                HsaFilterChip.ALL -> true
                HsaFilterChip.HSA_PAID -> r.hsaPaymentSource == HsaPaymentSource.HSA_PAID
                HsaFilterChip.REIMBURSE_LATER -> r.hsaPaymentSource == HsaPaymentSource.REIMBURSE_LATER
                HsaFilterChip.PENDING_DOCS -> r.hsaReimbursementStatus == HsaReimbursementStatus.PENDING_DOCUMENTATION
                HsaFilterChip.VISION -> r.hsaCategory == HsaCategory.VISION
                HsaFilterChip.DENTAL -> r.hsaCategory == HsaCategory.DENTAL
                HsaFilterChip.OTC_MEDS -> r.hsaCategory == HsaCategory.OTC_MEDS
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedDetail: StateFlow<ReceiptWithItems?> = _selectedReceiptId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeReceiptWithItems(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun selectFilter(chip: HsaFilterChip) { _selectedFilter.value = chip }
    fun selectTaxYear(year: Int) { _selectedTaxYear.value = year }
    fun selectMember(id: Long?) { _selectedMemberId.value = id }
    fun selectReceipt(id: Long?) { _selectedReceiptId.value = id }
    fun dismissExportResult() { _exportResult.value = null }
    fun clearMessage() { _exportMessage.value = null }

    fun updateHsaStatus(receipt: ReceiptEntity, status: HsaReimbursementStatus) {
        viewModelScope.launch {
            val amount = if (status == HsaReimbursementStatus.FULLY_REIMBURSED) receipt.totalAmountCents else receipt.reimbursedAmountCents
            repository.updateReceipt(receipt.copy(hsaReimbursementStatus = status, reimbursedAmountCents = amount))
        }
    }

    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            val memberMap = familyMembers.value.associateBy { it.id }
            val result = exportGenerator.exportCsvLedger(uri, receipts.value, memberMap, _selectedTaxYear.value)
            result.onSuccess { summary ->
                analyticsTracker.logHsaExportGenerated()
                _exportResult.value = summary
                _exportMessage.value = "CSV ledger exported (${summary.receiptCount} receipts)."
            }.onFailure {
                _exportMessage.value = "CSV export failed: ${it.message}"
            }
        }
    }

    fun exportPdf(uri: Uri) {
        viewModelScope.launch {
            val memberMap = familyMembers.value.associateBy { it.id }
            val result = exportGenerator.exportMergedPdfPacket(uri, receipts.value, memberMap, _selectedTaxYear.value)
            result.onSuccess { summary ->
                analyticsTracker.logHsaExportGenerated()
                _exportResult.value = summary
                _exportMessage.value = "PDF packet exported (${summary.receiptCount} receipts)."
            }.onFailure {
                _exportMessage.value = "PDF export failed: ${it.message}"
            }
        }
    }

    fun triggerRewardedAdForExport(activity: Activity, onUnlocked: () -> Unit) {
        adManager.showRewardedAd(
            activity = activity,
            onRewardEarned = {
                analyticsTracker.logAdRewardedCompleted()
                onUnlocked()
            }
        )
    }

    fun addCustomField(receiptId: Long, label: String, value: String) {
        viewModelScope.launch {
            repository.addCustomField(receiptId, label, value)
        }
    }

    fun deleteCustomField(field: ReceiptCustomFieldEntity) {
        viewModelScope.launch {
            repository.deleteCustomField(field)
        }
    }
}
