package com.returnvault.offline.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.returnvault.offline.data.local.dao.ReceiptWithItems
import com.returnvault.offline.data.local.entity.HsaReimbursementStatus
import com.returnvault.offline.data.local.entity.ReceiptEntity
import com.returnvault.offline.data.local.entity.ReturnStatus
import com.returnvault.offline.data.repository.ReceiptRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ReceiptDetailViewModel @Inject constructor(
    private val repository: ReceiptRepository
) : ViewModel() {

    private val receiptId = MutableStateFlow<Long?>(null)

    val receiptWithItems: StateFlow<ReceiptWithItems?> = receiptId
        .flatMapLatest { id ->
            if (id == null) flowOf(null) else repository.observeReceiptWithItems(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun loadReceipt(id: Long) {
        receiptId.value = id
    }

    fun updateReturnStatus(receipt: ReceiptEntity, status: ReturnStatus) {
        viewModelScope.launch {
            repository.updateReceipt(receipt.copy(returnStatus = status))
        }
    }

    fun updateHsaReimbursementStatus(
        receipt: ReceiptEntity,
        status: HsaReimbursementStatus,
        reimbursedAmountCents: Long = receipt.reimbursedAmountCents
    ) {
        viewModelScope.launch {
            val amount = if (status == HsaReimbursementStatus.FULLY_REIMBURSED) {
                receipt.totalAmountCents
            } else {
                reimbursedAmountCents
            }
            repository.updateReceipt(
                receipt.copy(
                    hsaReimbursementStatus = status,
                    reimbursedAmountCents = amount
                )
            )
        }
    }

    fun deleteReceipt(receipt: ReceiptEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteReceipt(receipt)
            onDeleted()
        }
    }
}
