package com.smartisanos.sidebar

import android.app.ActivityManager
import android.app.KeyguardManager
import android.content.Context
import android.content.res.Configuration
import android.provider.Settings
import com.smartisanos.sidebar.core.ZoomEnvironment

internal class AndroidZoomEnvironmentReader(
    private val context: Context,
    private val isAnimating: () -> Boolean,
    private val isBackupMode: () -> Boolean,
) {
    fun read(): ZoomEnvironment {
        val resolver = context.contentResolver
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return ZoomEnvironment(
            animating = isAnimating(),
            sidebarEnabled = Settings.Global.getInt(resolver, "side_bar_mode", 1) == 1,
            thumbPushDownEnabled = Settings.Global.getString(resolver, "thumb_push_down")
                .toBoolean(),
            smartShortcutEnabled = Settings.Global.getInt(
                resolver,
                "squeeze_side_buttons_enabled",
                1,
            ) == 1 && Settings.Global.getString(resolver, "squeeze_side_buttons") == "side_bar",
            smartisanKeySidebarEnabled = Settings.Global.getString(
                resolver,
                "smart_key_click_function",
            ) == "side_bar",
            landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
            keyguardLocked = keyguard?.isKeyguardLocked == true,
            featurePhoneMode = Settings.Global.getInt(resolver, "feature_phone_mode", 0) == 1,
            setupWizardShowing = Settings.Global.getInt(resolver, "device_provisioned", -1) == 0,
            backupMode = isBackupMode(),
            fingerprintEnrolling = isFingerprintEnrolling(),
        )
    }

    @Suppress("DEPRECATION")
    private fun isFingerprintEnrolling(): Boolean {
        val activityManager = context.getSystemService(ActivityManager::class.java) ?: return false
        val topActivity = activityManager.getRunningTasks(1).firstOrNull()?.topActivity
        return topActivity?.flattenToShortString() ==
            "com.android.settings/.FrontFingerprintEnrollingActivity"
    }
}
