package com.returnvault.offline.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ReturnStatus {
    ACTIVE,
    RETURNED,
    EXPIRED,
    KEEPING
}

enum class HsaPaymentSource {
    NONE,
    HSA_PAID,
    REIMBURSE_LATER
}

enum class HsaReimbursementStatus {
    NOT_APPLICABLE,
    PENDING_DOCUMENTATION,
    UNCLAIMED,
    PARTIALLY_REIMBURSED,
    FULLY_REIMBURSED
}

enum class HsaCategory(val label: String) {
    NONE("General"),
    VISION("Vision"),
    DENTAL("Dental"),
    OTC_MEDS("OTC Meds"),
    MEDICAL("Medical")
}

@Entity(
    tableName = "receipts",
    indices = [
        Index(value = ["retailerId"]),
        Index(value = ["returnDeadlineEpochDay"]),
        Index(value = ["isHsaEligible", "taxYear"]),
        Index(value = ["familyMemberId"])
    ]
)
data class ReceiptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val retailerId: String,
    val retailerName: String,
    val orderNumber: String = "",
    val purchaseDateEpochDay: Long,
    val returnDeadlineEpochDay: Long? = null,
    val warrantyEndEpochDay: Long? = null,
    val isOpenEndedReturn: Boolean = false,
    val isMemberExtended: Boolean = false,
    val isManualDeadlineOverride: Boolean = false,
    val totalAmountCents: Long = 0L,
    val itemCategory: String = "GENERAL",
    val imagePath: String? = null,
    val pdfPath: String? = null,
    val ocrRawText: String = "",
    val ocrCompleted: Boolean = false,
    val returnStatus: ReturnStatus = ReturnStatus.ACTIVE,
    // HSA / FSA Tax-Ready Vault fields
    val isHsaEligible: Boolean = false,
    val hsaPaymentSource: HsaPaymentSource = HsaPaymentSource.NONE,
    val hsaReimbursementStatus: HsaReimbursementStatus = HsaReimbursementStatus.NOT_APPLICABLE,
    val hsaCategory: HsaCategory = HsaCategory.NONE,
    val reimbursedAmountCents: Long = 0L,
    val taxYear: Int = 2026,
    val familyMemberId: Long? = null,
    val notes: String = "",
    val ruleExplanation: String = "",
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)
