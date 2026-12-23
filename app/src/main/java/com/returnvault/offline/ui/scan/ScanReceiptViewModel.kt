package com.returnvault.offline.ui.scan

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.returnvault.offline.data.local.entity.CustomCategoryEntity
import com.returnvault.offline.data.local.entity.FamilyMemberEntity
import com.returnvault.offline.data.local.entity.HsaCategory
import com.returnvault.offline.data.local.entity.HsaPaymentSource
import com.returnvault.offline.data.local.entity.HsaReimbursementStatus
import com.returnvault.offline.data.local.entity.ReceiptCustomFieldEntity
import com.returnvault.offline.data.local.entity.ReceiptEntity
import com.returnvault.offline.data.local.entity.ReceiptItemEntity
import com.returnvault.offline.data.repository.ReceiptRepository
import com.returnvault.offline.domain.rules.ItemCategory
import com.returnvault.offline.domain.rules.RetailerRuleDto
import com.returnvault.offline.domain.rules.ReturnWindowCalculator
import com.returnvault.offline.ocr.OcrWorker
import com.returnvault.offline.platform.analytics.AnalyticsTracker
import com.returnvault.offline.platform.billing.BillingManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import javax.inject.Inject

data class DraftSplitItem(
    val description: String = "",
    val amountText: String = "",
    val category: ItemCategory = ItemCategory.GENERAL,
    val isHsaEligible: Boolean = false,
    val hsaCategory: HsaCategory = HsaCategory.OTC_MEDS
)

data class DraftCustomField(
    val label: String,
    val value: String
)

