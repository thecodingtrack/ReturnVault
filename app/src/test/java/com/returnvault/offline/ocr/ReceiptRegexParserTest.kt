package com.returnvault.offline.ocr

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

class ReceiptRegexParserTest {

    @Test
    fun parsesBestBuyReceiptFields() {
        val sampleOcr = """
            BEST BUY STORE #0412
            Order # BBY01-806944210
            Date: 12/10/2026
            Sony WH-1000XM5 Headphones   $329.99
            Subtotal                     $329.99
            Total                        $359.69
        """.trimIndent()

        val parsed = ReceiptRegexParser.parse(sampleOcr)
        assertThat(parsed.retailerName).isEqualTo("Best Buy")
        assertThat(parsed.orderNumber).isEqualTo("BBY01-806944210")
        assertThat(parsed.purchaseDate).isEqualTo(LocalDate.of(2026, 12, 10))
        assertThat(parsed.totalAmountCents).isEqualTo(35969L)
    }

    @Test
    fun parsesCostcoReceiptWithMonthNameDate() {
        val sampleOcr = """
            COSTCO WHOLESALE #104
            Nov 28, 2026
            Invoice ID: CST-71029384
            Grand Total $42.50
        """.trimIndent()

        val parsed = ReceiptRegexParser.parse(sampleOcr)
        assertThat(parsed.retailerName).isEqualTo("Costco")
        assertThat(parsed.purchaseDate).isEqualTo(LocalDate.of(2026, 11, 28))
        assertThat(parsed.orderNumber).isEqualTo("CST-71029384")
        assertThat(parsed.totalAmountCents).isEqualTo(4250L)
    }
}
