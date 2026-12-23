package com.returnvault.offline.platform.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class RootCheckResult(
    val isRooted: Boolean,
    val reasons: List<String>
)

/**
 * Lightweight on-device RootCheck utility (no network calls, no crashes).
 * Checks common su binaries, test-keys build tags, known root packages, and writable system paths.
 */
@Singleton
class SecurityChecker @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val knownSuPaths = listOf(
        "/system/app/Superuser.apk",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/su",
        "/su/bin/su",
        "/system/xbin/daemonsu"
    )

    private val knownRootPackages = listOf(
        "com.topjohnwu.magisk",
        "eu.chainfire.supersu",
        "com.koushikdutta.superuser",
        "com.noshufou.android.su",
        "me.weishu.kernelsu",
        "com.kingroot.kinguser"
    )

    fun checkDeviceIntegrity(): RootCheckResult {
        val reasons = mutableListOf<String>()

        if (Build.TAGS?.contains("test-keys") == true) {
            reasons += "Build signed with test-keys"
        }

        if (knownSuPaths.any { path -> runCatching { File(path).exists() }.getOrDefault(false) }) {
            reasons += "Root binary (su) detected"
        }

        val pm = context.packageManager
        val foundPackages = knownRootPackages.filter { pkg ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
        }
        if (foundPackages.isNotEmpty()) {
            reasons += "Root management package installed (${foundPackages.joinToString()})"
        }

        if (hasWritableSystemPath()) {
            reasons += "System directory appears writable"
        }

        return RootCheckResult(
            isRooted = reasons.isNotEmpty(),
            reasons = reasons
        )
    }

    private fun hasWritableSystemPath(): Boolean {
        val testPaths = listOf("/system", "/system/bin", "/system/xbin", "/vendor/bin")
        return testPaths.any { path ->
            runCatching {
                val dir = File(path)
                dir.exists() && dir.canWrite()
            }.getOrDefault(false)
        }
    }
}
