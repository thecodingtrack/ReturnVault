package com.returnvault.offline.platform.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.returnvault.offline.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

interface AdManager {
    val shouldShowAds: StateFlow<Boolean>
    val isRewardedReady: StateFlow<Boolean>
    fun initialize()
    fun updateProStatus(isPro: Boolean)
    fun loadRewardedAd()
    fun showRewardedAd(activity: Activity, onRewardEarned: () -> Unit, onDismissed: () -> Unit = {})
}

@Singleton
class AdMobAdManager @Inject constructor(
    @ApplicationContext private val context: Context
) : AdManager {

    private val _shouldShowAds = MutableStateFlow(!BuildConfig.IS_PRO)
    override val shouldShowAds: StateFlow<Boolean> = _shouldShowAds.asStateFlow()

    private val _isRewardedReady = MutableStateFlow(false)
    override val isRewardedReady: StateFlow<Boolean> = _isRewardedReady.asStateFlow()

    private var rewardedAd: RewardedAd? = null
    private var initialized = false

    override fun initialize() {
        if (initialized || !_shouldShowAds.value) return
        initialized = true
        runCatching {
            MobileAds.initialize(context)
            loadRewardedAd()
        }
    }

    override fun updateProStatus(isPro: Boolean) {
        val show = !isPro && !BuildConfig.IS_PRO
        _shouldShowAds.value = show
        if (!show) {
            rewardedAd = null
            _isRewardedReady.value = false
        } else {
            initialize()
        }
    }

    override fun loadRewardedAd() {
        if (!_shouldShowAds.value) return
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            context,
            BuildConfig.ADMOB_REWARDED_UNIT_ID,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    _isRewardedReady.value = true
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    rewardedAd = null
                    _isRewardedReady.value = false
                }
            }
        )
    }

    override fun showRewardedAd(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onDismissed: () -> Unit
    ) {
        val ad = rewardedAd
        if (ad == null || !_shouldShowAds.value) {
            onDismissed()
            return
        }
        rewardedAd = null
        _isRewardedReady.value = false
        ad.show(activity) {
            onRewardEarned()
        }
        loadRewardedAd()
        onDismissed()
    }
}
