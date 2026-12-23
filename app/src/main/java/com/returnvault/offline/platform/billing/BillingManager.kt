package com.returnvault.offline.platform.billing

import com.returnvault.offline.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class ProProduct(
    val id: String,
    val title: String,
    val priceDisplay: String,
    val badge: String? = null
)

interface BillingManager {
    val isPro: StateFlow<Boolean>
    val freeReceiptLimit: Int
    val products: List<ProProduct>
    fun canAddMoreReceipts(currentActiveCount: Int): Boolean
    fun purchaseProduct(productId: String, onComplete: (Boolean) -> Unit)
    fun restorePurchases(onComplete: (Boolean) -> Unit)
}

/**
 * Play Billing abstraction stub driven by BuildConfig.IS_PRO.
 * Swap internals with BillingClient queries/purchases when product IDs are active in Play Console.
 */
@Singleton
class PlayBillingManager @Inject constructor() : BillingManager {

    private val _isPro = MutableStateFlow(BuildConfig.IS_PRO)
    override val isPro: StateFlow<Boolean> = _isPro.asStateFlow()

    override val freeReceiptLimit: Int = 25

    override val products: List<ProProduct> = listOf(
        ProProduct(
            id = BuildConfig.PRODUCT_LIFETIME_PRO,
            title = "ReturnVault Pro Lifetime",
            priceDisplay = "$14.99 one-time",
            badge = "Best Value"
        ),
        ProProduct(
            id = BuildConfig.PRODUCT_ANNUAL_PRO,
            title = "ReturnVault Pro Annual",
            priceDisplay = "$9.99 / year · 7-day free trial"
        )
    )

    override fun canAddMoreReceipts(currentActiveCount: Int): Boolean {
        return _isPro.value || currentActiveCount < freeReceiptLimit
    }

    override fun purchaseProduct(productId: String, onComplete: (Boolean) -> Unit) {
        // Stub: simulates successful unlock for QA. Replace with BillingClient.launchBillingFlow.
        _isPro.value = true
        onComplete(true)
    }

    override fun restorePurchases(onComplete: (Boolean) -> Unit) {
        onComplete(_isPro.value)
    }
}