@HiltViewModel
class ScanReceiptViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ReceiptRepository,
    private val analyticsTracker: AnalyticsTracker,
    private val billingManager: BillingManager
) : ViewModel() {

    private val _rules = MutableStateFlow<List<RetailerRuleDto>>(emptyList())
    val rules: StateFlow<List<RetailerRuleDto>> = _rules

    val familyMembers: StateFlow<List<FamilyMemberEntity>> = repository.observeFamilyMembers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCategories: StateFlow<List<CustomCategoryEntity>> = repository.observeCustomCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _savedImagePath = MutableStateFlow<String?>(null)
    val savedImagePath: StateFlow<String?> = _savedImagePath

    private val _savedPdfPath = MutableStateFlow<String?>(null)
    val savedPdfPath: StateFlow<String?> = _savedPdfPath

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    init {
        viewModelScope.launch {
            _rules.value = repository.getBundledRetailerRules()
        }
    }

    fun addCustomCategory(
        name: String,
        isHsaEligible: Boolean,
        defaultReturnDays: Int?
    ) {
        viewModelScope.launch {
            repository.addCustomCategory(name, isHsaEligible, defaultReturnDays)
            _statusMessage.value = "Added category \"$name\""
        }
    }

    fun copyUriToInternalReceipts(uri: Uri, isPdf: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "receipts").apply { mkdirs() }
                val ext = if (isPdf) "pdf" else "jpg"
                val dest = File(dir, "receipt_${System.currentTimeMillis()}.$ext")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { out -> input.copyTo(out) }
                } ?: error("Unable to read selected file.")
                if (isPdf) {
                    _savedPdfPath.value = dest.absolutePath
                } else {
                    _savedImagePath.value = dest.absolutePath
                }
            }.onFailure {
                _statusMessage.value = "Failed to import file: ${it.message}"
            }
        }
    }

    fun setCapturedImageFile(path: String) {
        _savedImagePath.value = path
    }

    fun clearMessage() { _statusMessage.value = null }

    fun saveReceipt(
        title: String,
        retailerId: String,
        orderNumber: String,
        amountText: String,
        purchaseDate: LocalDate,
        category: ItemCategory,
        customCategoryName: String?,
        customCategoryReturnDays: Int?,
        isMember: Boolean,
        manualDeadline: LocalDate?,
        isHsaEligible: Boolean,
        hsaPaymentSource: HsaPaymentSource,
        hsaCategory: HsaCategory,
        familyMemberId: Long?,
        notes: String,
        splitItems: List<DraftSplitItem>,
        customFields: List<DraftCustomField>,
        onSaved: (Long) -> Unit,
        onLimitReached: () -> Unit
    ) {
        viewModelScope.launch {
            val activeCount = repository.getActiveCount()
            if (!billingManager.canAddMoreReceipts(activeCount)) {
                onLimitReached()
                return@launch
            }

            val ruleList = _rules.value.ifEmpty { repository.getBundledRetailerRules() }
            val rule = ruleList.firstOrNull { it.id == retailerId }
                ?: ReturnWindowCalculator.matchRetailerRule(retailerId, ruleList)

            val effectiveManualDeadline = manualDeadline
                ?: customCategoryReturnDays?.let { purchaseDate.plusDays(it.toLong()) }

            val result = ReturnWindowCalculator.calculate(
                rule = rule,
                purchaseDate = purchaseDate,
                category = category,
                isMember = isMember,
                manualReturnDeadline = effectiveManualDeadline
            )

            val totalCents = parseCents(amountText)
            val resolvedCategoryLabel = customCategoryName?.takeIf { it.isNotBlank() } ?: category.name

            val entity = ReceiptEntity(
                title = title.ifBlank { "${rule.displayName} Receipt" },
                retailerId = rule.id,
                retailerName = rule.displayName,
                orderNumber = orderNumber.trim(),
                purchaseDateEpochDay = purchaseDate.toEpochDay(),
                returnDeadlineEpochDay = result.returnDeadline?.toEpochDay(),
                warrantyEndEpochDay = result.warrantyEndDate?.toEpochDay(),
                isOpenEndedReturn = result.isOpenEnded,
                isMemberExtended = isMember,
                isManualDeadlineOverride = effectiveManualDeadline != null,
                totalAmountCents = totalCents,
                itemCategory = resolvedCategoryLabel,
                imagePath = _savedImagePath.value,
                pdfPath = _savedPdfPath.value,
                isHsaEligible = isHsaEligible || splitItems.any { it.isHsaEligible },
                hsaPaymentSource = if (isHsaEligible) hsaPaymentSource else HsaPaymentSource.NONE,
                hsaReimbursementStatus = if (isHsaEligible) HsaReimbursementStatus.UNCLAIMED else HsaReimbursementStatus.NOT_APPLICABLE,
                hsaCategory = if (isHsaEligible) hsaCategory else HsaCategory.NONE,
                taxYear = purchaseDate.year,
                familyMemberId = familyMemberId,
                notes = notes.trim(),
                ruleExplanation = if (customCategoryName != null && customCategoryReturnDays != null) {
                    "Custom category \"$customCategoryName\" ($customCategoryReturnDays-day window)."
                } else {
                    result.explanation
                }
            )

            val itemEntities = splitItems.filter { it.description.isNotBlank() }.map { draft ->
                val itemWindow = ReturnWindowCalculator.calculate(
                    rule = rule,
                    purchaseDate = purchaseDate,
                    category = draft.category,
                    isMember = isMember
                )
                ReceiptItemEntity(
                    receiptId = 0,
                    description = draft.description.trim(),
                    amountCents = parseCents(draft.amountText),
                    category = draft.category.name,
                    returnDeadlineEpochDay = itemWindow.returnDeadline?.toEpochDay(),
                    warrantyEndEpochDay = itemWindow.warrantyEndDate?.toEpochDay(),
                    isHsaEligible = draft.isHsaEligible,
                    hsaCategory = if (draft.isHsaEligible) draft.hsaCategory else HsaCategory.NONE
                )
            }

            val customFieldEntities = customFields
                .filter { it.label.isNotBlank() && it.value.isNotBlank() }
                .map {
                    ReceiptCustomFieldEntity(
                        receiptId = 0,
                        fieldLabel = it.label.trim(),
                        fieldValue = it.value.trim()
                    )
                }

            val id = repository.saveReceipt(entity, itemEntities, customFieldEntities)

            _savedImagePath.value?.let { path ->
                OcrWorker.enqueue(context, id, path)
            }

            analyticsTracker.logReceiptScanned()
            analyticsTracker.logRetailerRuleApplied(rule.id)

            withContext(Dispatchers.Main) { onSaved(id) }
        }
    }

    private fun parseCents(text: String): Long {
        val cleaned = text.replace("$", "").replace(",", "").trim()
        return cleaned.toDoubleOrNull()?.let { Math.round(it * 100.0) } ?: 0L
    }
}
