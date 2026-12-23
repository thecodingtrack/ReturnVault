package com.returnvault.offline.domain.rules

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Pure Kotlin offline US retailer return-window & warranty date calculator.
 * Supports 2026-2027 holiday overrides, category exceptions (Apple, Electronics),
 * retailer membership toggles (Target Circle Card, Best Buy Plus/Total), and manual overrides.
 */
object ReturnWindowCalculator {

    private val isoDate: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun matchRetailerRule(
        rawRetailerName: String,
        rules: List<RetailerRuleDto>
    ): RetailerRuleDto {
        val normalized = rawRetailerName.trim().lowercase()
        if (normalized.isEmpty()) {
            return rules.firstOrNull { it.id == "custom" } ?: defaultCustomRule()
        }
        return rules.firstOrNull { rule ->
            rule.id == normalized ||
                rule.displayName.lowercase() == normalized ||
                normalized.contains(rule.displayName.lowercase()) ||
                rule.aliases.any { alias -> normalized.contains(alias.lowercase()) }
        } ?: rules.firstOrNull { it.id == "custom" } ?: defaultCustomRule()
    }

    fun calculate(
        rule: RetailerRuleDto,
        purchaseDate: LocalDate,
        category: ItemCategory = ItemCategory.GENERAL,
        isMember: Boolean = false,
        manualReturnDeadline: LocalDate? = null,
        manualWarrantyEndDate: LocalDate? = null
    ): ReturnWindowResult {
        val defaultWarranty = purchaseDate.plusMonths(rule.defaultWarrantyMonths.toLong())
        val finalWarranty = manualWarrantyEndDate ?: defaultWarranty

        if (manualReturnDeadline != null) {
            return ReturnWindowResult(
                retailerId = rule.id,
                retailerDisplayName = rule.displayName,
                returnDeadline = manualReturnDeadline,
                warrantyEndDate = finalWarranty,
                isOpenEnded = false,
                isHolidayRuleApplied = false,
                isMemberExtended = isMember,
                isManualOverride = true,
                explanation = "Manual return deadline override set by user."
            )
        }

        // Check category-specific override (e.g., Apple on Amazon/Target, Electronics on Costco/Target)
        val catOverride = rule.categoryOverrides.firstOrNull {
            it.category.equals(category.name, ignoreCase = true)
        }

        // Costco open-ended satisfaction guarantee unless Electronics/Major Appliances (90 days)
        if (rule.openEndedReturn && catOverride == null) {
            return ReturnWindowResult(
                retailerId = rule.id,
                retailerDisplayName = rule.displayName,
                returnDeadline = null,
                warrantyEndDate = finalWarranty,
                isOpenEnded = true,
                isHolidayRuleApplied = false,
                isMemberExtended = isMember,
                isManualOverride = false,
                explanation = "${rule.displayName} open-ended satisfaction guarantee. Warranty tracked for ${rule.defaultWarrantyMonths} months."
            )
        }

        val memberOpt = rule.membershipOption.takeIf { isMember }

        // Determine standard base deadline
        val baseDays = when {
            memberOpt?.overrideStandardDays != null -> memberOpt.overrideStandardDays
            catOverride != null -> catOverride.standardReturnDays + (memberOpt?.extraDays ?: 0)
            else -> rule.standardReturnDays + (memberOpt?.extraDays ?: 0)
        }
        val standardDeadline = purchaseDate.plusDays(baseDays.toLong())

        // Check holiday cutoff override (category holiday first, then member holiday, then general holiday)
        var holidayDeadline: LocalDate? = null
        var holidayNote = ""

        if (catOverride?.holidayPurchaseStartDate != null &&
            catOverride.holidayPurchaseEndDate != null &&
            catOverride.holidayReturnCutoffDate != null
        ) {
            val start = parseIso(catOverride.holidayPurchaseStartDate)
            val end = parseIso(catOverride.holidayPurchaseEndDate)
            if (!purchaseDate.isBefore(start) && !purchaseDate.isAfter(end)) {
                holidayDeadline = parseIso(catOverride.holidayReturnCutoffDate)
                holidayNote = catOverride.notes.ifBlank {
                    "2026-2027 holiday rule (${catOverride.displayName})"
                }
            }
        }

        if (holidayDeadline == null && rule.holidayWindow != null) {
            val hw = rule.holidayWindow
            val start = parseIso(hw.purchaseStartDate)
            val defaultEnd = parseIso(hw.purchaseEndDate)
            val memberEnd = memberOpt?.holidayPurchaseEndDate?.let(::parseIso)
            val effectiveEnd = if (memberEnd != null && !purchaseDate.isBefore(start) && !purchaseDate.isAfter(memberEnd)) {
                memberEnd
            } else {
                defaultEnd
            }

            if (!purchaseDate.isBefore(start) && !purchaseDate.isAfter(effectiveEnd)) {
                holidayDeadline = if (memberEnd != null &&
                    !purchaseDate.isAfter(memberEnd) &&
                    memberOpt.holidayReturnCutoffDate != null
                ) {
                    holidayNote = "${memberOpt.label} holiday window through ${memberOpt.holidayReturnCutoffDate}."
                    parseIso(memberOpt.holidayReturnCutoffDate)
                } else {
                    holidayNote = hw.notes.ifBlank { "2026-2027 holiday extended return window." }
                    parseIso(hw.returnCutoffDate)
                }
            }
        }

        // For Target Apple/Beats/phones (standard 15d, holiday Jan 8, 2027) and standard rules,
        // take the later of standard vs holiday cutoff when holiday applies.
        val isHolidayApplied = holidayDeadline != null && !holidayDeadline.isBefore(standardDeadline)
        val finalDeadline = if (isHolidayApplied) {
            // Note: Target Circle Card adds +30 days on top of standard days; keep whichever is later
            holidayDeadline!!
        } else {
            standardDeadline
        }

        val explanation = when {
            isHolidayApplied -> holidayNote
            memberOpt != null -> "${memberOpt.label} applied ($baseDays-day window from purchase)."
            catOverride != null -> "${catOverride.displayName}: ${catOverride.standardReturnDays}-day window."
            else -> "${rule.displayName} standard $baseDays-day return window."
        }

        return ReturnWindowResult(
            retailerId = rule.id,
            retailerDisplayName = rule.displayName,
            returnDeadline = finalDeadline,
            warrantyEndDate = finalWarranty,
            isOpenEnded = false,
            isHolidayRuleApplied = isHolidayApplied,
            isMemberExtended = isMember,
            isManualOverride = false,
            explanation = explanation
        )
    }

