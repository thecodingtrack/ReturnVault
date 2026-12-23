package com.returnvault.offline.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.returnvault.offline.BuildConfig

/**
 * Compact adaptive AdMob banner shown ONLY on Home Hub and PDF Export result screen.
 * Never placed inside HSA/FSA Vault, Camera Scanner, or Return Desk mode.
 */
@Composable
fun AdaptiveBannerAd(
    showAds: Boolean,
    modifier: Modifier = Modifier
) {
    if (!showAds || BuildConfig.IS_PRO || LocalInspectionMode.current) return

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        factory = { context ->
            AdView(context).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = BuildConfig.ADMOB_BANNER_UNIT_ID
                loadAd(AdRequest.Builder().build())
            }
        }
    )
}
