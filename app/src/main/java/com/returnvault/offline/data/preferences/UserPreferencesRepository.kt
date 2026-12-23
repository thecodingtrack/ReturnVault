package com.returnvault.offline.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "returnvault_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val analyticsOptOut: Boolean = false,
    val biometricVaultLockEnabled: Boolean = false,
    val restrictBiometricsOnRooted: Boolean = true,
    val isProUnlocked: Boolean = false,
    val hasSeededInitialData: Boolean = false,
    val hasSeenOnboarding: Boolean = false
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val ANALYTICS_OPT_OUT = booleanPreferencesKey("analytics_opt_out")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val RESTRICT_BIO_ROOT = booleanPreferencesKey("restrict_bio_root")
        val IS_PRO_UNLOCKED = booleanPreferencesKey("is_pro_unlocked")
        val HAS_SEEDED = booleanPreferencesKey("has_seeded_initial_data")
        val HAS_SEEN_ONBOARDING = booleanPreferencesKey("has_seen_onboarding")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val themeMode = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.SYSTEM)
        UserPreferences(
            themeMode = themeMode,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            analyticsOptOut = prefs[Keys.ANALYTICS_OPT_OUT] ?: false,
            biometricVaultLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            restrictBiometricsOnRooted = prefs[Keys.RESTRICT_BIO_ROOT] ?: true,
            isProUnlocked = prefs[Keys.IS_PRO_UNLOCKED] ?: false,
            hasSeededInitialData = prefs[Keys.HAS_SEEDED] ?: false,
            hasSeenOnboarding = prefs[Keys.HAS_SEEN_ONBOARDING] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setAnalyticsOptOut(optOut: Boolean) {
        context.dataStore.edit { it[Keys.ANALYTICS_OPT_OUT] = optOut }
    }

    suspend fun setBiometricVaultLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setRestrictBiometricsOnRooted(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RESTRICT_BIO_ROOT] = enabled }
    }

    suspend fun setProUnlocked(unlocked: Boolean) {
        context.dataStore.edit { it[Keys.IS_PRO_UNLOCKED] = unlocked }
    }

    suspend fun markSeeded() {
        context.dataStore.edit { it[Keys.HAS_SEEDED] = true }
    }

    suspend fun setHasSeenOnboarding(seen: Boolean) {
        context.dataStore.edit { it[Keys.HAS_SEEN_ONBOARDING] = seen }
    }
}