    fun daysRemaining(deadline: LocalDate?, today: LocalDate = LocalDate.now()): Long? {
        return deadline?.let { ChronoUnit.DAYS.between(today, it) }
    }

    enum class UrgencyLevel {
        EXPIRED,
        DUE_URGENT,     // <= 7 days (Red)
        DUE_SOON,       // 8..30 days (Amber)
        SAFE_WARRANTY   // > 30 days or open-ended (Green)
    }

    fun urgencyFor(deadline: LocalDate?, isOpenEnded: Boolean, today: LocalDate = LocalDate.now()): UrgencyLevel {
        if (isOpenEnded || deadline == null) return UrgencyLevel.SAFE_WARRANTY
        val remaining = ChronoUnit.DAYS.between(today, deadline)
        return when {
            remaining < 0 -> UrgencyLevel.EXPIRED
            remaining <= 7 -> UrgencyLevel.DUE_URGENT
            remaining <= 30 -> UrgencyLevel.DUE_SOON
            else -> UrgencyLevel.SAFE_WARRANTY
        }
    }

    private fun parseIso(value: String): LocalDate = LocalDate.parse(value, isoDate)

    private fun defaultCustomRule() = RetailerRuleDto(
        id = "custom",
        displayName = "Custom Retailer",
        standardReturnDays = 30,
        openEndedReturn = false,
        defaultWarrantyMonths = 12
    )
}
