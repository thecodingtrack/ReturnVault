package com.returnvault.offline.domain.rules

import kotlinx.serialization.Serializable

@Serializable
data class RetailerRulesConfig(
    val schemaVersion: Int = 1,
    val effectiveSeason: String = "2026-2027",
    val rules: List<RetailerRuleDto> = emptyList()
)

@Serializable
data class RetailerRuleDto(
    val id: String,
    val displayName: String,
    val aliases: List<String> = emptyList(),
    val standardReturnDays: Int = 30,
    val openEndedReturn: Boolean = false,
    val defaultWarrantyMonths: Int = 12,
    val holidayWindow: HolidayWindowDto? = null,
    val categoryOverrides: List<CategoryOverrideDto> = emptyList(),
    val membershipOption: MembershipOptionDto? = null
)

@Serializable
data class HolidayWindowDto(
    val purchaseStartDate: String,
    val purchaseEndDate: String,
    val returnCutoffDate: String,
    val notes: String = ""
)

@Serializable
data class CategoryOverrideDto(
    val category: String,
    val displayName: String,
    val standardReturnDays: Int,
    val holidayPurchaseStartDate: String? = null,
    val holidayPurchaseEndDate: String? = null,
    val holidayReturnCutoffDate: String? = null,
    val notes: String = ""
)

@Serializable
data class MembershipOptionDto(
    val label: String,
    val extraDays: Int = 0,
    val overrideStandardDays: Int? = null,
    val holidayPurchaseEndDate: String? = null,
    val holidayReturnCutoffDate: String? = null
)

enum class ItemCategory(val label: String) {
    GENERAL("General Merchandise"),
    ELECTRONICS("Electronics / Appliances"),
    APPLE("Apple / Beats / Mobile"),
    HSA_OTC("HSA/FSA OTC Meds"),
    HSA_VISION("HSA/FSA Vision"),
    HSA_DENTAL("HSA/FSA Dental"),
    HSA_MEDICAL("HSA/FSA Medical")
}

data class ReturnWindowResult(
    val retailerId: String,
    val retailerDisplayName: String,
    val returnDeadline: java.time.LocalDate?,
    val warrantyEndDate: java.time.LocalDate?,
    val isOpenEnded: Boolean,
    val isHolidayRuleApplied: Boolean,
    val isMemberExtended: Boolean,
    val isManualOverride: Boolean,
    val explanation: String
)
