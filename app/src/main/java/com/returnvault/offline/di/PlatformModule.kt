package com.returnvault.offline.di

import com.returnvault.offline.platform.ads.AdManager
import com.returnvault.offline.platform.ads.AdMobAdManager
import com.returnvault.offline.platform.analytics.AnalyticsTracker
import com.returnvault.offline.platform.analytics.FirebaseAnalyticsTracker
import com.returnvault.offline.platform.billing.BillingManager
import com.returnvault.offline.platform.billing.PlayBillingManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PlatformModule {

    @Binds
    @Singleton
    abstract fun bindAdManager(impl: AdMobAdManager): AdManager

    @Binds
    @Singleton
    abstract fun bindAnalyticsTracker(impl: FirebaseAnalyticsTracker): AnalyticsTracker

    @Binds
    @Singleton
    abstract fun bindBillingManager(impl: PlayBillingManager): BillingManager
}
