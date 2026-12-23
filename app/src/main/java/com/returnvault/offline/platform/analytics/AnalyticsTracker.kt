package com.returnvault.offline.platform.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Privacy-safe analytics wrapper.
 * STRICT RULE: Never log OCR text, dollar amounts, order numbers, or medical/HSA notes.
 */
interface AnalyticsTracker {
    fun setCollectionEnabled(enabled: Boolean)
    fun logReceiptScanned()
    fun logOcrCompleted()
    fun logRetailerRuleApplied(retailer: String)
    fun logHsaExportGenerated()
    fun logAdRewardedCompleted()
    fun logProPaywallViewed()
}

@Singleton
class FirebaseAnalyticsTracker @Inject constructor(
    @ApplicationContext private val context: Context
) : AnalyticsTracker {

    private var optOut = false

    private val analytics: FirebaseAnalytics? by lazy {
        runCatching { FirebaseAnalytics.getInstance(context) }.getOrNull()
    }

    override fun setCollectionEnabled(enabled: Boolean) {
        optOut = !enabled
        runCatching { analytics?.setAnalyticsCollectionEnabled(enabled) }
    }

    override fun logReceiptScanned() = logEvent("receipt_scanned")

    override fun logOcrCompleted() = logEvent("ocr_completed")

    override fun logRetailerRuleApplied(retailer: String) {
        val safeRetailer = retailer.take(32).replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
        logEvent("retailer_rule_applied", Bundle().apply {
            putString("retailer", safeRetailer)
        })
    }

    override fun logHsaExportGenerated() = logEvent("hsa_export_generated")

    override fun logAdRewardedCompleted() = logEvent("ad_rewarded_completed")

    override fun logProPaywallViewed() = logEvent("pro_paywall_viewed")

    private fun logEvent(name: String, params: Bundle? = null) {
        if (optOut) return
        runCatching { analytics?.logEvent(name, params) }
    }
}
