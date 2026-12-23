package com.returnvault.offline.domain.rules

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

class ReturnWindowCalculatorTest {

    private val amazon = RetailerRuleDto(
        id = "amazon",
        displayName = "Amazon",
        aliases = listOf("amazon.com", "amzn"),
        standardReturnDays = 30,
        defaultWarrantyMonths = 12,
        holidayWindow = HolidayWindowDto("2026-11-01", "2026-12-31", "2027-01-31"),
        categoryOverrides = listOf(
            CategoryOverrideDto(
                category = "APPLE",
                displayName = "Apple Products",
                standardReturnDays = 30,
                holidayPurchaseStartDate = "2026-11-01",
                holidayPurchaseEndDate = "2026-12-31",
                holidayReturnCutoffDate = "2027-01-15"
            )
        )
    )

    private val costco = RetailerRuleDto(
        id = "costco",
        displayName = "Costco",
        standardReturnDays = 0,
        openEndedReturn = true,
        defaultWarrantyMonths = 24,
        categoryOverrides = listOf(
            CategoryOverrideDto(
                category = "ELECTRONICS",
                displayName = "Electronics & Major Appliances",
                standardReturnDays = 90
            )
        )
    )

    private val target = RetailerRuleDto(
        id = "target",
        displayName = "Target",
        standardReturnDays = 90,
        defaultWarrantyMonths = 12,
        holidayWindow = HolidayWindowDto("2026-11-01", "2026-12-24", "2027-01-24"),
        categoryOverrides = listOf(
            CategoryOverrideDto(
                category = "ELECTRONICS",
                displayName = "Electronics & Entertainment",
                standardReturnDays = 30,
                holidayPurchaseStartDate = "2026-11-01",
                holidayPurchaseEndDate = "2026-12-24",
                holidayReturnCutoffDate = "2027-01-24"
            ),
            CategoryOverrideDto(
                category = "APPLE",
                displayName = "Apple, Beats & Mobile Phones",
                standardReturnDays = 15,
                holidayPurchaseStartDate = "2026-11-01",
                holidayPurchaseEndDate = "2026-12-24",
                holidayReturnCutoffDate = "2027-01-08"
            )
        ),
        membershipOption = MembershipOptionDto(
            label = "Target Circle Card (+30 days)",
            extraDays = 30
        )
    )

    private val bestBuy = RetailerRuleDto(
        id = "best_buy",
        displayName = "Best Buy",
        standardReturnDays = 15,
        defaultWarrantyMonths = 12,
        holidayWindow = HolidayWindowDto("2026-10-30", "2026-12-31", "2027-01-15"),
        membershipOption = MembershipOptionDto(
            label = "My Best Buy Plus / Total",
            overrideStandardDays = 60,
            holidayPurchaseEndDate = "2026-12-03",
            holidayReturnCutoffDate = "2027-01-31"
        )
    )

    private val walmart = RetailerRuleDto(
        id = "walmart",
        displayName = "Walmart",
        standardReturnDays = 90,
        defaultWarrantyMonths = 12,
        holidayWindow = HolidayWindowDto("2026-10-01", "2026-12-31", "2027-01-31")
    )

    @Test
    fun amazon_holidayStandard_returnsJan31_2027() {
        val res = ReturnWindowCalculator.calculate(amazon, LocalDate.of(2026, 11, 20))
        assertThat(res.returnDeadline).isEqualTo(LocalDate.of(2027, 1, 31))
        assertThat(res.isHolidayRuleApplied).isTrue()
    }

    @Test
    fun amazon_holidayApple_returnsJan15_2027() {
        val res = ReturnWindowCalculator.calculate(
            amazon,
            LocalDate.of(2026, 11, 25),
            category = ItemCategory.APPLE
        )
        assertThat(res.returnDeadline).isEqualTo(LocalDate.of(2027, 1, 15))
        assertThat(res.isHolidayRuleApplied).isTrue()
    }

    @Test
    fun costco_general_isOpenEnded() {
        val res = ReturnWindowCalculator.calculate(costco, LocalDate.of(2026, 12, 1))
        assertThat(res.isOpenEnded).isTrue()
        assertThat(res.returnDeadline).isNull()
    }

    @Test
    fun costco_electronics_is90Days() {
        val purchase = LocalDate.of(2026, 12, 1)
        val res = ReturnWindowCalculator.calculate(costco, purchase, category = ItemCategory.ELECTRONICS)
        assertThat(res.isOpenEnded).isFalse()
        assertThat(res.returnDeadline).isEqualTo(purchase.plusDays(90))
    }

    @Test
    fun target_circleCard_adds30DaysStandard() {
        val purchase = LocalDate.of(2026, 5, 1)
        val res = ReturnWindowCalculator.calculate(target, purchase, isMember = true)
        assertThat(res.returnDeadline).isEqualTo(purchase.plusDays(120))
        assertThat(res.isMemberExtended).isTrue()
    }

    @Test
    fun target_holidayElectronics_returnsJan24_2027() {
        val res = ReturnWindowCalculator.calculate(
            target,
            LocalDate.of(2026, 12, 10),
            category = ItemCategory.ELECTRONICS
        )
        assertThat(res.returnDeadline).isEqualTo(LocalDate.of(2027, 1, 24))
    }

    @Test
    fun target_holidayApple_returnsJan8_2027() {
        val res = ReturnWindowCalculator.calculate(
            target,
            LocalDate.of(2026, 12, 10),
            category = ItemCategory.APPLE
        )
        assertThat(res.returnDeadline).isEqualTo(LocalDate.of(2027, 1, 8))
    }

    @Test
    fun bestBuy_standard_is15Days() {
        val purchase = LocalDate.of(2026, 8, 1)
        val res = ReturnWindowCalculator.calculate(bestBuy, purchase)
        assertThat(res.returnDeadline).isEqualTo(purchase.plusDays(15))
    }

    @Test
    fun bestBuy_holidayStandard_returnsJan15_2027() {
        val res = ReturnWindowCalculator.calculate(bestBuy, LocalDate.of(2026, 11, 15))
        assertThat(res.returnDeadline).isEqualTo(LocalDate.of(2027, 1, 15))
    }

    @Test
    fun bestBuy_plusTotalHolidayBeforeDec3_returnsJan31_2027() {
        val res = ReturnWindowCalculator.calculate(bestBuy, LocalDate.of(2026, 11, 20), isMember = true)
        assertThat(res.returnDeadline).isEqualTo(LocalDate.of(2027, 1, 31))
    }

    @Test
    fun walmart_holidayOctToDec_returnsJan31_2027() {
        val res = ReturnWindowCalculator.calculate(walmart, LocalDate.of(2026, 10, 5))
        assertThat(res.returnDeadline).isEqualTo(LocalDate.of(2027, 1, 31))
    }

    @Test
    fun manualOverride_alwaysWins() {
        val overrideDate = LocalDate.of(2027, 3, 15)
        val res = ReturnWindowCalculator.calculate(
            bestBuy,
            LocalDate.of(2026, 11, 15),
            manualReturnDeadline = overrideDate
        )
        assertThat(res.returnDeadline).isEqualTo(overrideDate)
        assertThat(res.isManualOverride).isTrue()
    }
}
