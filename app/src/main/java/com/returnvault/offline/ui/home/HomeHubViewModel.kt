package com.returnvault.offline.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.returnvault.offline.data.local.dao.ReceiptWithItems
import com.returnvault.offline.data.local.entity.HsaReimbursementStatus
import com.returnvault.offline.data.local.entity.ReceiptCustomFieldEntity
import com.returnvault.offline.data.local.entity.ReceiptEntity
import com.returnvault.offline.data.local.entity.ReturnStatus
import com.returnvault.offline.data.repository.ReceiptRepository
import com.returnvault.offline.domain.rules.ReturnWindowCalculator
import com.returnvault.offline.domain.rules.ReturnWindowCalculator.UrgencyLevel
import com.returnvault.offline.platform.ads.AdManager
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

enum class HomeUrgencyFilter(val label: String) {
    ALL("All"),
    URGENT("Due ≤ 7d"),
    SOON("8–30d"),
    SAFE("Safe / Warranty")
}

@HiltViewModel
class HomeHubViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: ReceiptRepository,
    adManager: AdManager
) : ViewModel() {

    val searchQuery: StateFlow<String> = savedStateHandle.getStateFlow("home_search", "")
    private val _selectedFilter = MutableStateFlow(HomeUrgencyFilter.ALL)
    val selectedFilter: StateFlow<HomeUrgencyFilter> = _selectedFilter

    private val _selectedReceiptId = MutableStateFlow<Long?>(savedStateHandle["selected_receipt_id"])
    val selectedReceiptId: StateFlow<Long?> = _selectedReceiptId

    val shouldShowAds: StateFlow<Boolean> = adManager.shouldShowAds

    val receipts: StateFlow<List<ReceiptEntity>> = combine(
        searchQuery.flatMapLatest { q -> repository.searchReceipts(q) },
        _selectedFilter
    ) { list, filter ->
        val today = LocalDate.now()
        list.filter { receipt ->
            if (filter == HomeUrgencyFilter.ALL) return@filter true
            val deadline = receipt.returnDeadlineEpochDay?.let { LocalDate.ofEpochDay(it) }
            val urgency = ReturnWindowCalculator.urgencyFor(deadline, receipt.isOpenEndedReturn, today)
            when (filter) {
                HomeUrgencyFilter.URGENT -> urgency == UrgencyLevel.DUE_URGENT
                HomeUrgencyFilter.SOON -> urgency == UrgencyLevel.DUE_SOON
                HomeUrgencyFilter.SAFE -> urgency == UrgencyLevel.SAFE_WARRANTY
                HomeUrgencyFilter.ALL -> true
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedReceiptDetail: StateFlow<ReceiptWithItems?> = _selectedReceiptId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeReceiptWithItems(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun onSearchQueryChange(query: String) {
        savedStateHandle["home_search"] = query
    }

    fun onFilterChange(filter: HomeUrgencyFilter) {
        _selectedFilter.value = filter
    }

    fun selectReceipt(id: Long?) {
        _selectedReceiptId.value = id
        savedStateHandle["selected_receipt_id"] = id
    }

    fun updateReturnStatus(receipt: ReceiptEntity, status: ReturnStatus) {
        viewModelScope.launch { repository.updateReceipt(receipt.copy(returnStatus = status)) }
    }

    fun updateHsaStatus(receipt: ReceiptEntity, status: HsaReimbursementStatus) {
        viewModelScope.launch {
            val amount = if (status == HsaReimbursementStatus.FULLY_REIMBURSED) receipt.totalAmountCents else receipt.reimbursedAmountCents
            repository.updateReceipt(receipt.copy(hsaReimbursementStatus = status, reimbursedAmountCents = amount))
        }
    }

    fun deleteReceipt(receipt: ReceiptEntity) {
        viewModelScope.launch {
            repository.deleteReceipt(receipt)
            if (_selectedReceiptId.value == receipt.id) selectReceipt(null)
        }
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
